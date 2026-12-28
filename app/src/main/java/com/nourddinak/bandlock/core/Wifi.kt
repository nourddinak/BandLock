package com.nourddinak.bandlock.core

enum class Band(val label: String, val short: String) { GHZ_2_4("2.4 GHz", "2.4G"), GHZ_5("5 GHz", "5G"), GHZ_6("6 GHz", "6G") }

fun bandOf(freqMhz: Int): Band = when {
    freqMhz < 2500 -> Band.GHZ_2_4
    freqMhz >= 5925 -> Band.GHZ_6
    else -> Band.GHZ_5
}

fun channelOf(freqMhz: Int): Int = when {
    freqMhz == 2484 -> 14
    freqMhz < 2500 -> (freqMhz - 2407) / 5
    freqMhz == 5935 -> 2
    freqMhz >= 5925 -> (freqMhz - 5950) / 5
    else -> (freqMhz - 5000) / 5
}

/**
 * The band a network is locked to. 6G, 5G and 2.4G: that band only.
 * Smart: 5 or 6 GHz while its signal is good, 2.4 GHz when the phone is far from the router.
 */
enum class Target(val short: String, val label: String) {
    G5("5G", "5 GHz"),
    G24("2.4G", "2.4 GHz"),
    G6("6G", "6 GHz"),
    AUTO("Smart", "Smart");

    fun matches(ap: AccessPoint) = matches(ap.freqMhz)
    fun matches(freqMhz: Int) = accepts(bandOf(freqMhz))
    fun accepts(band: Band) = when (this) {
        G24 -> band == Band.GHZ_2_4
        G5 -> band == Band.GHZ_5
        G6 -> band == Band.GHZ_6
        AUTO -> true
    }
    /** Picked over other matching access points whenever one is usable. */
    fun prefers(freqMhz: Int) = when (this) {
        AUTO -> bandOf(freqMhz) != Band.GHZ_2_4
        else -> true
    }
    /** Smart band priority: 6 GHz > 5 GHz > 2.4 GHz. Single bands: all equal. */
    fun rank(freqMhz: Int) = if (this == AUTO) bandOf(freqMhz).ordinal else 0
    /** Matching access points on the best band that is strong enough (Smart: 6, then 5, then 2.4 GHz). */
    fun pick(aps: List<AccessPoint>, limits: Limits? = null) = aps.filter { matches(it) }.let { l ->
        val ok = l.filter { this != AUTO || it.rssi >= (limits?.keep(it.band) ?: smartKeepRssi(it.band)) }
        val top = ok.maxOfOrNull { rank(it.freqMhz) }
        ok.filter { rank(it.freqMhz) == top }.ifEmpty { l }
    }
}

/**
 * Smart band: stays on a band down to this signal, then steps down a band.
 * 6 GHz always reads a few dB weaker than 5 GHz at the same spot, so it gets a lower bar (issue #6).
 */
fun smartKeepRssi(band: Band) = when (band) {
    Band.GHZ_6 -> -78
    Band.GHZ_5 -> -70
    Band.GHZ_2_4 -> Int.MIN_VALUE
}
/** Smart band: steps back up to a band from this signal, a few dB above [smartKeepRssi] so it doesn't bounce. */
fun smartUpRssi(band: Band) = when (band) {
    Band.GHZ_6 -> -72
    Band.GHZ_5 -> -65
    Band.GHZ_2_4 -> Int.MIN_VALUE
}
/**
 * The user's own Smart limits in dBm (issue #8): below min BandLock goes down a band, above max it
 * tries a higher one. Without them Smart uses [smartKeepRssi] and [smartUpRssi].
 */
data class Limits(val min6: Int = -78, val min5: Int = -70, val max5: Int = -60, val max24: Int = -55) {
    fun keep(band: Band) = when (band) { Band.GHZ_6 -> min6; Band.GHZ_5 -> min5; Band.GHZ_2_4 -> Int.MIN_VALUE }
    fun up(band: Band) = when (band) { Band.GHZ_6 -> Int.MAX_VALUE; Band.GHZ_5 -> max5; Band.GHZ_2_4 -> max24 }

