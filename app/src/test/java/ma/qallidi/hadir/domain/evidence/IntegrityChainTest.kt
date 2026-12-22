package ma.qallidi.hadir.domain.evidence

import ma.qallidi.hadir.domain.evidence.IntegrityChain.Row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrityChainTest {

    /** Builds a correctly chained list of n signals. */
    private fun chain(n: Int, start: String = IntegrityChain.GENESIS): MutableList<Row> {
        val rows = mutableListOf<Row>()
        var prev = start
        repeat(n) { i ->
            val h = IntegrityChain.link(prev, "WIFI", "ENTER", 1000L + i, 2000L + i)
            rows += Row("WIFI", "ENTER", 1000L + i, 2000L + i, prev, h)
            prev = h
        }
        return rows
    }

    @Test fun intactChainVerifies() {
        assertEquals(IntegrityChain.Result.Verified, IntegrityChain.verify(chain(5)))
    }

    @Test fun emptyOrUnchainedIsUnchained() {
        assertEquals(IntegrityChain.Result.Unchained, IntegrityChain.verify(emptyList()))
        val legacy = listOf(Row("WIFI", "ENTER", 1L, 2L, null, null), Row("GPS", "EXIT", 3L, 4L, null, null))
        assertEquals(IntegrityChain.Result.Unchained, IntegrityChain.verify(legacy))
    }

    @Test fun alteredFieldBreaksAtThatRow() {
        val rows = chain(5)
        // Someone edits the time of row 2 but leaves its stored hash: recompute won't match.
        rows[2] = rows[2].copy(atUtc = 99999L)
        assertEquals(IntegrityChain.Result.Broken(2), IntegrityChain.verify(rows))
    }

    @Test fun removedRowBreaksContinuity() {
        val rows = chain(5)
        rows.removeAt(2) // row 3 now points at a hash that is no longer its predecessor
        val r = IntegrityChain.verify(rows)
        assertTrue(r is IntegrityChain.Result.Broken)
    }

    @Test fun legacyThenChainStillVerifies() {
        val rows = mutableListOf(Row("WIFI", "ENTER", 1L, 2L, null, null))
        rows += chain(3) // a chain that starts fresh after the legacy row
        assertEquals(IntegrityChain.Result.Verified, IntegrityChain.verify(rows))
    }

    @Test fun sameInputGivesSameHash() {
        assertEquals(
            IntegrityChain.link("abc", "STID", "BADGE", 10L, 20L),
            IntegrityChain.link("abc", "STID", "BADGE", 10L, 20L),
        )
    }
}
