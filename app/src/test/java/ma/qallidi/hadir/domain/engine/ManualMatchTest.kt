package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Direction.IN
import ma.qallidi.hadir.domain.model.Direction.OUT
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.realBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ManualMatchTest {
    private fun at(t: String): Instant = Instant.parse("2026-12-29T${if (t.length == 5) "$t:00" else t}Z")
    private fun badge(id: Long, d: Direction, t: String) =
        PresenceEvent(id = id, direction = d, at = at(t), badgeAt = at(t), sources = setOf(SignalSource.STID))
    private fun manual(id: Long, d: Direction, t: String) =
        PresenceEvent(id = id, direction = d, at = at(t), sources = setOf(SignalSource.MANUAL), manual = true)

    @Test fun `29-12, six moves become the three real ones`() {
        val day = listOf(
            badge(1, IN, "07:47:20"), badge(2, OUT, "12:15:10"), manual(3, OUT, "12:16"),
            manual(4, IN, "13:16"), badge(5, OUT, "13:16:30"), manual(6, IN, "13:17"),
        )
        val r = ManualMatch.repair(day)
        assertEquals(setOf(3L, 4L, 6L), r.removed.map { it.id }.toSet())
        assertEquals(listOf(5L to IN), r.flipped.map { it.id to it.direction })
        assertTrue(ManualMatch.repair(listOf(day[0], day[1]) + r.flipped).removed.isEmpty())
    }

    @Test fun `out by badge and back by hand right after are two moves`() {
        val day = listOf(badge(1, IN, "08:00"), badge(2, OUT, "12:15"), manual(3, IN, "12:17"))
        val r = ManualMatch.repair(day)
        assertTrue(r.removed.isEmpty() && r.flipped.isEmpty())
    }

    @Test fun `a move added by hand far from any badge stays`() {
        val day = listOf(badge(1, IN, "08:00"), manual(2, OUT, "12:15"), badge(3, IN, "12:45"))
        assertTrue(ManualMatch.repair(day).removed.isEmpty())
    }

    @Test fun `a badge right after an entry added by hand confirms it instead of leaving`() {
        val day = listOf(badge(1, IN, "07:47"), badge(2, OUT, "12:15"), manual(3, IN, "13:16"))
        val c = FusionEngine.apply(day, Signal(SignalSource.STID, SignalKind.BADGE, at("13:16:30"))) as FusionChange.Merged
        assertEquals(IN to at("13:16:30"), c.after.direction to c.after.at)
        assertTrue(c.after.realBadge)
        assertFalse(c.after.manual)
        // Hours later it is a new move.
        val exit = FusionEngine.apply(day, Signal(SignalSource.STID, SignalKind.BADGE, at("16:24"))) as FusionChange.Added
        assertEquals(OUT, exit.event.direction)
    }
}
