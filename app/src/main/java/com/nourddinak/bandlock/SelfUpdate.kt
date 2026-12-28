package com.nourddinak.bandlock

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nourddinak.bandlock.data.Release
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * In-app update: downloads BandLock.apk, checks its SHA-256 against GitHub's, and installs it with a
 * PackageInstaller session. On Android 12+ the update needs no "Install" tap, because BandLock is
 * updating itself. Where Android still asks, its confirmation screen is shown instead.
 */
object SelfUpdate {
    sealed interface State {
        data object Idle : State
        data class Downloading(val done: Long, val total: Long) : State
        data object Installing : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    /** "Install unknown apps" is on for BandLock (always true before Android 8). */
    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

    fun openInstallSetting(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Downloads, verifies and starts the install. Retries the download once. */
    suspend fun run(ctx: Context, r: Release) {
        if (_state.value is State.Downloading || _state.value == State.Installing) return
        val app = ctx.applicationContext
        val result = runCatching { download(app, r) }.recoverCatching { download(app, r) }
        val apk = result.getOrElse {
            _state.value = State.Failed(it.message ?: "Download failed")
            return
        }
        _state.value = State.Installing
        runCatching { withContext(Dispatchers.IO) { install(app, apk) } }
            .onFailure { _state.value = State.Failed(it.message ?: "Couldn't start the install") }
    }

    fun reset() { _state.value = State.Idle }

    private suspend fun download(ctx: Context, r: Release): File = withContext(Dispatchers.IO) {
        val want = r.sha256 ?: error("This release has no checksum, so it can't be verified. Download it from GitHub instead.")
        require(r.apkUrl.startsWith("https://github.com/nourddinak/BandLock/releases/download/")) { "Unexpected download address" }
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        val file = File(dir, "BandLock.apk")
        val c = URL(r.apkUrl).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 30_000; c.useCaches = false
        c.setRequestProperty("User-Agent", "BandLock")
        try {
            if (c.responseCode != 200) error("Download failed (HTTP ${c.responseCode})")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            _state.value = State.Downloading(0, total)
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var lastPct = -1L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n); md.update(buf, 0, n)
                        done += n
                        val pct = if (total > 0) done * 100 / total else -1
                        if (pct != lastPct) { lastPct = pct; _state.value = State.Downloading(done, total) }
                    }
                }
            }
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (!got.equals(want, ignoreCase = true)) { file.delete(); error("The download was damaged. Try again.") }
            file
        } finally { c.disconnect() }
    }

    private fun install(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { s ->
                s.openWrite("BandLock.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out, 64 * 1024) }
                    s.fsync(out)
                }
                val cb = Intent(ctx, InstallResultReceiver::class.java).setPackage(ctx.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).commit()
                s.commit(PendingIntent.getBroadcast(ctx, id, cb, flags).intentSender)
            }
        } catch (e: Exception) {
            installer.abandonSession(id)
            throw e
        }
    }

    internal fun onResult(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android wants a tap after all (older Android, first-time permission, some phone brands).
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm == null) { _state.value = State.Failed("Android didn't show the install screen"); return }
                runCatching { ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { _state.value = State.Failed("Open BandLock and tap Update again") }
            }
            // Runs in the new version's process. Some phones (TECNO) never run MY_PACKAGE_REPLACED's work,
            // so bring the lock back here too, and say the update is done since the screen can't reopen.
            PackageInstaller.STATUS_SUCCESS -> {
                _state.value = State.Idle
                val app = ctx.applicationContext
                reopenIfOurs(app)
                Notices.updated(app, Updater.installed(app))
                restoreLock(app)
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = State.Idle
            else -> _state.value = State.Failed(
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.let { "Install failed: $it" } ?: "Install failed",
            )
        }
    }

    private const val PREFS = "self_update"
    private const val KEY = "started"

    /** After an update BandLock started itself: bring it back on screen. Android may block it from the background; then a tap reopens it. */
    fun reopenIfOurs(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.getBoolean(KEY, false)) return
        p.edit().remove(KEY).apply()
        runCatching { ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        File(ctx.cacheDir, "update").deleteRecursively()
    }
}

/** Not exported: only the system installer's PendingIntent reaches it. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        Lock.runAsync { try { SelfUpdate.onResult(ctx, intent) } catch (e: Exception) { Crash.record(e) } finally { pending.finish() } }
    }
}
