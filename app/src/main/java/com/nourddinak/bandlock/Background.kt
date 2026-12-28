package com.nourddinak.bandlock

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.nourddinak.bandlock.data.Store

/** Quick Settings tile: lock on/off. */
class LockTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val s = Store.get(this).now
        if (s.networks.isEmpty()) return openApp()
        val turningOn = !s.lockOn
        val started = Lock.setEnabled(this, turningOn)
        refresh()
        if (turningOn && !started) openApp()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val s = Store.get(this).now
        tile.state = if (s.lockOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            s.networks.isEmpty() -> Loc.ctx(this).getString(R.string.tile_set_up)
            s.lockOn -> Loc.ctx(this).getString(R.string.st_on)
            else -> Loc.ctx(this).getString(R.string.st_off)
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
        else startActivityAndCollapse(i)
    }
}

/** Brings the lock back after a reboot or an app update. If Android refuses, unpins (fail-safe). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = ctx.applicationContext
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED) { LockService.resetBackgroundGuard(app); SelfUpdate.reopenIfOurs(app) }
        val pending = goAsync()
        Lock.runAsync { try { restoreLock(app) } finally { pending.finish() } }
    }
}

/** After a reboot or an update: starts the lock again if it was on. If Android refuses, unpins (fail-safe). */
fun restoreLock(app: Context) {
    runCatching { Legacy.cleanUp(app) }.onFailure(Crash::record)
    runCatching { Updater.schedule(app) }.onFailure(Crash::record)
    if (!Store.get(app).now.lockOn || LockService.running) return
    if (LockService.start(app, fromBackground = true, fromBoot = true)) {
        Lock.resetStatesAndWatch(app)
    } else {
        Lock.disableAndRelease(app)
        Notices.problem(app, Loc.ctx(app).getString(R.string.n_lock_stopped_restart))
    }
}

/** Every 15 min: re-check even if the watcher was killed, and bring it back. */
class WatchWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val app = applicationContext
        if (!Store.get(app).now.lockOn) return Result.success()
        Engine.tick(app)
        // Only bring it back: a start from the background is the risky case (Crashlytics 0055b556, Android 11 Realme).
        if (!LockService.running) LockService.start(app, fromBackground = true)
        return Result.success()
    }
}
