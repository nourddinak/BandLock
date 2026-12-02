package com.nourddinak.bandlock.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NotesTest {
    @Test fun stripsMarkdown() = assertEquals(
        "BandLock 1.1.0\nKeep **fast** Wi-Fi".replace("**", "") + "\n•  Lock to `2.4 GHz`".replace("`", "") + "\nSee the README",
        plainNotes("# BandLock 1.1.0\n\nKeep **fast** Wi-Fi\n- Lock to `2.4 GHz`\nSee the [README](https://x.y)"),
    )
}
