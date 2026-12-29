package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.realBadge
import java.time.Duration

/**
 * A move added by hand right next to a real badge is the same move: the badge gives the time, my word gives the
 * direction (a badge alone doesn't say in or out). Pure.
 */
object ManualMatch {
    fun repair(events: List<PresenceEvent>): DoubleBadge.Repair {
        val removed = mutableListOf<PresenceEvent>()
        val flipped = mutableListOf<PresenceEvent>()
        events.filter { it.realBadge }.forEach { badge ->
            val near = events.filter {
                it.manual && !it.realBadge && it !in removed && Duration.between(it.at, badge.at).abs() <= DoubleBadge.WINDOW
            }
            val said = near.map { it.direction }.distinct().singleOrNull() ?: return@forEach
            if (said != badge.direction) {
                // Turned back only if it then follows the move before it; otherwise these are two real moves.
                val start = minOf(badge.at, near.minOf { it.at })
                val before = events.lastOrNull { it.at.isBefore(start) && it !in removed }
                val previous = before?.let { b -> flipped.firstOrNull { it.id == b.id } ?: b }?.direction ?: Direction.OUT
                if (previous == said) return@forEach
                flipped += badge.copy(direction = said)
            }
            removed += near
        }
        return DoubleBadge.Repair(removed, flipped)
    }
}
