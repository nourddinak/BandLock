package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test fun bands() {
        assertEquals(Band.GHZ_2_4, bandOf(2437)); assertEquals(Band.GHZ_5, bandOf(5180)); assertEquals(Band.GHZ_6, bandOf(5955))
        assertEquals(6, channelOf(2437)); assertEquals(36, channelOf(5180)); assertEquals(14, channelOf(2484))
        assertTrue(Target.G5.matches(5180)); assertFalse(Target.G5.matches(2412)); assertTrue(Target.G24.matches(2412))
        // 5G is 5 GHz only (issue #4); 6G is 6 GHz only; 2.4G is 2.4 GHz only.
        assertFalse(Target.G5.matches(5955)); assertFalse(Target.G24.matches(5955))
        assertTrue(Target.G6.matches(5955)); assertFalse(Target.G6.matches(5180)); assertFalse(Target.G6.matches(2412))
        assertEquals("6G", bandOf(5955).short); assertEquals("5G", bandOf(5180).short); assertEquals("2.4G", bandOf(2437).short)
    }

    @Test fun onlyBandOfNetwork() {
        // 5 and 6 GHz, no 2.4: not "5G only" (issue #4).
        assertNull(onlyBand(has24 = false, has5 = true, has6 = true))
        assertEquals(Target.G5, onlyBand(has24 = false, has5 = true, has6 = false))
        assertEquals(Target.G24, onlyBand(has24 = true, has5 = false, has6 = false))
        assertEquals(Target.G6, onlyBand(has24 = false, has5 = false, has6 = true))
        assertNull(onlyBand(has24 = true, has5 = true, has6 = false))
        assertNull(onlyBand(has24 = false, has5 = false, has6 = false))
        val net = groupScan(listOf(
            AccessPoint("H", "1", 5180, -41, Security.WPA2_WPA3), AccessPoint("H", "2", 5975, -44, Security.WPA3),
        )).single()
        assertTrue(net.has(Target.G5)); assertTrue(net.has(Target.G6)); assertFalse(net.has(Target.G24))
        assertEquals("1", net.best(Target.G5)!!.bssid); assertEquals("2", net.best(Target.G6)!!.bssid)
    }

    @Test fun security() {
        assertEquals(Security.WPA2, securityOf("[WPA2-PSK-CCMP][ESS]"))
        assertEquals(Security.WPA2_WPA3, securityOf("[RSN-PSK+SAE-CCMP][ESS]"))
        assertEquals(Security.WPA3, securityOf("[RSN-SAE-CCMP][ESS]"))
        assertEquals(Security.UNSUPPORTED, securityOf("[WPA2-EAP-CCMP]"))
        assertEquals(Security.OWE, securityOf("[RSN-OWE-CCMP]"))
        assertEquals(Security.OPEN, securityOf("[ESS]"))
    }

    @Test fun grouping() {
        val g = groupScan(listOf(
            AccessPoint("A", "1", 2437, -70, Security.WPA2), AccessPoint("B", "2", 5180, -40, Security.WPA2),
            AccessPoint("A", "3", 5180, -60, Security.WPA2),
        ))
        assertEquals(listOf("B", "A"), g.map { it.ssid })
        assertTrue(g[1].has(Target.G5) && g[1].has(Target.G24))
        assertEquals("3", g[1].best(Target.G5)?.bssid)
    }

    @Test fun mixedSecurityPerAp() {
        // Strongest AP is 6 GHz WPA3, 5 GHz AP is WPA2: SSID summary stays WPA2_WPA3 and per-AP lookup picks exact security.
        val net = groupScan(listOf(
            AccessPoint("Home", "a6", 5975, -40, Security.WPA3),
            AccessPoint("Home", "a5", 5180, -48, Security.WPA2),
        )).single()
        assertEquals(Security.WPA2_WPA3, net.security)
        assertEquals(Security.WPA2, securityFor(net.security, Security.WPA2, 5180))
        assertEquals(Security.WPA3, securityFor(net.security, Security.WPA3, 5975))
        assertEquals(Security.WPA3, securityFor(Security.WPA2, Security.WPA3, 5180))
    }

    @Test fun signalBars() = assertEquals(listOf(4, 3, 2, 1, 0), listOf(-50, -60, -70, -80, -90).map(::bars))

    @Test fun versions() {
        assertTrue(isNewer("2.0.0", "1.1.0")); assertTrue(isNewer("v2.10", "2.9.9"))
        assertFalse(isNewer("2.0.0", "2.0.0")); assertFalse(isNewer("2.0.0-beta", "2.0.0"))
    }

    @Test fun notes() = assertEquals(
        "BandLock 2.0\nKeep fast Wi-Fi\n•  Lock to 2.4 GHz\nSee the README",
        plainNotes("# BandLock 2.0\n\nKeep **fast** Wi-Fi\n- Lock to `2.4 GHz`\nSee the [README](https://x.y)"),
    )

    @Test fun passwords() {
        assertTrue(validPassword(Security.OPEN, ""))
        assertFalse(validPassword(Security.WPA2, "short"))
        assertTrue(validPassword(Security.WPA2, "longenough"))
        assertFalse(validPassword(Security.WPA2, "z".repeat(64)))
        assertTrue(validPassword(Security.WPA2, "a".repeat(64)))
    }

    // Fix it
    private val net = LockedNetwork("Home", Security.WPA2, Target.G5, LockState(pinned = "aa:00:00:00:00:05"))

    @Test fun allGood() = assertEquals(emptyList<Issue>(), issues(Facts()))

    @Test fun issueOrder() = assertEquals(
        listOf(Issue.WIFI_OFF, Issue.NO_LOCATION, Issue.LOCATION_OFF, Issue.WRONG_PASSWORD, Issue.LOCK_STOPPED, Issue.NO_NOTIFICATIONS),
        issues(Facts(wifiOn = false, fineLocation = false, locationOn = false, notifications = false,
            lockOn = true, serviceRunning = false, networks = listOf(net.copy(authFailed = true)), backgroundLocation = false)),
    )

    @Test fun shizukuStoppedOnlyIfWanted() {
        assertEquals(listOf(Issue.SHIZUKU_STOPPED), issues(Facts(wantsShizuku = true, shizukuReady = false)))
        assertEquals(emptyList<Issue>(), issues(Facts(wantsShizuku = false, shizukuReady = false)))
    }

    @Test fun suggestionsBlockedNeedsNetworks() {
        assertEquals(emptyList<Issue>(), issues(Facts(suggestionsApproved = false)))
        assertEquals(listOf(Issue.SUGGESTIONS_BLOCKED), issues(Facts(suggestionsApproved = false, networks = listOf(net))))
    }

    // Saved copy in the way
    private val ap5 = AccessPoint("Home", "aa:00:00:00:00:05", 5180, -60, Security.WPA2)
    private fun saved(ssid: String, bssid: String) = Connection(ssid, bssid, 2437, -50, true, viaBandLock = false)

    @Test fun otherSavedBlocks() = assertEquals("Cafe", savedCopyInTheWay(true, listOf(net), saved("Cafe", "c1"), listOf(ap5)))
    @Test fun otherSavedFineWhenAway() = assertNull(savedCopyInTheWay(true, listOf(net), saved("Cafe", "c1"), emptyList()))
    @Test fun ownCopyOnWrongAp() = assertEquals("Home", savedCopyInTheWay(true, listOf(net), saved("Home", "x"), listOf(ap5)))
    @Test fun ownCopyOnPinFine() = assertNull(savedCopyInTheWay(true, listOf(net), saved("Home", ap5.bssid), listOf(ap5)))
    @Test fun ownCopyMloOnTargetFine() {
        val c = saved("Home", "aa:00:00:00:00:06").copy(freqMhz = 5975, links = listOf(Link(Band.GHZ_5, -55), Link(Band.GHZ_6, -45)))
        assertNull(savedCopyInTheWay(true, listOf(net), c, listOf(ap5)))
    }
    @Test fun phoneMacEntryIsOurs() =
        assertNull(savedCopyInTheWay(true, listOf(net.copy(shizukuSaved = true)), saved("Home", "x"), listOf(ap5), phoneMac = true))
    @Test fun viaBandLockFine() = assertNull(savedCopyInTheWay(true, listOf(net), saved("Cafe", "c").copy(viaBandLock = true), listOf(ap5)))
    @Test fun unknownSourceQuiet() = assertNull(savedCopyInTheWay(true, listOf(net), saved("Cafe", "c").copy(viaBandLock = null), listOf(ap5)))
    @Test fun lockOffQuiet() = assertNull(savedCopyInTheWay(false, listOf(net), saved("Cafe", "c"), listOf(ap5)))
}
