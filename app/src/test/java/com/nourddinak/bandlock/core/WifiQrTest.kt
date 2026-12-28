package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiQrTest {
    @Test fun wpa() = assertEquals("WIFI:T:WPA;S:Home;P:secret12;;", wifiQr("Home", Security.WPA2, "secret12"))
    @Test fun open() = assertEquals("WIFI:T:nopass;S:Cafe;;", wifiQr("Cafe", Security.OPEN, null))
    @Test fun escapes() = assertEquals("""WIFI:T:WPA;S:a\;b;P:p\:w\\x\";;""", wifiQr("a;b", Security.WPA3, """p:w\x""""))
}
