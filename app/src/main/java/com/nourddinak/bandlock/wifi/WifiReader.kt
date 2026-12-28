package com.nourddinak.bandlock.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.MloLink
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.os.Build
import android.net.wifi.WifiManager
import android.os.SystemClock
import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Band
import com.nourddinak.bandlock.core.Connection
import com.nourddinak.bandlock.core.Link
import com.nourddinak.bandlock.core.securityOf

/** Read-only view of Wi-Fi state. Needs location permission (and location on) to see SSIDs. */
object WifiReader {
    private const val MAX_SCAN_AGE_MS = 120_000L

    fun wifi(ctx: Context): WifiManager = ctx.applicationContext.getSystemService(WifiManager::class.java)

    /** The phone itself can use 6 GHz (Wi-Fi 6E/7). */
    fun has6(ctx: Context) = Build.VERSION.SDK_INT >= 30 && runCatching { wifi(ctx).is6GHzBandSupported }.getOrDefault(false)

    fun wifiOn(ctx: Context) = runCatching { wifi(ctx).isWifiEnabled }.getOrDefault(true)

    @Suppress("DEPRECATION") // ScanResult.SSID is the only API-30 way; still works on 36.
    fun accessPoints(ctx: Context): List<AccessPoint> {
        val now = SystemClock.elapsedRealtime()
        val results = runCatching { wifi(ctx).scanResults }.getOrNull().orEmpty()
        return results
            .filter { !it.SSID.isNullOrEmpty() && now - it.timestamp / 1000 < MAX_SCAN_AGE_MS }
            .map { AccessPoint(it.SSID, it.BSSID.lowercase(), it.frequency, it.level, securityOf(it.capabilities)) }
            .distinctBy { it.bssid }
    }

    /** Asks for a fresh scan. Android throttles apps to about 4 scans per 2 minutes. */
    @Suppress("DEPRECATION")
    fun requestScan(ctx: Context): Boolean = runCatching { wifi(ctx).startScan() }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun info(ctx: Context): WifiInfo? = runCatching { wifi(ctx).connectionInfo }.getOrNull()
        ?.takeIf { it.networkId != -1 || it.bssid != null && it.bssid != "02:00:00:00:00:00" }

    fun connection(ctx: Context): Connection? {
        val i = info(ctx) ?: return null
        val ssid = i.ssid?.removeSurrounding("\"")?.takeIf { it != WifiManager.UNKNOWN_SSID } ?: return null
        val bssid = i.bssid?.lowercase() ?: return null
        val caps = wifiCaps(ctx)
        val mld = if (Build.VERSION.SDK_INT >= 33) runCatching { i.apMldMacAddress?.toString()?.lowercase() }.getOrNull() else null
        return Connection(
            ssid, bssid, i.frequency, i.rssi,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            viaBandLock = ephemeral(i),
            links = links(i),
            mldBssid = mld,
        )
    }

    /** Wi-Fi 7 multi-link: associated links (ACTIVE or IDLE), if more than one. Android 14+. */
    private fun links(i: WifiInfo): List<Link> {
        if (Build.VERSION.SDK_INT < 34) return emptyList()
        val l = runCatching { i.associatedMloLinks }.getOrNull().orEmpty()
            .filter { it.state == MloLink.MLO_LINK_STATE_ACTIVE || it.state == MloLink.MLO_LINK_STATE_IDLE }
            .mapNotNull { m ->
                val band = when (m.band) {
                    ScanResult.WIFI_BAND_24_GHZ -> Band.GHZ_2_4
                    ScanResult.WIFI_BAND_5_GHZ -> Band.GHZ_5
                    ScanResult.WIFI_BAND_6_GHZ -> Band.GHZ_6
                    else -> null
                }
                val linkBssid = runCatching { m.apMacAddress?.toString()?.lowercase() }.getOrNull()
                band?.let { Link(it, m.rssi, linkBssid) }
            }
        return l.takeIf { it.size > 1 }.orEmpty()
    }

    /** The MAC address the phone uses on the current network, if Android shows it. */
    @Suppress("DEPRECATION")
    fun macInUse(ctx: Context): String? = info(ctx)?.macAddress?.lowercase()?.takeIf { it != "02:00:00:00:00:00" }

    // shortcut: no public getter says which app's network the phone joined (the package name is
    // redacted for apps), but WifiInfo.toString() shows "Ephemeral: true" for app-suggested
    // networks and false for saved ones. Null if the field is missing.
    private val ephemeralRegex = Regex("""Ephemeral: (true|false)""")

    private fun ephemeral(i: WifiInfo): Boolean? = ephemeralRegex.find(i.toString())?.groupValues?.get(1)?.toBooleanStrict()

    @Suppress("DEPRECATION") // allNetworks: activeNetwork may be cellular while Wi-Fi has no internet.
    private fun wifiCaps(ctx: Context): NetworkCapabilities? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.firstNotNullOfOrNull { n ->
            cm.getNetworkCapabilities(n)?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        }
    }

    fun supports5GHz(ctx: Context) = runCatching { wifi(ctx).is5GHzBandSupported }.getOrDefault(true)
}
