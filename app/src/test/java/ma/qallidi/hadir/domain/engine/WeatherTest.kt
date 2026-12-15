package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Weather
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test fun `wmo codes map to the five skies`() {
        assertEquals(Weather.SUNNY, Weather.fromWmo(0))
        assertEquals(Weather.SUNNY, Weather.fromWmo(2))
        assertEquals(Weather.CLOUDY, Weather.fromWmo(3))
        assertEquals(Weather.FOGGY, Weather.fromWmo(45))
        assertEquals(Weather.RAINY, Weather.fromWmo(61))
        assertEquals(Weather.RAINY, Weather.fromWmo(81))
        assertEquals(Weather.STORMY, Weather.fromWmo(95))
        assertEquals(Weather.CLOUDY, Weather.fromWmo(73))
    }
}
