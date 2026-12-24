package ma.qallidi.hadir.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StidScreenMatcherTest {
    @Test fun `finds the success line on STid's screen`() {
        val screen = listOf("Your virtual cards", "M. QUALIDI", "Successful identification : ATTIJARIWAFAv1", "Close")
        assertEquals("Successful identification : ATTIJARIWAFAv1", StidScreenMatcher.successLine(screen))
    }

    @Test fun `small wording changes still count as a badge`() {
        listOf("Identification successful", "IDENTIFICATION RÉUSSIE : LECTEUR 1", "Authentification réussie", "Identified successfully", "Identification effectuée avec succès")
            .forEach { assertEquals(it, StidScreenMatcher.successLine(listOf(it))) }
    }

    @Test fun `a failure or a help text is never a badge`() {
        listOf(
            "Unsuccessful identification", "Identification non réussie", "Identification sans succès", "Identification", "Success",
            "To get a successful identification, hold your phone near the reader and wait until it vibrates; if nothing happens, open the app and try again.",
        ).forEach { assertNull(it, StidScreenMatcher.successLine(listOf(it))) }
    }

    @Test fun `the hint never shows digits`() {
        assertEquals("ACCESS ••••", StidScreenMatcher.hint(listOf("Close", "ACCESS 1234")))
        assertNull(StidScreenMatcher.hint(listOf("Close", "M. X")))
    }

    @Test fun `french wording and failures`() {
        assertEquals("Identification réussie", StidScreenMatcher.successLine(listOf("Identification réussie")))
        assertNull(StidScreenMatcher.successLine(listOf("Identification failed")))
        assertNull(StidScreenMatcher.successLine(listOf("Your virtual cards", "ACCESS", "Close")))
    }
}
