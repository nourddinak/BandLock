package com.nourddinak.bandlock

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.net.wifi.WifiNetworkSuggestion
import android.service.quicksettings.TileService
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nourddinak.bandlock.core.Fallback
import com.nourddinak.bandlock.core.Limits
import com.nourddinak.bandlock.core.LockPolicy
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.LockedNetwork
import com.nourddinak.bandlock.core.PolicyConfig
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.securityFor
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Pinner
import com.nourddinak.bandlock.wifi.Shizuku
import com.nourddinak.bandlock.wifi.WifiReader
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Everything the user can do. The UI, the tile and the receivers all go through here. */
object Lock {
    private const val WORK = "bandlock2-watch"
    private val io = Executors.newSingleThreadExecutor()

    fun runAsync(block: () -> Unit) = io.execute(block)

    /** Adds (or replaces) a network and turns the lock on. Returns the suggestion status code. */
    fun connect(ctx: Context, ssid: String, security: Security, password: String?, target: Target): Int {
        val store = Store.get(ctx)
        val old = store.network(ssid)
        store.setPassword(ssid, password)
        val shizuku = Shizuku.ready(ctx)
        if (shizuku) Shizuku.approveSuggestions(ctx.packageName)
        // Pin directly to the strongest target AP if already visible so Android doesn't first latch
        // onto another band (e.g. 6 GHz when 5G was chosen); still triggers the approval prompt.
        val initialAp = LockPolicy.best(WifiReader.accessPoints(ctx).filter { it.ssid == ssid }, PolicyConfig().minRssi, target, store.now.activeLimits)
        val initSec = securityFor(security, initialAp?.security, initialAp?.freqMhz)
        val status = if (store.now.phoneMac && shizuku) 0 else Pinner(ctx).set(ssid, initSec, password, initialAp?.bssid)
        store.update { s ->
            val net = LockedNetwork(ssid, security, target, shizukuSaved = old?.shizukuSaved == true)
            s.copy(networks = s.networks.filter { it.ssid != ssid } + net)
        }
        Engine.resetStuck(ssid)
        Notices.cancelProblem(ctx)
        setEnabled(ctx, true)
        return status
    }

    /** Changes the band of a network; the lock re-evaluates it from scratch. */
    fun setTarget(ctx: Context, ssid: String, target: Target) {
        Engine.resetStuck(ssid)
        Store.get(ctx).updateNetwork(ssid) { it.copy(target = target, state = LockState()) }
        refresh(ctx)
    }

    /** Pins one exact access point of a network, or any on the band ([bssid] null). */
    fun setAp(ctx: Context, ssid: String, bssid: String?) {
        Engine.resetStuck(ssid)
        Store.get(ctx).updateNetwork(ssid) { it.copy(ap = bssid, state = LockState()) }
        refresh(ctx)
    }

    fun setEnabled(ctx: Context, on: Boolean, fromBackground: Boolean = false): Boolean {
        val app = ctx.applicationContext
        val store = Store.get(app)
        Engine.forgetLinks()
        // Fresh state on every toggle so the lock is re-evaluated from scratch.
        store.update { s -> s.copy(lockOn = on && s.networks.isNotEmpty(), networks = s.networks.map { it.copy(state = LockState()) }) }
        var started = true
        if (store.now.lockOn) {
            started = LockService.start(app, fromBackground = fromBackground)
            ensureWatch(app)
        } else {
            LockService.stop(app)
            WorkManager.getInstance(app).cancelUniqueWork(WORK)
            Notices.cancelFallback(app)
            io.execute {
                if (!Store.get(app).now.lockOn) runCatching { releaseAll(app) }
            }
        }
        updateTile(app)
        return started
    }

