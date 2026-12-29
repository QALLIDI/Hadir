package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.SignalSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AlertPlannerTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private fun at(hhmm: String): Instant =
        LocalDate.of(2026, 12, 14).atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant()
    private fun ev(d: Direction, t: String, badged: Boolean = true) =
        PresenceEvent(direction = d, at = at(t), badgeAt = if (badged) at(t) else null, sources = setOf(SignalSource.GEOFENCE))

    private fun planAt(events: List<PresenceEvent>, now: String) =
        AlertPlanner.plan(events, at(now), zone).associate { it.type to it.at }

    @Test fun `inside in the morning plans only the target`() {
        val p = planAt(listOf(ev(Direction.IN, "08:45")), "10:00")
        assertEquals(setOf(AlertType.TARGET_REACHED), p.keys)
        assertEquals(at("16:45"), p[AlertType.TARGET_REACHED])
    }

    @Test fun `open lunch plans the warning and the limit`() {
        val p = planAt(listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:30")), "12:40")
        assertEquals(at("13:20"), p[AlertType.LUNCH_WARNING])
        assertEquals(at("13:30"), p[AlertType.LUNCH_EXCEEDED])
        assertFalse(AlertType.TARGET_REACHED in p)
    }

    @Test fun `the day closes 30 min after the exit, and a 30 min break limit still alerts`() {
        val out = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:30"))
        val rules = ma.qallidi.hadir.domain.model.WorkRules(lunchLimit = java.time.Duration.ofMinutes(30))
        val p = AlertPlanner.plan(out, at("12:31"), zone, rules).associate { it.type to it.at }
        assertEquals(at("13:00"), p[AlertType.DAY_CLOSED])
        assertEquals(at("13:00"), p[AlertType.LUNCH_EXCEEDED])
        assertTrue(AlertPlanner.isDue(AlertType.LUNCH_EXCEEDED, out, at("13:00"), zone, rules))
        assertFalse(AlertType.DAY_CLOSED in planAt(out, "13:05"))
        assertFalse(AlertType.DAY_CLOSED in planAt(out + ev(Direction.IN, "12:50"), "12:55"))
    }

    @Test fun `nothing is planned or due once the day is over`() {
        val day = listOf(ev(Direction.IN, "08:00"), ev(Direction.OUT, "16:24", badged = false))
        assertEquals(at("16:54"), planAt(day, "16:25")[AlertType.DAY_CLOSED])
        assertTrue(planAt(day, "16:54").isEmpty())
        assertFalse(AlertPlanner.isDue(AlertType.MISSED_BADGE, day, at("16:55"), zone))
    }

    @Test fun `exit without badge plans the missed badge alert`() {
        val p = planAt(listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:36", badged = false)), "12:36")
        assertEquals(at("12:38"), p[AlertType.MISSED_BADGE])
    }

    @Test fun `past times are never planned`() {
        val p = planAt(listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:30")), "13:25")
        assertFalse(AlertType.LUNCH_WARNING in p)
        assertTrue(AlertType.LUNCH_EXCEEDED in p)
    }

    @Test fun `stale lunch alarm does nothing after coming back`() {
        val back = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:30"), ev(Direction.IN, "13:15"))
        assertFalse(AlertPlanner.isDue(AlertType.LUNCH_WARNING, back, at("13:20"), zone))
        val stillOut = back.take(2)
        assertTrue(AlertPlanner.isDue(AlertType.LUNCH_WARNING, stillOut, at("13:20"), zone))
        assertTrue(AlertPlanner.isDue(AlertType.LUNCH_EXCEEDED, stillOut, at("13:31"), zone))
    }

    @Test fun `target is due once 8 hours are inside`() {
        val day = listOf(ev(Direction.IN, "08:45"), ev(Direction.OUT, "12:30"), ev(Direction.IN, "13:30"))
        assertFalse(AlertPlanner.isDue(AlertType.TARGET_REACHED, day, at("17:44"), zone))
        assertTrue(AlertPlanner.isDue(AlertType.TARGET_REACHED, day, at("17:45"), zone))
    }

    @Test fun `badge arriving late cancels the missed badge alert`() {
        val exit = ev(Direction.OUT, "12:36", badged = false)
        assertTrue(AlertPlanner.isDue(AlertType.MISSED_BADGE, listOf(ev(Direction.IN, "08:45"), exit), at("12:39"), zone))
        val fixed = exit.copy(sources = exit.sources + SignalSource.STID, badgeAt = at("12:37"))
        assertFalse(AlertPlanner.isDue(AlertType.MISSED_BADGE, listOf(ev(Direction.IN, "08:45"), fixed), at("12:39"), zone))
    }
}
