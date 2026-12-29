package com.nourddinak.bandlock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Frequency -> band classification (issue #25): every real channel centre in
 * each band, the edges between bands, and what each lock target accepts.
 */
class BandClassificationTest {

    @Test fun every24GhzChannelIs24Ghz() {
        // Channels 1-13 sit 5 MHz apart from 2412 MHz; channel 14 is 2484 MHz.
        for (channel in 1..13) {
            val freqMhz = 2412 + 5 * (channel - 1)
            assertEquals("channel $channel ($freqMhz MHz)", Band.GHZ_2_4, bandOf(freqMhz))
            assertEquals("channel $channel ($freqMhz MHz)", channel, channelOf(freqMhz))
        }
        assertEquals(Band.GHZ_2_4, bandOf(2484))
        assertEquals(14, channelOf(2484))
    }

    @Test fun every5GhzChannelIs5Ghz() {
        val channels = listOf(
            36, 40, 44, 48, 52, 56, 60, 64,
            100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 140, 144,
            149, 153, 157, 161, 165,
        )
        for (channel in channels) {
            val freqMhz = 5000 + 5 * channel
            assertEquals("channel $channel ($freqMhz MHz)", Band.GHZ_5, bandOf(freqMhz))
            assertEquals("channel $channel ($freqMhz MHz)", channel, channelOf(freqMhz))
        }
    }

    @Test fun every6GhzChannelIs6Ghz() {
        // 20 MHz channels 1, 5, 9, ... 233, centred at 5955 MHz and up.
        // Channel 2 (5935 MHz) is the special case below the first 20 MHz channel.
        assertEquals(Band.GHZ_6, bandOf(5935))
        assertEquals(2, channelOf(5935))
        for (channel in 1..233 step 4) {
            val freqMhz = 5950 + 5 * channel
            assertEquals("channel $channel ($freqMhz MHz)", Band.GHZ_6, bandOf(freqMhz))
            assertEquals("channel $channel ($freqMhz MHz)", channel, channelOf(freqMhz))
        }
    }

    @Test fun bandEdges() {
        // The last megahertz below each cut-off stays in the lower band.
        assertEquals(Band.GHZ_2_4, bandOf(2499))
        assertEquals(Band.GHZ_5, bandOf(2500))
        assertEquals(Band.GHZ_5, bandOf(5924))
        assertEquals(Band.GHZ_6, bandOf(5925))
    }

    @Test fun targetsAcceptOnlyTheirBand() {
        val freqByBand = mapOf(Band.GHZ_2_4 to 2437, Band.GHZ_5 to 5180, Band.GHZ_6 to 5955)
        val targetByBand = mapOf(Band.GHZ_2_4 to Target.G24, Band.GHZ_5 to Target.G5, Band.GHZ_6 to Target.G6)
        for ((band, freqMhz) in freqByBand) {
            for ((targetBand, target) in targetByBand) {
                assertEquals(
                    "$target on $freqMhz MHz",
                    band == targetBand,
                    target.matches(freqMhz),
                )
                assertEquals("$target accepts $band", band == targetBand, target.accepts(band))
            }
            // Smart accepts every band but only prefers 5 and 6 GHz.
            assertTrue("Smart matches $freqMhz MHz", Target.AUTO.matches(freqMhz))
            assertEquals(
                "Smart prefers $freqMhz MHz",
                band != Band.GHZ_2_4,
                Target.AUTO.prefers(freqMhz),
            )
        }
    }

    @Test fun smartRanks6Above5Above24() {
        assertTrue(Target.AUTO.rank(5955) > Target.AUTO.rank(5180))
        assertTrue(Target.AUTO.rank(5180) > Target.AUTO.rank(2437))
        // Single-band targets do not rank: every matching access point is equal.
        assertEquals(0, Target.G5.rank(5180))
        assertEquals(0, Target.G6.rank(5955))
        assertEquals(0, Target.G24.rank(2437))
    }

    @Test fun accessPointReportsItsBandAndChannel() {
        val ap24 = AccessPoint("Home", "aa", 2462, -50, Security.WPA2)
        val ap5 = AccessPoint("Home", "bb", 5745, -50, Security.WPA2)
        val ap6 = AccessPoint("Home", "cc", 5975, -50, Security.WPA3)
        assertEquals(Band.GHZ_2_4, ap24.band); assertEquals(11, ap24.channel)
        assertEquals(Band.GHZ_5, ap5.band); assertEquals(149, ap5.channel)
        assertEquals(Band.GHZ_6, ap6.band); assertEquals(5, ap6.channel)
        assertFalse(Target.G5.matches(ap6))
        assertTrue(Target.G6.matches(ap6))
    }
}
