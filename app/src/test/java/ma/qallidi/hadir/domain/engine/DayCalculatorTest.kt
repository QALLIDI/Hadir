package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.SignalSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DayCalculatorTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private fun at(hhmm: String): Instant =
        LocalDate.of(2026, 12, 14).atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant()
    private fun ev(d: Direction, t: String) = PresenceEvent(direction = d, at = at(t), badgeAt = at(t), sources = setOf(SignalSource.STID))

    private val typicalDay = listOf(
        ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:36"),
        ev(Direction.IN, "13:28"), ev(Direction.OUT, "17:41"),
    )

    @Test fun `typical day sums inside and outside time`() {
        val s = DayCalculator.summarize(typicalDay, at("18:00"), zone)
        assertEquals(Duration.ofMinutes(231 + 253), s.inside) // 3h51 + 4h13
        // Target reached before leaving: the time after the last exit isn't "outside".
        assertEquals(Duration.ofMinutes(52), s.outside)
        assertEquals(Duration.ofMinutes(52), s.lunch!!.duration)
        assertFalse(s.isInside)
        assertTrue(s.finished)
        assertNull(s.doneAt)
    }

    @Test fun `30 min outside without a new entry closes the day, coming back reopens it`() {
        val out = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:36"))
        assertFalse(DayCalculator.summarize(out, at("13:05"), zone).finished)
        val closed = DayCalculator.summarize(out, at("13:06"), zone)
        assertTrue(closed.finished && closed.autoEnded)
        assertEquals(Duration.ZERO, closed.outside)
        assertEquals(Duration.ofMinutes(480 - 231), closed.remaining)
        // A long break is counted in full once back.
        val back = DayCalculator.summarize(out + ev(Direction.IN, "13:28"), at("13:30"), zone)
        assertFalse(back.finished || back.autoEnded)
        assertEquals(Duration.ofMinutes(52), back.lunch!!.duration)
    }

    @Test fun `the day is over after the hours, by hand or an afternoon exit, never during a long break`() {
        fun over(t: String, vararg e: PresenceEvent, ended: Boolean = false) =
            DayCalculator.summarize(e.toList(), at(t), zone, ma.qallidi.hadir.domain.model.WorkRules(dayEnded = ended)).over
        val entry = ev(Direction.IN, "08:00")
        assertTrue(over("16:25", entry, ev(Direction.OUT, "16:24")))
        assertFalse(over("13:10", entry, ev(Direction.OUT, "12:15"))) // closed, but the return badge must be read
        assertFalse(over("15:40", entry, ev(Direction.OUT, "15:20")))
        assertTrue(over("15:50", entry, ev(Direction.OUT, "15:20")))
        assertTrue(over("12:20", entry, ev(Direction.OUT, "12:15"), ended = true))
        assertFalse(over("17:00", entry, ev(Direction.OUT, "16:24"), ev(Direction.IN, "16:50")))
        // Only GPS says I left: wait before going quiet, the badge may still come.
        val gps = PresenceEvent(direction = Direction.OUT, at = at("16:20"), sources = setOf(SignalSource.GEOFENCE))
        assertFalse(over("16:24", entry, gps))
        assertTrue(over("16:50", entry, gps))
    }

    @Test fun `a day finished by hand can be resumed until it closes by itself`() {
        val out = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "16:00"))
        val rules = ma.qallidi.hadir.domain.model.WorkRules(dayEnded = true)
        val s = DayCalculator.summarize(out, at("16:10"), zone, rules)
        assertTrue(s.finished && !s.autoEnded)
        assertTrue(DayCalculator.summarize(out, at("16:30"), zone, rules).autoEnded)
    }

    @Test fun `leaving before the target is not finished and keeps counting outside`() {
        val early = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:36"), ev(Direction.IN, "13:28"), ev(Direction.OUT, "16:00"))
        val s = DayCalculator.summarize(early, at("16:20"), zone)
        assertFalse(s.finished)
        assertEquals(Duration.ofMinutes(52 + 20), s.outside)
    }

    @Test fun `finish the day ends it before the target`() {
        val early = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:36"), ev(Direction.IN, "13:28"), ev(Direction.OUT, "16:00"))
        val rules = ma.qallidi.hadir.domain.model.WorkRules(dayEnded = true)
        val s = DayCalculator.summarize(early, at("18:00"), zone, rules)
        assertTrue(s.finished)
        assertEquals(Duration.ofMinutes(52), s.outside) // the time after 16:00 is not "outside"
        assertEquals(Duration.ofMinutes(480 - 231 - 152), s.remaining)
    }

    @Test fun `finish the day does nothing while still inside`() {
        val inside = listOf(ev(Direction.IN, "08:45"))
        val s = DayCalculator.summarize(inside, at("12:00"), zone, ma.qallidi.hadir.domain.model.WorkRules(dayEnded = true))
        assertFalse(s.finished)
    }

    @Test fun `coming back after finishing reopens the day`() {
        val back = typicalDay + ev(Direction.IN, "18:30")
        val s = DayCalculator.summarize(back, at("18:40"), zone)
        assertFalse(s.finished)
        assertTrue(s.isInside)
    }

    @Test fun `ongoing lunch is detected inside the window`() {
        val s = DayCalculator.summarize(typicalDay.take(2), at("13:00"), zone)
        assertTrue(s.lunch!!.open)
        assertEquals(Duration.ofMinutes(24), s.lunch!!.duration)
    }

    @Test fun `short coffee break is not lunch`() {
        val events = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:00"), ev(Direction.IN, "12:05"))
        assertNull(DayCalculator.summarize(events, at("12:30"), zone).lunch)
    }

    @Test fun `exit outside the lunch window is not lunch`() {
        val events = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "10:00"), ev(Direction.IN, "10:40"))
        assertNull(DayCalculator.summarize(events, at("11:00"), zone).lunch)
    }

    @Test fun `done plus remaining always equals the target`() {
        val s = DayCalculator.summarize(typicalDay.take(1), at("10:10").plusSeconds(30), zone)
        assertEquals(Duration.ofHours(8), Duration.ofMinutes(s.inside.toMinutes()).plus(s.remaining))
    }

    @Test fun `day done at does not assume a break`() {
        val s = DayCalculator.summarize(typicalDay.take(1), at("10:10"), zone)
        // 1h25 done, 6h35 remaining = 16:45
        assertEquals(at("16:45"), s.doneAt)
    }

    @Test fun `a break that was taken pushes the finish back`() {
        val s = DayCalculator.summarize(typicalDay.take(3), at("14:00"), zone)
        // 3h51 + 0h32 = 4h23 done, 3h37 remaining
        assertEquals(at("17:37"), s.doneAt)
    }

    @Test fun `remaining never goes negative`() {
        val s = DayCalculator.summarize(listOf(ev(Direction.IN, "08:00")), at("18:30"), zone)
        assertEquals(Duration.ZERO, s.remaining)
        assertNull(s.doneAt)
    }

    @Test fun `formatter outputs match the design`() {
        assertEquals("5h12", DurationFormatter.hoursMinutes(Duration.ofMinutes(312)))
        assertEquals("−0h14", DurationFormatter.signed(Duration.ofMinutes(-14)))
        assertEquals("1:01:43", DurationFormatter.clock(Duration.ofSeconds(3703)))
    }
}
