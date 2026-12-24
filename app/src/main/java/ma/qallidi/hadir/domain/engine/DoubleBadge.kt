package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.realBadge
import java.time.Duration
import java.time.Instant

/**
 * One badge can be seen twice: the reader over Bluetooth when you walk up to it, then STid's success screen
 * once it worked. The second sighting must not count as the opposite move. Pure.
 */
object DoubleBadge {
    /** From walking up to the reader to STid's message: opening the app and holding the phone takes a while. */
    val WINDOW: Duration = Duration.ofSeconds(120)

    /** Two different witnesses this close together saw the same badge. The same witness twice is two badges. */
    fun same(lastVia: String, lastAt: Instant, via: String, at: Instant): Boolean =
        lastVia != via && Duration.between(lastAt, at).abs() <= WINDOW

    data class Repair(val removed: List<PresenceEvent>, val flipped: List<PresenceEvent>)

    /**
     * Doubles already stored in a day. After the first one, "in" and "out" were swapped for every badge that
     * followed, so those are turned back.
     * @param via what saw the badge at a given time ("reader", "screen").
     */
    fun repair(events: List<PresenceEvent>, via: Map<Instant, String>): Repair {
        val removed = mutableListOf<PresenceEvent>()
        val flipped = mutableListOf<PresenceEvent>()
        var lastBadge: Pair<String, Instant>? = null
        var direction: Direction? = null
        for (e in events) {
            val badgeAt = e.badgeAt
            val seenBy = badgeAt?.let { via[it] }
            if (e.realBadge && badgeAt != null && seenBy != null) {
                val last = lastBadge
                if (last != null && same(last.first, last.second, seenBy, badgeAt)) {
                    removed += e
                    continue
                }
                lastBadge = seenBy to badgeAt
                if (removed.isNotEmpty() && e.direction == direction) {
                    val turned = if (e.direction == Direction.IN) Direction.OUT else Direction.IN
                    flipped += e.copy(direction = turned)
                    direction = turned
                    continue
                }
            }
            direction = e.direction
        }
        return Repair(removed, flipped)
    }
}
