package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Smart band, router pinning, channel crowding, connection check, backup. */
class FeaturesTest {
    private val a5 = AccessPoint("Home", "aa:00:00:00:00:05", 5180, -60, Security.WPA2)
    private val b5 = AccessPoint("Home", "bb:00:00:00:00:05", 5200, -50, Security.WPA2)
    private val a24 = AccessPoint("Home", "aa:00:00:00:00:24", 2437, -40, Security.WPA2)
    private fun on(ap: AccessPoint, rssi: Int = ap.rssi) = Connection(ap.ssid, ap.bssid, ap.freqMhz, rssi, true)
    private val smart = PolicyConfig(target = Target.AUTO)
    private fun d(s: LockState, aps: List<AccessPoint>, c: Connection?, cfg: PolicyConfig) =
        LockPolicy.decide("Home", s, aps, c, 100_000, cfg)

    @Test fun smartPrefers5WhenUsable() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(), listOf(a5, a24), null, smart).action)

    @Test fun smartTakes24WhenFar() =
        assertEquals(Action.Pin(a24.bssid), d(LockState(), listOf(a5.copy(rssi = -80), a24), null, smart).action)

    @Test fun smartDropsTo24WhenWeak() {
        val weak = a5.copy(rssi = -78)
        assertEquals(Action.Pin(a24.bssid), d(LockState(pinned = a5.bssid), listOf(weak, a24), on(weak), smart).action)
    }

    @Test fun smartKeepsWeak5WithNoBetter24() {
        val weak = a5.copy(rssi = -78)
        assertEquals(Action.None, d(LockState(pinned = a5.bssid), listOf(weak, a24.copy(rssi = -85)), on(weak), smart).action)
    }

    @Test fun pinnedApWinsOverStronger() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(), listOf(a5, b5), null, PolicyConfig(onlyBssid = a5.bssid)).action)

    @Test fun pinnedApLeavesOtherAp() =
        assertEquals(Action.Pin(a5.bssid), d(LockState(pinned = b5.bssid), listOf(a5, b5), on(b5), PolicyConfig(onlyBssid = a5.bssid)).action)

    @Test fun crowded24Overlaps() {
        val aps = listOf(2412, 2437, 2437, 2442).mapIndexed { i, f -> a24.copy(bssid = "0$i", freqMhz = f, rssi = -60) }
        val load = channelLoad(aps, Band.GHZ_2_4)
        assertEquals(listOf(1, 6, 7, 11), load.keys.toList())
        assertEquals(3, load[6])
        assertEquals(1, quietestChannel(load, Band.GHZ_2_4, 6)) // 7 overlaps 11, so 1 is quieter or tied
    }

    @Test fun noTipWhenAlreadyQuietest() {
        val aps = listOf(a24.copy(freqMhz = 2412), a24.copy(bssid = "x", freqMhz = 2412))
        val load = channelLoad(aps, Band.GHZ_2_4)
        assertNull(quietestChannel(load, Band.GHZ_2_4, 11))
    }

    @Test fun verdicts() {
        assertEquals(Verdict.OK, verdict(Health(5, 50, 20)))
        assertEquals(Verdict.SLOW_ROUTER, verdict(Health(300, 600, 20)))
        assertEquals(Verdict.SLOW_INTERNET, verdict(Health(5, null, 20)))
        assertEquals(Verdict.SLOW_DNS, verdict(Health(5, 50, 900)))
    }

    @Test fun backupRoundTrip() {
        val b = Backup(Fallback.KEEP_LOCK, listOf(
            BackupNetwork(LockedNetwork("Home", Security.WPA2, Target.AUTO, ap = "aa:bb"), "pa\"ss"),
            BackupNetwork(LockedNetwork("Cafe", Security.OPEN, Target.G24), null),
        ))
        val r = parseBackup(backupJson(b))!!
        assertEquals(b.fallback, r.fallback)
        assertEquals(b.networks.map { it.net.ssid to it.password }, r.networks.map { it.net.ssid to it.password })
        assertEquals(listOf(Target.AUTO, Target.G24), r.networks.map { it.net.target })
        assertEquals("aa:bb", r.networks[0].net.ap)
        assertNull(parseBackup("{\"hello\":1}"))
        assertNull(parseBackup("not json"))
    }

    // Wi-Fi 7 (#4): Android reports one link (here 6 GHz) of a 5 + 6 GHz multi-link connection.
    private val a6 = AccessPoint("Home", "aa:00:00:00:00:06", 5975, -45, Security.WPA3)
    private val mlo = listOf(Link(Band.GHZ_5, -55), Link(Band.GHZ_6, -45))
    private val g5 = PolicyConfig()

    @Test fun mloWithBandLinkIsLocked() {
        val c = on(a6).copy(links = mlo)
        val r = d(LockState(pinned = a5.bssid), listOf(a5, a6), c, g5)
        assertEquals(Action.None, r.action)
        assertEquals(false, r.state.stuck)
        assertEquals(Status.LOCKED, statusOf(true, "Home", r.state, false, c, Target.G5))
    }

    @Test fun mloReportingPinnedBssidOn6IsNotRepinned() =
        assertEquals(Action.None, d(LockState(pinned = a5.bssid), listOf(a5, a6), on(a5).copy(freqMhz = 5975, links = mlo), g5).action)

    @Test fun mloWithoutBandLinkIsStuck() {
        val c = on(a6).copy(links = listOf(Link(Band.GHZ_6, -45), Link(Band.GHZ_2_4, -40)))
        val r = d(LockState(pinned = a5.bssid), listOf(a5, a6), c, g5)
        assertEquals(true, r.state.stuck)
        assertEquals(Status.SWITCHING, statusOf(true, "Home", r.state, false, c, Target.G5))
    }

    @Test fun mloIdleInvalidRssiStaysLocked() {
        // Wi-Fi 7 EMLSR/power-save: 5 GHz link is IDLE with INVALID_RSSI (-127) while 6 GHz is ACTIVE (-45).
        val c = on(a6).copy(links = listOf(Link(Band.GHZ_5, -127, a5.bssid), Link(Band.GHZ_6, -45, a6.bssid)))
        val r = d(LockState(pinned = a5.bssid), listOf(a5, a6), c, g5)
        assertEquals(Action.None, r.action)
        assertEquals(false, r.state.stuck)
        assertEquals(null, r.state.troubleSince)
        assertEquals(Status.LOCKED, statusOf(true, "Home", r.state, false, c, Target.G5))
    }

    @Test fun mloPartialScanMissingPinnedApStaysLocked() {
        // Sparse 6 GHz scan omits a6 while MLO still reports an associated 6 GHz link.
        val c = on(a5).copy(links = listOf(Link(Band.GHZ_5, -45, a5.bssid), Link(Band.GHZ_6, -50, a6.bssid)))
        val r = d(LockState(pinned = a6.bssid), listOf(a5), c, PolicyConfig(target = Target.G6))
        assertEquals(Action.None, r.action)
        assertEquals(false, r.state.stuck)
        assertEquals(Status.LOCKED, statusOf(true, "Home", r.state, false, c, Target.G6))
    }

    @Test fun smartPartialScanDoesNotDowngradeHealthy5() {
        // Smart locked on 5 GHz (-62 dBm): partial scan only sees 2.4 GHz (-40 dBm). Must not downgrade via hysteresis.
        val r = d(LockState(pinned = a5.bssid), listOf(a24), on(a5, -62), smart)
        assertEquals(Action.None, r.action)
    }

    @Test fun mloOnlyBssidMatchesSpecificLink() {
        val c = on(a6).copy(links = listOf(Link(Band.GHZ_5, -55, a5.bssid), Link(Band.GHZ_6, -45, a6.bssid)))
        val ok = d(LockState(pinned = a5.bssid), listOf(a5, b5, a6), c, PolicyConfig(onlyBssid = a5.bssid))
        assertEquals(Action.None, ok.action)
        assertEquals(false, ok.state.stuck)

        val other = d(LockState(pinned = b5.bssid), listOf(a5, b5, a6), c.copy(links = listOf(Link(Band.GHZ_5, -55, a5.bssid), Link(Band.GHZ_6, -45, a6.bssid))), PolicyConfig(onlyBssid = b5.bssid))
        assertEquals(true, other.state.stuck)
    }
}
