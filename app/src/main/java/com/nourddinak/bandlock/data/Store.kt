package com.nourddinak.bandlock.data

import android.content.Context
import com.nourddinak.bandlock.core.BandSwitch
import com.nourddinak.bandlock.core.Fallback
import com.nourddinak.bandlock.core.Limits
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.LockedNetwork
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.core.Target
import com.nourddinak.bandlock.core.limitsJson
import com.nourddinak.bandlock.core.parseLimits
import com.nourddinak.bandlock.core.parseSwitches
import com.nourddinak.bandlock.core.switchesJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Snapshot(
    val networks: List<LockedNetwork> = emptyList(),
    val lockOn: Boolean = false,
    val onboarded: Boolean = false,
    /** Connect with the phone's real MAC instead of a random one, for every network. Needs Shizuku. */
    val phoneMac: Boolean = false,
    val fallback: Fallback = Fallback.NEVER_LOSE,
    /** The user chose to use Shizuku (in the wizard or settings). */
    val useShizuku: Boolean = false,
    val autoUpdateCheck: Boolean = true,
    /** Smart's signal limits, used only while [customLimits] is on. */
    val limits: Limits = Limits(),
    val customLimits: Boolean = false,
) {
    val activeLimits get() = limits.takeIf { customLimits }
}

data class DayStats(val day: String, val lockedMs: Long = 0, val switches: Int = 0, val fallbacks: Int = 0)

data class Release(val version: String, val apkUrl: String, val pageUrl: String, val notes: String, val sha256: String? = null, val size: Long = 0)

/**
 * Settings and lock state for BandLock 2. A new prefs file: nothing from 1.x is carried over.
 * Passwords are stored next to it, Keystore-encrypted.
 */
