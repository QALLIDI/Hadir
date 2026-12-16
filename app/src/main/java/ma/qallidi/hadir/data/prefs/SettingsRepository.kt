package ma.qallidi.hadir.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.domain.engine.StidMatcher
import ma.qallidi.hadir.domain.engine.StidMode
import ma.qallidi.hadir.domain.engine.StidRules
import ma.qallidi.hadir.domain.engine.HrColumnMapping
import ma.qallidi.hadir.domain.model.ScheduleSettings
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.DayOfWeek
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** A Bluetooth device (the STid reader at the door), stored as "address|name". */
data class SavedReader(val address: String, val name: String) {
    fun encode() = "$address|${name.replace("|", " ")}"

    companion object {
        fun decode(s: String): SavedReader? = s.split('|', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() }
            ?.let { SavedReader(it[0], it[1]) }
    }
}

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
    val stidEnabled: Boolean = true,
    val stidPackage: String = StidRules.DEFAULT_PACKAGE,
    val stidKeywordMode: Boolean = false,
    val stidSuccessKeywords: String = "",
    val stidFailureKeywords: String = StidRules.DEFAULT_FAILURE.joinToString(", "),
    val stidIgnoreOngoing: Boolean = true,
    val wifiEnabled: Boolean = true,
    /** Office network names (SSID, without quotes). */
    val officeSsids: Set<String> = emptySet(),
    val workDays: Set<DayOfWeek> = ScheduleSettings().workDays,
    val ramadanEnabled: Boolean = true,
    val ramadanTargetMinutes: Int = 360,
    /** Shift for Islamic holidays and Ramadan; Morocco is usually one day after Umm al-Qura. */
    val hijriOffset: Int = 1,
    /** Name printed on exported reports. */
    val exportName: String = "",
    val hrMapping: HrColumnMapping? = null,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val readerEnabled: Boolean = true,
    /** Office STid readers saved from "Find my reader". */
    val readers: List<SavedReader> = emptyList(),
    val readerThresholdDbm: Int = -70,
    val weatherSky: Boolean = true,
) {
    fun schedule() = ScheduleSettings(workDays, targetMinutes, ramadanEnabled, ramadanTargetMinutes)

    fun stidRules() = StidRules(
        packageName = stidPackage.trim().ifEmpty { StidRules.DEFAULT_PACKAGE },
        mode = if (stidKeywordMode) StidMode.KEYWORDS else StidMode.ANY,
        successKeywords = StidMatcher.parseKeywords(stidSuccessKeywords),
        failureKeywords = StidMatcher.parseKeywords(stidFailureKeywords),
        ignoreOngoing = stidIgnoreOngoing,
    )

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
        val stidOn = booleanPreferencesKey("stid_enabled")
        val stidPkg = stringPreferencesKey("stid_package")
        val stidKw = booleanPreferencesKey("stid_keyword_mode")
        val stidOk = stringPreferencesKey("stid_success_keywords")
        val stidFail = stringPreferencesKey("stid_failure_keywords")
        val stidOngoing = booleanPreferencesKey("stid_ignore_ongoing")
        val wifiOn = booleanPreferencesKey("wifi_enabled")
        val ssids = stringSetPreferencesKey("office_ssids")
        val workDays = stringSetPreferencesKey("work_days")
        val ramadanOn = booleanPreferencesKey("ramadan_enabled")
        val ramadanTarget = intPreferencesKey("ramadan_target_minutes")
        val hijri = intPreferencesKey("hijri_offset")
        val exportName = stringPreferencesKey("export_name")
        val hrMapping = stringPreferencesKey("hr_mapping")
        val theme = stringPreferencesKey("theme")
        val weatherSky = booleanPreferencesKey("weather_sky")
        val readerOn = booleanPreferencesKey("reader_enabled")
        val readers = stringSetPreferencesKey("readers")
        val readerThreshold = intPreferencesKey("reader_threshold")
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

    suspend fun setStid(
        enabled: Boolean? = null,
        packageName: String? = null,
        keywordMode: Boolean? = null,
        success: String? = null,
        failure: String? = null,
        ignoreOngoing: Boolean? = null,
    ) {
        context.settingsStore.edit { p ->
            enabled?.let { p[K.stidOn] = it }
            packageName?.let { p[K.stidPkg] = it.trim() }
            keywordMode?.let { p[K.stidKw] = it }
            success?.let { p[K.stidOk] = it }
            failure?.let { p[K.stidFail] = it }
            ignoreOngoing?.let { p[K.stidOngoing] = it }
        }
    }

    suspend fun setWifiEnabled(on: Boolean) {
        context.settingsStore.edit { it[K.wifiOn] = on }
    }

    suspend fun addOfficeSsid(ssid: String) {
        context.settingsStore.edit { it[K.ssids] = (it[K.ssids] ?: emptySet()) + ssid }
    }

    suspend fun removeOfficeSsid(ssid: String) {
        context.settingsStore.edit { it[K.ssids] = (it[K.ssids] ?: emptySet()) - ssid }
    }

    suspend fun setSchedule(
        workDays: Set<DayOfWeek>? = null,
        ramadanEnabled: Boolean? = null,
        ramadanTargetMinutes: Int? = null,
        hijriOffset: Int? = null,
    ) {
        context.settingsStore.edit { p ->
            workDays?.let { p[K.workDays] = it.map { d -> d.name }.toSet() }
            ramadanEnabled?.let { p[K.ramadanOn] = it }
            ramadanTargetMinutes?.let { p[K.ramadanTarget] = it.coerceIn(180, 480) }
            hijriOffset?.let { p[K.hijri] = it.coerceIn(-2, 2) }
        }
    }

    suspend fun setReaderEnabled(on: Boolean) {
        context.settingsStore.edit { it[K.readerOn] = on }
    }

    suspend fun addReader(r: SavedReader) {
        context.settingsStore.edit { p ->
            val cur = (p[K.readers] ?: emptySet()).filterNot { it.startsWith(r.address + "|") }.toSet()
            p[K.readers] = cur + r.encode()
        }
    }

    suspend fun removeReader(address: String) {
        context.settingsStore.edit { p -> p[K.readers] = (p[K.readers] ?: emptySet()).filterNot { it.startsWith("$address|") }.toSet() }
    }

    suspend fun setReaderThreshold(dbm: Int) {
        context.settingsStore.edit { it[K.readerThreshold] = dbm.coerceIn(-95, -40) }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.settingsStore.edit { it[K.theme] = mode.name }
    }

    suspend fun setWeatherSky(on: Boolean) {
        context.settingsStore.edit { it[K.weatherSky] = on }
    }

    suspend fun setExportName(name: String) {
        context.settingsStore.edit { it[K.exportName] = name.trim() }
    }

    suspend fun setHrMapping(m: HrColumnMapping) {
        context.settingsStore.edit {
            it[K.hrMapping] = listOf(m.date, m.inTime, m.lunchOut, m.lunchIn, m.outTime, m.headerRows).joinToString(",")
        }
    }

    private fun parseMapping(raw: String?): HrColumnMapping? {
        val n = raw?.split(',')?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (n.size != 6) return null
        return HrColumnMapping(n[0], n[1], n[2], n[3], n[4], n[5])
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
            stidEnabled = this[K.stidOn] ?: true,
            stidPackage = this[K.stidPkg] ?: d.stidPackage,
            stidKeywordMode = this[K.stidKw] ?: false,
            stidSuccessKeywords = this[K.stidOk] ?: "",
            stidFailureKeywords = this[K.stidFail] ?: d.stidFailureKeywords,
            stidIgnoreOngoing = this[K.stidOngoing] ?: true,
            wifiEnabled = this[K.wifiOn] ?: true,
            officeSsids = this[K.ssids] ?: emptySet(),
            workDays = this[K.workDays]?.mapNotNull { n -> DayOfWeek.values().firstOrNull { it.name == n } }?.toSet() ?: d.workDays,
            ramadanEnabled = this[K.ramadanOn] ?: true,
            ramadanTargetMinutes = this[K.ramadanTarget] ?: d.ramadanTargetMinutes,
            hijriOffset = this[K.hijri] ?: d.hijriOffset,
            exportName = this[K.exportName] ?: "",
            hrMapping = parseMapping(this[K.hrMapping]),
            theme = ThemeMode.entries.firstOrNull { it.name == this[K.theme] } ?: ThemeMode.SYSTEM,
            weatherSky = this[K.weatherSky] ?: true,
            readerEnabled = this[K.readerOn] ?: true,
            readers = this[K.readers].orEmpty().mapNotNull { SavedReader.decode(it) }.sortedBy { it.name },
            readerThresholdDbm = this[K.readerThreshold] ?: -70,
        )
    }
}