    fun ensureWatch(ctx: Context) {
        val app = ctx.applicationContext
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WatchWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    /** Resets per-network state and schedules WatchWorker after BootReceiver already started LockService. */
    fun resetStatesAndWatch(ctx: Context) {
        val app = ctx.applicationContext
        Store.get(app).update { s -> s.copy(networks = s.networks.map { it.copy(state = LockState()) }) }
        ensureWatch(app)
        updateTile(app)
    }

    /** Disables the lock without blocking the main thread (e.g. if LockService foreground start is refused). */
    fun disableAsync(ctx: Context, notifyStopped: Boolean = false) {
        val app = ctx.applicationContext
        setEnabled(app, false)
        if (notifyStopped) Notices.problem(app, Loc.ctx(app).getString(R.string.n_lock_stopped))
    }

    /** Disables the lock and releases pins synchronously on the caller's background thread (e.g. BootReceiver). */
    fun disableAndRelease(ctx: Context) {
        val app = ctx.applicationContext
        Store.get(app).update { s -> s.copy(lockOn = false, networks = s.networks.map { it.copy(state = LockState()) }) }
        LockService.stop(app)
        WorkManager.getInstance(app).cancelUniqueWork(WORK)
        Notices.cancelFallback(app)
        runCatching { releaseAll(app) }
        updateTile(app)
    }

    /** Re-applies the lock now, e.g. after a setting changed. */
    fun refresh(ctx: Context) {
        val store = Store.get(ctx)
        store.update { s -> s.copy(networks = s.networks.map { it.copy(state = LockState()) }) }
        Notices.cancelFallback(ctx)
        if (store.now.lockOn) LockService.start(ctx)
        updateTile(ctx)
    }

    /** Smart's signal limits. Keeps the current pin: the lock only moves if the new limits say so. */
    fun setLimits(ctx: Context, on: Boolean, limits: Limits) {
        val store = Store.get(ctx)
        store.update { it.copy(customLimits = on, limits = limits.valid()) }
        if (store.now.lockOn) LockService.start(ctx)
    }

    fun setFallback(ctx: Context, mode: Fallback) {
        Store.get(ctx).update { it.copy(fallback = mode) }
        refresh(ctx)
    }

    /**
     * Phone MAC on/off for every network. Off: the real-MAC saved entries BandLock wrote are
     * removed, so they don't compete with the suggestions that take over again.
     */
    fun setPhoneMac(ctx: Context, on: Boolean) {
        val store = Store.get(ctx)
        if (store.now.phoneMac == on) return
        store.update { it.copy(phoneMac = on) }
        if (!on && Shizuku.ready(ctx)) {
            store.now.networks.filter { it.shizukuSaved }.forEach { Shizuku.forget(it.ssid) }
            store.update { s -> s.copy(networks = s.networks.map { it.copy(shizukuSaved = false, realMac = false) }) }
        }
        refresh(ctx)
    }

    /** New password after Android said the old one is wrong. */
    fun retypePassword(ctx: Context, ssid: String, password: String) {
        val store = Store.get(ctx)
        val net = store.network(ssid) ?: return
        connect(ctx, ssid, net.security, password, net.target)
    }

    /** Unpins every network so Android behaves normally, keeping them in the list. */
    private fun releaseAll(ctx: Context) {
        val store = Store.get(ctx)
        val pinner = Pinner(ctx)
        val saved = store.now.phoneMac && Shizuku.ready(ctx)
        store.now.networks.forEach {
            val pw = store.password(it.ssid)
            if (saved && it.shizukuSaved) Shizuku.save(it.ssid, it.security, pw, null)
            else pinner.set(it.ssid, it.security, pw, null)
        }
    }

    /**
     * Removes one network: its suggestion, password and state. Returns an unpinned suggestion the
     * UI can offer to save into Android's own Wi-Fi list, or null if it was put back already.
     */
    fun remove(ctx: Context, ssid: String): WifiNetworkSuggestion? {
        val store = Store.get(ctx)
        val net = store.network(ssid) ?: return null
        val pw = store.password(ssid)
        val restored = net.shizukuSaved && Shizuku.ready(ctx) && Shizuku.restore(ssid, net.security, pw)
        val pinner = Pinner(ctx)
        pinner.remove(ssid)
        val handBack = runCatching { pinner.build(ssid, net.security, pw, null) }.getOrNull()
        store.setPassword(ssid, null)
        store.update { s -> s.copy(networks = s.networks.filter { it.ssid != ssid }) }
        if (store.now.networks.isEmpty()) setEnabled(ctx, false)
        // Android 10 has no "save this network" screen to hand it back to.
        return if (restored || Build.VERSION.SDK_INT < 30) null else handBack
    }

    fun updateTile(ctx: Context) {
        runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, LockTile::class.java)) }
        LockWidget.update(ctx)
    }
}
