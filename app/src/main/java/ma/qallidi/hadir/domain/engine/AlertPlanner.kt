package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.acknowledged
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class AlertType { LUNCH_WARNING, LUNCH_EXCEEDED, TARGET_REACHED, MISSED_BADGE }

data class PlannedAlert(val type: AlertType, val at: Instant)

/**
 * Decides when time-based alerts should fire (DAT §4.1 step 3–4). Pure: the Android side only
 * schedules what [plan] returns and, when an alarm fires, re-checks [isDue] against the current log,
 * so an alarm made stale by a later event does nothing.
 */
object AlertPlanner {

    fun plan(events: List<PresenceEvent>, now: Instant, zone: ZoneId, rules: WorkRules = WorkRules()): List<PlannedAlert> {
        val s = DayCalculator.summarize(events, now, zone, rules)
        val out = mutableListOf<PlannedAlert>()

        s.lunch?.takeIf { it.open && rules.expectLunch }?.let { lunch ->
            out += PlannedAlert(AlertType.LUNCH_WARNING, lunch.start.plus(rules.lunchLimit).minus(rules.lunchWarning))
            out += PlannedAlert(AlertType.LUNCH_EXCEEDED, lunch.start.plus(rules.lunchLimit))
        }
        if (s.isInside && !rules.dailyTarget.isZero && s.inside < rules.dailyTarget) {
            out += PlannedAlert(AlertType.TARGET_REACHED, now.plus(rules.dailyTarget.minus(s.inside)))
        }
        events.maxByOrNull { it.at }?.let { last ->
            if (!last.acknowledged) out += PlannedAlert(AlertType.MISSED_BADGE, last.at.plus(rules.missedBadgeDelay))
        }
        return out.filter { it.at.isAfter(now) }
    }

    fun isDue(type: AlertType, events: List<PresenceEvent>, now: Instant, zone: ZoneId, rules: WorkRules = WorkRules()): Boolean {
        val s = DayCalculator.summarize(events, now, zone, rules)
        val lunchElapsed: Duration? = s.lunch?.takeIf { it.open && rules.expectLunch }?.duration
        return when (type) {
            AlertType.LUNCH_WARNING -> lunchElapsed != null &&
                lunchElapsed >= rules.lunchLimit.minus(rules.lunchWarning) && lunchElapsed < rules.lunchLimit
            AlertType.LUNCH_EXCEEDED -> lunchElapsed != null && lunchElapsed >= rules.lunchLimit
            AlertType.TARGET_REACHED -> !rules.dailyTarget.isZero && s.inside >= rules.dailyTarget
            AlertType.MISSED_BADGE -> events.maxByOrNull { it.at }?.let { FusionEngine.missedBadgeDue(it, now, rules) } == true
        }
    }
}
