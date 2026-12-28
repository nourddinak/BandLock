package com.nourddinak.bandlock

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.Status
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.isMloLocked
import com.nourddinak.bandlock.core.statusOf
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.WifiReader
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Pure pre-flight eligibility check for starting [LockService] with FOREGROUND_SERVICE_TYPE_LOCATION.
 * Calling startForegroundService() when startForeground() is guaranteed to fail with SecurityException
 * or ForegroundServiceStartNotAllowedException leads to ForegroundServiceDidNotStartInTimeException.
 */
internal fun canStartLocationFgs(
    sdkInt: Int,
    hasLocation: Boolean,
    hasBackgroundLocation: Boolean,
    isForeground: Boolean,
    fromBackground: Boolean,
    fromBoot: Boolean,
    batteryUnrestricted: Boolean,
): Boolean {
    if (!hasLocation) return false
    val fg = !fromBackground && isForeground
    if (fg) return true
    if (fromBackground && !hasBackgroundLocation) return false
    if (sdkInt >= 34 && !hasBackgroundLocation) return false
    if (fromBackground && !fromBoot && sdkInt >= 31 && !batteryUnrestricted) return false
    return true
}

/**
 * The watcher. Re-evaluates on Wi-Fi changes, on new scan results and every 10 s, and asks for
 * scans sparingly: Android allows apps about 4 scans per 2 minutes, and scans cost battery.
 */
