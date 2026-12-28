package com.nourddinak.bandlock.core

/** A network the user locked. Its password is stored apart, encrypted. */
data class LockedNetwork(
    val ssid: String,
    val security: Security,
    val target: Target = Target.G5,
    val state: LockState = LockState(),
    /** Android said the password is wrong. */
    val authFailed: Boolean = false,
    /** BandLock (via Shizuku) wrote Android's saved entry for this SSID. */
    val shizukuSaved: Boolean = false,
    /** That saved entry was written fresh with the phone's real MAC. */
    val realMac: Boolean = false,
    /** The user pinned this exact access point (BSSID); null: any on the band. */
    val ap: String? = null,
)

/** Something the Fix it screen checks. [shizuku]: Shizuku can repair it without the user. */
enum class Issue(val shizuku: Boolean) {
    WIFI_OFF(true),
    LOCATION_OFF(true),
    NO_LOCATION(true),
    NO_BACKGROUND_LOCATION(true),
    NO_NEARBY(true),
    NO_NOTIFICATIONS(true),
    BATTERY(true),
    SUGGESTIONS_BLOCKED(true),
    SAVED_COPY(true),
    WRONG_PASSWORD(false),
    LOCK_STOPPED(false),
    SHIZUKU_STOPPED(false),
}

/** Everything Fix it looks at, read from the phone in one go. */
data class Facts(
    val wifiOn: Boolean = true,
    val locationOn: Boolean = true,
    val fineLocation: Boolean = true,
    val backgroundLocation: Boolean = true,
    /** Android 13+ only; true below. */
    val nearby: Boolean = true,
    val notifications: Boolean = true,
    val batteryUnrestricted: Boolean = true,
    /** null: Android 11 can't tell. */
    val suggestionsApproved: Boolean? = true,
    val lockOn: Boolean = false,
    val serviceRunning: Boolean = false,
    val networks: List<LockedNetwork> = emptyList(),
    /** The user turned Shizuku on in BandLock. */
    val wantsShizuku: Boolean = false,
    val shizukuReady: Boolean = false,
    /** A saved Wi-Fi network that holds the phone instead of a locked one. */
    val savedInTheWay: String? = null,
)

/** Problems, most important first. Empty: all good. */
fun issues(f: Facts): List<Issue> = buildList {
    if (!f.wifiOn) add(Issue.WIFI_OFF)
    if (!f.fineLocation) add(Issue.NO_LOCATION)
    if (!f.locationOn) add(Issue.LOCATION_OFF)
    if (!f.nearby) add(Issue.NO_NEARBY)
    if (f.networks.any { it.authFailed }) add(Issue.WRONG_PASSWORD)
    if (f.suggestionsApproved == false && f.networks.isNotEmpty()) add(Issue.SUGGESTIONS_BLOCKED)
    if (f.savedInTheWay != null) add(Issue.SAVED_COPY)
    if (f.lockOn && !f.serviceRunning) add(Issue.LOCK_STOPPED)
    if (f.fineLocation && !f.backgroundLocation) add(Issue.NO_BACKGROUND_LOCATION)
    if (!f.notifications) add(Issue.NO_NOTIFICATIONS)
    if (!f.batteryUnrestricted) add(Issue.BATTERY)
    if (f.wantsShizuku && !f.shizukuReady) add(Issue.SHIZUKU_STOPPED)
}

/**
 * The user's own saved Wi-Fi that keeps the phone away from a locked network, or null.
 * Android always prefers saved networks over app suggestions, so this is the #1 reason a lock
 * "doesn't stick".
 */
fun savedCopyInTheWay(
    lockOn: Boolean, nets: List<LockedNetwork>, conn: Connection?, aps: List<AccessPoint>,
    phoneMac: Boolean = false, minRssi: Int = -80,
): String? {
    if (!lockOn || conn == null || conn.viaBandLock != false) return null
    val same = nets.find { it.ssid == conn.ssid }
    // Phone MAC mode: BandLock itself keeps this network in Android's saved list.
    if (same != null && phoneMac && same.shizukuSaved) return null
    if (same != null) {
        val onPin = same.state.pinned != null && (
            conn.bssid.equals(same.state.pinned, ignoreCase = true) ||
                (!same.state.stuck && isMloLocked(conn, same.ssid, same.target, same.state.pinned, same.ap))
            )
        return conn.ssid.takeIf { same.state.pinned != null && !onPin }
    }
    val wanted = nets.any { n -> aps.any { it.ssid == n.ssid && n.target.matches(it) && it.rssi >= minRssi } }
    return conn.ssid.takeIf { wanted }
}

/** The one thing the network page shows while (and after) connecting. */
enum class Hint {
    WAITING, CONNECTED, LOCK_OFF, WRONG_PASSWORD, ALLOW_SUGGESTION, SUGGESTION_BLOCKED,
    /** KEEP_LOCK or fallback: nothing on the chosen band nearby. */
    NO_BAND_NEARBY,
    SWITCHING,
    /** On the right network through the user's own saved copy, on the wrong access point. */
    FORGET_SAVED_COPY,
    /** On another network or none: tap the network once in Wi-Fi settings. */
    TAP_NETWORK,
}

/** How long to just wait for Android before asking the user to step in. */
const val PATIENCE_MS = 25_000L

fun hint(
    net: LockedNetwork?, lockOn: Boolean, conn: Connection?,
    approvalPending: Boolean, approvalRejected: Boolean, shizuku: Boolean, waitedMs: Long,
): Hint {
    if (net == null) return Hint.WAITING
    val s = net.state
    val onPin = s.pinned != null && (
        (conn?.ssid == net.ssid && conn.bssid.equals(s.pinned, ignoreCase = true)) ||
            (!s.stuck && isMloLocked(conn, net.ssid, net.target, s.pinned, net.ap))
        )
    return when {
        net.authFailed -> Hint.WRONG_PASSWORD
        !lockOn -> Hint.LOCK_OFF
        onPin -> Hint.CONNECTED
        approvalRejected -> Hint.SUGGESTION_BLOCKED
        approvalPending -> Hint.ALLOW_SUGGESTION
        s.holding || (s.pinned == null && s.fallbackSince != null) -> Hint.NO_BAND_NEARBY
        s.pinned == null -> Hint.WAITING
        shizuku && waitedMs < PATIENCE_MS * 2 -> Hint.SWITCHING
        waitedMs < PATIENCE_MS -> Hint.WAITING
        conn?.ssid == net.ssid && conn.viaBandLock != true -> Hint.FORGET_SAVED_COPY
        else -> Hint.TAP_NETWORK
    }
}
