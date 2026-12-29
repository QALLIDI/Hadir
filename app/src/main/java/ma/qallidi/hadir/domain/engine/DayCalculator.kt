package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DaySummary
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Interval
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.WorkRules
import ma.qallidi.hadir.domain.model.realBadge
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Derives a day's figures from its presence events (DAT §4.1 step 5). Pure: inject `now` and `zone`. */
object DayCalculator {

    fun summarize(
        events: List<PresenceEvent>,
        now: Instant,
        zone: ZoneId,
        rules: WorkRules = WorkRules(),
    ): DaySummary {
        val sorted = events.sortedBy { it.at }
        var inside = Duration.ZERO
        var outside = Duration.ZERO
        val outs = mutableListOf<Interval>()

        sorted.forEachIndexed { i, e ->
            val next = sorted.getOrNull(i + 1)
            val end = next?.at ?: now
            val d = if (end.isAfter(e.at)) Duration.between(e.at, end) else Duration.ZERO
            when (e.direction) {
                Direction.IN -> inside = inside.plus(d)
                Direction.OUT -> {
                    outside = outside.plus(d)
                    outs += Interval(e.at, maxOf(end, e.at), open = next == null)
                }
            }
        }

        val isInside = sorted.lastOrNull()?.direction == Direction.IN
        // Whole minutes everywhere, so "done" + "remaining" always equals the target.
        val insideMinutes = Duration.ofMinutes(inside.toMinutes())
        val targetReached = !rules.dailyTarget.isZero && insideMinutes >= rules.dailyTarget
        // Derived, never stored: a new entry makes the last move an IN, which reopens the day by itself.
        val autoEnded = !isInside && rules.autoEndAfter != null &&
            sorted.lastOrNull()?.let { !now.isBefore(it.at.plus(rules.autoEndAfter)) } == true
        val finished = !isInside && sorted.isNotEmpty() && (targetReached || rules.dayEnded || autoEnded)
        if (finished) {
            // After the last exit of a finished day you're simply gone home: not "outside", not lunch.
            outs.removeLastOrNull()?.let { outside = outside.minus(it.duration) }
        }
        val remaining = rules.dailyTarget.minus(insideMinutes).let { if (it.isNegative) Duration.ZERO else it }

        // A break over 30 min also closes the day, so "over" needs more: hours done, "Finish the day", or an afternoon exit.
        // And a sure exit: GPS drift at the office must not silence the real badge that follows.
        val last = sorted.lastOrNull()
        val sureExit = last != null && (last.realBadge || last.manual || rules.dayEnded || autoEnded)
        val over = finished && sureExit && (
            remaining.isZero || rules.dayEnded ||
                last?.at?.atZone(zone)?.toLocalTime()?.isAfter(rules.lunchWindowEnd) == true
            )

        val lunch = outs.firstOrNull { o ->
            val t = o.start.atZone(zone).toLocalTime()
            !t.isBefore(rules.lunchWindowStart) && !t.isAfter(rules.lunchWindowEnd) &&
                (o.open || o.duration >= rules.minLunch)
        }
        // No break is owed, so none is added in advance; one that is taken pushes the finish back by itself.
        val doneAt = if (isInside && !remaining.isZero) {
            now.plus(remaining)
        } else {
            null
        }

        return DaySummary(
            inside = inside,
            outside = outside,
            lunch = lunch,
            isInside = isInside,
            currentSince = sorted.lastOrNull()?.at,
            remaining = remaining,
            doneAt = doneAt,
            finished = finished,
            autoEnded = autoEnded,
            over = over,
        )
    }
}
