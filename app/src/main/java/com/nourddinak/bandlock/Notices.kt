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
    private const val STATUS = "status"
    private const val ALERTS = "alerts"

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun createChannels(ctx: Context) {
        nm(ctx).createNotificationChannels(
            listOf(
                NotificationChannel(STATUS, "Lock status", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(ALERTS, "Fallback notices", NotificationManager.IMPORTANCE_DEFAULT),
            )
        )
    }

    private fun build(ctx: Context, channel: String, title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .build()
    }

    fun status(ctx: Context, text: String) = build(ctx, STATUS, "BandLock", text)

    fun updateStatus(ctx: Context, text: String) = post(ctx, STATUS_ID, status(ctx, text))

    fun fallback(ctx: Context, ssid: String) = post(
        ctx, FALLBACK_ID,
        build(ctx, ALERTS, "5 GHz not available — using normal Wi-Fi",
            "$ssid: no usable 5/6 GHz access point. BandLock re-locks automatically when one is back."),
    )

    fun cancelFallback(ctx: Context) = nm(ctx).cancel(FALLBACK_ID)

    fun cancelProblem(ctx: Context) = nm(ctx).cancel(PROBLEM_ID)

    fun problem(ctx: Context, text: String) = post(ctx, PROBLEM_ID, build(ctx, ALERTS, "BandLock", text))

    private fun post(ctx: Context, id: Int, n: Notification) {
        if (nm(ctx).areNotificationsEnabled()) nm(ctx).notify(id, n)
    }
}
