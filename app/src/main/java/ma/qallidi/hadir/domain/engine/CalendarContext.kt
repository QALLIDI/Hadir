package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.RamadanPeriod
import ma.qallidi.hadir.domain.model.ScheduleSettings
import java.time.LocalDate

/** Everything needed to plan any day. Holidays and Ramadan estimates are computed once per year. */
class CalendarContext(
    val userTypes: Map<LocalDate, DayType>,
    storedRamadan: List<RamadanPeriod>,
    val schedule: ScheduleSettings,
    val hijriOffset: Int,
) {
    private val stored = storedRamadan.associateBy { it.year }
    private val holidayCache = HashMap<Int, Map<LocalDate, String>>()
    private val ramadanCache = HashMap<Int, RamadanPeriod?>()

    fun holidays(year: Int): Map<LocalDate, String> = holidayCache.getOrPut(year) { MoroccoCalendar.holidays(year, hijriOffset) }

    /** The user's saved dates win; otherwise the Hijri estimate (not confirmed). */
    fun ramadan(year: Int): RamadanPeriod? = stored[year] ?: ramadanCache.getOrPut(year) {
        MoroccoCalendar.ramadan(year, hijriOffset)?.let { (start, end) ->
            RamadanPeriod(year, start, end, schedule.ramadanTargetMinutes, confirmed = false)
        }
    }

    fun plan(date: LocalDate): DayPlan = DayPlanner.plan(
        date,
        userTypes[date],
        holidays(date.year),
        listOfNotNull(ramadan(date.year), ramadan(date.year - 1)),
        schedule,
    )
}