    /** Values from a file or an older version, forced into the range the sliders allow. */
    fun valid() = Limits(min6.coerceIn(RANGE), min5.coerceIn(RANGE.first, RANGE.last - GAP), max24 = max24.coerceIn(RANGE),
        max5 = max5.coerceIn(min5.coerceIn(RANGE.first, RANGE.last - GAP) + GAP, RANGE.last))

    companion object {
        /** -80 is where any access point stops being usable ([PolicyConfig.minRssi]). */
        val RANGE = -80..-40
        /** Smallest distance between the 5 GHz min and max. */
        const val GAP = 5
    }
}

/** Android reports WifiInfo.INVALID_RSSI (-127) for idle/transitioning MLO links; ignore below this. */
const val MIN_VALID_RSSI = -120

/**
 * Resolves the security type for a specific access point: prefers the target AP's scanned security
 * when known, falling back to the SSID's stored security. 6 GHz is always WPA3-only, so a mixed
 * WPA2/WPA3 network joins a 6 GHz access point with WPA3.
 */
fun securityFor(fallback: Security, apSecurity: Security?, freqMhz: Int?): Security {
    val base = apSecurity?.takeIf { it != Security.UNSUPPORTED } ?: fallback
    return if (base == Security.WPA2_WPA3 && freqMhz != null && bandOf(freqMhz) == Band.GHZ_6) Security.WPA3 else base
}

/** 6 GHz is WPA3 only, so a mixed WPA2/WPA3 network joins a 6 GHz access point with WPA3. */
fun securityFor(security: Security, freqMhz: Int?) = securityFor(security, null, freqMhz)

/** Security types BandLock can join. [shell] is the name `cmd wifi connect-network` expects. */
enum class Security(val label: String, val shell: String?) {
    OPEN("Open", "open"),
    OWE("Enhanced open", "owe"),
    WPA2("WPA2", "wpa2"),
    WPA3("WPA3", "wpa3"),
    WPA2_WPA3("WPA2/WPA3", "wpa2"),
    UNSUPPORTED("Not supported", null);

    val needsPassword get() = this == WPA2 || this == WPA3 || this == WPA2_WPA3
}

/** Parses ScanResult.capabilities, e.g. "[RSN-PSK+SAE-CCMP][ESS]". */
fun securityOf(capabilities: String): Security {
    val c = capabilities.uppercase()
    val psk = "PSK" in c
    val sae = "SAE" in c
    return when {
        "EAP" in c || "WEP" in c -> Security.UNSUPPORTED
        psk && sae -> Security.WPA2_WPA3
        sae -> Security.WPA3
        psk -> Security.WPA2
        "OWE" in c -> Security.OWE
        else -> Security.OPEN
    }
}

data class AccessPoint(
    val ssid: String,
    val bssid: String,
    val freqMhz: Int,
    val rssi: Int,
    val security: Security,
) {
    val band get() = bandOf(freqMhz)
    val channel get() = channelOf(freqMhz)
}

/** One SSID as the network list shows it: every access point of it in range. */
data class ScannedNetwork(val ssid: String, val security: Security, val aps: List<AccessPoint>) {
    val rssi get() = aps.maxOf { it.rssi }
    fun has(t: Target) = aps.any { t.matches(it) && t.prefers(it.freqMhz) }
    fun best(t: Target) = t.pick(aps).maxByOrNull { it.rssi }
}

/** How many access points (any network) sit on or overlap each channel of [band]. 2.4 GHz channels overlap ±4. */
fun channelLoad(aps: List<AccessPoint>, band: Band): Map<Int, Int> {
    val on = aps.filter { it.band == band && it.rssi >= -85 }
    val chans = (on.map { it.channel } + candidateChannels(band)).distinct().sorted()
    val near = if (band == Band.GHZ_2_4) 4 else 0
    return chans.associateWith { c -> on.count { kotlin.math.abs(it.channel - c) <= near } }
}

