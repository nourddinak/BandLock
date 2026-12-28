package com.nourddinak.bandlock.wifi

import android.content.Context
import android.net.MacAddress
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.data.Store

/**
 * Pins with WifiNetworkSuggestion.setBssid. Each locked SSID has at most one suggestion: pinned to
 * an access point on the chosen band, unpinned in fallback, or none while the lock holds off.
 * Suggestions always use a random MAC; phone-MAC mode goes through [Shizuku] instead.
 */
class Pinner(context: Context) {
    private val ctx = context.applicationContext
    private val wm get() = WifiReader.wifi(ctx)

    fun build(ssid: String, security: Security, password: String?, bssid: String?): WifiNetworkSuggestion =
        WifiNetworkSuggestion.Builder().setSsid(ssid).apply {
            when (security) {
                Security.WPA2, Security.WPA2_WPA3 -> setWpa2Passphrase(password!!)
                Security.WPA3 -> setWpa3Passphrase(password!!)
                Security.OWE -> setIsEnhancedOpen(true)
                Security.OPEN -> Unit
                Security.UNSUPPORTED -> error("unsupported security")
            }
            if (bssid != null) setBssid(MacAddress.fromString(bssid))
        }.build()

    /** Replaces this SSID's suggestion. Returns a WifiManager.STATUS_NETWORK_SUGGESTIONS_* code. */
    fun set(ssid: String, security: Security, password: String?, bssid: String?): Int {
        val new = runCatching { build(ssid, security, password, bssid) }.getOrElse {
            return WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_INVALID
        }
        val existing = ours(ssid)
        val old = existing.filter { it != new }
        if (old.isEmpty() && existing.isNotEmpty()) return WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS
        // Remove conflicting suggestions before adding the new one (with disconnect on API 33+)
        // so Android drops the old BSSID instead of keeping the active connection on the old band.
        if (old.isNotEmpty()) removeSuggestions(old)
        val status = wm.addNetworkSuggestions(listOf(new))
        if (Build.VERSION.SDK_INT < 30) added.edit().putString(ssid, "${security.name}|${bssid.orEmpty()}").apply()
        return if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE)
            WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS else status
    }

    /** Forces a disconnect+re-add when stuck on BandLock's own suggestion on the wrong BSSID. Call off main thread. */
    fun forceReapply(ssid: String, security: Security, password: String?, bssid: String?): Int {
        val new = runCatching { build(ssid, security, password, bssid) }.getOrElse {
            return WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_INVALID
        }
        remove(ssid)
        runCatching { Thread.sleep(350) }
        val status = wm.addNetworkSuggestions(listOf(new))
        if (Build.VERSION.SDK_INT < 30) added.edit().putString(ssid, "${security.name}|${bssid.orEmpty()}").apply()
        return if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE)
            WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS else status
    }

    fun has(ssid: String) = ours(ssid).isNotEmpty()

    fun remove(ssid: String) {
        ours(ssid).takeIf { it.isNotEmpty() }?.let(::removeSuggestions)
        if (Build.VERSION.SDK_INT < 30) added.edit().remove(ssid).apply()
    }

    private fun removeSuggestions(list: List<WifiNetworkSuggestion>) {
        if (list.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33) wm.removeNetworkSuggestions(list, WifiManager.ACTION_REMOVE_SUGGESTION_DISCONNECT)
        else wm.removeNetworkSuggestions(list)
    }

    /** Removes every suggestion this app ever added, 1.x ones included. */
    fun removeAll() {
        runCatching { wm.removeNetworkSuggestions(emptyList()) }
        if (Build.VERSION.SDK_INT < 30) added.edit().clear().apply()
    }

    private fun ours(ssid: String): List<WifiNetworkSuggestion> {
        if (Build.VERSION.SDK_INT >= 30) return runCatching { wm.networkSuggestions }.getOrDefault(emptyList())
            .filter { it.ssid?.removeSurrounding("\"") == ssid }
        // Android 10 can't list an app's suggestions: rebuild the one BandLock last added.
        val r = added.getString(ssid, null) ?: return emptyList()
        return runCatching {
            val (sec, bssid) = r.split("|", limit = 2)
            listOf(build(ssid, Security.valueOf(sec), Store.get(ctx).password(ssid), bssid.ifEmpty { null }))
        }.getOrDefault(emptyList())
    }

    /** Android 10 only: what BandLock last suggested per SSID (security|bssid). */
    private val added get() = ctx.getSharedPreferences("pinner", Context.MODE_PRIVATE)

    /** null when the platform can't tell (Android 11). Updated by a system listener. */
    fun approval(): Approval? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        if (!listening) synchronized(Companion) {
            if (!listening) {
                runCatching { wm.addSuggestionUserApprovalStatusListener(ctx.mainExecutor) { approval = map(it) } }
                listening = true
            }
        }
        return approval
    }

    private fun map(status: Int) = when (status) {
        WifiManager.STATUS_SUGGESTION_APPROVAL_PENDING -> Approval.PENDING
        WifiManager.STATUS_SUGGESTION_APPROVAL_REJECTED_BY_USER -> Approval.REJECTED
        WifiManager.STATUS_SUGGESTION_APPROVAL_APPROVED_BY_USER,
        WifiManager.STATUS_SUGGESTION_APPROVAL_APPROVED_BY_CARRIER_PRIVILEGE -> Approval.APPROVED
        else -> Approval.UNKNOWN
    }

    companion object {
        @Volatile private var listening = false
        @Volatile private var approval: Approval = Approval.UNKNOWN
    }

    enum class Approval { UNKNOWN, PENDING, APPROVED, REJECTED }
}
