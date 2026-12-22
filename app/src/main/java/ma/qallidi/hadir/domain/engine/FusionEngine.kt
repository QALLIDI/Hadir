package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.WorkRules
import ma.qallidi.hadir.domain.model.realBadge
import ma.qallidi.hadir.domain.model.acknowledged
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
 * - The badge time is the real time. GPS, Wi-Fi and other signals only detect an entry or exit:
 *   when a badge joins an event that was only detected, the event moves to the badge time.
 * - A badge attaches to the last event that was only detected (no badge yet) if it comes within
 *   [WorkRules.badgeConfirmWindow];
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

        val confirmsDetected = isBadge && last != null && !last.realBadge && !last.manual &&
            !signal.at.isBefore(last.at) && Duration.between(last.at, signal.at) <= rules.badgeConfirmWindow
        if (confirmsDetected) {
            val detected = last!!
            val after = detected.copy(at = signal.at, badgeAt = signal.at, sources = detected.sources + signal.source)
            return FusionChange.Merged(detected, after)
        }

        val direction = when (signal.kind) {
            SignalKind.ENTER -> Direction.IN
            SignalKind.EXIT -> Direction.OUT
            SignalKind.BADGE -> if (isInside(events)) Direction.OUT else Direction.IN
        }

        if (withinMerge && last!!.direction == direction) {
            val firstBadge = isBadge && !last.realBadge
            val after = last.copy(
                at = if (firstBadge) signal.at else last.at,
                sources = last.sources + signal.source,
                badgeAt = last.badgeAt ?: if (isBadge) signal.at else null,
            )
            return FusionChange.Merged(last, after)
        }

        if (direction == Direction.IN && last != null && last.direction == Direction.OUT &&
            !last.acknowledged &&
            Duration.between(last.at, signal.at) < rules.flapThreshold
        ) {
            return FusionChange.FlapCancelled(last)
        }

        // The complementary case: after a CONFIRMED exit (a badge, or one I added by hand), a GPS/Wi-Fi
        // re-entry this soon is boundary drift from lingering near the reader — e.g. waiting for a friend
        // just outside. The exit was real, so keep it and ignore the blip instead of reopening the day.
        if (direction == Direction.IN && !isBadge && last != null && last.direction == Direction.OUT &&
            last.acknowledged && !signal.at.isBefore(last.at) &&
            Duration.between(last.at, signal.at) < rules.lingerWindow
        ) {
            return FusionChange.Ignored("lingering near the reader after a confirmed exit")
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
        !event.acknowledged && !now.isBefore(event.at.plus(rules.missedBadgeDelay))
}
