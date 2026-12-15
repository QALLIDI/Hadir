package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Duration
import java.time.Instant

/** What applying one signal did to the day's presence events. */
sealed interface FusionChange {
    data class Added(val event: PresenceEvent) : FusionChange
    data class Merged(val before: PresenceEvent, val after: PresenceEvent) : FusionChange
    data class FlapCancelled(val removed: PresenceEvent) : FusionChange
    data class Ignored(val reason: String) : FusionChange
}

/**
 * Turns raw signals into presence events (DAT §4.1). Pure and deterministic.
 *
 * - A signal within [WorkRules.mergeWindow] of the last event in the same direction is merged into it.
 * - A badge with no direction attaches to the last un-badged event within the merge window;
 *   otherwise it means IN when outside and OUT when inside.
 * - An exit followed by an entry within [WorkRules.flapThreshold] (no badge, not manual) is GPS drift:
 *   the exit is cancelled.
 */
object FusionEngine {

    fun isInside(events: List<PresenceEvent>): Boolean = events.lastOrNull()?.direction == Direction.IN

    fun apply(events: List<PresenceEvent>, signal: Signal, rules: WorkRules = WorkRules()): FusionChange {
        val last = events.lastOrNull()
        val isBadge = signal.kind == SignalKind.BADGE
        val withinMerge = last != null && !signal.at.isBefore(last.at) &&
            Duration.between(last.at, signal.at) <= rules.mergeWindow

        if (isBadge && withinMerge && last!!.badgeAt == null) {
            val after = last.copy(badgeAt = signal.at, sources = last.sources + signal.source)
            return FusionChange.Merged(last, after)
        }

        val direction = when (signal.kind) {
            SignalKind.ENTER -> Direction.IN
            SignalKind.EXIT -> Direction.OUT
            SignalKind.BADGE -> if (isInside(events)) Direction.OUT else Direction.IN
        }

        if (withinMerge && last!!.direction == direction) {
            val after = last.copy(
                sources = last.sources + signal.source,
                badgeAt = last.badgeAt ?: if (isBadge) signal.at else null,
            )
            return FusionChange.Merged(last, after)
        }

        if (direction == Direction.IN && last != null && last.direction == Direction.OUT &&
            last.badgeAt == null && !last.manual &&
            Duration.between(last.at, signal.at) < rules.flapThreshold
        ) {
            return FusionChange.FlapCancelled(last)
        }

        if (last == null && direction == Direction.OUT) return FusionChange.Ignored("exit before any entry today")
        if (last != null && last.direction == direction) return FusionChange.Ignored("duplicate ${direction.name}")

        return FusionChange.Added(
            PresenceEvent(
                direction = direction,
                at = signal.at,
                badgeAt = if (isBadge) signal.at else null,
                sources = setOf(signal.source),
            ),
        )
    }

    /** The missed-badge alert is due for [event] at [now] (DAT §4.1 step 4). */
    fun missedBadgeDue(event: PresenceEvent, now: Instant, rules: WorkRules = WorkRules()): Boolean =
        event.badgeAt == null && !event.manual && !now.isBefore(event.at.plus(rules.missedBadgeDelay))
}
