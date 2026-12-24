package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.ScheduleSettings
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.WorkRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class HistoryCsvTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private val wed = LocalDate.of(2026, 12, 23)
    private val now = at(LocalDate.of(2026, 12, 25), "10:00")

    private fun at(d: LocalDate, t: String): Instant = d.atTime(LocalTime.parse(t)).atZone(zone).toInstant()
    private fun badge(d: LocalDate, dir: Direction, t: String) =
        PresenceEvent(direction = dir, at = at(d, t), badgeAt = at(d, t), sources = setOf(SignalSource.STID))

    private fun record(d: LocalDate, events: List<PresenceEvent>, type: DayType? = null) =
        DayPlanner.record(DayPlanner.plan(d, type, emptyMap(), emptyList(), ScheduleSettings()), events, now, zone, WorkRules())

    private fun rows(csv: String) = csv.removePrefix("\uFEFF").split("\r\n").map { it.split(";") }

    @Test fun `the month file lists its days, then every entry and exit`() {
        val events = listOf(badge(wed, Direction.OUT, "16:30"), badge(wed, Direction.IN, "07:47"))
        val csv = HistoryCsv.days(listOf(record(wed, events.sortedBy { it.at })), events, zone)
        assertTrue("Excel needs the BOM for accents", csv.startsWith("\uFEFF"))
        val r = rows(csv)
        assertEquals(listOf("2026-12-23", "WORK", "07:47"), r[1].take(3))
        assertEquals("16:30", r[1][5])
        assertEquals("523", r[1][6])
        assertEquals("43", r[1][8])
        assertEquals(listOf("IN", "OUT"), r.subList(4, 6).map { it[2] }) // sorted by time
        assertEquals("STID", r[4][4])
    }

    @Test fun `the months file has one line per month with its totals`() {
        val nov = LocalDate.of(2026, 11, 30)
        val a = record(nov, listOf(badge(nov, Direction.IN, "09:00"), badge(nov, Direction.OUT, "15:45")))
        val b = record(wed, listOf(badge(wed, Direction.IN, "08:00"), badge(wed, Direction.OUT, "17:00")))
        val leave = record(wed.plusDays(1), emptyList(), DayType.LEAVE)
        val r = rows(HistoryCsv.months(listOf(YearMonth.of(2026, 11) to listOf(a), YearMonth.of(2026, 12) to listOf(b, leave))))
        assertEquals(listOf("2026-11", "1", "1", "6:45", "8:00", "-1:15"), r[1].take(6))
        assertEquals(listOf("2026-12", "1", "1", "9:00", "8:00", "1:00"), r[2].take(6))
        assertEquals("1", r[2][9])
    }

    @Test fun `long months and negative balances read as hours`() {
        assertEquals("162:30", HistoryCsv.hours(9750))
        assertEquals("-0:05", HistoryCsv.hours(-5))
    }
}
