package com.nourddinak.bandlock

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nourddinak.bandlock.core.isNewer
import com.nourddinak.bandlock.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class Release(val version: String, val apkUrl: String, val pageUrl: String, val notes: String)

/**
 * Checks GitHub Releases for a newer BandLock: on app open (at most every few hours) and in the
 * background every 12 h. Sends nothing about the user or the phone. Can be turned off.
 */
object Updater {
    private const val API = "https://api.github.com/repos/nourddinak/BandLock/releases/latest"
    private const val WORK = "bandlock-updates"
    private const val OPEN_EVERY_MS = 6 * 60 * 60 * 1000L

    private val _available = MutableStateFlow<Release?>(null)
    /** A release newer than the installed one, once a check has found it. */
    val available: StateFlow<Release?> = _available

    fun installed(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"

    suspend fun fetchLatest(): Release = withContext(Dispatchers.IO) {
        val c = URL(API).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 10_000; c.useCaches = false
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "BandLock")
        try {
            val o = JSONObject(c.inputStream.bufferedReader().readText())
            val assets = o.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                .firstOrNull { it.optString("name") == "BandLock.apk" }?.optString("browser_download_url")
            val page = o.getString("html_url")
            Release(o.getString("tag_name").removePrefix("v"), apk ?: page, page, o.optString("body").trim())
        } finally { c.disconnect() }
    }

    /** Checks now. Returns the newer release, or null if up to date. Throws if GitHub can't be reached. */
    suspend fun check(ctx: Context): Release? {
        val r = fetchLatest()
        Store.get(ctx).markUpdateCheck(r)
        val newer = r.takeIf { isNewer(it.version, installed(ctx)) }
        _available.value = newer
        return newer
    }

    /** On app open: checks if it's been a while. Quiet on failure. */
    suspend fun checkOnOpen(ctx: Context) {
        val store = Store.get(ctx)
        if (!store.now.autoUpdateCheck) return
        if (System.currentTimeMillis() - store.lastUpdateCheck() < OPEN_EVERY_MS) {
            // Checked recently: reuse that answer instead of asking GitHub again.
            _available.value = store.lastRelease()?.takeIf { isNewer(it.version, installed(ctx)) }
            return
        }
        runCatching { check(ctx) }
    }

    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!Store.get(ctx).now.autoUpdateCheck) { wm.cancelUniqueWork(WORK); return }
        wm.enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }
}

/** Background check; notifies once per new version. */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = Store.get(ctx)
        if (!store.now.autoUpdateCheck) return Result.success()
        val r = runCatching { Updater.check(ctx) }.getOrElse { return Result.retry() } ?: return Result.success()
        if (store.notifiedVersion() != r.version) {
            Notices.createChannels(ctx)
            Notices.update(ctx, r.version)
            store.markNotified(r.version)
        }
        return Result.success()
    }
}
