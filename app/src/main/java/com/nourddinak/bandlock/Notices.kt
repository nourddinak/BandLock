package com.nourddinak.bandlock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Notices {
    const val STATUS_ID = 1
    private const val FALLBACK_ID = 2
    private const val PROBLEM_ID = 3
    private const val UPDATE_ID = 4
    private const val SWITCH_ID = 5
    private const val STATUS = "bl2_status"
    private const val ALERTS = "bl2_alerts"
    private const val UPDATES = "bl2_updates"
    /** BandLock 1.x channels, removed by the cleanup. */
    val LEGACY = listOf("status", "alerts", "updates")

    private fun nm(ctx: Context): NotificationManager? =
        ctx.applicationContext.getSystemService(NotificationManager::class.java)

    fun createChannels(ctx: Context) {
        val mgr = nm(ctx) ?: return
        val l = Loc.ctx(ctx)
        mgr.createNotificationChannels(
            listOf(
                NotificationChannel(STATUS, l.getString(R.string.ch_status).ifBlank { "Lock status" }, NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(ALERTS, l.getString(R.string.ch_alerts).ifBlank { "Alerts" }, NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(UPDATES, l.getString(R.string.ch_updates).ifBlank { "App updates" }, NotificationManager.IMPORTANCE_DEFAULT),
            )
        )
    }

    private fun ensureChannel(ctx: Context, channel: String) {
        val mgr = nm(ctx) ?: return
        if (mgr.getNotificationChannel(channel) == null) createChannels(ctx)
    }

    private fun build(ctx: Context, channel: String, title: String, text: String, actions: List<Notification.Action> = emptyList()): Notification {
        ensureChannel(ctx, channel)
        val app = ctx.applicationContext
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(app, channel)
            .apply { actions.forEach { addAction(it) } }
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(channel != STATUS)
        if (channel == STATUS) {
            b.setOngoing(true)
            b.setCategory(Notification.CATEGORY_SERVICE)
        }
        return b.build()
    }

    fun status(ctx: Context, text: String, actions: List<Notification.Action> = emptyList()) = build(ctx, STATUS, "BandLock", text, actions)

    fun postStatus(ctx: Context, n: Notification) = post(ctx, STATUS_ID, n)

    fun updateStatus(ctx: Context, text: String, actions: List<Notification.Action> = emptyList()) = post(ctx, STATUS_ID, status(ctx, text, actions))

    /** The locked band is usable again after a fallback. */
    fun back(ctx: Context, ssid: String, band: String) =
        post(ctx, FALLBACK_ID, build(ctx, ALERTS, Loc.ctx(ctx).getString(R.string.n_back_title, band), Loc.ctx(ctx).getString(R.string.n_back_text, ssid, band)))

    fun fallback(ctx: Context, ssid: String, band: String, keep: Boolean) = post(
        ctx, FALLBACK_ID,
        if (keep) build(ctx, ALERTS, Loc.ctx(ctx).getString(R.string.no_band_nearby, band), Loc.ctx(ctx).getString(R.string.n_keep_text, ssid, band))
        else build(ctx, ALERTS, Loc.ctx(ctx).getString(R.string.n_any_title, band), Loc.ctx(ctx).getString(R.string.n_any_text, ssid, band)),
    )

    fun cancelFallback(ctx: Context) { nm(ctx)?.cancel(FALLBACK_ID) }

    /** No Shizuku: Android won't move the phone by itself, so ask the user to (tap it, or forget the saved copy). */
    fun switchYourself(ctx: Context, ssid: String, band: String, savedCopy: Boolean) {
        val l = Loc.ctx(ctx)
        val wifi = PendingIntent.getActivity(ctx, 40, Intent(android.provider.Settings.ACTION_WIFI_SETTINGS), PendingIntent.FLAG_IMMUTABLE)
        val open = Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_tile), l.getString(R.string.open_wifi), wifi).build()
        val text = if (savedCopy) l.getString(R.string.forget_steps, ssid) else l.getString(R.string.open_wifi_tap)
        post(ctx, SWITCH_ID, build(ctx, ALERTS, l.getString(R.string.n_switch_title, ssid, band), text, listOf(open)))
    }

    fun cancelSwitch(ctx: Context) { nm(ctx)?.cancel(SWITCH_ID) }

    fun cancelProblem(ctx: Context) { nm(ctx)?.cancel(PROBLEM_ID) }

    fun wrongPassword(ctx: Context, ssid: String) =
        post(ctx, PROBLEM_ID, build(ctx, ALERTS, Loc.ctx(ctx).getString(R.string.wrong_password), Loc.ctx(ctx).getString(R.string.n_wrong_text, ssid)))

    fun updated(ctx: Context, version: String) =
        post(ctx, UPDATE_ID, build(ctx, UPDATES, Loc.ctx(ctx).getString(R.string.n_updated_title, version), Loc.ctx(ctx).getString(R.string.n_updated_text)))

    fun update(ctx: Context, version: String) =
        post(ctx, UPDATE_ID, build(ctx, UPDATES, Loc.ctx(ctx).getString(R.string.n_update_title, version), Loc.ctx(ctx).getString(R.string.n_update_text)))

    fun problem(ctx: Context, text: String) = post(ctx, PROBLEM_ID, build(ctx, ALERTS, "BandLock", text))

    private fun post(ctx: Context, id: Int, n: Notification) {
        val mgr = nm(ctx) ?: return
        if (mgr.areNotificationsEnabled()) mgr.notify(id, n)
    }
}
