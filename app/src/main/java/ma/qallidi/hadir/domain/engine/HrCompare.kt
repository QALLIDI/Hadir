package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayRecord
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** One day of the HR badge report. Any time may be missing. */
data class HrRecord(
    val day: LocalDate,
    val inTime: LocalTime?,
    val lunchOut: LocalTime?,
    val lunchIn: LocalTime?,
    val outTime: LocalTime?,
)

/** Which spreadsheet column holds what (indexes into a row); -1 = not in the report. */
data class HrColumnMapping(
    val date: Int,
    val inTime: Int,
    val lunchOut: Int = -1,
    val lunchIn: Int = -1,
    val outTime: Int = -1,
    val headerRows: Int = 1,
)

enum class HrStatus { MATCH, DIFF, MISSING_IN_HR, MISSING_IN_APP }

data class TimeCheck(val label: String, val hr: LocalTime?, val app: LocalTime?) {
    /** App minus HR in whole minutes (positive: Hadir saw it later). Null when one side is missing. */
    val diffMinutes: Long? get() = if (hr != null && app != null) Duration.between(hr, app).toMinutes() else null
}

data class DayComparison(val day: LocalDate, val status: HrStatus, val checks: List<TimeCheck>) {
    val worstDiffMinutes: Long get() = checks.mapNotNull { it.diffMinutes }.maxOfOrNull { kotlin.math.abs(it) } ?: 0
}

object HrMatcher {

    fun compare(hr: List<HrRecord>, app: List<DayRecord>, toleranceMinutes: Long = 2): List<DayComparison> {
        val hrByDay = hr.groupBy { it.day }.mapValues { it.value.first() }
        val appByDay = app.filter { it.events > 0 }.associateBy { it.date }
        return (hrByDay.keys + appByDay.keys).sorted().map { day ->
            val h = hrByDay[day]
            val a = appByDay[day]
            val checks = listOf(
                TimeCheck("In", h?.inTime, a?.firstIn),
                TimeCheck("Lunch out", h?.lunchOut, a?.lunchOut),
                TimeCheck("Lunch in", h?.lunchIn, a?.lunchIn),
                TimeCheck("Out", h?.outTime, a?.lastOut),
            ).filter { it.hr != null || it.app != null }
            val status = when {
                h == null -> HrStatus.MISSING_IN_HR
                a == null -> HrStatus.MISSING_IN_APP
                checks.any { (it.hr == null) != (it.app == null) } -> HrStatus.DIFF
                checks.any { kotlin.math.abs(it.diffMinutes ?: 0) > toleranceMinutes } -> HrStatus.DIFF
                else -> HrStatus.MATCH
            }
            DayComparison(day, status, checks)
        }
    }
}

/** Turns spreadsheet rows into HR records. Lenient: unreadable rows are skipped, not fatal. */
object HrParser {

    private val dateFormats = listOf("dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "dd.MM.yyyy", "dd/MM/yy", "yyyy/MM/dd")
        .map { DateTimeFormatter.ofPattern(it) }
    private val excelEpoch: LocalDate = LocalDate.of(1899, 12, 30)

    fun parse(rows: List<List<String>>, m: HrColumnMapping): List<HrRecord> =
        rows.drop(m.headerRows).mapNotNull { row ->
            val day = parseDate(row.getOrNull(m.date)) ?: return@mapNotNull null
            HrRecord(
                day = day,
                inTime = parseTime(row.cell(m.inTime)),
                lunchOut = parseTime(row.cell(m.lunchOut)),
                lunchIn = parseTime(row.cell(m.lunchIn)),
                outTime = parseTime(row.cell(m.outTime)),
            )
        }

    private fun List<String>.cell(i: Int) = if (i < 0) null else getOrNull(i)

    fun parseDate(raw: String?): LocalDate? {
        val s = raw?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() } ?: return null
        // Excel stores dates as days since 1899-12-30.
        s.toDoubleOrNull()?.let { n -> return if (n in 20000.0..80000.0) excelEpoch.plusDays(n.toLong()) else null }
        for (f in dateFormats) {
            try {
                return LocalDate.parse(s, f)
            } catch (e: DateTimeParseException) {
                // try the next format
            }
        }
        return null
    }

    fun parseTime(raw: String?): LocalTime? {
        val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Excel stores times as a fraction of a day.
        s.toDoubleOrNull()?.let { f ->
            if (f >= 0.0 && f < 1.0) return LocalTime.ofSecondOfDay(Math.round(f * 86_400).coerceAtMost(86_399))
        }
        val m = Regex("""(\d{1,2})[:hH.](\d{2})(?::(\d{2}))?""").find(s) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        val sec = m.groupValues[3].toIntOrNull() ?: 0
        return if (h in 0..23 && min in 0..59 && sec in 0..59) LocalTime.of(h, min, sec) else null
    }
}

/** Minimal RFC 4180 CSV reader; detects `,`, `;` or tab from the first line. */
object Csv {
    fun parse(text: String): List<List<String>> {
        val clean = text.removePrefix("﻿")
        val first = clean.lineSequence().firstOrNull().orEmpty()
        val sep = listOf(';', ',', '\t').maxBy { c -> first.count { it == c } }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < clean.length) {
            val c = clean[i]
            when {
                quoted && c == '"' && clean.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == sep -> { row += cell.toString(); cell.clear() }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && clean.getOrNull(i + 1) == '\n') i++
                    row += cell.toString(); cell.clear()
                    if (row.any { it.isNotBlank() }) rows += row
                    row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        row += cell.toString()
        if (row.any { it.isNotBlank() }) rows += row
        return rows
    }

    fun escape(v: String): String = if (v.any { it == ';' || it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
}
