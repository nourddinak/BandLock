package com.nourddinak.bandlock.data

import android.content.Context
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.Security
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LockedNetwork(
    val ssid: String,
    val security: Security,
    val state: LockState = LockState(),
    /** Shizuku has written Android's saved entry for this SSID; restore it on removal. */
    val shizukuTouched: Boolean = false,
    /** Android reported an authentication failure for this network's suggestion. */
    val authFailed: Boolean = false,
)

data class Snapshot(
    val networks: List<LockedNetwork> = emptyList(),
    val lockOn: Boolean = false,
    val autoMode: Boolean = false,
    val onboarded: Boolean = false,
)

/** App settings and lock state. Passwords are stored separately, Keystore-encrypted. */
class Store private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("bandlock", Context.MODE_PRIVATE)
    private val _snap = MutableStateFlow(load())
    val snapshot: StateFlow<Snapshot> = _snap
    val now get() = _snap.value

    @Synchronized
    fun update(f: (Snapshot) -> Snapshot) {
        val s = f(_snap.value)
        prefs.edit()
            .putString("networks", JSONArray(s.networks.map(::toJson)).toString())
            .putBoolean("lockOn", s.lockOn)
            .putBoolean("autoMode", s.autoMode)
            .putBoolean("onboarded", s.onboarded)
            .apply()
        _snap.value = s
    }

    fun updateNetwork(ssid: String, f: (LockedNetwork) -> LockedNetwork) =
        update { s -> s.copy(networks = s.networks.map { if (it.ssid == ssid) f(it) else it }) }

    fun setPassword(ssid: String, password: String?) {
        val e = prefs.edit()
        if (password.isNullOrEmpty()) e.remove(pwKey(ssid)) else e.putString(pwKey(ssid), Secrets.encrypt(password))
        e.apply()
    }

    fun password(ssid: String): String? = prefs.getString(pwKey(ssid), null)?.let(Secrets::decrypt)

    private fun pwKey(ssid: String) = "pw:$ssid"

    private fun load(): Snapshot {
        val arr = JSONArray(prefs.getString("networks", "[]"))
        val nets = (0 until arr.length()).mapNotNull { runCatching { fromJson(arr.getJSONObject(it)) }.getOrNull() }
        return Snapshot(
            nets,
            prefs.getBoolean("lockOn", false),
            prefs.getBoolean("autoMode", false),
            prefs.getBoolean("onboarded", false),
        )
    }

    private fun toJson(n: LockedNetwork) = JSONObject()
        .put("ssid", n.ssid).put("security", n.security.name)
        .put("pinned", n.state.pinned).put("fallbackSince", n.state.fallbackSince)
        .put("troubleSince", n.state.troubleSince).put("stuck", n.state.stuck)
        .put("shizukuTouched", n.shizukuTouched).put("authFailed", n.authFailed)

    private fun fromJson(o: JSONObject) = LockedNetwork(
        o.getString("ssid"),
        Security.valueOf(o.getString("security")),
        LockState(
            pinned = o.optString("pinned").ifEmpty { null },
            fallbackSince = if (o.has("fallbackSince")) o.getLong("fallbackSince") else null,
            troubleSince = if (o.has("troubleSince")) o.getLong("troubleSince") else null,
            stuck = o.optBoolean("stuck"),
        ),
        o.optBoolean("shizukuTouched"),
        o.optBoolean("authFailed"),
    )

    companion object {
        @Volatile private var instance: Store? = null
        fun get(ctx: Context) = instance ?: synchronized(this) {
            instance ?: Store(ctx.applicationContext).also { instance = it }
        }
    }
}
