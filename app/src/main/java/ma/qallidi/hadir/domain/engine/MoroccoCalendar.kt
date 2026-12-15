package ma.qallidi.hadir.domain.engine

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * Moroccan public holidays. Fixed dates are exact; Islamic dates come from the Umm al-Qura Hijri
 * calendar and are estimates (Morocco follows moon sighting, often one day later): [hijriOffsetDays]
 * shifts them, and any day can still be overridden in the Calendar.
 */
object MoroccoCalendar {

    private val fixed = listOf(
        Triple(1, 1, "New Year"),
        Triple(1, 11, "Independence Manifesto"),
        Triple(1, 14, "Amazigh New Year"),
        Triple(5, 1, "Labour Day"),
        Triple(7, 30, "Throne Day"),
        Triple(8, 14, "Oued Ed-Dahab Day"),
        Triple(8, 20, "Revolution of the King and the People"),
        Triple(8, 21, "Youth Day"),
        Triple(10, 31, "Unity Day"), // Aid Al Wahda, from 2026
        Triple(11, 6, "Green March"),
        Triple(11, 18, "Independence Day"),
    )

    /** Hijri month/day pairs and names; two-day holidays are listed twice. */
    private val islamic = listOf(
        Triple(10, 1, "Eid al-Fitr"),
        Triple(10, 2, "Eid al-Fitr (2nd day)"),
        Triple(12, 10, "Eid al-Adha"),
        Triple(12, 11, "Eid al-Adha (2nd day)"),
        Triple(1, 1, "Islamic New Year"),
        Triple(3, 12, "Mawlid"),
        Triple(3, 13, "Mawlid (2nd day)"),
    )

    fun holidays(year: Int, hijriOffsetDays: Int = 0): Map<LocalDate, String> {
        val out = sortedMapOf<LocalDate, String>()
        fixed.forEach { (m, d, name) ->
            if (m == 10 && d == 31 && year < 2026) return@forEach
            out[LocalDate.of(year, m, d)] = name
        }
        // Hijri years that overlap this Gregorian year.
        hijriYearsOverlapping(year).forEach { hy ->
            islamic.forEach { (m, d, name) ->
                hijri(hy, m, d, hijriOffsetDays)?.takeIf { it.year == year }?.let { out[it] = name }
            }
        }
        return out
    }

    /** Estimated first and last day of the Ramadan that starts in [year]. */
    fun ramadan(year: Int, hijriOffsetDays: Int = 0): Pair<LocalDate, LocalDate>? {
        for (hy in hijriYearsOverlapping(year)) {
            val start = hijri(hy, 9, 1, hijriOffsetDays) ?: continue
            if (start.year != year) continue
            val shawwal = hijri(hy, 10, 1, hijriOffsetDays) ?: continue
            return start to shawwal.minusDays(1)
        }
        return null
    }

    private fun hijriYearsOverlapping(year: Int): List<Int> = try {
        val a = HijrahDate.from(LocalDate.of(year, 1, 1)).get(ChronoField.YEAR)
        val b = HijrahDate.from(LocalDate.of(year, 12, 31)).get(ChronoField.YEAR)
        (a..b).toList()
    } catch (e: Exception) {
        emptyList() // outside the supported Hijri range
    }

    private fun hijri(year: Int, month: Int, day: Int, offset: Int): LocalDate? = try {
        LocalDate.from(HijrahDate.of(year, month, day)).plusDays(offset.toLong())
    } catch (e: Exception) {
        null
    }
}
