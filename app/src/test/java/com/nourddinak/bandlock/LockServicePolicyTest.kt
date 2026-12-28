package com.nourddinak.bandlock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockServicePolicyTest {

    @Test
    fun deniesWithoutLocationPermission() {
        assertFalse(
            canStartLocationFgs(
                sdkInt = 35,
                hasLocation = false,
                hasBackgroundLocation = true,
                isForeground = true,
                fromBackground = false,
                fromBoot = false,
                batteryUnrestricted = true,
            )
        )
    }

    @Test
    fun allowsForegroundWithWhileInUseLocationOnly() {
        assertTrue(
            canStartLocationFgs(
                sdkInt = 35,
                hasLocation = true,
                hasBackgroundLocation = false,
                isForeground = true,
                fromBackground = false,
                fromBoot = false,
                batteryUnrestricted = false,
            )
        )
    }

    @Test
    fun deniesTileOrWidgetWithoutBackgroundLocationOnApi34Plus() {
        assertFalse(
            canStartLocationFgs(
                sdkInt = 34,
                hasLocation = true,
                hasBackgroundLocation = false,
                isForeground = false,
                fromBackground = false,
                fromBoot = false,
                batteryUnrestricted = true,
            )
        )
        assertTrue(
            canStartLocationFgs(
                sdkInt = 33,
                hasLocation = true,
                hasBackgroundLocation = false,
                isForeground = false,
                fromBackground = false,
                fromBoot = false,
                batteryUnrestricted = false,
            )
        )
    }

    @Test
    fun backgroundWorkerRequiresBackgroundLocationAndBatteryExemptionOnApi31Plus() {
        // Android 11 (API 30): allowed with background location even without battery whitelist
        assertTrue(
            canStartLocationFgs(
                sdkInt = 30,
                hasLocation = true,
                hasBackgroundLocation = true,
                isForeground = false,
                fromBackground = true,
                fromBoot = false,
                batteryUnrestricted = false,
            )
        )
        // Android 11 without background location: denied
        assertFalse(
            canStartLocationFgs(
                sdkInt = 30,
                hasLocation = true,
                hasBackgroundLocation = false,
                isForeground = false,
                fromBackground = true,
                fromBoot = false,
                batteryUnrestricted = true,
            )
        )
        // Android 12+ (API 31) without battery exemption: denied
        assertFalse(
            canStartLocationFgs(
                sdkInt = 31,
                hasLocation = true,
                hasBackgroundLocation = true,
                isForeground = false,
                fromBackground = true,
                fromBoot = false,
                batteryUnrestricted = false,
            )
        )
        // Android 12+ (API 31) with battery exemption + background location: allowed
        assertTrue(
            canStartLocationFgs(
                sdkInt = 31,
                hasLocation = true,
                hasBackgroundLocation = true,
                isForeground = false,
                fromBackground = true,
                fromBoot = false,
                batteryUnrestricted = true,
            )
        )
    }

    @Test
    fun bootReceiverRequiresBackgroundLocationNotBatteryExemption() {
        assertTrue(
            canStartLocationFgs(
                sdkInt = 35,
                hasLocation = true,
                hasBackgroundLocation = true,
                isForeground = false,
                fromBackground = true,
                fromBoot = true,
                batteryUnrestricted = false,
            )
        )
        assertFalse(
            canStartLocationFgs(
                sdkInt = 35,
                hasLocation = true,
                hasBackgroundLocation = false,
                isForeground = false,
                fromBackground = true,
                fromBoot = true,
                batteryUnrestricted = true,
            )
        )
    }
}
