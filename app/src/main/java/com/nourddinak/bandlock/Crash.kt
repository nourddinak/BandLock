package com.nourddinak.bandlock

import android.content.Context
import android.os.Build
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.nourddinak.bandlock.data.Store

/**
 * Crash reports through Firebase Crashlytics. On by default, off with one switch in Settings.
 *
 * Sent: the error and stack trace, app version, phone maker and model, Android and One UI version,
 * security patch, whether Shizuku is on, and Firebase's random install ID. Never sent: Wi-Fi names,
 * BSSIDs, MAC addresses or passwords. Crashlytics can't filter a report on the phone, so BandLock's
 * own exception messages must never contain those (logcat is not sent).
 *
 * Kept apart from [Store] on purpose: this runs before anything else, so it must not depend on
 * code that might be what crashes.
 */
object Crash {
    private const val FILE = "bandlock-crash"
    private const val KEY = "enabled"

    fun enabled(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).commit()
        apply(ctx)
    }

    /** Called first thing at app start. No-op when the build has no google-services.json. */
    fun apply(ctx: Context) {
        val c = crashlytics() ?: return
        val on = enabled(ctx)
        c.setCrashlyticsCollectionEnabled(on)
        if (!on) { c.deleteUnsentReports(); return }
        val app = ctx.applicationContext
        c.setCustomKey("one_ui", oneUi() ?: "none")
        c.setCustomKey("security_patch", Build.VERSION.SECURITY_PATCH)
        c.setCustomKey("install", if (freshInstall(app)) "fresh" else "update")
        runCatching { c.setCustomKey("shizuku", Store.get(app).now.useShizuku) }
    }

    /** Reports an error that was caught, so the app keeps running. */
    fun record(t: Throwable) { crashlytics()?.recordException(t) }

    private fun crashlytics() = runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()

    private fun oneUi(): String? = runCatching {
        val v = Class.forName("android.os.SystemProperties")
            .getMethod("get", String::class.java).invoke(null, "ro.build.version.oneui") as String
        // 80000 -> 8.0, 70100 -> 7.1
        v.toIntOrNull()?.let { "${it / 10000}.${it % 10000 / 100}" }
    }.getOrNull()

    private fun freshInstall(ctx: Context) = runCatching {
        val p = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        p.firstInstallTime == p.lastUpdateTime
    }.getOrDefault(true)
}
