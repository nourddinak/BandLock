package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HintTest {
    private val pin = "aa:00:00:00:00:01"
    private val net = LockedNetwork("Home", Security.WPA2, Target.G5, LockState(pinned = pin))
    private fun conn(bssid: String, ssid: String = "Home") = Connection(ssid, bssid, 5180, -50, true)
    private fun h(n: LockedNetwork? = net, c: Connection? = null, pending: Boolean = false, rejected: Boolean = false,
                  shizuku: Boolean = false, waited: Long = 60_000, on: Boolean = true) =
        hint(n, on, c, pending, rejected, shizuku, waited)

    @Test fun connected() = assertEquals(Hint.CONNECTED, h(c = conn(pin)))
    @Test fun wrongPasswordFirst() = assertEquals(Hint.WRONG_PASSWORD, h(net.copy(authFailed = true), conn(pin)))
    @Test fun lockOff() = assertEquals(Hint.LOCK_OFF, h(on = false))
    @Test fun pending() = assertEquals(Hint.ALLOW_SUGGESTION, h(pending = true))
    @Test fun rejected() = assertEquals(Hint.SUGGESTION_BLOCKED, h(rejected = true))
    @Test fun waitsFirst() = assertEquals(Hint.WAITING, h(c = conn("bb"), waited = 5_000))
    @Test fun savedCopy() = assertEquals(Hint.FORGET_SAVED_COPY, h(c = conn("bb").copy(viaBandLock = false)))
    @Test fun viaBandLockWrongBssidTapsNotForget() = assertEquals(Hint.TAP_NETWORK, h(c = conn("bb").copy(viaBandLock = true)))
    @Test fun mloCoveringTargetIsConnected() {
        val mloConn = Connection("Home", "aa:00:00:00:00:06", 5975, -45, true, viaBandLock = true,
            links = listOf(Link(Band.GHZ_5, -55, pin), Link(Band.GHZ_6, -45, "aa:00:00:00:00:06")))
        assertEquals(Hint.CONNECTED, h(c = mloConn))
    }
    @Test fun otherNetwork() = assertEquals(Hint.TAP_NETWORK, h(c = conn("cc", "Cafe")))
    @Test fun none() = assertEquals(Hint.TAP_NETWORK, h(c = null))
    @Test fun shizukuSwitches() = assertEquals(Hint.SWITCHING, h(c = conn("bb"), shizuku = true, waited = 10_000))
    @Test fun holding() = assertEquals(Hint.NO_BAND_NEARBY, h(net.copy(state = LockState(holding = true))))
    @Test fun fallback() = assertEquals(Hint.NO_BAND_NEARBY, h(net.copy(state = LockState(fallbackSince = 1))))
    @Test fun starting() = assertEquals(Hint.WAITING, h(net.copy(state = LockState())))
}
