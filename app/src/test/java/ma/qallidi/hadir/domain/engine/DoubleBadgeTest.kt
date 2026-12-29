package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Direction.IN
import ma.qallidi.hadir.domain.model.Direction.OUT
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.SignalSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DoubleBadgeTest {
    private fun at(t: String): Instant = Instant.parse("2026-12-24T${if (t.length == 5) "$t:00" else t}Z")
    private fun badge(id: Long, d: Direction, t: String) =
        PresenceEvent(id = id, direction = d, at = at(t), badgeAt = at(t), sources = setOf(SignalSource.STID))

    @Test fun `the reader then the screen is one badge, the same witness twice is two`() {
        assertTrue(DoubleBadge.same("reader", at("12:53"), "screen", at("12:54")))
        assertTrue(DoubleBadge.same("screen", at("12:53"), "reader", at("12:53:30")))
        assertFalse(DoubleBadge.same("reader", at("12:53"), "reader", at("12:54:40")))
        assertFalse(DoubleBadge.same("reader", at("08:44"), "screen", at("08:48")))
    }

    @Test fun `24-12, one exit stored as an exit and an entry`() {
        val manual = PresenceEvent(id = 1, direction = IN, at = at("07:39"), sources = setOf(SignalSource.MANUAL), manual = true)
        val day = listOf(manual, badge(2, OUT, "12:53"), badge(3, IN, "12:54"))
        val r = DoubleBadge.repair(day, mapOf(at("12:53") to "reader", at("12:54") to "screen"))
        assertEquals(listOf(3L), r.removed.map { it.id })
        assertTrue(r.flipped.isEmpty())
    }

    @Test fun `badges after a double are turned back the right way`() {
        val day = listOf(
            badge(1, IN, "08:00"), badge(2, OUT, "12:53"), badge(3, IN, "12:54"),
            badge(4, OUT, "13:20"), badge(5, IN, "13:21"), badge(6, OUT, "16:30"),
        )
        val via = mapOf(
            at("08:00") to "reader", at("12:53") to "reader", at("12:54") to "screen",
            at("13:20") to "reader", at("13:21") to "screen", at("16:30") to "reader",
        )
        val r = DoubleBadge.repair(day, via)
        assertEquals(listOf(3L, 5L), r.removed.map { it.id })
        assertEquals(listOf(4L to IN), r.flipped.map { it.id to it.direction })
    }

    private fun pass(id: Long, d: Direction, t: String) =
        PresenceEvent(id = id, direction = d, at = at(t), sources = setOf(SignalSource.READER))
    private val window = java.time.Duration.ofMinutes(20)

    @Test fun `29-12, the false exit goes and the exit badge is an exit again`() {
        val day = listOf(badge(1, IN, "07:47"), pass(2, OUT, "12:10"), badge(3, IN, "12:15"), badge(4, OUT, "12:45"))
        val r = DoubleBadge.repairPasses(day, setOf(at("12:10")), window)
        assertEquals(listOf(2L), r.removed.map { it.id })
        assertEquals(listOf(3L to OUT, 4L to IN), r.flipped.map { it.id to it.direction })
        // Repaired once, nothing more to do.
        val fixed = listOf(day[0]) + r.flipped
        assertTrue(DoubleBadge.repairPasses(fixed, setOf(at("12:10")), window).removed.isEmpty())
    }

    @Test fun `a pass kept because STid reading was off, or with no badge after it, stays`() {
        val day = listOf(badge(1, IN, "07:47"), pass(2, OUT, "12:10"), badge(3, IN, "12:40"))
        assertTrue(DoubleBadge.repairPasses(day, emptySet(), window).removed.isEmpty())
        assertTrue(DoubleBadge.repairPasses(day.take(2), setOf(at("12:10")), window).removed.isEmpty())
    }

    @Test fun `a normal day is left alone`() {
        val day = listOf(badge(1, IN, "08:00"), badge(2, OUT, "08:01:40"), badge(3, IN, "08:05"))
        val r = DoubleBadge.repair(day, day.associate { it.at to "reader" })
        assertTrue(r.removed.isEmpty() && r.flipped.isEmpty())
        // Without knowing what saw a badge, nothing is changed.
        assertTrue(DoubleBadge.repair(day, emptyMap()).removed.isEmpty())
    }
}
