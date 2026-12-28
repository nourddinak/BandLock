package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The user's own Smart limits (issue #8), the switch log (issue #9) and the Smart fixes from issue #6. */
class LimitsTest {
    private val a6 = AccessPoint("Home", "aa:00:00:00:00:06", 5975, -60, Security.WPA3)
    private val a5 = AccessPoint("Home", "aa:00:00:00:00:05", 5180, -60, Security.WPA2)
    private val a24 = AccessPoint("Home", "aa:00:00:00:00:24", 2437, -50, Security.WPA2)
    private val mine = PolicyConfig(target = Target.AUTO, limits = Limits(min6 = -75, min5 = -65, max5 = -50, max24 = -45))
    private val auto = PolicyConfig(target = Target.AUTO)
    private fun on(ap: AccessPoint) = Connection(ap.ssid, ap.bssid, ap.freqMhz, ap.rssi, true)
    private fun pinned(ap: AccessPoint, trouble: Long? = null) = LockState(pinned = ap.bssid, freq = ap.freqMhz, troubleSince = trouble)
    private fun d(s: LockState, aps: List<AccessPoint>, c: Connection?, cfg: PolicyConfig = mine, now: Long = 100_000) =
        LockPolicy.decide("Home", s, aps, c, now, cfg)
    private fun AccessPoint.at(rssi: Int) = copy(rssi = rssi)

    @Test fun leavesBelowMin() {
        val r = d(pinned(a5), listOf(a5.at(-66), a24), on(a5.at(-66)))
        assertEquals(Action.Pin(a24.bssid), r.action)
        assertEquals(Why.WEAK, r.why)
        assertEquals(Action.None, d(pinned(a5), listOf(a5.at(-65), a24), on(a5.at(-65))).action)
        // The user's number decides, even if the lower band isn't stronger.
        assertEquals(Action.Pin(a24.bssid), d(pinned(a5), listOf(a5.at(-66), a24.at(-70)), on(a5.at(-66))).action)
        assertEquals(Action.Pin(a5.bssid), d(pinned(a6), listOf(a6.at(-76), a5, a24), on(a6.at(-76))).action)
    }

    @Test fun goesUpOnlyAboveMax() {
        // 5 GHz is fine, but 2.4 GHz hasn't reached the max yet.
        assertEquals(Action.None, d(pinned(a24), listOf(a24.at(-46), a5.at(-30)), on(a24.at(-46))).action)
        val r = d(pinned(a24), listOf(a24.at(-45), a5), on(a24.at(-45)))
        assertEquals(Action.Pin(a5.bssid), r.action)
        assertEquals(Why.BETTER_BAND, r.why)
        assertEquals(Action.Pin(a6.bssid), d(pinned(a5), listOf(a5.at(-50), a6), on(a5.at(-50))).action)
    }

    @Test fun neverGoesUpToABandItWouldLeaveAgain() {
        assertEquals(Action.None, d(pinned(a24), listOf(a24.at(-40), a5.at(-62)), on(a24.at(-40))).action)
        assertEquals(Action.Pin(a5.bssid), d(pinned(a24), listOf(a24.at(-40), a5.at(-60)), on(a24.at(-40))).action)
    }

    @Test fun settlesAtEverySignal() {
        // Whatever the signals, following the decisions must end on one access point, never go round.
        val steps = -80..-40 step 4
        for (cfg in listOf(mine, mine.copy(limits = Limits()), auto)) for (r6 in steps) for (r5 in steps) for (r24 in steps) {
            val aps = listOf(a6.at(r6), a5.at(r5), a24.at(r24))
            for (start in aps) {
                var ap = start
                var moves = 0
                while (true) {
                    val a = d(pinned(ap), aps, on(ap), cfg).action as? Action.Pin ?: break
                    ap = aps.first { it.bssid == a.bssid }
                    assertTrue("loops at $r6 $r5 $r24 from ${start.band} (${cfg.limits})", ++moves < 4)
                }
            }
        }
    }

    @Test fun limitsOnlyTouchSmart() {
        val g5 = mine.copy(target = Target.G5)
        assertEquals(Action.None, d(pinned(a5), listOf(a5.at(-75), a24), on(a5.at(-75)), g5).action)
    }

    @Test fun badLimitsAreRepaired() {
        val l = Limits(min6 = -200, min5 = -30, max5 = -90, max24 = 5).valid()
        assertEquals(Limits(-80, -45, -40, -40), l)
        assertEquals(l, parseLimits(limitsJson(l)))
        assertEquals(Limits(), Limits().valid())
    }

    // Issue #6: one scan without the 5 GHz access point sent the phone to 2.4 GHz at once.
    @Test fun missedScanWaitsBeforeGoingDown() {
        val first = d(pinned(a5), listOf(a24), null, auto)
        assertEquals(Action.None, first.action)
        assertEquals(Action.None, d(first.state, listOf(a24), null, auto, now = 110_000).action)
        assertEquals(Action.None, d(first.state, listOf(a5, a24), on(a5), auto, now = 110_000).action)
        val late = d(first.state, listOf(a24), null, auto, now = 115_000)
        assertEquals(Action.Pin(a24.bssid), late.action)
        assertEquals(Why.LOST, late.why)
    }

    // Issue #6: on Wi-Fi 7 the strong 2.4 GHz link hid a weak 5 GHz one.
    @Test fun mloUsesThePinnedBandsSignal() {
        val c = on(a5.at(-78)).copy(links = listOf(Link(Band.GHZ_5, -78), Link(Band.GHZ_2_4, -50)))
        assertEquals(Action.Pin(a24.bssid), d(pinned(a5), listOf(a5.at(-78), a24), c, auto).action)
        assertEquals(Action.Pin(a24.bssid), d(pinned(a5), listOf(a5.at(-78), a24), c).action)
    }

    @Test fun mloLogsThePinnedBand() {
        val c = on(a6).copy(links = listOf(Link(Band.GHZ_6, -60), Link(Band.GHZ_5, -55)))
        assertEquals(Link(Band.GHZ_5, -55), activeLink(c, 5180))
        assertEquals(Link(Band.GHZ_6, -60), activeLink(c, null))
        assertEquals(Link(Band.GHZ_2_4, -50), activeLink(on(a24), 5180))
    }

    @Test fun logRoundTripAndCsv() {
        val l = listOf(
            BandSwitch(0, "My \"Home\", 2", Band.GHZ_5, Band.GHZ_2_4, -72, -58, Why.WEAK),
            BandSwitch(1, "Home", Band.GHZ_2_4, Band.GHZ_5, -50, -60, null),
        )
        assertEquals(l, parseSwitches(switchesJson(l)))
        assertEquals(emptyList<BandSwitch>(), parseSwitches("broken"))
        val csv = switchesCsv(l).lines()
        assertEquals("time,network,from,to,from_dbm,to_dbm,reason", csv[0])
        assertTrue(csv[1].endsWith(",\"My \"\"Home\"\", 2\",5G,2.4G,-72,-58,weak"))
        assertTrue(csv[2].endsWith(",\"Home\",2.4G,5G,-50,-60,android"))
    }

    @Test fun backupKeepsLimits() {
        val b = Backup(Fallback.NEVER_LOSE, emptyList(), Limits(min5 = -66))
        assertEquals(b.limits, parseBackup(backupJson(b))!!.limits)
        assertNull(parseBackup(backupJson(b.copy(limits = null)))!!.limits)
    }
}
