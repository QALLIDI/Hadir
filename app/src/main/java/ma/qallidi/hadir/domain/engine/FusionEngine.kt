package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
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
 * - The reader (Bluetooth) only times a move GPS or Wi-Fi detected. It makes one by itself only when STid's screen
 *   can't be read ([WorkRules.readerAlone]), and never proves a badge. STid's success screen within
 *   [DoubleBadge.WINDOW] is the same pass: the event takes the screen's time and becomes a real badge.
 * - A detection that arrives late, older than the last event, never adds a move.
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

        // Signals can arrive late (GPS above all): stamped before the last event although we hear of them after it.
        val late = last != null && signal.at.isBefore(last.at)
        val lateBy = if (late) Duration.between(signal.at, last!!.at) else Duration.ZERO
        val previous = events.getOrNull(events.size - 2)

        val stid = signal.source == SignalSource.STID
        val samePass = last != null && Duration.between(last.at, signal.at).abs() <= DoubleBadge.WINDOW

        // The reader noticed the phone just after the screen gave the badge: one more witness, nothing moves.
        if (isBadge && !stid && last != null && last.realBadge && samePass) {
            return FusionChange.Merged(last, last.copy(sources = last.sources + signal.source))
        }

        // I just added this move by hand and the badge comes with it: same move, my direction, the badge's time.
        if (isBadge && last != null && last.manual && !last.realBadge &&
            Duration.between(last.at, signal.at).abs() <= rules.mergeWindow &&
            (!late || previous == null || previous.at.isBefore(signal.at))
        ) {
            val sources = last.sources + signal.source
            return FusionChange.Merged(
                last,
                if (stid) last.copy(at = signal.at, badgeAt = signal.at, sources = sources, manual = false) else last.copy(sources = sources),
            )
        }

        val confirmsDetected = isBadge && last != null && !last.realBadge && !last.manual &&
            if (last.sources == setOf(SignalSource.READER)) {
                // Later than that, it's the next pass at the reader: a new move.
                stid && samePass && (previous == null || previous.at.isBefore(signal.at))
            } else if (late) {
                // The badge a few moments before GPS noticed the same move.
                lateBy <= rules.mergeWindow && (previous == null || previous.at.isBefore(signal.at))
            } else {
                Duration.between(last.at, signal.at) <= rules.badgeConfirmWindow
            }
        // STid's screen is being read, and it said nothing: walking past the reader is not an entry or an exit.
        if (isBadge && !stid && !rules.readerAlone && !confirmsDetected) {
            return FusionChange.Ignored("near the reader, no badge seen on STid's screen")
        }
        if (confirmsDetected) {
            val detected = last!!
            val after = detected.copy(at = signal.at, badgeAt = if (stid) signal.at else null, sources = detected.sources + signal.source)
            return FusionChange.Merged(detected, after)
        }

        val direction = when (signal.kind) {
            SignalKind.ENTER -> Direction.IN
            SignalKind.EXIT -> Direction.OUT
            SignalKind.BADGE -> if (isInside(events)) Direction.OUT else Direction.IN
        }

        // A late detection never makes a new move: slipped in before the last event, it would always leave two
        // entries (or two exits) in a row. It only backs up that event when it is the same move.
        if (late && !isBadge) {
            if (last!!.direction == direction && !last.manual && lateBy <= rules.mergeWindow) {
                return FusionChange.Merged(last, last.copy(sources = last.sources + signal.source))
            }
            return FusionChange.Ignored("late ${signal.source.name} signal, older than the last move")
        }

        if (withinMerge && last!!.direction == direction) {
            val firstBadge = isBadge && !last.realBadge
            val after = last.copy(
                at = if (firstBadge) signal.at else last.at,
                sources = last.sources + signal.source,
                badgeAt = last.badgeAt ?: if (stid && isBadge) signal.at else null,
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
                badgeAt = if (stid && isBadge) signal.at else null,
                sources = setOf(signal.source),
            ),
        )
    }

    /**
     * Events that repeat the direction of the one before them and were only detected (no badge, nothing by
     * hand): leftovers of late GPS signals. Dropping them never changes the hours, only the list.
     */
    fun redundant(events: List<PresenceEvent>): List<PresenceEvent> {
        val dropped = mutableListOf<PresenceEvent>()
        var kept: PresenceEvent? = null
        for (e in events) {
            if (kept?.direction == e.direction && !e.acknowledged) dropped += e else kept = e
        }
        return dropped
    }

    /** The missed-badge alert is due for [event] at [now] (DAT §4.1 step 4). */
    fun missedBadgeDue(event: PresenceEvent, now: Instant, rules: WorkRules = WorkRules()): Boolean =
        !event.acknowledged && !now.isBefore(event.at.plus(rules.missedBadgeDelay))
}
