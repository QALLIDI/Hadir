package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lng: Double, val accuracyM: Float = 0f) {
    fun encode() = "$lat,$lng,$accuracyM"

    companion object {
        fun decode(s: String?): GeoPoint? = s?.split(',')?.mapNotNull { it.toDoubleOrNull() }
            ?.takeIf { it.size == 3 }?.let { GeoPoint(it[0], it[1], it[2].toFloat()) }
    }
}

/** The three places the user saved: the STid reader, their desk, and the company door after the reader. */
data class OfficePlaces(val reader: GeoPoint? = null, val desk: GeoPoint? = null, val door: GeoPoint? = null) {
    val canTellDirection get() = desk != null && door != null
}

/**
 * Tells an entry from an exit by where the phone is ~45 s after the badge: nearer the desk = entered,
 * nearer the door (or beyond it) = left. Indoor GPS is only good to 10–30 m, so when the fix can't
 * clearly separate desk and door the answer is null and the badge keeps its normal meaning.
 */
object OfficePositions {

    fun distanceM(a: GeoPoint, b: GeoPoint): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * asin(sqrt(h))
    }

    fun direction(fix: GeoPoint, places: OfficePlaces): Direction? {
        val desk = places.desk ?: return null
        val door = places.door ?: return null
        val gap = distanceM(desk, door)
        if (gap < 10) return null // too close together to ever tell apart
        val toDesk = distanceM(fix, desk)
        val toDoor = distanceM(fix, door)
        // Needs a clear lead: at least a quarter of the desk–door gap, and half the fix's own error.
        val margin = max(gap * 0.25, fix.accuracyM * 0.5)
        return when {
            abs(toDesk - toDoor) < margin -> null
            toDesk < toDoor -> Direction.IN
            else -> Direction.OUT
        }
    }

    /** A fix too vague to use at all (worse than the desk–door distance). */
    fun usable(fix: GeoPoint, places: OfficePlaces): Boolean {
        val desk = places.desk ?: return false
        val door = places.door ?: return false
        return fix.accuracyM <= max(35.0, distanceM(desk, door)).toFloat()
    }
}
