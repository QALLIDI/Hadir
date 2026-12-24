package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.PresenceEvent
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** The history as text for Excel (`;` separated, UTF-8 with BOM). Pure. */
object HistoryCsv {
    private val hm = DateTimeFormatter.ofPattern("HH:mm")

    /** Two sections: one line per day, then one line per entry/exit. */
    fun days(days: List<DayRecord>, events: List<PresenceEvent>, zone: ZoneId): String = build {
        line("date", "type", "first_in", "lunch_out", "lunch_in", "last_out", "inside_min", "target_min", "balance_min", "manual_events", "missing_exit", "holiday")
        days.forEach { d ->
            line(
                d.date.toString(), d.plan.type.name, t(d.firstIn), t(d.lunchOut), t(d.lunchIn), t(d.lastOut),
                d.insideMinutes.toString(), d.plan.targetMinutes.toString(), d.balanceMinutes.toString(),
                d.manualEvents.toString(), d.missingExit.toString(), d.plan.holidayName.orEmpty(),
            )
        }
        append("\r\n")
        line("date", "time", "direction", "badge_time", "sources", "manual", "reason")
        events.sortedBy { it.at }.forEach { e ->
            val z = e.at.atZone(zone)
            line(
                z.toLocalDate().toString(), z.toLocalTime().withNano(0).toString(), e.direction.name,
                e.badgeAt?.atZone(zone)?.toLocalTime()?.withNano(0)?.toString().orEmpty(),
                e.sources.joinToString("+") { it.name }, e.manual.toString(), e.reason.orEmpty(),
            )
        }
    }

    /** One line per month, oldest first. */
    fun months(months: List<Pair<YearMonth, List<DayRecord>>>): String = build {
        line("month", "work_days", "days_present", "inside", "target", "balance", "avg_arrival", "avg_departure", "avg_lunch_min", "leave", "sick", "holidays")
        months.forEach { (month, days) ->
            val p = DayPlanner.totals(days)
            line(
                month.toString(), p.workDays.toString(), p.daysPresent.toString(),
                hours(p.insideMinutes), hours(p.targetMinutes), hours(p.balanceMinutes),
                t(p.avgArrival), t(p.avgDeparture), p.avgLunchMinutes?.toString().orEmpty(),
                p.leaveDays.toString(), p.sickDays.toString(), p.holidays.toString(),
            )
        }
    }

    /** 9750 → "162:30", -75 → "-1:15". */
    fun hours(minutes: Int): String {
        val m = abs(minutes)
        return (if (minutes < 0) "-" else "") + "${m / 60}:${(m % 60).toString().padStart(2, '0')}"
    }

    private fun build(block: StringBuilder.() -> Unit) = StringBuilder("\uFEFF").apply(block).toString()
    private fun StringBuilder.line(vararg v: String) { append(v.joinToString(";") { Csv.escape(it) }).append("\r\n") }
    private fun t(time: LocalTime?) = time?.format(hm).orEmpty()
}
