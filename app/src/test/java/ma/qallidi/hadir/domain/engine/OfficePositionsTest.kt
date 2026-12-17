package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficePositionsTest {
    // ~1e-5 degrees of latitude ≈ 1.11 m. Desk 40 m north of the door, reader in between.
    private val door = GeoPoint(33.590000, -7.610000)
    private val reader = GeoPoint(33.590090, -7.610000)
    private val desk = GeoPoint(33.590360, -7.610000)
    private val places = OfficePlaces(reader, desk, door)
    private fun north(m: Double, acc: Float = 8f) = GeoPoint(33.590000 + m / 111_195.0, -7.610000, acc)

    @Test fun `distance is right`() {
        assertEquals(40.0, OfficePositions.distanceM(door, desk), 0.5)
    }

    @Test fun `near the desk after badging is an entry`() {
        assertEquals(Direction.IN, OfficePositions.direction(north(36.0), places))
    }

    @Test fun `at or beyond the door is an exit`() {
        assertEquals(Direction.OUT, OfficePositions.direction(north(2.0), places))
        assertEquals(Direction.OUT, OfficePositions.direction(north(-30.0), places))
    }

    @Test fun `halfway or a vague fix cannot tell`() {
        assertNull(OfficePositions.direction(north(20.0), places))
        assertNull(OfficePositions.direction(north(30.0, acc = 40f), places))
        assertFalse(OfficePositions.usable(north(30.0, acc = 60f), places))
        assertTrue(OfficePositions.usable(north(30.0, acc = 12f), places))
    }

    @Test fun `places round-trip as text`() {
        assertEquals(desk, GeoPoint.decode(desk.encode()))
        assertNull(GeoPoint.decode("nonsense"))
        assertFalse(OfficePlaces(desk = desk).canTellDirection)
    }
}
