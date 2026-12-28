package com.nourddinak.bandlock

import android.app.Notification
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import com.nourddinak.bandlock.core.Status
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.isMloLocked
import com.nourddinak.bandlock.core.statusOf
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.WifiReader

/** Buttons in the lock notification and on the widget: switch band, turn the lock on or off. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val store = Store.get(ctx)
        when (i.action) {
            BAND -> {
                val ssid = i.getStringExtra(SSID) ?: return
                val t = runCatching { Target.valueOf(i.getStringExtra(TARGET)!!) }.getOrNull() ?: return
                if (store.network(ssid) != null) Lock.setTarget(ctx, ssid, t)
            }
            OFF -> Lock.setEnabled(ctx, false)
            TOGGLE -> if (store.now.networks.isEmpty()) {
                ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                val turningOn = !store.now.lockOn
                if (!Lock.setEnabled(ctx, turningOn) && turningOn) {
                    runCatching { ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        }
        LockWidget.update(ctx)
    }

    companion object {
        const val BAND = "com.nourddinak.bandlock.BAND"
        const val OFF = "com.nourddinak.bandlock.OFF"
        const val TOGGLE = "com.nourddinak.bandlock.TOGGLE"
        private const val SSID = "ssid"
        private const val TARGET = "target"

        fun intent(ctx: Context, action: String, code: Int, ssid: String? = null, t: Target? = null): PendingIntent =
            PendingIntent.getBroadcast(
                ctx, code,
                Intent(ctx, ActionReceiver::class.java).setAction(action).putExtra(SSID, ssid).putExtra(TARGET, t?.name),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** Notification buttons for [ssid]: the other bands it can use, then Turn off. */
        fun notificationActions(ctx: Context, ssid: String, current: Target, has6: Boolean): List<Notification.Action> {
            val l = Loc.ctx(ctx)
            val bands = listOf(Target.G5, Target.G24, Target.G6, Target.AUTO)
                .filter { it != current && (it != Target.G6 || has6) }.take(2)
            return bands.mapIndexed { n, t ->
                val label = if (t == Target.AUTO) l.getString(R.string.smart) else t.short
                Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_tile), label, intent(ctx, BAND, 10 + n, ssid, t)).build()
            } + Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_tile), l.getString(R.string.turn_off), intent(ctx, OFF, 20)).build()
        }
    }
}

/** Home screen widget: the band the phone is locked on, the network, and an on/off button. */
class LockWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { update(ctx) }

    companion object {
        fun update(ctx: Context) = runCatching {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, LockWidget::class.java))
            if (ids.isEmpty()) return@runCatching
            val s = Store.get(ctx).now
            val l = Loc.ctx(ctx)
            val conn = WifiReader.connection(ctx)
            val lead = s.networks.find { it.ssid == conn?.ssid } ?: s.networks.firstOrNull()
            val status = lead?.let { statusOf(s.lockOn, it.ssid, it.state, it.authFailed, conn, it.target) }
            val onIt = lead != null && conn?.ssid == lead.ssid
            val mloLocked = onIt && s.lockOn && status == Status.LOCKED &&
                lead!!.target != Target.AUTO && isMloLocked(conn, lead.ssid, lead.target, lead.state.pinned, lead.ap)
            val band = when {
                lead == null -> "–"
                mloLocked -> lead.target.short
                onIt && s.lockOn -> bandOf(conn!!.freqMhz).short
                lead.target == Target.AUTO -> l.getString(R.string.smart)
                else -> lead.target.short
            }
            val color = when (status) {
                Status.LOCKED -> 0xFF22C55E.toInt()
                Status.OFF, null -> 0xFF9AA3B2.toInt()
                Status.WRONG_PASSWORD -> 0xFFF87171.toInt()
                Status.FALLBACK, Status.WAITING -> 0xFFF59E0B.toInt()
                else -> 0xFF5B9BFF.toInt()
            }
            val v = RemoteViews(ctx.packageName, R.layout.widget_lock).apply {
                setTextViewText(R.id.w_band, band)
                setTextColor(R.id.w_band, color)
                setTextViewText(R.id.w_ssid, lead?.ssid ?: l.getString(R.string.tile_set_up))
                setTextViewText(R.id.w_status, status?.let { l.getString(it.res) } ?: "")
                setImageViewResource(R.id.w_power, R.drawable.ic_power)
                setInt(R.id.w_power, "setColorFilter", if (s.lockOn) 0xFFF2F4F8.toInt() else 0xFF5B9BFF.toInt())
                setOnClickPendingIntent(R.id.w_power, ActionReceiver.intent(ctx, ActionReceiver.TOGGLE, 30))
                setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(ctx, 31, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            }
            mgr.updateAppWidget(ids, v)
        }
    }
}
