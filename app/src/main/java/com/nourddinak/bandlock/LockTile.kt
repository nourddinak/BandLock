package com.nourddinak.bandlock

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nourddinak.bandlock.data.Store

class LockTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val s = Store.get(this).now
        if (s.networks.isEmpty()) return openApp()
        Lock.setEnabled(this, !s.lockOn)
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val s = Store.get(this).now
        tile.state = if (s.lockOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            s.networks.isEmpty() -> "Set up"
            s.lockOn -> "5 GHz lock on"
            else -> "Off"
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
