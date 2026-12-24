package ma.qallidi.hadir.domain.backup

import ma.qallidi.hadir.domain.backup.HistoryMerge.Event
import ma.qallidi.hadir.domain.backup.HistoryMerge.History
import ma.qallidi.hadir.domain.backup.HistoryMerge.Revision
import ma.qallidi.hadir.domain.backup.HistoryMerge.Signal
import ma.qallidi.hadir.domain.evidence.IntegrityChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryMergeTest {
    private val empty = History(emptyList(), emptyList(), emptyList())

    private fun chain(vararg at: Long): List<Signal> {
        var prev = IntegrityChain.GENESIS
        return at.map { t ->
            val h = IntegrityChain.link(prev, "STID", "BADGE", t, t + 1)
            Signal("STID", "BADGE", t, null, t + 1, prev, h).also { prev = h }
        }
    }

    private fun event(id: Long, at: Long, dir: String = "IN", updated: Long = at + 1) =
        Event(id, "2026-12-23", dir, at, at, "STID", false, null, null, at + 1, updated)

    private fun verify(s: List<Signal>) =
        IntegrityChain.verify(s.map { IntegrityChain.Row(it.source, it.kind, it.atUtc, it.createdAt, it.prevHash, it.hash) })

    private val saved = History(chain(100, 200), listOf(event(7, 100), event(9, 200, "OUT")), listOf(Revision(9, null, "{}", 300, "fix")))

    @Test fun `a fresh install gets everything back, evidence included`() {
        val r = requireNotNull(HistoryMerge.merge(saved, empty))
        assertEquals(saved.signals, r.signals)
        assertEquals(listOf(100L, 200L), r.events.map { it.atUtc })
        assertEquals("the audit trail follows its event", r.events[1].id, r.revisions.single().eventId)
        assertEquals(IntegrityChain.Result.Verified, verify(r.signals))
    }

    @Test fun `what was recorded since the reinstall is kept, and the chain still verifies`() {
        val local = History(chain(500), listOf(event(1, 500)), listOf(Revision(1, null, "{}", 600, "mine")))
        val r = requireNotNull(HistoryMerge.merge(saved, local))
        assertEquals(listOf(100L, 200L, 500L), r.signals.map { it.atUtc })
        assertEquals(listOf(100L, 200L, 500L), r.events.map { it.atUtc })
        assertEquals(3, r.events.map { it.id }.toSet().size)
        assertEquals(r.events[2].id, r.revisions.first { it.reason == "mine" }.eventId)
        assertEquals(IntegrityChain.Result.Verified, verify(r.signals))
    }

    @Test fun `restoring twice, or on a phone that has it all, changes nothing`() {
        val once = requireNotNull(HistoryMerge.merge(saved, empty))
        assertNull(HistoryMerge.merge(saved, once))
    }

    @Test fun `an older then a newer backup never duplicates events, and the latest correction wins`() {
        val first = requireNotNull(HistoryMerge.merge(saved, empty))
        val newer = History(chain(100, 200, 300), listOf(event(7, 100), event(9, 200, "IN", updated = 900), event(10, 300, "OUT")), saved.revisions)
        val r = requireNotNull(HistoryMerge.merge(newer, first))
        assertEquals(listOf("IN", "IN", "OUT"), r.events.map { it.direction })
        assertEquals(3, r.signals.size)
        assertEquals(1, r.revisions.size)
    }

    @Test fun `a history made only of manual events comes back too`() {
        val manual = event(1, 100).copy(badgeAtUtc = null, sources = "MANUAL", manual = true)
        assertEquals(1, HistoryMerge.merge(History(emptyList(), listOf(manual), emptyList()), empty)?.events?.size)
    }

    @Test fun `a file with an altered or missing signal is refused`() {
        val s = chain(100, 200, 300)
        val altered = listOf(s[0], s[1].copy(atUtc = 150), s[2])
        assertThrows(HistoryMerge.DamagedException::class.java) { HistoryMerge.merge(saved.copy(signals = altered), empty) }
        assertThrows(HistoryMerge.DamagedException::class.java) { HistoryMerge.merge(saved.copy(signals = listOf(s[0], s[2])), empty) }
    }

    @Test fun `a restore never hides a break already on this phone`() {
        val s = chain(500, 600)
        assertThrows(HistoryMerge.DamagedException::class.java) {
            HistoryMerge.merge(saved, empty.copy(signals = listOf(s[0].copy(atUtc = 501), s[1])))
        }
    }

    @Test fun `a badge typed into the file comes back as manual, not as a badge`() {
        val r = requireNotNull(HistoryMerge.merge(saved.copy(events = saved.events + event(11, 250)), empty))
        val fake = r.events.single { it.atUtc == 250L }
        assertNull(fake.badgeAtUtc)
        assertTrue(fake.manual)
        assertEquals("MANUAL", fake.sources)
        assertTrue(r.events.filter { it.atUtc != 250L }.none { it.manual })
    }
}
