package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.PeriodTotals
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.RamadanPeriod
import ma.qallidi.hadir.domain.model.ScheduleSettings
import ma.qallidi.hadir.domain.model.WorkRules
import ma.qallidi.hadir.domain.model.Direction
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Decides each day's type and target (DAT §2.1), then turns events into history. Pure. */
object DayPlanner {

    /** Priority: what the user chose › public holiday › work week. Ramadan changes the target of work days. */
    fun plan(
        date: LocalDate,
        userType: DayType?,
        holidays: Map<LocalDate, String>,
        ramadan: List<RamadanPeriod>,
        schedule: ScheduleSettings,
    ): DayPlan {
        val holiday = holidays[date]
        val type = userType ?: when {
            holiday != null -> DayType.HOLIDAY
            date.dayOfWeek in schedule.workDays -> DayType.WORK
            else -> DayType.OFF
        }
        val period = if (schedule.ramadanEnabled) ramadan.firstOrNull { date in it } else null
        val target = when {
            type != DayType.WORK -> 0
            period != null -> period.targetMinutes
            else -> schedule.dailyTargetMinutes
        }
        return DayPlan(date, type, target, holiday, ramadan = period != null, userSet = userType != null)
    }

    /** Today's rules: target from the plan, no lunch expected during Ramadan. */
    fun rulesFor(plan: DayPlan, base: WorkRules): WorkRules =
        base.copy(
            dailyTarget = Duration.ofMinutes(plan.targetMinutes.toLong()),
            expectLunch = !plan.ramadan,
            dayEnded = plan.date in base.endedDays,
        )

    /**
     * Figures for one day. Today is measured up to [now]; a past day that ends inside is measured up to its
     * last event (never to midnight) and flagged [DayRecord.missingExit].
     */
    fun record(plan: DayPlan, events: List<PresenceEvent>, now: Instant, zone: ZoneId, base: WorkRules): DayRecord {
        val sorted = events.sortedBy { it.at }
        val today = now.atZone(zone).toLocalDate()
        val rules = rulesFor(plan, base)
        val endsInside = sorted.lastOrNull()?.direction == Direction.IN
        val missingExit = plan.date.isBefore(today) && endsInside
        val measureAt = when {
            plan.date.isBefore(today) -> sorted.lastOrNull()?.at ?: now
            else -> now
        }
        val s = DayCalculator.summarize(sorted, measureAt, zone, rules)
        fun t(i: Instant?) = i?.atZone(zone)?.toLocalTime()
        return DayRecord(
            plan = plan,
            insideMinutes = s.inside.toMinutes().toInt(),
            outsideMinutes = s.outside.toMinutes().toInt(),
            lunchMinutes = s.lunch?.duration?.toMinutes()?.toInt(),
            firstIn = t(sorted.firstOrNull { it.direction == Direction.IN }?.at),
            lastOut = t(sorted.lastOrNull { it.direction == Direction.OUT }?.at?.takeIf { !endsInside }),
            lunchOut = t(s.lunch?.start),
            lunchIn = t(s.lunch?.takeIf { !it.open }?.end),
            events = sorted.size,
            manualEvents = sorted.count { it.manual },
            missingExit = missingExit,
            firstInBadged = sorted.firstOrNull { it.direction == Direction.IN }?.let { it.badgeAt != null && !it.manual } == true,
            allBadged = sorted.isNotEmpty() && sorted.all { it.badgeAt != null && !it.manual },
            finished = s.finished || (plan.date.isBefore(today) && sorted.isNotEmpty() && !endsInside),
            endedEarly = rules.dayEnded && s.finished && !s.remaining.isZero,
            lunchLimitMinutes = rules.lunchLimit.toMinutes().toInt(),
        )
    }

    fun totals(days: List<DayRecord>): PeriodTotals {
        val work = days.filter { it.plan.type == DayType.WORK && it.tracked }
        val present = days.filter { it.insideMinutes > 0 }
        val lunches = present.mapNotNull { it.lunchMinutes }
        return PeriodTotals(
            insideMinutes = days.sumOf { it.insideMinutes },
            targetMinutes = work.sumOf { it.plan.targetMinutes },
            balanceMinutes = days.sumOf { it.balanceMinutes },
            workDays = work.size,
            daysPresent = present.size,
            avgLunchMinutes = lunches.takeIf { it.isNotEmpty() }?.average()?.toInt(),
            avgArrival = averageTime(present.mapNotNull { it.firstIn }),
            avgDeparture = averageTime(present.mapNotNull { it.lastOut }),
            leaveDays = days.count { it.plan.type == DayType.LEAVE },
            sickDays = days.count { it.plan.type == DayType.SICK },
            holidays = days.count { it.plan.type == DayType.HOLIDAY },
            remoteDays = days.count { it.plan.type == DayType.REMOTE },
        )
    }

    private fun averageTime(times: List<LocalTime>): LocalTime? =
        times.takeIf { it.isNotEmpty() }?.map { it.toSecondOfDay() }?.average()?.toLong()?.let(LocalTime::ofSecondOfDay)
}
