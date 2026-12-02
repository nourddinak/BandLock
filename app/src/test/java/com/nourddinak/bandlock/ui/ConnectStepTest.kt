package com.nourddinak.bandlock.ui

import com.nourddinak.bandlock.core.AccessPoint
import com.nourddinak.bandlock.core.Connection
import com.nourddinak.bandlock.core.TargetBand
import com.nourddinak.bandlock.core.LockState
import com.nourddinak.bandlock.core.Security
import com.nourddinak.bandlock.data.LockedNetwork
import com.nourddinak.bandlock.wifi.SuggestionPinner.Approval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectStepTest {
    private val pin = "aa:00:00:00:00:01"
    private val net = LockedNetwork("Home", Security.WPA2, LockState(pinned = pin))
    private fun conn(bssid: String, ssid: String = "Home") = Connection(ssid, bssid, 2437, -50, true)

    private fun step(n: LockedNetwork = net, c: Connection? = null, a: Approval? = Approval.APPROVED, shizuku: Boolean = false, waited: Long = 60_000) =
        connectStep(n, true, c, a, shizuku, waited)

    @Test fun connectedOnPin() = assertEquals(ConnectStep.Connected("2.4 GHz"), step(c = conn(pin)))
    @Test fun wrongPasswordFirst() = assertEquals(ConnectStep.WrongPassword, step(net.copy(authFailed = true), conn(pin)))
    @Test fun lockOff() = assertEquals(ConnectStep.LockOff, connectStep(net, false, null, null, false, 0))
    @Test fun pendingApproval() = assertEquals(ConnectStep.AllowSuggestion, step(a = Approval.PENDING))
    @Test fun waitsBeforeNagging() = assertEquals(ConnectStep.Waiting, step(c = conn("bb:00:00:00:00:09"), waited = 5_000))
    @Test fun savedCopyInTheWay() = assertEquals(ConnectStep.ForgetSavedCopy, step(c = conn("bb:00:00:00:00:09")))
    @Test fun otherNetwork() = assertEquals(ConnectStep.TapNetwork("Cafe"), step(c = conn("cc:00:00:00:00:01", "Cafe")))
    @Test fun otherNetworkViaApp() = assertEquals(ConnectStep.TapNetwork(null),
        step(c = conn("cc:00:00:00:00:01", "Cafe").copy(viaBandLock = true)))
    @Test fun notConnected() = assertEquals(ConnectStep.TapNetwork(null), step(c = null))

    // savedCopyInTheWay
    private val ap5 = AccessPoint("Home5", "dd:00:00:00:00:01", 5180, -60, Security.WPA2)
    private val net5 = LockedNetwork("Home5", Security.WPA2, LockState(pinned = ap5.bssid), target = TargetBand.FAST)
    private fun own(ssid: String, bssid: String) = Connection(ssid, bssid, 2437, -50, true, viaBandLock = false)

    @Test fun otherSavedNetworkBlocksLockedOne() =
        assertEquals("Home24", savedCopyInTheWay(true, listOf(net5), own("Home24", "ee:00:00:00:00:01"), listOf(ap5)))
    @Test fun otherSavedNetworkFineWhenLockedOneAway() =
        assertNull(savedCopyInTheWay(true, listOf(net5), own("Cafe", "ee:00:00:00:00:01"), emptyList()))
    @Test fun ownCopyOfLockedNetworkOnWrongAp() =
        assertEquals("Home5", savedCopyInTheWay(true, listOf(net5), own("Home5", "dd:00:00:00:00:09"), listOf(ap5)))
    @Test fun ownCopyOnPinnedApIsFine() =
        assertNull(savedCopyInTheWay(true, listOf(net5), own("Home5", ap5.bssid), listOf(ap5)))
    @Test fun deviceMacEntryIsOurs() =
        assertNull(savedCopyInTheWay(true, listOf(net5.copy(shizukuTouched = true)), own("Home5", "dd:00:00:00:00:09"), listOf(ap5), deviceMac = true))
    @Test fun viaBandLockIsFine() =
        assertNull(savedCopyInTheWay(true, listOf(net5), own("Home24", "ee:00:00:00:00:01").copy(viaBandLock = true), listOf(ap5)))
    @Test fun unknownSourceSaysNothing() =
        assertNull(savedCopyInTheWay(true, listOf(net5), own("Home24", "ee:00:00:00:00:01").copy(viaBandLock = null), listOf(ap5)))
    @Test fun shizukuSwitches() = assertEquals(ConnectStep.Switching, step(c = conn("bb:00:00:00:00:09"), shizuku = true))
    @Test fun fallbackIsFine() = assertEquals(
        ConnectStep.NoTargetBandNearby,
        step(net.copy(state = LockState(fallbackSince = 1)), conn("bb:00:00:00:00:09")),
    )
}
