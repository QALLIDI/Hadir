package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HrCompareTest {
    private val d1 = LocalDate.of(2026, 12, 14)
    private val d2 = d1.plusDays(1)
    private val d3 = d1.plusDays(2)

    private fun app(d: LocalDate, inT: String, outT: String?) = DayRecord(
        plan = DayPlan(d, DayType.WORK, 480, null, false, false),
        insideMinutes = 480, outsideMinutes = 0, lunchMinutes = null,
        firstIn = LocalTime.parse(inT), lastOut = outT?.let(LocalTime::parse), lunchOut = null, lunchIn = null,
        events = 2, manualEvents = 0, missingExit = false,
    )

    @Test fun `csv with semicolons and quotes`() {
        val rows = Csv.parse("﻿Date;Entrée;Sortie\r\n14/12/2026;08:45;\"17:30\"\n\n15/12/2026;8h50;18:02\n")
        assertEquals(3, rows.size)
        assertEquals(listOf("14/12/2026", "08:45", "17:30"), rows[1])
    }

    @Test fun `dates and times in many shapes`() {
        assertEquals(d1, HrParser.parseDate("14/12/2026"))
        assertEquals(d1, HrParser.parseDate("2026-12-14 00:00"))
        assertEquals(d1, HrParser.parseDate("46370"))
        assertEquals(LocalTime.of(8, 50), HrParser.parseTime("8h50"))
        assertEquals(LocalTime.of(12, 0), HrParser.parseTime("0.5"))
        assertEquals(null, HrParser.parseTime("--"))
    }

    @Test fun `match, diff and missing days`() {
        val rows = Csv.parse("Date;In;Out\n14/12/2026;08:45;17:30\n15/12/2026;08:50;18:00\n")
        val hr = HrParser.parse(rows, HrColumnMapping(date = 0, inTime = 1, outTime = 2))
        val result = HrMatcher.compare(hr, listOf(app(d1, "08:46", "17:31"), app(d2, "08:50", "17:40"), app(d3, "09:00", "17:00")))
        assertEquals(listOf(HrStatus.MATCH, HrStatus.DIFF, HrStatus.MISSING_IN_HR), result.map { it.status })
        assertEquals(20L, result[1].worstDiffMinutes)
    }
}
