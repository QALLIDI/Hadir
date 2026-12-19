package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.DaySummary
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Interval
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.WorkRules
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
        val finished = !isInside && sorted.isNotEmpty() && (targetReached || rules.dayEnded)
        if (finished) {
            // After the last exit of a finished day you're simply gone home: not "outside", not lunch.
            outs.removeLastOrNull()?.let { outside = outside.minus(it.duration) }
        }
        val remaining = rules.dailyTarget.minus(insideMinutes).let { if (it.isNegative) Duration.ZERO else it }

        val lunch = outs.firstOrNull { o ->
            val t = o.start.atZone(zone).toLocalTime()
            !t.isBefore(rules.lunchWindowStart) && !t.isAfter(rules.lunchWindowEnd) &&
                (o.open || o.duration >= rules.minLunch)
        }
        val lunchStillToCome = rules.expectLunch && lunch == null && now.atZone(zone).toLocalTime().isBefore(rules.lunchWindowEnd)
        val doneAt = if (isInside && !remaining.isZero) {
            now.plus(remaining).plus(if (lunchStillToCome) rules.lunchLimit else Duration.ZERO)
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
            lunchIncludedInDoneAt = doneAt != null && lunchStillToCome,
            finished = finished,
        )
    }
}
