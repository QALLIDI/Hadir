package ma.qallidi.hadir.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** What a day is supposed to be. Only WORK has a target; the others are balance-neutral. */
enum class DayType { WORK, REMOTE, LEAVE, SICK, HOLIDAY, OFF }

data class RamadanPeriod(
    val year: Int,
    val start: LocalDate,
    val end: LocalDate,
    val targetMinutes: Int,
    /** False while the dates are only the Hijri estimate. */
    val confirmed: Boolean,
) {
    operator fun contains(day: LocalDate) = !day.isBefore(start) && !day.isAfter(end)
}

data class ScheduleSettings(
    val workDays: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
    ),
    val dailyTargetMinutes: Int = 480,
    val ramadanEnabled: Boolean = true,
    val ramadanTargetMinutes: Int = 360,
)

data class DayPlan(
    val date: LocalDate,
    val type: DayType,
    val targetMinutes: Int,
    val holidayName: String?,
    val ramadan: Boolean,
    /** True when the user chose the type; false when it comes from the week, holidays or Ramadan. */
    val userSet: Boolean,
)

/** One day of history: the plan plus what Hadir measured. */
data class DayRecord(
    val plan: DayPlan,
    val insideMinutes: Int,
    val outsideMinutes: Int,
    val lunchMinutes: Int?,
    val firstIn: LocalTime?,
    val lastOut: LocalTime?,
    val lunchOut: LocalTime?,
    val lunchIn: LocalTime?,
    val events: Int,
    val manualEvents: Int,
    /** Past day that ended "inside": the exit was never recorded. */
    val missingExit: Boolean,
    /** False for days before Hadir was installed: they don't count in targets or balance. */
    val tracked: Boolean = true,
    /** v2 game: the first entry of the day was a real badge (not GPS only, not manual). */
    val firstInBadged: Boolean = false,
    /** v2 game: every entry and exit of the day has a badge and none is manual. */
    val allBadged: Boolean = false,
    /** The day is over: left after the target, ended with "Finish the day", or a past day with a recorded exit. */
    val finished: Boolean = false,
    /** Ended early with "Finish the day" before reaching the target. */
    val endedEarly: Boolean = false,
    /** Lunch limit of this day, in minutes (v2 game "Lunch kept"). */
    val lunchLimitMinutes: Int = 30,
) {
    val date: LocalDate get() = plan.date

    /** Balance counts tracked work days only; a leave, holiday or day before Hadir never makes you owe time. */
    val balanceMinutes: Int get() = if (plan.type == DayType.WORK && tracked) insideMinutes - plan.targetMinutes else 0
}

data class PeriodTotals(
    val insideMinutes: Int,
    val targetMinutes: Int,
    val balanceMinutes: Int,
    val workDays: Int,
    val daysPresent: Int,
    val avgLunchMinutes: Int?,
    val avgArrival: LocalTime?,
    val avgDeparture: LocalTime?,
    val leaveDays: Int,
    val sickDays: Int,
    val holidays: Int,
    val remoteDays: Int,
)
