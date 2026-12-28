package com.nourddinak.bandlock.core

/** What happens when the locked band is gone. Chosen by the user. */
enum class Fallback {
    /** Join the network on any band until the locked one is back. */
    NEVER_LOSE,
    /** Stay off the other band, even if that means no Wi-Fi for a while. */
    KEEP_LOCK,
}

/**
 * Per-network lock state. `pinned == null`: not pinned, either fresh, in fallback
 * (fallbackSince set) or withheld from Android in KEEP_LOCK mode (holding).
 */
data class LockState(
    val pinned: String? = null,
    val fallbackSince: Long? = null,
    val troubleSince: Long? = null,
    /** Pinned AP is fine, but the phone sits on another AP of the same SSID. */
    val stuck: Boolean = false,
    /** KEEP_LOCK and no access point on the band: the network is withheld from Android. */
    val holding: Boolean = false,
    /** Frequency of [pinned], so its band is known even when a scan misses it. */
    val freq: Int? = null,
)

sealed interface Action {
    data object None : Action
    data class Pin(val bssid: String) : Action
    /** Let Android use any access point of the network. */
    data object Release : Action
    /** Withhold the network from Android (KEEP_LOCK, nothing on the band yet). */
    data object Hold : Action
}

/** Why BandLock changed access point. Written to the switch log. */
enum class Why { START, WEAK, BETTER_BAND, STRONGER_AP, LOST, FALLBACK }

data class Decision(val action: Action, val state: LockState, val why: Why? = null)

private fun pin(ap: AccessPoint, why: Why) = Decision(Action.Pin(ap.bssid), LockState(pinned = ap.bssid, freq = ap.freqMhz), why)

data class PolicyConfig(
    val target: Target = Target.G5,
    val fallback: Fallback = Fallback.NEVER_LOSE,
    /** Below this an access point counts as unusable. */
    val minRssi: Int = -80,
    /** Extra dB needed to re-lock after a fallback, so it doesn't bounce at the edge. */
    val relockMargin: Int = 5,
    /** Roam to another access point on the band only if it is this much stronger. */
    val hysteresisDb: Int = 8,
    /** How long a problem must last before falling back. */
    val graceMs: Long = 30_000,
    /** Minimum time spent in fallback before re-locking. */
    val relockCooldownMs: Long = 60_000,
    /** The user picked this exact access point: never use another one. */
    val onlyBssid: String? = null,
    /** Smart only: the user's own signal limits. */
    val limits: Limits? = null,
    /** A scan can miss an access point: how long it must be gone before going to a lower band (issue #6). */
    val lostMs: Long = 15_000,
)

object LockPolicy {

    /** Strongest usable access point on [target] (on its preferred band if any). Never one on another band. */
    fun best(aps: List<AccessPoint>, minRssi: Int, target: Target, limits: Limits? = null): AccessPoint? =
        target.pick(aps.filter { it.rssi >= minRssi }, limits).maxByOrNull { it.rssi }

