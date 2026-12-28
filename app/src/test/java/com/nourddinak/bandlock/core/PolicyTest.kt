package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyTest {
    private val a5 = AccessPoint("Home", "aa:00:00:00:00:05", 5180, -60, Security.WPA2)
    private val b5 = AccessPoint("Home", "bb:00:00:00:00:05", 5200, -50, Security.WPA2)
    private val a24 = AccessPoint("Home", "aa:00:00:00:00:24", 2437, -40, Security.WPA2)
    private fun on(ap: AccessPoint, rssi: Int = ap.rssi, ok: Boolean = true) = Connection(ap.ssid, ap.bssid, ap.freqMhz, rssi, ok)
    private val keep = PolicyConfig(fallback = Fallback.KEEP_LOCK)
    private val slow = PolicyConfig(target = Target.G24)

    private fun d(s: LockState, aps: List<AccessPoint>, c: Connection?, now: Long = 100_000, cfg: PolicyConfig = PolicyConfig()) =
        LockPolicy.decide("Home", s, aps, c, now, cfg)

    @Test fun pinsStrongest5() = assertEquals(Action.Pin(b5.bssid), d(LockState(), listOf(a5, b5, a24), null).action)
    @Test fun pins24WhenAsked() = assertEquals(Action.Pin(a24.bssid), d(LockState(), listOf(a5, b5, a24), null, cfg = slow).action)
    @Test fun never24For5() = assertEquals(Action.Release, d(LockState(), listOf(a24), null).action)

    @Test fun keepLockHoldsWhenNoBand() {
        val r = d(LockState(), listOf(a24), null, cfg = keep)
        assertEquals(Action.Hold, r.action)
        assertTrue(r.state.holding)
        assertEquals(Action.None, d(r.state, listOf(a24), null, cfg = keep).action)
    }

    @Test fun keepLockPinsWhenBandBack() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(holding = true), listOf(a5, a24), null, cfg = keep).action)

    @Test fun healthyStays() {
        val s = LockState(pinned = b5.bssid)
        assertEquals(Action.None, d(s, listOf(a5, b5), on(b5)).action)
    }

    @Test fun roamsOnlyWithHysteresis() {
        val s = LockState(pinned = a5.bssid)
        assertEquals(Action.None, d(s, listOf(a5, b5.copy(rssi = -55)), on(a5)).action)
        assertEquals(Action.Pin(b5.bssid), d(s, listOf(a5, b5.copy(rssi = -50)), on(a5)).action)
    }

    @Test fun fallsBackAfterGrace() {
        val s = LockState(pinned = a5.bssid)
        val first = d(s, listOf(a24), null, now = 0)
        assertEquals(Action.None, first.action)
        assertEquals(Action.Release, d(first.state, listOf(a24), null, now = 31_000).action)
    }

    @Test fun keepLockNeverReleases() {
        val s = LockState(pinned = a5.bssid, troubleSince = 0)
        val r = d(s, listOf(a24), null, now = 999_000, cfg = keep)
        assertEquals(Action.None, r.action)
        assertEquals(a5.bssid, r.state.pinned)
    }

    @Test fun relockWaitsForCooldownAndMargin() {
        val s = LockState(fallbackSince = 0)
        assertEquals(Action.None, d(s, listOf(a5), null, now = 30_000).action)
        assertEquals(Action.None, d(s, listOf(a5.copy(rssi = -78)), null, now = 90_000).action)
        assertEquals(Action.Pin(a5.bssid), d(s, listOf(a5), null, now = 90_000).action)
    }

    @Test fun otherNetworkLeftAlone() {
        val s = LockState(pinned = a5.bssid, troubleSince = 0)
        val cafe = Connection("Cafe", "cc:00:00:00:00:01", 2437, -50, true)
        val r = d(s, emptyList(), cafe, now = 999_000)
        assertEquals(Action.None, r.action)
        assertEquals(null, r.state.troubleSince)
    }

    @Test fun stuckOnOtherAp() {
        val s = LockState(pinned = b5.bssid)
        val r = d(s, listOf(b5, a24), on(a24))
        assertEquals(Action.None, r.action)
        assertTrue(r.state.stuck)
    }

    @Test fun noInternetFallsBack() {
        val s = LockState(pinned = b5.bssid, troubleSince = 0)
        assertEquals(Action.Release, d(s, listOf(b5), on(b5, ok = false), now = 40_000).action)
    }

    @Test fun status() {
        assertEquals(Status.OFF, statusOf(false, "Home", LockState(), false, null))
        assertEquals(Status.LOCKED, statusOf(true, "Home", LockState(pinned = b5.bssid), false, on(b5)))
        assertEquals(Status.WRONG_PASSWORD, statusOf(true, "Home", LockState(pinned = b5.bssid), true, on(b5)))
        assertEquals(Status.WAITING, statusOf(true, "Home", LockState(holding = true), false, null))
        assertEquals(Status.FALLBACK, statusOf(true, "Home", LockState(fallbackSince = 1), false, on(a24)))
        assertEquals(Status.SWITCHING, statusOf(true, "Home", LockState(pinned = b5.bssid), false, on(a24)))
        assertEquals(Status.AWAY, statusOf(true, "Home", LockState(pinned = b5.bssid), false, on(a24).copy(ssid = "Cafe")))
    }

    private val s6 = AccessPoint("Home", "aa:00:00:00:00:06", 5975, -68, Security.WPA3)
    private val six = PolicyConfig(target = Target.G6)
    private val sixKeep = PolicyConfig(target = Target.G6, fallback = Fallback.KEEP_LOCK)

    @Test fun g6PinsOnly6EvenWhen5Stronger() = assertEquals(Action.Pin(s6.bssid), d(LockState(), listOf(s6, b5, a24), null, cfg = six).action)
    @Test fun g6NeverPins5WhenNo6() {
        assertEquals(Action.Release, d(LockState(), listOf(b5, a24, s6.copy(rssi = -85)), null, cfg = six).action)
        assertEquals(Action.Hold, d(LockState(), listOf(b5, a24, s6.copy(rssi = -85)), null, cfg = sixKeep).action)
    }
    @Test fun g6Never24() = assertEquals(Action.Release, d(LockState(), listOf(a24), null, cfg = six).action)
    @Test fun g6StaysOn6() = assertEquals(Action.None, d(LockState(pinned = s6.bssid), listOf(s6, b5), on(s6), cfg = six).action)
    @Test fun g6WeakWaitsGraceThenFallsBack() {
        val weak = s6.copy(rssi = -84)
        val first = d(LockState(pinned = s6.bssid), listOf(weak, b5), on(weak), now = 0, cfg = six)
        assertEquals(Action.None, first.action)
        assertEquals(Action.Release, d(first.state, listOf(weak, b5), on(weak), now = 31_000, cfg = six).action)
        assertEquals(Action.None, d(first.state, listOf(weak, b5), on(weak), now = 999_000, cfg = sixKeep).action)
    }
    @Test fun g6PartialScanOmitting6StaysOnHealthy6() {
        // Sparse 6 GHz scan omits s6 while phone is still on healthy 6 GHz (-62 dBm) and 5 GHz is -45 dBm.
        assertEquals(Action.None, d(LockState(pinned = s6.bssid), listOf(b5.copy(rssi = -45), a24), on(s6, -62), cfg = six).action)
    }
    @Test fun g6LeavesOld5Pin() =
        assertEquals(Action.Pin(s6.bssid), d(LockState(pinned = b5.bssid), listOf(s6, b5), on(b5), cfg = six).action)
    @Test fun g6RelocksAfterFallbackCooldownAndMargin() {
        val s = LockState(fallbackSince = 0)
        assertEquals(Action.None, d(s, listOf(s6.copy(rssi = -77), b5), on(b5), now = 90_000, cfg = six).action)
        assertEquals(Action.Pin(s6.bssid), d(s, listOf(s6, b5), on(b5), now = 90_000, cfg = six).action)
    }

    // Issue #4: 5G must never pick or keep a 6 GHz access point.
    @Test fun g5Skips6EvenWhenStronger() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(), listOf(s6.copy(rssi = -40), a5), null).action)
    @Test fun g5LeavesOld6Pin() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(pinned = s6.bssid), listOf(s6.copy(rssi = -40), a5), on(s6, -40)).action)
    @Test fun g5Old6PinNo5Falls() {
        assertEquals(Action.Release, d(LockState(pinned = s6.bssid), listOf(s6), on(s6)).action)
        assertEquals(Action.Hold, d(LockState(pinned = s6.bssid), listOf(s6), on(s6), cfg = keep).action)
    }
    @Test fun g5Only6NearbyFallsBack() = assertEquals(Action.Release, d(LockState(), listOf(s6, a24), null).action)

    @Test fun wpa3For6() {
        assertEquals(Security.WPA3, securityFor(Security.WPA2_WPA3, 5975))
        assertEquals(Security.WPA2_WPA3, securityFor(Security.WPA2_WPA3, 5180))
        assertEquals(Security.WPA2, securityFor(Security.WPA2, 5975))
        assertEquals(Security.WPA2_WPA3, securityFor(Security.WPA2_WPA3, null))
    }

    private val smart6 = PolicyConfig(target = Target.AUTO)

    @Test fun smartTiers() {
        // 6 GHz first while usable, even if 5 GHz is stronger.
        assertEquals(Action.Pin(s6.bssid), d(LockState(), listOf(s6, b5, a24), null, cfg = smart6).action)
        // 6 GHz too weak: 5 GHz before 2.4 GHz.
        assertEquals(Action.Pin(b5.bssid), d(LockState(), listOf(s6.copy(rssi = -80), b5, a24), null, cfg = smart6).action)
        // On 6 GHz, it fades: step down to 5 GHz, not 2.4 GHz.
        assertEquals(Action.Pin(b5.bssid), d(LockState(pinned = s6.bssid), listOf(s6.copy(rssi = -80), b5, a24), on(s6, -80), cfg = smart6).action)
        // On 5 GHz, 6 GHz comes back clearly: step up.
        assertEquals(Action.Pin(s6.bssid), d(LockState(pinned = b5.bssid), listOf(s6.copy(rssi = -60), b5), on(b5), cfg = smart6).action)
    }

    @Test fun smartPerBandThresholds() {
        // Weak 5 GHz (-72) is left for 2.4 GHz sooner than before (issue #6).
        assertEquals(Action.Pin(a24.bssid), d(LockState(pinned = b5.bssid), listOf(b5.copy(rssi = -72), a24), on(b5, -72), cfg = smart6).action)
        // 5 GHz at -68 is still fine: stays.
        assertEquals(Action.None, d(LockState(pinned = b5.bssid), listOf(b5.copy(rssi = -68), a24), on(b5, -68), cfg = smart6).action)
        // 6 GHz at -70 is good enough to climb back from 5 GHz.
        assertEquals(Action.Pin(s6.bssid), d(LockState(pinned = b5.bssid), listOf(s6.copy(rssi = -70), b5), on(b5), cfg = smart6).action)
        // ...but not at -75: stays on 5 GHz.
        assertEquals(Action.None, d(LockState(pinned = b5.bssid), listOf(s6.copy(rssi = -75), b5), on(b5), cfg = smart6).action)
    }
}
