package ma.qallidi.hadir.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ReaderProximityTest {
    private val t0 = Instant.parse("2026-12-16T12:30:00Z")
    private fun at(s: Long) = t0.plusSeconds(s)

    /** Feeds (second, rssi) samples and returns the seconds at which a badge was emitted. */
    private fun run(vararg samples: Pair<Long, Int>): List<Long> {
        var st = ReaderState()
        val out = mutableListOf<Long>()
        samples.forEach { (s, rssi) ->
            val (next, badge) = ReaderProximity.onSample(st, rssi, at(s))
            st = next
            if (badge) out += s
        }
        return out
    }

    @Test fun `walking up to the reader is one badge, standing there is not more`() {
        assertEquals(listOf(10L), run(0L to -90, 5L to -80, 10L to -62, 12L to -55, 20L to -60, 30L to -64))
    }

    @Test fun `weak signal only is never a badge`() {
        assertEquals(emptyList<Long>(), run(0L to -88, 10L to -79, 20L to -75))
    }

    @Test fun `leaving and coming back later is a second badge`() {
        assertEquals(listOf(0L, 3600L), run(0L to -60, 20L to -85, 120L to -95, 3600L to -58))
    }

    @Test fun `quick flicker near the reader does not double badge`() {
        assertEquals(listOf(0L), run(0L to -60, 30L to -80, 60L to -62))
    }
}
