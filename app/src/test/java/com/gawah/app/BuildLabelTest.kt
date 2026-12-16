package com.gawah.app

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildLabelTest {
    @Test fun fullShaIsCutToSeven() =
        assertEquals("1a2b3c4", BuildLabel.shortSha("1a2b3c4d5e6f7a8b9c0d"))

    @Test fun upperCaseIsLowered() =
        assertEquals("abcdef0", BuildLabel.shortSha("ABCDEF0123"))

    @Test fun missingShaSaysLocal() {
        assertEquals("local", BuildLabel.shortSha(null))
        assertEquals("local", BuildLabel.shortSha(""))
        assertEquals("local", BuildLabel.shortSha("   "))
    }

    @Test fun shortOrNonHexSaysLocal() {
        assertEquals("local", BuildLabel.shortSha("abc"))
        assertEquals("local", BuildLabel.shortSha("local"))
        assertEquals("local", BuildLabel.shortSha("zzzzzzzzz"))
    }
}
