package ma.qallidi.hadir.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import org.json.JSONArray
import org.json.JSONObject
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
import ma.qallidi.hadir.domain.engine.GeoPoint
import ma.qallidi.hadir.domain.engine.HrColumnMapping
import ma.qallidi.hadir.domain.engine.OfficePlaces
import ma.qallidi.hadir.domain.model.AppStyle
import ma.qallidi.hadir.domain.model.ScheduleSettings
import ma.qallidi.hadir.domain.model.WorkRules
import ma.qallidi.hadir.domain.game.Celebrations
import ma.qallidi.hadir.i18n.AppLanguage
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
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
    val lunchLimitMinutes: Int = 30,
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
    val style: AppStyle = AppStyle.GOLD,
    /** Automatic copies of the history in Downloads/Hadir/history. */
    val historyFiles: Boolean = true,
    val readerEnabled: Boolean = true,
    /** Office STid readers saved from "Find my reader". */
    val readers: List<SavedReader> = emptyList(),
    val readerThresholdDbm: Int = -70,
    /** Exact spots: STid reader, my desk, company door after the reader. */
    val places: OfficePlaces = OfficePlaces(),
    val weatherSky: Boolean = true,
    /** ISO dates the user ended early with "Finish the day". */
    val endedDays: Set<String> = emptySet(),
    /** v2: language of the whole app (screens, notifications, widgets). */
    val language: AppLanguage = AppLanguage.SYSTEM,
    /** v2: points, streaks, goals and trophies. Off hides every game element; nothing is lost. */
    val gameEnabled: Boolean = true,
    /** v2: how many daily goals are shown (1–3). */
    val dailyGoals: Int = 2,
    /** v2: "Arrive on time" means a badged first entry before this time (minutes after midnight). */
    val onTimeBeforeMinutes: Int = 9 * 60,
    val celebrations: Celebrations = Celebrations.VIBRATE,
) {
    fun schedule() = ScheduleSettings(workDays, targetMinutes, ramadanEnabled, ramadanTargetMinutes)

    fun gameRules() = ma.qallidi.hadir.domain.game.GameRules(
        onTimeBefore = java.time.LocalTime.of(onTimeBeforeMinutes / 60, onTimeBeforeMinutes % 60),
        goals = dailyGoals,
    )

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
        endedDays = endedDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet(),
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
        val style = stringPreferencesKey("app_style")
        val historyFiles = booleanPreferencesKey("history_files")
        val language = stringPreferencesKey("language")
        val gameOn = booleanPreferencesKey("game_enabled")
        val dailyGoals = intPreferencesKey("daily_goals")
        val onTime = intPreferencesKey("on_time_before")
        val celebrations = stringPreferencesKey("celebrations")
        val weatherSky = booleanPreferencesKey("weather_sky")
        val endedDays = stringSetPreferencesKey("ended_days")
        val readerOn = booleanPreferencesKey("reader_enabled")
        val readers = stringSetPreferencesKey("readers")
        val readerThreshold = intPreferencesKey("reader_threshold")
        val placeReader = stringPreferencesKey("place_reader")
        val placeDesk = stringPreferencesKey("place_desk")
        val placeDoor = stringPreferencesKey("place_door")
        val lastSignal = longPreferencesKey("last_signal_at")
        val appLock = booleanPreferencesKey("app_lock")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    /**
     * When the last detection of any kind happened. Deliberately NOT part of AppSettings, so writing
     * it on every signal doesn't churn the settings flow or the auto-backup. Used by Detection Health.
     */
    suspend fun setLastSignal(millis: Long) {
        context.settingsStore.edit { it[K.lastSignal] = millis }
    }

    suspend fun lastSignal(): Long? = context.settingsStore.data.first()[K.lastSignal]

    val appLock: Flow<Boolean> = context.settingsStore.data.map { it[K.appLock] ?: false }

    suspend fun setAppLock(on: Boolean) {
        context.settingsStore.edit { it[K.appLock] = on }
    }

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

    enum class Place { READER, DESK, DOOR }

    suspend fun setPlace(place: Place, point: GeoPoint?) {
        val key = when (place) {
            Place.READER -> K.placeReader
            Place.DESK -> K.placeDesk
            Place.DOOR -> K.placeDoor
        }
        context.settingsStore.edit { if (point == null) it.remove(key) else it[key] = point.encode() }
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

    suspend fun setHistoryFiles(on: Boolean) {
        context.settingsStore.edit { it[K.historyFiles] = on }
    }

    suspend fun setStyle(style: AppStyle) {
        context.settingsStore.edit { it[K.style] = style.name }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.settingsStore.edit { it[K.language] = lang.name }
    }

    suspend fun setGame(enabled: Boolean? = null, dailyGoals: Int? = null, onTimeBeforeMinutes: Int? = null, celebrations: Celebrations? = null) {
        context.settingsStore.edit {
            enabled?.let { v -> it[K.gameOn] = v }
            dailyGoals?.let { v -> it[K.dailyGoals] = v.coerceIn(1, 2) }
            onTimeBeforeMinutes?.let { v -> it[K.onTime] = v.coerceIn(6 * 60, 12 * 60) }
            celebrations?.let { v -> it[K.celebrations] = v.name }
        }
    }

    /** "Finish the day": ends [day] even before the target. Undo with ended = false. Keeps the last 120 days. */
    suspend fun setDayEnded(day: LocalDate, ended: Boolean) {
        context.settingsStore.edit {
            val now = (it[K.endedDays] ?: emptySet())
            val next = if (ended) now + day.toString() else now - day.toString()
            it[K.endedDays] = next.sortedDescending().take(120).toSet()
        }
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

    /** Every setting as JSON (type-tagged), for the backup file. */
    suspend fun exportJson(): String {
        val prefs = context.settingsStore.data.first()
        val out = JSONObject()
        prefs.asMap().forEach { (key, value) ->
            val entry = when (value) {
                is Boolean -> JSONObject().put("t", "b").put("v", value)
                is Int -> JSONObject().put("t", "i").put("v", value)
                is Long -> JSONObject().put("t", "l").put("v", value)
                is Double -> JSONObject().put("t", "d").put("v", value)
                is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
                is String -> JSONObject().put("t", "s").put("v", value)
                is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(value.map { it.toString() }))
                else -> null
            }
            entry?.let { out.put(key.name, it) }
        }
        return JSONObject().put("app", "hadir").put("version", 1).put("settings", out).toString(2)
    }

    /** Replaces all settings with the ones in a backup file. Returns how many were restored. */
    suspend fun importJson(json: String): Int {
        val root = JSONObject(json)
        require(root.optString("app") == "hadir") { "Not a Hadir backup" }
        val src = root.getJSONObject("settings")
        var n = 0
        context.settingsStore.edit { p ->
            p.clear()
            src.keys().forEach { name ->
                val e = src.getJSONObject(name)
                when (e.getString("t")) {
                    "b" -> p[booleanPreferencesKey(name)] = e.getBoolean("v")
                    "i" -> p[intPreferencesKey(name)] = e.getInt("v")
                    "l" -> p[longPreferencesKey(name)] = e.getLong("v")
                    "d" -> p[doublePreferencesKey(name)] = e.getDouble("v")
                    "f" -> p[floatPreferencesKey(name)] = e.getDouble("v").toFloat()
                    "s" -> p[stringPreferencesKey(name)] = e.getString("v")
                    "ss" -> {
                        val arr = e.getJSONArray("v")
                        p[stringSetPreferencesKey(name)] = (0 until arr.length()).map { arr.getString(it) }.toSet()
                    }
                    else -> return@forEach
                }
                n++
            }
        }
        return n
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
            endedDays = this[K.endedDays] ?: emptySet(),
            workDays = this[K.workDays]?.mapNotNull { n -> DayOfWeek.values().firstOrNull { it.name == n } }?.toSet() ?: d.workDays,
            ramadanEnabled = this[K.ramadanOn] ?: true,
            ramadanTargetMinutes = this[K.ramadanTarget] ?: d.ramadanTargetMinutes,
            hijriOffset = this[K.hijri] ?: d.hijriOffset,
            exportName = this[K.exportName] ?: "",
            hrMapping = parseMapping(this[K.hrMapping]),
            theme = ThemeMode.entries.firstOrNull { it.name == this[K.theme] } ?: ThemeMode.SYSTEM,
            style = AppStyle.entries.firstOrNull { it.name == this[K.style] } ?: AppStyle.GOLD,
            historyFiles = this[K.historyFiles] ?: true,
            language = AppLanguage.entries.firstOrNull { it.name == this[K.language] } ?: AppLanguage.SYSTEM,
            gameEnabled = this[K.gameOn] ?: true,
            dailyGoals = (this[K.dailyGoals] ?: 2).coerceIn(1, 2),
            onTimeBeforeMinutes = this[K.onTime] ?: (9 * 60),
            celebrations = Celebrations.entries.firstOrNull { it.name == this[K.celebrations] } ?: Celebrations.VIBRATE,
            weatherSky = this[K.weatherSky] ?: true,
            readerEnabled = this[K.readerOn] ?: true,
            readers = this[K.readers].orEmpty().mapNotNull { SavedReader.decode(it) }.sortedBy { it.name },
            readerThresholdDbm = this[K.readerThreshold] ?: -70,
            places = OfficePlaces(
                reader = GeoPoint.decode(this[K.placeReader]),
                desk = GeoPoint.decode(this[K.placeDesk]),
                door = GeoPoint.decode(this[K.placeDoor]),
            ),
        )
    }
}
