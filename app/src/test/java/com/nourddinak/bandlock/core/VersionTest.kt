package com.nourddinak.bandlock.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test fun compares() {
        assertTrue(isNewer("1.1.0", "1.0.0"))
        assertTrue(isNewer("v1.10.0", "1.9.9"))
        assertTrue(isNewer("2", "1.9"))
        assertFalse(isNewer("1.0.0", "1.0.0"))
        assertFalse(isNewer("1.0", "1.0.0"))
        assertFalse(isNewer("1.0.0", "1.1.0"))
        assertFalse(isNewer("1.1.0-beta", "1.1.0"))
    }
}