    /**
     * @param aps recent scan results for this network's SSID only.
     * @param conn the current Wi-Fi connection (any SSID), or null.
     */
    fun decide(ssid: String, s: LockState, all: List<AccessPoint>, conn: Connection?, now: Long, c: PolicyConfig = PolicyConfig()): Decision {
        val aps = if (c.onlyBssid == null) all else all.filter { it.bssid.equals(c.onlyBssid, ignoreCase = true) }
        val limits = c.limits.takeIf { c.target == Target.AUTO }
        val top = best(aps, c.minRssi, c.target, limits)

        if (s.pinned == null) {
            val inFallback = s.fallbackSince != null
            val cooling = inFallback && now - s.fallbackSince!! < c.relockCooldownMs
            val margin = if (inFallback) c.relockMargin else 0
            val good = top?.takeIf { it.rssi >= c.minRssi + margin }
            return when {
                good != null && !cooling -> pin(good, Why.START)
                c.fallback == Fallback.KEEP_LOCK ->
                    if (s.holding) Decision(Action.None, s) else Decision(Action.Hold, LockState(holding = true))
                !inFallback -> Decision(Action.Release, LockState(fallbackSince = now), Why.FALLBACK)
                else -> Decision(Action.None, s)
            }
        }

        val pinnedAp = aps.find { it.bssid.equals(s.pinned, ignoreCase = true) }
        // Wi-Fi 7 (MLO): the phone uses several bands at once and Android reports one link's
        // BSSID and frequency (or the MLD MAC). An associated link on the target band counts as on the pin.
        val mlo = isMloLocked(conn, ssid, c.target, s.pinned, c.onlyBssid, pinnedAp != null)
        val exactBssid = conn != null && conn.ssid == ssid && conn.bssid.equals(s.pinned, ignoreCase = true)
        val onPin = mlo || exactBssid
        // The signal that counts is the pinned band's own link, not the strongest one (issue #6).
        val pinBand = (pinnedAp?.freqMhz ?: s.freq)?.let(::bandOf)
        val mloRssi = conn?.links
            ?.filter { c.target.accepts(it.band) && (pinBand == null || it.band == pinBand) && it.rssi >= MIN_VALID_RSSI }
            ?.maxOfOrNull { it.rssi }
        val connValidRssi = conn?.rssi?.takeIf { it >= MIN_VALID_RSSI }
        val pinnedRssi = when {
            mlo -> mloRssi ?: pinnedAp?.rssi ?: connValidRssi
            onPin -> connValidRssi ?: pinnedAp?.rssi
            else -> pinnedAp?.rssi
        }
        val pinnedFreq = when {
            exactBssid && !mlo -> conn!!.freqMhz
            pinnedAp != null -> pinnedAp.freqMhz
            else -> s.freq
        }
        // Pinned to an access point the band no longer allows (e.g. a 6 GHz pin when switched to 5G,
        // or a 5 GHz pin from before 6G became 6 GHz-only): start over, as if nothing were pinned.
        val wrongAp = c.onlyBssid != null && !s.pinned.equals(c.onlyBssid, ignoreCase = true)
        if (wrongAp || pinnedFreq != null && !c.target.matches(pinnedFreq)) return decide(ssid, LockState(), aps, conn, now, c)
        val pinnedRank = when {
            pinnedFreq != null -> c.target.rank(pinnedFreq)
            mlo -> conn!!.links.filter { c.target.accepts(it.band) }.maxOfOrNull { if (c.target == Target.AUTO) it.band.ordinal else 0 } ?: -1
            else -> -1
        }
        // With the user's own limits, a higher band only counts once this one is above its max (or unusable).
        val mayGoUp = limits != null && pinnedRank >= 0 &&
            (pinnedRssi == null || pinnedRssi < c.minRssi || pinnedRssi >= limits.up(Band.entries[pinnedRank]))
        val best = if (limits == null || pinnedRank < 0) top else best(
            aps.filter { c.target.rank(it.freqMhz) <= pinnedRank || mayGoUp && it.rssi >= limits.keep(it.band) + c.relockMargin },
            c.minRssi, c.target, limits,
        )
        val bestRank = best?.let { c.target.rank(it.freqMhz) } ?: -1
        // Back up to a better band (Smart: 2.4 -> 5 -> 6 GHz) even if weaker, once it is clearly usable.
        val upMin = when {
            limits != null -> c.minRssi
            c.target == Target.AUTO && best != null -> smartUpRssi(best.band)
            else -> c.minRssi + c.relockMargin
        }
        val upgrade = best != null && (pinnedFreq != null || mlo) && bestRank > pinnedRank && best.rssi >= upMin
        // Smart band: the better band got weak, step down to a stronger, lower band.
        val downgrade = c.target == Target.AUTO && best != null && pinnedRssi != null &&
            bestRank < pinnedRank && Band.entries[pinnedRank].let { b ->
                if (limits != null) pinnedRssi < limits.keep(b) else pinnedRssi < smartKeepRssi(b) && best.rssi > pinnedRssi
            }

        // Never let RSSI hysteresis downgrade out of a preferred band on a partial scan.
        val sameOrBetterTier = bestRank >= pinnedRank
        val hysteresisRoam = pinnedRssi != null && sameOrBetterTier && best != null && best.rssi >= pinnedRssi + c.hysteresisDb
        // Gone from the scan. A lower band has to wait a moment: the next scan often finds it again.
        val lostAndOffPin = !onPin && pinnedRssi == null && (sameOrBetterTier || conn != null && conn.ssid != ssid ||
            s.troubleSince != null && now - s.troubleSince >= c.lostMs)

        if (best != null && !best.bssid.equals(s.pinned, ignoreCase = true) &&
            (lostAndOffPin || hysteresisRoam || upgrade || downgrade)
        ) return pin(best, when {
            downgrade -> Why.WEAK
            upgrade -> Why.BETTER_BAND
            hysteresisRoam -> Why.STRONGER_AP
            else -> Why.LOST
        })

        if (onPin && (pinnedRssi == null || pinnedRssi >= c.minRssi) && conn!!.validated)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = false))

        // On another network entirely: the user is elsewhere, nothing to fix.
        if (conn != null && conn.ssid != ssid)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = false))

        // Same SSID, other AP, while the pinned one is fine: Android hasn't switched yet.
        if (conn != null && !onPin && pinnedAp != null && pinnedAp.rssi >= c.minRssi)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = true))

        // Weak, no internet, not connected, or pinned AP gone.
        val since = s.troubleSince ?: now
        return when {
            now - since < c.graceMs -> Decision(Action.None, s.copy(troubleSince = since, stuck = false))
            // Keep the lock: never let go of the band, just wait for it.
            c.fallback == Fallback.KEEP_LOCK -> Decision(Action.None, s.copy(troubleSince = since, stuck = false))
            else -> Decision(Action.Release, LockState(fallbackSince = now), Why.FALLBACK)
        }
    }
}

/** How a locked network is doing. Shared by the UI, the tile and the notification. */
enum class Status(val label: String) {
    OFF("Off"),
    LOCKED("Locked"),
    SWITCHING("Switching"),
    WAITING("Waiting for band"),
    FALLBACK("Fallback"),
    AWAY("Not nearby"),
    STARTING("Starting"),
    WRONG_PASSWORD("Wrong password"),
}

fun statusOf(lockOn: Boolean, ssid: String, s: LockState, authFailed: Boolean, conn: Connection?, target: Target? = null): Status = when {
    !lockOn -> Status.OFF
    authFailed -> Status.WRONG_PASSWORD
    s.pinned != null && conn != null && conn.ssid == ssid && conn.bssid.equals(s.pinned, ignoreCase = true) -> Status.LOCKED
    // Wi-Fi 7 multi-link with an associated link on the band: the policy treats it as on the pin.
    s.pinned != null && !s.stuck && target != null && isMloLocked(conn, ssid, target, s.pinned) -> Status.LOCKED
    s.pinned != null && conn != null && conn.ssid != ssid -> Status.AWAY
    s.pinned != null && s.troubleSince != null -> Status.WAITING
    s.pinned != null -> Status.SWITCHING
    s.holding -> Status.WAITING
    s.fallbackSince != null -> Status.FALLBACK
    else -> Status.STARTING
}
