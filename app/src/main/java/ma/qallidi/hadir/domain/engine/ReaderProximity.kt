package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Duration
import java.time.Instant

/**
 * STid only vibrates when you badge, so Hadir infers the badge from being right next to the office
 * STid reader (Bluetooth signal strength). Pure state machine:
 * a badge is emitted when the signal becomes strong after you were away from the reader.
 */
data class ReaderRules(
    /** dBm: stronger (closer to 0) than this means "at the reader". */
    val thresholdDbm: Int = -70,
    /** No strong signal for this long = you walked away. */
    val leaveAfter: Duration = Duration.ofSeconds(45),
    /** Never two badges closer than this. */
    val minGap: Duration = Duration.ofSeconds(90),
)

data class ReaderState(val near: Boolean = false, val lastStrongAt: Instant? = null, val lastBadgeAt: Instant? = null)

object ReaderProximity {

    /** @return the new state and whether this sample is a badge. */
    fun onSample(state: ReaderState, rssi: Int, at: Instant, rules: ReaderRules = ReaderRules()): Pair<ReaderState, Boolean> {
        val awayLongEnough = state.lastStrongAt == null || Duration.between(state.lastStrongAt, at) > rules.leaveAfter
        if (rssi < rules.thresholdDbm) {
            return (if (state.near && awayLongEnough) state.copy(near = false) else state) to false
        }
        val approach = !state.near || awayLongEnough
        val gapOk = state.lastBadgeAt == null || Duration.between(state.lastBadgeAt, at) >= rules.minGap
        val badge = approach && gapOk
        return ReaderState(near = true, lastStrongAt = at, lastBadgeAt = if (badge) at else state.lastBadgeAt) to badge
    }

    /**
     * A reader badge confirms an entry/exit; it never creates one (walking past the reader inside the building
     * must not flip you outside). Returns the event to mark, if one is within the merge window before or after.
     */
    fun eventToConfirm(events: List<PresenceEvent>, badgeAt: Instant, rules: WorkRules = WorkRules()): PresenceEvent? =
        events.lastOrNull()?.takeIf {
            it.badgeAt == null && Duration.between(it.at, badgeAt).abs() <= rules.mergeWindow
        }

    fun confirmed(event: PresenceEvent, badgeAt: Instant): PresenceEvent =
        event.copy(badgeAt = badgeAt, sources = event.sources + SignalSource.STID)
}
