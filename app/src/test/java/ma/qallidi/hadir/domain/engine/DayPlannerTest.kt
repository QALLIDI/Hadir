package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.RamadanPeriod
import ma.qallidi.hadir.domain.model.ScheduleSettings
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.WorkRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DayPlannerTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private val schedule = ScheduleSettings()
    private val mon = LocalDate.of(2026, 12, 14)
    private val sat = LocalDate.of(2026, 12, 19)
    private val ramadan = listOf(RamadanPeriod(2027, LocalDate.of(2027, 2, 8), LocalDate.of(2027, 3, 8), 360, false))

    private fun plan(d: LocalDate, user: DayType? = null, holidays: Map<LocalDate, String> = emptyMap()) =
        DayPlanner.plan(d, user, holidays, ramadan, schedule)

    private fun at(d: LocalDate, hhmm: String): Instant = d.atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant()
    private fun ev(d: LocalDate, dir: Direction, t: String, manual: Boolean = false) =
        PresenceEvent(direction = dir, at = at(d, t), sources = setOf(SignalSource.GEOFENCE), manual = manual)

    @Test fun `weekdays are work days, weekends off`() {
        assertEquals(DayType.WORK, plan(mon).type)
        assertEquals(480, plan(mon).targetMinutes)
        assertEquals(DayType.OFF, plan(sat).type)
        assertEquals(0, plan(sat).targetMinutes)
    }

    @Test fun `holiday beats the work week, the user beats both`() {
        val h = mapOf(mon to "Test holiday")
        assertEquals(DayType.HOLIDAY, plan(mon, holidays = h).type)
        val worked = plan(mon, DayType.WORK, h)
        assertEquals(DayType.WORK, worked.type)
        assertTrue(worked.userSet)
        assertEquals(0, plan(mon, DayType.LEAVE).targetMinutes)
    }

    @Test fun `ramadan work day has its own target and no lunch`() {
        val p = plan(LocalDate.of(2027, 2, 10))
        assertTrue(p.ramadan)
        assertEquals(360, p.targetMinutes)
        val rules = DayPlanner.rulesFor(p, WorkRules())
        assertFalse(rules.expectLunch)
        assertEquals(360, rules.dailyTarget.toMinutes())
    }

    @Test fun `past day record and balance`() {
        val events = listOf(
            ev(mon, Direction.IN, "08:40"), ev(mon, Direction.OUT, "12:30"),
            ev(mon, Direction.IN, "13:20", manual = true), ev(mon, Direction.OUT, "17:30"),
        )
        val r = DayPlanner.record(plan(mon), events, at(mon.plusDays(1), "09:00"), zone, WorkRules())
        assertEquals(230 + 250, r.insideMinutes)
        assertEquals(50, r.lunchMinutes)
        assertEquals(LocalTime.of(8, 40), r.firstIn)
        assertEquals(LocalTime.of(17, 30), r.lastOut)
        assertEquals(LocalTime.of(12, 30), r.lunchOut)
        assertEquals(LocalTime.of(13, 20), r.lunchIn)
        assertEquals(1, r.manualEvents)
        assertEquals(0, r.balanceMinutes)
        assertFalse(r.missingExit)
    }

    @Test fun `past day without exit stops at the last event`() {
        val events = listOf(ev(mon, Direction.IN, "08:40"), ev(mon, Direction.OUT, "12:30"), ev(mon, Direction.IN, "13:30"))
        val r = DayPlanner.record(plan(mon), events, at(mon.plusDays(2), "09:00"), zone, WorkRules())
        assertTrue(r.missingExit)
        assertEquals(230, r.insideMinutes)
        assertNull(r.lastOut)
    }

    @Test fun `totals only count work days in the balance`() {
        val work = DayPlanner.record(plan(mon), listOf(ev(mon, Direction.IN, "09:00"), ev(mon, Direction.OUT, "16:00")),
            at(mon.plusDays(1), "09:00"), zone, WorkRules())
        val leave = DayPlanner.record(plan(mon.plusDays(1), DayType.LEAVE), emptyList(), at(mon.plusDays(2), "09:00"), zone, WorkRules())
        val t = DayPlanner.totals(listOf(work, leave))
        assertEquals(-60, t.balanceMinutes)
        assertEquals(1, t.workDays)
        assertEquals(1, t.leaveDays)
        assertEquals(LocalTime.of(9, 0), t.avgArrival)
    }
}
