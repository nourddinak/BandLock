package com.nourddinak.bandlock.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.nourddinak.bandlock.core.Security
import rikka.shizuku.Shizuku as Rikka
import java.util.concurrent.TimeUnit

/**
 * Optional power-up. With Shizuku running, BandLock runs shell commands to grant its own
 * permissions, switch access point at once, keep the phone's real MAC, and forget saved copies
 * that get in the way. Non-root Shizuku stops on reboot, so the lock never depends on it.
 */
object Shizuku {
    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val TAG = "BandLock"

    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    fun state(ctx: Context): State {
        val s = state0()
        val installed = runCatching { ctx.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess
        return if (s == State.NOT_RUNNING && !installed) State.NOT_INSTALLED else s
    }

    fun ready(ctx: Context) = state(ctx) == State.READY

    fun requestPermission() = runCatching { Rikka.requestPermission(1) }

    fun addPermissionListener(l: () -> Unit): Rikka.OnRequestPermissionResultListener {
        val listener = Rikka.OnRequestPermissionResultListener { _, _ -> l() }
        runCatching { Rikka.addRequestPermissionResultListener(listener) }
        return listener
    }

    fun removePermissionListener(l: Rikka.OnRequestPermissionResultListener) =
        runCatching { Rikka.removeRequestPermissionResultListener(l) }

    /**
     * Grants everything BandLock needs in one go: location (also in the background), nearby
     * Wi-Fi devices, notifications, no battery limits, and approval of its Wi-Fi suggestions.
     * Returns how many steps worked.
     */
    fun grantAll(pkg: String): Int {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        var ok = perms.count { ok(listOf("pm", "grant", pkg, it)) }
        if (allowBattery(pkg)) ok++
        if (approveSuggestions(pkg)) ok++
        return ok
    }

    fun allowBattery(pkg: String) = ok(listOf("dumpsys", "deviceidle", "whitelist", "+$pkg"))

    fun approveSuggestions(pkg: String) = ok(listOf("cmd", "wifi", "network-suggestions-set-user-approved", pkg, "yes"))

    fun wifiOn() = ok(listOf("cmd", "wifi", "set-wifi-enabled", "enabled"))

    fun locationOn() = ok(listOf("cmd", "location", "set-location-enabled", "true")) ||
        ok(listOf("settings", "put", "secure", "location_mode", "3"))

    /**
     * Connects to [bssid] now. With [phoneMac] the saved entry uses the real MAC (`-r none`) and
     * keeps auto-join on, so Android rejoins through it. Otherwise auto-join is off: the entry is
     * only for the instant switch, the app's suggestion holds the lock.
     */
    fun connect(ssid: String, security: Security, password: String?, bssid: String, phoneMac: Boolean, fresh: Boolean = false): Boolean {
        val sec = security.shell ?: return false
        // Android keeps an existing entry's MAC setting when connect-network updates it, so the
        // real MAC only takes on an entry written from scratch.
        if (fresh) forget(ssid)
        val args = buildList {
            add("cmd"); add("wifi"); add("connect-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
            add("-b"); add(bssid)
            if (phoneMac) { add("-r"); add("none") } else add("-d")
        }
        val (code, out) = run(args) ?: return false
        Log.i(TAG, "connect-network exit=$code") // never log args: password
        return code == 0 && !out.contains("error", ignoreCase = true)
    }

    /**
     * Writes Android's saved entry for [ssid] with the real MAC and auto-join on, pinned to
     * [bssid] or (null) to any access point. Replaces the old entries; doesn't connect.
     */
    fun save(ssid: String, security: Security, password: String?, bssid: String?): Boolean {
        val sec = security.shell ?: return false
        forget(ssid)
        val args = buildList {
            add("cmd"); add("wifi"); add("add-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
            if (bssid != null) { add("-b"); add(bssid) }
            add("-r"); add("none")
        }
        return run(args)?.first == 0
    }

    /** Puts back a plain saved entry for [ssid] (random MAC, any access point, auto-join on). */
    fun restore(ssid: String, security: Security, password: String?): Boolean {
        val sec = security.shell ?: return false
        forget(ssid)
        val args = buildList {
            add("cmd"); add("wifi"); add("add-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
        }
        return run(args)?.first == 0
    }

    /** Removes Android's saved entries for [ssid]. */
    fun forget(ssid: String) = savedIds(ssid).forEach { run(listOf("cmd", "wifi", "forget-network", it)) }

    fun hasSaved(ssid: String) = savedIds(ssid).isNotEmpty()

    /** `cmd wifi list-networks` ids for [ssid]. */
    private fun savedIds(ssid: String): List<String> {
        val (_, out) = run(listOf("cmd", "wifi", "list-networks")) ?: return emptyList()
        return out.lines().drop(1).mapNotNull { line ->
            val parts = line.trim().split(Regex("\\s{2,}"))
            parts.getOrNull(0)?.takeIf { parts.getOrNull(1) == ssid }
        }.distinct()
    }

    private fun ok(args: List<String>) = run(args)?.let { (code, out) ->
        code == 0 && !out.contains("exception", ignoreCase = true) && !out.contains("error", ignoreCase = true)
    } == true

    // shortcut: Shizuku.newProcess is hidden in API 13 and reached via reflection; switch to a
    // Shizuku UserService if a future Shizuku release removes it.
    private fun run(args: List<String>): Pair<Int, String>? = runCatching {
        if (state0() != State.READY) return null
        val m = Rikka::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        ).apply { isAccessible = true }
        val p = m.invoke(null, args.toTypedArray(), null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        if (!p.waitFor(15, TimeUnit.SECONDS)) { p.destroy(); return null }
        p.exitValue() to out
    }.onFailure { Log.w(TAG, "shizuku command failed: ${it.javaClass.simpleName}") }.getOrNull()

    private fun state0() = when {
        !runCatching { Rikka.pingBinder() }.getOrDefault(false) -> State.NOT_RUNNING
        runCatching { Rikka.checkSelfPermission() }.getOrDefault(-1) != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
        else -> State.READY
    }
}