/** Channels worth suggesting to set a router to (no 6 GHz advice: it's rarely crowded). */
fun candidateChannels(band: Band) = when (band) {
    Band.GHZ_2_4 -> listOf(1, 6, 11)
    Band.GHZ_5 -> listOf(36, 40, 44, 48, 149, 153, 157, 161)
    Band.GHZ_6 -> emptyList()
}

/** The least busy suggested channel, if it is clearly quieter than [current]. */
fun quietestChannel(load: Map<Int, Int>, band: Band, current: Int?): Int? {
    val best = candidateChannels(band).minByOrNull { load[it] ?: 0 } ?: return null
    val here = current?.let { load[it] } ?: return best
    return best.takeIf { best != current && (load[best] ?: 0) < here }
}

/** The only band a network offers, or null if it has more than one (or none). */
fun onlyBand(has24: Boolean, has5: Boolean, has6: Boolean): Target? =
    listOfNotNull(Target.G24.takeIf { has24 }, Target.G5.takeIf { has5 }, Target.G6.takeIf { has6 }).singleOrNull()

/** Groups scan results by SSID, strongest first. */
fun groupScan(aps: List<AccessPoint>): List<ScannedNetwork> =
    aps.groupBy { it.ssid }.map { (ssid, list) ->
        val sorted = list.sortedByDescending { it.rssi }
        val hasWpa2 = sorted.any { it.security == Security.WPA2 || it.security == Security.WPA2_WPA3 }
        val hasWpa3 = sorted.any { it.security == Security.WPA3 || it.security == Security.WPA2_WPA3 }
        val sec = when {
            hasWpa2 && hasWpa3 -> Security.WPA2_WPA3
            else -> sorted.firstOrNull { it.security != Security.UNSUPPORTED }?.security ?: sorted.first().security
        }
        ScannedNetwork(ssid, sec, sorted)
    }.sortedByDescending { it.rssi }

/** 0..4 signal bars. */
fun bars(rssi: Int): Int = when {
    rssi >= -55 -> 4
    rssi >= -65 -> 3
    rssi >= -75 -> 2
    rssi >= -85 -> 1
    else -> 0
}

/** What the phone is connected to right now. */
data class Connection(
    val ssid: String,
    val bssid: String,
    val freqMhz: Int,
    val rssi: Int,
    val validated: Boolean,
    /** True: via an app suggestion (BandLock's). False: via a saved network. Null: unknown. */
    val viaBandLock: Boolean? = null,
    /** Wi-Fi 7: every associated band the connection is using at once (empty if not multi-link). */
    val links: List<Link> = emptyList(),
    /** Wi-Fi 7: AP MLD MAC address when reported by Android 13+. */
    val mldBssid: String? = null,
)

data class Link(val band: Band, val rssi: Int, val bssid: String? = null)

/** True when [conn] is a Wi-Fi 7 MLO connection on [ssid] covering [target] (and [onlyBssid] if set). */
fun isMloLocked(
    conn: Connection?,
    ssid: String,
    target: Target,
    pinned: String?,
    onlyBssid: String? = null,
    pinnedApPresent: Boolean = true,
): Boolean {
    if (conn == null || conn.ssid != ssid || conn.links.isEmpty()) return false
    if (onlyBssid != null) {
        if (conn.links.any { it.bssid != null }) {
            return conn.links.any { it.bssid.equals(onlyBssid, ignoreCase = true) && target.accepts(it.band) }
        }
        return conn.links.any { target.accepts(it.band) } &&
            (conn.bssid.equals(onlyBssid, ignoreCase = true) || (pinnedApPresent && pinned.equals(onlyBssid, ignoreCase = true)))
    }
    return conn.links.any { target.accepts(it.band) }
}
