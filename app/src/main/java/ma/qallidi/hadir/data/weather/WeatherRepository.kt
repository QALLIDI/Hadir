package ma.qallidi.hadir.data.weather

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.domain.model.Weather
import ma.qallidi.hadir.domain.model.WeatherNow
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Clock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

private val Context.weatherStore by preferencesDataStore(name = "weather")

/**
 * Current weather at the office for the animated sky (design, DAT §9). The only network call Hadir makes
 * besides backup: Open-Meteo (no account, no key), with coordinates rounded to ~1 km.
 */
@Singleton
class WeatherRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    private val kWeather = stringPreferencesKey("weather")
    private val kTemp = intPreferencesKey("temp")
    private val kAt = longPreferencesKey("at")

    val current: Flow<WeatherNow?> = context.weatherStore.data.map { p ->
        val w = Weather.entries.firstOrNull { it.name == p[kWeather] } ?: return@map null
        WeatherNow(w, p[kTemp], p[kAt] ?: 0)
    }

    /** Refreshes when the cached value is older than 30 minutes. Failures keep the last sky. */
    suspend fun refreshIfStale() {
        val s = settings.current()
        if (!s.weatherSky) return
        val wp = s.workplace ?: return
        val last = current.first()
        if (last != null && clock.millis() - last.fetchedAt < MAX_AGE_MS) return
        val now = withContext(Dispatchers.IO) { fetch(wp.lat, wp.lng) } ?: return
        context.weatherStore.edit {
            it[kWeather] = now.weather.name
            now.temperatureC?.let { t -> it[kTemp] = t }
            it[kAt] = now.fetchedAt
        }
    }

    private fun fetch(lat: Double, lng: Double): WeatherNow? = try {
        val url = URL(
            String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=weather_code,temperature_2m",
                lat, lng,
            ),
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        try {
            if (conn.responseCode != 200) {
                null
            } else {
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONObject("current")
                WeatherNow(
                    Weather.fromWmo(json.getInt("weather_code")),
                    json.optDouble("temperature_2m").takeIf { !it.isNaN() }?.roundToInt(),
                    clock.millis(),
                )
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val MAX_AGE_MS = 30 * 60 * 1000L
    }
}
