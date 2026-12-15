package ma.qallidi.hadir.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

data class Workplace(val lat: Double, val lng: Double, val radiusM: Int)

data class AppSettings(
    val workplace: Workplace? = null,
    val targetMinutes: Int = 480,
    val lunchLimitMinutes: Int = 60,
    val lunchWarningMinutes: Int = 10,
    val missedBadgeMinutes: Int = 2,
    val alertMove: Boolean = true,
    val alertLunch: Boolean = true,
    val alertTarget: Boolean = true,
    val alertMissedBadge: Boolean = true,
) {
    fun rules() = WorkRules(
        dailyTarget = Duration.ofMinutes(targetMinutes.toLong()),
        lunchLimit = Duration.ofMinutes(lunchLimitMinutes.toLong()),
        lunchWarning = Duration.ofMinutes(lunchWarningMinutes.toLong()),
        missedBadgeDelay = Duration.ofMinutes(missedBadgeMinutes.toLong()),
    )
}

enum class AlertToggle { MOVE, LUNCH, TARGET, MISSED_BADGE }

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private object K {
        val lat = doublePreferencesKey("workplace_lat")
        val lng = doublePreferencesKey("workplace_lng")
        val radius = intPreferencesKey("workplace_radius")
        val target = intPreferencesKey("target_minutes")
        val lunch = intPreferencesKey("lunch_limit_minutes")
        val warn = intPreferencesKey("lunch_warning_minutes")
        val missed = intPreferencesKey("missed_badge_minutes")
        val aMove = booleanPreferencesKey("alert_move")
        val aLunch = booleanPreferencesKey("alert_lunch")
        val aTarget = booleanPreferencesKey("alert_target")
        val aMissed = booleanPreferencesKey("alert_missed_badge")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setWorkplace(lat: Double, lng: Double, radiusM: Int) {
        context.settingsStore.edit {
            it[K.lat] = lat
            it[K.lng] = lng
            it[K.radius] = radiusM
        }
    }

    suspend fun setRadius(radiusM: Int) {
        context.settingsStore.edit { it[K.radius] = radiusM }
    }

    suspend fun setRule(target: Int? = null, lunch: Int? = null, warning: Int? = null, missed: Int? = null) {
        context.settingsStore.edit { p ->
            target?.let { p[K.target] = it.coerceIn(240, 600) }
            lunch?.let { p[K.lunch] = it.coerceIn(30, 120) }
            warning?.let { p[K.warn] = it.coerceIn(5, 20) }
            missed?.let { p[K.missed] = it.coerceIn(1, 10) }
        }
    }

    suspend fun setAlert(toggle: AlertToggle, on: Boolean) {
        val key = when (toggle) {
            AlertToggle.MOVE -> K.aMove
            AlertToggle.LUNCH -> K.aLunch
            AlertToggle.TARGET -> K.aTarget
            AlertToggle.MISSED_BADGE -> K.aMissed
        }
        context.settingsStore.edit { it[key] = on }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        val lat = this[K.lat]
        val lng = this[K.lng]
        return AppSettings(
            workplace = if (lat != null && lng != null) Workplace(lat, lng, this[K.radius] ?: 150) else null,
            targetMinutes = this[K.target] ?: d.targetMinutes,
            lunchLimitMinutes = this[K.lunch] ?: d.lunchLimitMinutes,
            lunchWarningMinutes = this[K.warn] ?: d.lunchWarningMinutes,
            missedBadgeMinutes = this[K.missed] ?: d.missedBadgeMinutes,
            alertMove = this[K.aMove] ?: true,
            alertLunch = this[K.aLunch] ?: true,
            alertTarget = this[K.aTarget] ?: true,
            alertMissedBadge = this[K.aMissed] ?: true,
        )
    }
}
