package ma.qallidi.hadir.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoroccoCalendarTest {

    @Test fun `fixed holidays, Unity Day from 2026 only`() {
        val h26 = MoroccoCalendar.holidays(2026)
        assertEquals("Green March", h26[LocalDate.of(2026, 11, 6)])
        assertEquals("Unity Day", h26[LocalDate.of(2026, 10, 31)])
        assertFalse(LocalDate.of(2025, 10, 31) in MoroccoCalendar.holidays(2025))
    }

    @Test fun `islamic holidays follow the hijri calendar and the offset`() {
        assertEquals("Eid al-Adha", MoroccoCalendar.holidays(2026, 0)[LocalDate.of(2026, 5, 27)])
        assertEquals("Eid al-Adha", MoroccoCalendar.holidays(2026, 1)[LocalDate.of(2026, 5, 28)])
        assertTrue(MoroccoCalendar.holidays(2026, 0).values.count { it.startsWith("Eid al-Fitr") } == 2)
    }

    @Test fun `ramadan estimate`() {
        assertEquals(LocalDate.of(2027, 2, 8) to LocalDate.of(2027, 3, 8), MoroccoCalendar.ramadan(2027, 0))
        assertEquals(LocalDate.of(2026, 2, 19), MoroccoCalendar.ramadan(2026, 1)?.first)
    }
}
