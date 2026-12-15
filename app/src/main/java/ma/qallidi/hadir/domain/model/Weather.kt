package ma.qallidi.hadir.domain.model

/** The five skies of the design. */
enum class Weather {
    SUNNY, CLOUDY, RAINY, STORMY, FOGGY;

    companion object {
        /** WMO weather interpretation codes, as returned by Open-Meteo. Snow is shown as cloudy. */
        fun fromWmo(code: Int): Weather = when (code) {
            0, 1, 2 -> SUNNY
            45, 48 -> FOGGY
            in 51..67, in 80..82 -> RAINY
            in 95..99 -> STORMY
            else -> CLOUDY
        }
    }
}

data class WeatherNow(val weather: Weather, val temperatureC: Int?, val fetchedAt: Long)
