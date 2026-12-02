package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPolicyTest {
    private val ssid = "Home"
    private fun ap(bssid: String, freq: Int, rssi: Int) = AccessPoint(ssid, bssid, freq, rssi, Security.WPA2)
    private fun conn(bssid: String, freq: Int, rssi: Int, validated: Boolean = true, name: String = ssid) =
        Connection(name, bssid, freq, rssi, validated)

    private val router5 = ap("aa:00:00:00:00:01", 5180, -60)
    private val repeater5 = ap("aa:00:00:00:00:02", 5745, -70)
    private val repeater24 = ap("aa:00:00:00:00:03", 2437, -40)

    @Test fun bandsAndChannels() {
        assertEquals(Band.GHZ_2_4, bandOf(2437)); assertEquals(6, channelOf(2437))
        assertEquals(14, channelOf(2484))
        assertEquals(Band.GHZ_5, bandOf(5180)); assertEquals(36, channelOf(5180))
        assertEquals(Band.GHZ_6, bandOf(5955)); assertEquals(1, channelOf(5955))
        assertEquals(2, channelOf(5935))
    }

    @Test fun security() {
        assertEquals(Security.WPA2, securityOf("[WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]"))
        assertEquals(Security.WPA3, securityOf("[RSN-SAE-CCMP][ESS]"))
        assertEquals(Security.WPA2_WPA3, securityOf("[RSN-PSK+SAE-CCMP][ESS]"))
        assertEquals(Security.OWE, securityOf("[RSN-OWE-CCMP][ESS]"))
        assertEquals(Security.OPEN, securityOf("[ESS]"))
        assertEquals(Security.UNSUPPORTED, securityOf("[RSN-EAP-CCMP][ESS]"))
    }

    @Test fun bestNeverPicks24EvenIfStrongest() {
        assertEquals(router5, LockPolicy.best(listOf(repeater24, router5, repeater5), -80))
        assertNull(LockPolicy.best(listOf(repeater24), -80))
    }

    @Test fun freshLockPinsStrongest5() {
        val d = LockPolicy.decide(ssid, LockState(), listOf(repeater24, repeater5, router5), null, 0)
        assertEquals(Action.Pin(router5.bssid), d.action)
    }

    @Test fun freshLockWithout5FallsBackAtOnce() {
        val d = LockPolicy.decide(ssid, LockState(), listOf(repeater24), null, 0)
        assertEquals(Action.Release, d.action)
        assertEquals(0L, d.state.fallbackSince)
    }

    @Test fun hysteresisNoRoamUnder8dB() {
        val s = LockState(pinned = repeater5.bssid)
        val better = router5.copy(rssi = -63) // 7 dB better
        val d = LockPolicy.decide(ssid, s, listOf(repeater5, better), conn(repeater5.bssid, 5745, -70), 0)
        assertEquals(Action.None, d.action)
    }

    @Test fun roamsWhen8dBBetter() {
        val s = LockState(pinned = repeater5.bssid)
        val better = router5.copy(rssi = -62)
        val d = LockPolicy.decide(ssid, s, listOf(repeater5, better), conn(repeater5.bssid, 5745, -70), 0)
        assertEquals(Action.Pin(router5.bssid), d.action)
    }

    @Test fun weakSignalFallsBackOnlyAfterGrace() {
        val s = LockState(pinned = router5.bssid)
        val weak = conn(router5.bssid, 5180, -85)
        val aps = listOf(router5.copy(rssi = -85), repeater24)
        val d1 = LockPolicy.decide(ssid, s, aps, weak, 1_000)
        assertEquals(Action.None, d1.action)
        val d2 = LockPolicy.decide(ssid, d1.state, aps, weak, 20_000)
        assertEquals(Action.None, d2.action)
        val d3 = LockPolicy.decide(ssid, d2.state, aps, weak, 31_000)
        assertEquals(Action.Release, d3.action)
    }

    @Test fun recoveryResetsTroubleTimer() {
        val s = LockState(pinned = router5.bssid, troubleSince = 0)
        val d = LockPolicy.decide(ssid, s, listOf(router5), conn(router5.bssid, 5180, -60), 25_000)
        assertNull(d.state.troubleSince)
    }

    @Test fun noInternetFallsBack() {
        val s = LockState(pinned = router5.bssid, troubleSince = 0)
        val d = LockPolicy.decide(ssid, s, listOf(router5), conn(router5.bssid, 5180, -50, validated = false), 30_000)
        assertEquals(Action.Release, d.action)
    }

    @Test fun pinnedGoneAndNoOther5FallsBack() {
        val s = LockState(pinned = router5.bssid, troubleSince = 0)
        val d = LockPolicy.decide(ssid, s, listOf(repeater24), conn(repeater24.bssid, 2437, -40), 30_000)
        assertEquals(Action.Release, d.action)
    }

    @Test fun pinnedGoneRoamsToOther5() {
        val s = LockState(pinned = router5.bssid)
        val d = LockPolicy.decide(ssid, s, listOf(repeater5, repeater24), null, 0)
        assertEquals(Action.Pin(repeater5.bssid), d.action)
    }

    @Test fun relockAfterCooldownWithMargin() {
        val s = LockState(fallbackSince = 0)
        val aps = listOf(router5, repeater24)
        assertEquals(Action.None, LockPolicy.decide(ssid, s, aps, null, 59_000).action)
        assertEquals(Action.Pin(router5.bssid), LockPolicy.decide(ssid, s, aps, null, 60_000).action)
        // -78 is usable but below the re-lock margin (-80 + 5).
        val edge = listOf(router5.copy(rssi = -78))
        assertEquals(Action.None, LockPolicy.decide(ssid, s, edge, null, 120_000).action)
    }

    @Test fun otherNetworkIsNotTrouble() {
        val s = LockState(pinned = router5.bssid)
        val d = LockPolicy.decide(ssid, s, emptyList(), conn("bb:00:00:00:00:09", 5180, -50, name = "Work"), 100_000)
        assertEquals(Action.None, d.action)
        assertNull(d.state.troubleSince)
    }

    @Test fun savedNetworkWinningIsReportedNotFallback() {
        val s = LockState(pinned = router5.bssid)
        val d = LockPolicy.decide(ssid, s, listOf(router5, repeater24), conn(repeater24.bssid, 2437, -40), 100_000)
        assertEquals(Action.None, d.action)
        assertTrue(d.state.stuck)
    }

    @Test fun neverPins24AnywhereInAScenario() {
        var s = LockState()
        var t = 0L
        val aps = listOf(repeater24, repeater24.copy(bssid = "aa:00:00:00:00:04", rssi = -30))
        repeat(20) {
            val d = LockPolicy.decide(ssid, s, aps, conn(repeater24.bssid, 2437, -40), t)
            assertTrue(d.action !is Action.Pin)
            s = d.state; t += 10_000
        }
    }

    // 2.4 GHz mode (issue #1): same rules, opposite band.
    private val slow = PolicyConfig(target = TargetBand.SLOW)

    @Test fun slowModeBestNeverPicks5EvenIfStrongest() {
        val strong5 = router5.copy(rssi = -30)
        assertEquals(repeater24, LockPolicy.best(listOf(strong5, repeater24), -80, TargetBand.SLOW))
        assertNull(LockPolicy.best(listOf(strong5, repeater5), -80, TargetBand.SLOW))
    }

    @Test fun slowModePins24() {
        val d = LockPolicy.decide(ssid, LockState(), listOf(router5, repeater24), null, 0, slow)
        assertEquals(Action.Pin(repeater24.bssid), d.action)
    }

    @Test fun slowModeWithout24FallsBack() {
        val d = LockPolicy.decide(ssid, LockState(), listOf(router5, repeater5), null, 0, slow)
        assertEquals(Action.Release, d.action)
    }

    @Test fun slowModeStaysOnPinned24() {
        val s = LockState(pinned = repeater24.bssid)
        val d = LockPolicy.decide(ssid, s, listOf(router5, repeater24), conn(repeater24.bssid, 2437, -40), 0, slow)
        assertEquals(Action.None, d.action)
    }
}
