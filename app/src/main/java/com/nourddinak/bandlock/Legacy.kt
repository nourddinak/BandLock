package com.nourddinak.bandlock

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.work.WorkManager
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.data.Secrets
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Pinner
import com.nourddinak.bandlock.wifi.Shizuku
import org.json.JSONArray

/**
 * BandLock 2 starts fresh: nothing from 1.x is carried over. This removes what 1.x left behind
 * (its Wi-Fi suggestions, settings, saved passwords and key, background jobs and notification
 * channels) once, on the first start after the update.
 */
object Legacy {
    private const val OLD_PREFS = "bandlock"

    @Synchronized
    fun cleanUp(ctx: Context) {
        val store = Store.get(ctx)
        if (store.legacyCleaned) return
        val old = ctx.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
        val hadOld = old.all.isNotEmpty()

        // Nothing of 2.0 exists yet, so "remove all" only hits 1.x suggestions.
        if (store.now.networks.isEmpty()) Pinner(ctx).removeAll()

        // 1.x may have rewritten Android's own saved entries through Shizuku. Put them back
        // to normal while the old password can still be read.
        if (hadOld && Shizuku.ready(ctx)) runCatching {
            val arr = JSONArray(old.getString("networks", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (!o.optBoolean("shizukuTouched")) continue
                val ssid = o.getString("ssid")
                val sec = runCatching { Security.valueOf(o.getString("security")) }.getOrNull() ?: continue
                val pw = old.getString("pw:$ssid", null)?.let(Secrets::decryptLegacy)
                Shizuku.restore(ssid, sec, pw)
            }
        }.onFailure { Log.w("BandLock", "legacy restore failed: ${it.javaClass.simpleName}") }

        old.edit().clear().commit()
        ctx.deleteSharedPreferences(OLD_PREFS)
        Secrets.deleteKey(Secrets.LEGACY_ALIAS)
        WorkManager.getInstance(ctx).apply {
            cancelUniqueWork("bandlock-safety")
            cancelUniqueWork("bandlock-updates")
        }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        Notices.LEGACY.forEach { runCatching { nm.deleteNotificationChannel(it) } }
        store.legacyCleaned = true
        if (hadOld) Log.i("BandLock", "1.x leftovers removed")
    }
}
