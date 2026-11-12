package com.nourddinak.bandlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nourddinak.bandlock.data.Store

/** Re-arms the lock after reboot or app update in auto mode; otherwise unpins (fail-safe). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val s = Store.get(ctx).now
        if (!s.lockOn) return
        val rearm = s.autoMode || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (rearm && LockService.start(ctx)) Lock.setEnabled(ctx, true) else Lock.setEnabled(ctx, false)
    }
}