class LockService : Service() {
    private val exec = Executors.newSingleThreadScheduledExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var lastScan = 0L
    private var lastText = ""
    @Volatile private var lastNotification: Notification? = null
    private var registered = false
    private var loopScheduled = false

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = post()
        override fun onLost(network: Network) = post()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = post()
    }
    // Android 11+: created lazily so the class is never loaded on Android 10.
    @get:androidx.annotation.RequiresApi(30)
    @delegate:android.annotation.SuppressLint("NewApi")
    private val authListener by lazy { authListener() }
    @androidx.annotation.RequiresApi(30)
    private fun authListener() = WifiManager.SuggestionConnectionStatusListener { suggestion, status ->
        if (status != WifiManager.STATUS_SUGGESTION_CONNECTION_FAILURE_AUTHENTICATION) return@SuggestionConnectionStatusListener
        val ssid = suggestion.ssid?.removeSurrounding("\"") ?: return@SuggestionConnectionStatusListener
        Log.w(TAG, "password rejected for $ssid")
        Store.get(this).updateNetwork(ssid) { it.copy(authFailed = true) }
        Notices.wrongPassword(this, ssid)
    }
    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = post()
    }

    @Volatile private var lastStartId = 0

    private fun promoteToForeground() {
        Notices.createChannels(this)
        val n = lastNotification ?: Notices.status(this, Loc.ctx(this).getString(R.string.starting))
        startForeground(Notices.STATUS_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        lastNotification = n
        clearBgGuards(this)
    }

    private fun ensureRegistered() {
        if (registered) return
        registered = true
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), netCallback,
            )
        }.onFailure { Log.w(TAG, "registerNetworkCallback failed: ${it.javaClass.simpleName}") }
        runCatching {
            ContextCompat.registerReceiver(
                this, scanReceiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.w(TAG, "registerReceiver failed: ${it.javaClass.simpleName}") }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WifiReader.wifi(this).addSuggestionConnectionStatusListener(exec, authListener)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val wasPending = synchronized(stateLock) {
            val p = startPending
            startPending = false
            p
        }
        val lockOn = Store.get(this).now.lockOn
        // System START_STICKY restart (intent == null, no startForegroundService() obligation):
        // do not call startForeground() if the lock is off or background start is not permitted.
        if (intent == null && !wasPending) {
            if (!lockOn || !canStart(this, fromBackground = true, fromBoot = false)) {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
        try {
            promoteToForeground()
        } catch (e: Exception) {
            // Android refused (e.g. background restriction or permission revoked mid-flight).
            // Fail safe: never leave a pin without a watcher.
            Log.w(TAG, "foreground start refused: ${e.javaClass.simpleName}")
            if (Build.VERSION.SDK_INT < 34) {
                runCatching {
                    Notices.createChannels(this)
                    startForeground(Notices.STATUS_ID, Notices.status(this, Loc.ctx(this).getString(R.string.starting)))
                }
            }
            synchronized(stateLock) {
                if (instance === this) {
                    running = false
                    instance = null
                }
            }
            Lock.disableAsync(applicationContext, notifyStopped = true)
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (!lockOn) {
            // Lock was turned off while startForegroundService() was in flight; startForeground()
            // has now satisfied Android's contract, so we can stop cleanly.
            synchronized(stateLock) {
                if (instance === this) {
                    running = false
                    instance = null
                }
            }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf(startId)
            return START_NOT_STICKY
        }
        synchronized(stateLock) {
            running = true
            instance = this
        }
        ensureRegistered()
        if (!loopScheduled) {
            loopScheduled = true
            exec.scheduleWithFixedDelay(::loop, 0, 10, TimeUnit.SECONDS)
        } else {
            post()
        }
        return START_STICKY
    }

    private fun post() {
        if (!exec.isShutdown) exec.execute(::evaluate)
    }

    private fun recheck() {
        if (!exec.isShutdown) exec.execute {
            lastText = ""
            evaluate()
        }
    }

    private fun requestStop() {
        main.post {
            val id = lastStartId
            if (id == 0) return@post
            if (Store.get(this).now.lockOn) return@post
            synchronized(stateLock) {
                if (isStartPendingLocked()) return@post
                if (instance === this) {
                    running = false
                    instance = null
                }
            }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf(id)
        }
    }

    private fun loop() {
        evaluate()
        val nets = Store.get(this).now.networks
        val unsettled = nets.any { it.state.pinned == null || it.state.troubleSince != null || it.state.stuck }
        val screenOn = getSystemService(PowerManager::class.java).isInteractive
        val every = when {
            unsettled && screenOn -> 30_000L
            unsettled -> 120_000L
            screenOn -> 60_000L
            else -> 300_000L
        }
        val now = System.currentTimeMillis()
        if (now - lastScan >= every && WifiReader.requestScan(this)) lastScan = now
    }

    private fun evaluate() = runCatching {
        val store = Store.get(this)
        if (!store.now.lockOn) {
            requestStop()
            return@runCatching
        }
        Engine.tick(this)
        val conn = WifiReader.connection(this)
        val nets = store.now.networks
        // The network the phone is on (or the first one) leads the notification.
        val lead = nets.find { it.ssid == conn?.ssid } ?: nets.firstOrNull()
        val text = lead?.let {
            val st = statusOf(true, it.ssid, it.state, it.authFailed, conn, it.target)
            // Locked: keep the chosen band steady on MLO (instead of flipping between links); Smart shows actual band.
            val mlo = it.target != Target.AUTO && isMloLocked(conn, it.ssid, it.target, it.state.pinned, it.ap)
            val band = when {
                mlo -> it.target.short
                conn?.ssid == it.ssid -> bandOf(conn.freqMhz).short
                else -> it.target.short
            }
            if (st == Status.LOCKED) Loc.ctx(this).getString(R.string.st_target_locked, it.ssid, band) else "${it.ssid} · " + Loc.ctx(this).getString(st.res)
        } ?: Loc.ctx(this).getString(R.string.no_networks)
        val key = text + lead?.target
        if (key != lastText) {
            lastText = key
            val has6 = lead != null && WifiReader.accessPoints(this).any { it.ssid == lead.ssid && it.band == Band.GHZ_6 }
            val n = Notices.status(this, text, lead?.let { ActionReceiver.notificationActions(this, it.ssid, it.target, has6) }.orEmpty())
            lastNotification = n
            Notices.postStatus(this, n)
            Lock.updateTile(this)
        }
    }.onFailure { Log.w(TAG, "evaluate failed", it) }

    override fun onDestroy() {
        synchronized(stateLock) {
            if (instance === this) {
                running = false
                instance = null
            }
        }
        exec.shutdownNow()
        if (registered) {
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(netCallback) }
            runCatching { unregisterReceiver(scanReceiver) }
            if (Build.VERSION.SDK_INT >= 30) runCatching { WifiReader.wifi(this).removeSuggestionConnectionStatusListener(authListener) }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        private const val TAG = "BandLock"
        private const val START_PENDING_TIMEOUT_MS = 15_000L
        private const val BG_PREFS = "bandlock-fgs"
        private const val KEY_BG_PENDING = "bg_start_pending"
        private const val KEY_BG_BLOCKED = "bg_start_blocked"

        private val stateLock = Any()
        @Volatile private var instance: LockService? = null
        @Volatile private var startPending = false
        @Volatile private var startPendingAt = 0L

        @Volatile var running = false
            private set

        private fun bgPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(BG_PREFS, Context.MODE_PRIVATE)

        private fun isStartPendingLocked(): Boolean {
            if (!startPending) return false
            if (SystemClock.elapsedRealtime() - startPendingAt > START_PENDING_TIMEOUT_MS) {
                startPending = false
                return false
            }
            return true
        }

        private fun clearBgGuards(ctx: Context) {
            val p = bgPrefs(ctx)
            if (p.getBoolean(KEY_BG_PENDING, false) || p.getBoolean(KEY_BG_BLOCKED, false)) {
                p.edit().putBoolean(KEY_BG_PENDING, false).putBoolean(KEY_BG_BLOCKED, false).apply()
            }
        }

        @android.annotation.SuppressLint("ApplySharedPref")
        private fun checkBgGuardLocked(ctx: Context): Boolean {
            val p = bgPrefs(ctx)
            if (p.getBoolean(KEY_BG_BLOCKED, false)) return false
            if (p.getBoolean(KEY_BG_PENDING, false)) {
                // Previous background startForegroundService() crashed/died before startForeground() completed.
                p.edit().putBoolean(KEY_BG_BLOCKED, true).putBoolean(KEY_BG_PENDING, false).commit()
                Log.w(TAG, "background FGS tripped circuit breaker; waiting for foreground reopen")
                return false
            }
            return true
        }

        @android.annotation.SuppressLint("ApplySharedPref")
        private fun markBgPending(ctx: Context) {
            bgPrefs(ctx).edit().putBoolean(KEY_BG_PENDING, true).commit()
        }

        @android.annotation.SuppressLint("ApplySharedPref")
        private fun clearBgPendingOnly(ctx: Context) {
            bgPrefs(ctx).edit().putBoolean(KEY_BG_PENDING, false).commit()
        }

        /** Resets the background-start circuit breaker (called when the app opens in foreground or updates). */
        fun resetBackgroundGuard(ctx: Context) = synchronized(stateLock) {
            clearBgGuards(ctx)
        }

        private fun hasLocationPerm(ctx: Context): Boolean =
            ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        private fun isProcessForeground(): Boolean = runCatching {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }.getOrDefault(false)

        fun canStart(ctx: Context, fromBackground: Boolean = false, fromBoot: Boolean = false): Boolean {
            val app = ctx.applicationContext
            return canStartLocationFgs(
                sdkInt = Build.VERSION.SDK_INT,
                hasLocation = hasLocationPerm(app),
                hasBackgroundLocation = Perms.background(app),
                isForeground = isProcessForeground(),
                fromBackground = fromBackground,
                fromBoot = fromBoot,
                batteryUnrestricted = runCatching { Perms.battery(app) }.getOrDefault(false),
            )
        }

        /**
         * Ensures the watcher service is running and re-evaluates.
         * Returns false if Android refuses or pre-flight checks show a foreground start is not allowed.
         */
        fun start(ctx: Context, fromBackground: Boolean = false, fromBoot: Boolean = false): Boolean {
            val app = ctx.applicationContext
            val live = synchronized(stateLock) {
                if (!fromBackground) clearBgGuards(app)
                instance?.takeIf { running }
            }
            if (live != null) {
                live.recheck()
                return true
            }
            synchronized(stateLock) {
                if (isStartPendingLocked()) return true
                if (fromBackground && !checkBgGuardLocked(app)) return false
                if (!canStart(app, fromBackground = fromBackground, fromBoot = fromBoot)) {
                    Log.w(TAG, "service start skipped: missing permissions or background exemption")
                    return false
                }
                Notices.createChannels(app)
                if (fromBackground) markBgPending(app)
                startPending = true
                startPendingAt = SystemClock.elapsedRealtime()
            }
            return runCatching {
                app.startForegroundService(Intent(app, LockService::class.java))
            }.onFailure {
                synchronized(stateLock) {
                    startPending = false
                    if (fromBackground) clearBgPendingOnly(app)
                }
                Log.w(TAG, "service start refused: ${it.javaClass.simpleName}")
            }.isSuccess
        }

        /** Stops the watcher without racing an in-flight startForegroundService() call. */
        fun stop(ctx: Context) {
            val live = synchronized(stateLock) {
                if (isStartPendingLocked()) return
                instance
            }
            if (live != null) {
                live.requestStop()
            } else if (running) {
                runCatching { ctx.applicationContext.stopService(Intent(ctx.applicationContext, LockService::class.java)) }
            }
        }
    }
}
