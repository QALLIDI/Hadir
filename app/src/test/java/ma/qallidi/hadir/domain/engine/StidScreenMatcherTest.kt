package ma.qallidi.hadir.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StidScreenMatcherTest {
    @Test fun `finds the success line on STid's screen`() {
        val screen = listOf("Your virtual cards", "M. QUALIDI", "Successful identification : ATTIJARIWAFAv1", "Close")
        assertEquals("Successful identification : ATTIJARIWAFAv1", StidScreenMatcher.successLine(screen))
    }

    @Test fun `french wording and failures`() {
        assertEquals("Identification réussie", StidScreenMatcher.successLine(listOf("Identification réussie")))
        assertNull(StidScreenMatcher.successLine(listOf("Identification failed")))
        assertNull(StidScreenMatcher.successLine(listOf("Your virtual cards", "ACCESS", "Close")))
    }
}