class Store private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val _snap = MutableStateFlow(load())
    val snapshot: StateFlow<Snapshot> = _snap
    val now get() = _snap.value

    @Synchronized
    fun update(f: (Snapshot) -> Snapshot) {
        val s = f(_snap.value)
        prefs.edit()
            .putString("networks", JSONArray(s.networks.map(::toJson)).toString())
            .putBoolean("lockOn", s.lockOn)
            .putBoolean("onboarded", s.onboarded)
            .putBoolean("phoneMac", s.phoneMac)
            .putString("fallback", s.fallback.name)
            .putBoolean("useShizuku", s.useShizuku)
            .putBoolean("autoUpdateCheck", s.autoUpdateCheck)
            .putString("limits", limitsJson(s.limits).toString())
            .putBoolean("customLimits", s.customLimits)
            .apply()
        _snap.value = s
    }

    fun network(ssid: String) = now.networks.find { it.ssid == ssid }

    fun updateNetwork(ssid: String, f: (LockedNetwork) -> LockedNetwork) =
        update { s -> s.copy(networks = s.networks.map { if (it.ssid == ssid) f(it) else it }) }

    fun setPassword(ssid: String, password: String?) {
        val e = prefs.edit()
        // Keystore can fail transiently (Crashlytics f80b1be6, error -41): retry once, then don't crash the connect.
        val enc = password?.takeIf { it.isNotEmpty() }?.let { pw ->
            runCatching { Secrets.encrypt(pw) }.recoverCatching { Secrets.encrypt(pw) }.onFailure(com.nourddinak.bandlock.Crash::record).getOrNull()
        }
        if (enc == null) e.remove(pwKey(ssid)) else e.putString(pwKey(ssid), enc)
        e.apply()
    }

    fun password(ssid: String): String? = prefs.getString(pwKey(ssid), null)?.let(Secrets::decrypt)

    fun lastUpdateCheck(): Long = prefs.getLong("lastUpdateCheck", 0)

    fun markUpdateCheck(r: Release) = prefs.edit()
        .putLong("lastUpdateCheck", System.currentTimeMillis())
        .putString("lastRelease", JSONObject().put("v", r.version).put("apk", r.apkUrl).put("page", r.pageUrl).put("notes", r.notes).put("sha256", r.sha256).put("size", r.size).toString())
        .apply()

    fun lastRelease(): Release? = runCatching {
        val o = JSONObject(prefs.getString("lastRelease", null)!!)
        Release(o.getString("v"), o.getString("apk"), o.getString("page"), o.optString("notes"),
            o.optString("sha256").takeIf { it.isNotEmpty() }, o.optLong("size"))
    }.getOrNull()

    fun notifiedVersion(): String? = prefs.getString("notifiedVersion", null)
    fun markNotified(version: String) = prefs.edit().putString("notifiedVersion", version).apply()

    /** Today's lock stats; a new day starts from zero. */
    fun stats(today: String): DayStats = runCatching {
        val o = JSONObject(prefs.getString("stats", null)!!)
        if (o.getString("day") != today) DayStats(today) else DayStats(today, o.getLong("lockedMs"), o.getInt("switches"), o.getInt("fallbacks"))
    }.getOrDefault(DayStats(today))

    @Synchronized
    fun addStats(today: String, lockedMs: Long = 0, switches: Int = 0, fallbacks: Int = 0) {
        val s = stats(today)
        prefs.edit().putString("stats", JSONObject().put("day", today).put("lockedMs", s.lockedMs + lockedMs)
            .put("switches", s.switches + switches).put("fallbacks", s.fallbacks + fallbacks).toString()).apply()
        _stats.value = stats(today)
    }

    private val _stats = MutableStateFlow(DayStats(""))
    val statsFlow: StateFlow<DayStats> = _stats

    private val switchFile = java.io.File(ctx.filesDir, "switches.json")
    private val _switches = MutableStateFlow(runCatching { parseSwitches(switchFile.readText()) }.getOrDefault(emptyList()))
    /** The switch log, oldest first. */
    val switches: StateFlow<List<BandSwitch>> = _switches

    @Synchronized
    fun addSwitch(s: BandSwitch) {
        // shortcut: keeps the last 500 in one small file; move to a database if people need more.
        _switches.value = (_switches.value + s).takeLast(500)
        runCatching { switchFile.writeText(switchesJson(_switches.value)) }
    }

    /** Last speed test per band ("5G" etc.), in bytes per second. */
    fun speeds(): Map<String, Double> = runCatching {
        val o = JSONObject(prefs.getString("speeds", "{}")!!)
        o.keys().asSequence().associateWith { o.getDouble(it) }
    }.getOrDefault(emptyMap())

    fun setSpeed(band: String, bytesPerSec: Double) =
        prefs.edit().putString("speeds", JSONObject(speeds() + (band to bytesPerSec)).toString()).apply()

    /** True once the 1.x leftovers were cleaned up. */
    var legacyCleaned: Boolean
        get() = prefs.getBoolean("legacyCleaned", false)
        set(v) { prefs.edit().putBoolean("legacyCleaned", v).apply() }

    private fun pwKey(ssid: String) = "pw:$ssid"

    private fun load(): Snapshot {
        val arr = JSONArray(prefs.getString("networks", "[]"))
        val nets = (0 until arr.length()).mapNotNull { runCatching { fromJson(arr.getJSONObject(it)) }.getOrNull() }
        return Snapshot(
            nets,
            prefs.getBoolean("lockOn", false),
            prefs.getBoolean("onboarded", false),
            prefs.getBoolean("phoneMac", false),
            runCatching { Fallback.valueOf(prefs.getString("fallback", null)!!) }.getOrDefault(Fallback.NEVER_LOSE),
            prefs.getBoolean("useShizuku", false),
            prefs.getBoolean("autoUpdateCheck", true),
            runCatching { parseLimits(JSONObject(prefs.getString("limits", null)!!)) }.getOrDefault(Limits()),
            prefs.getBoolean("customLimits", false),
        )
    }

    private fun toJson(n: LockedNetwork) = JSONObject()
        .put("ssid", n.ssid).put("security", n.security.name).put("target", n.target.name)
        .put("pinned", n.state.pinned).put("fallbackSince", n.state.fallbackSince)
        .put("troubleSince", n.state.troubleSince).put("stuck", n.state.stuck).put("holding", n.state.holding)
        .put("freq", n.state.freq)
        .put("authFailed", n.authFailed).put("shizukuSaved", n.shizukuSaved).put("realMac", n.realMac).put("ap", n.ap)

    private fun fromJson(o: JSONObject) = LockedNetwork(
        o.getString("ssid"),
        Security.valueOf(o.getString("security")),
        runCatching { Target.valueOf(o.getString("target")) }.getOrDefault(Target.G5),
        LockState(
            pinned = o.optString("pinned").ifEmpty { null },
            fallbackSince = if (o.has("fallbackSince")) o.getLong("fallbackSince") else null,
            troubleSince = if (o.has("troubleSince")) o.getLong("troubleSince") else null,
            stuck = o.optBoolean("stuck"),
            holding = o.optBoolean("holding"),
            freq = if (o.has("freq")) o.getInt("freq") else null,
        ),
        o.optBoolean("authFailed"),
        o.optBoolean("shizukuSaved"),
        o.optBoolean("realMac"),
        o.optString("ap").ifEmpty { null },
    )

    companion object {
        private const val FILE = "bandlock2"
        @Volatile private var instance: Store? = null
        fun get(ctx: Context) = instance ?: synchronized(this) {
            instance ?: Store(ctx.applicationContext).also { instance = it }
        }
    }
}
