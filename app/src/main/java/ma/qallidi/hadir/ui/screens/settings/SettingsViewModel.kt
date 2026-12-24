package ma.qallidi.hadir.ui.screens.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.lifecycle.HiltViewModel
import ma.qallidi.hadir.i18n.strings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.AlertToggle
import ma.qallidi.hadir.data.prefs.AppSettings
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.signals.wifi.WifiMonitor
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import ma.qallidi.hadir.data.prefs.SavedReader
import ma.qallidi.hadir.data.prefs.SettingsBackup
import ma.qallidi.hadir.data.prefs.SettingsRepository.Place
import ma.qallidi.hadir.signals.position.PositionChecker
import ma.qallidi.hadir.signals.reader.ReaderScanner
import ma.qallidi.hadir.signals.reader.SeenDevice
import android.net.Uri
import ma.qallidi.hadir.data.prefs.ThemeMode
import ma.qallidi.hadir.data.profile.ProfilePhoto
import ma.qallidi.hadir.data.weather.WeatherRepository
import ma.qallidi.hadir.signals.wifi.WifiReader
import ma.qallidi.hadir.signals.Permissions
import ma.qallidi.hadir.signals.SetupStatus
import ma.qallidi.hadir.signals.geofence.GeofenceRegistrar
import javax.inject.Inject
import kotlin.math.roundToInt

data class SettingsUiState(
    val settings: AppSettings,
    val setup: SetupStatus,
    /** null = not tried yet (no workplace or missing permission). */
    val fenceActive: Boolean?,
    val busy: Boolean,
    val message: String?,
    val currentSsid: String? = null,
    val stidInstalled: Boolean = false,
    val stidRecent: List<StidLogEntry> = emptyList(),
)

/** What the phone reports right now; re-read on every resume. */
private data class DeviceInfo(val setup: SetupStatus, val currentSsid: String?, val stidInstalled: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val registrar: GeofenceRegistrar,
    private val alerts: AlertCoordinator,
    private val stidLog: StidLog,
    private val wifi: WifiMonitor,
    private val profilePhoto: ProfilePhoto,
    private val weather: WeatherRepository,
    private val readerScanner: ReaderScanner,
    private val backup: SettingsBackup,
    private val historyFiles: ma.qallidi.hadir.evidence.HistoryFiles,
    private val positions: PositionChecker,
    private val gameRepository: ma.qallidi.hadir.data.repository.GameRepository,
) : ViewModel() {

    /** Messages are worded in the app language. */
    private val t: ma.qallidi.hadir.i18n.Strings get() = state.value.settings.language.strings()

    /** The place being measured right now, if any. */
    val capturing = MutableStateFlow<Place?>(null)

    /** Takes the best of a few GPS fixes where the user stands and saves it as [place]. */
    fun capturePlace(place: Place) = viewModelScope.launch {
        if (!Permissions.status(context).fineLocation) {
            message.value = t.msgAllowLocation
            return@launch
        }
        capturing.value = place
        try {
            val f = positions.bestFix()
            if (f == null) {
                message.value = t.msgNoFix
                return@launch
            }
            settings.setPlace(place, f)
            if (place == Place.DESK) {
                // The office zone now centres on your desk instead of the building's address.
                settings.setWorkplace(f.lat, f.lng, settings.current().workplace?.radiusM ?: 150)
                applyDetection()
            }
            val name = when (place) { Place.READER -> t.placeReader; Place.DESK -> t.placeDesk; Place.DOOR -> t.placeDoor }
            message.value = t.msgPlaceSaved(name, f.accuracyM.toInt()) + if (f.accuracyM > 25) t.msgVague else ""
        } finally {
            capturing.value = null
        }
    }

    fun clearPlace(place: Place) = viewModelScope.launch { settings.setPlace(place, null) }

    fun exportSettings(uri: Uri) = viewModelScope.launch {
        message.value = try {
            backup.exportTo(uri)
            t.msgSettingsSaved
        } catch (e: Exception) {
            t.msgSaveFailed
        }
    }

    val historyFilesSupported = historyFiles.supported

    fun setHistoryFiles(on: Boolean) = viewModelScope.launch { settings.setHistoryFiles(on) }

    fun saveHistoryNow() = viewModelScope.launch {
        message.value = try {
            t.msgHistorySaved(historyFiles.save())
        } catch (e: Exception) {
            t.msgSaveFailed
        }
    }

    fun restoreSettings(uri: Uri) = viewModelScope.launch {
        message.value = try {
            val r = backup.importFrom(uri)
            applyReaders()
            onResume()
            t.msgRestored(r.settings, r.days)
        } catch (e: ma.qallidi.hadir.domain.backup.HistoryMerge.DamagedException) {
            t.msgBackupDamaged
        } catch (e: Exception) {
            t.msgNotSettings
        }
    }

    /** null = not searching; a list = live results of "Find my reader". */
    val discovered = MutableStateFlow<List<SeenDevice>?>(null)
    private var discovery: Job? = null

    fun findReaders() {
        discovery?.cancel()
        if (!readerScanner.bluetoothOn()) {
            message.value = t.msgBluetoothOff
            return
        }
        discovered.value = emptyList()
        discovery = viewModelScope.launch {
            withTimeoutOrNull(20_000) {
                readerScanner.discover().collect { discovered.value = it }
            }
            if (discovered.value.isNullOrEmpty()) {
                message.value = t.msgNoDevice
                discovered.value = null
            }
        }
    }

    fun stopFinding() {
        discovery?.cancel()
        discovered.value = null
    }

    fun addReader(d: SeenDevice) = viewModelScope.launch {
        settings.addReader(SavedReader(d.address, d.name.ifBlank { "Reader" }))
        stopFinding()
        message.value = t.msgReaderSaved
        applyReaders()
    }

    fun removeReader(address: String) = viewModelScope.launch {
        settings.removeReader(address)
        applyReaders()
    }

    fun setReaderEnabled(on: Boolean) = viewModelScope.launch {
        settings.setReaderEnabled(on)
        applyReaders()
    }

    fun setReaderThreshold(dbm: Int) = viewModelScope.launch { settings.setReaderThreshold(dbm) }

    private suspend fun applyReaders() {
        val s = settings.current()
        readerScanner.startBackground(if (s.readerEnabled) s.readers else emptyList())
    }

    val photo = profilePhoto.photo
    val weatherNow = weather.current

    fun setStyle(style: ma.qallidi.hadir.domain.model.AppStyle) = viewModelScope.launch {
        settings.setStyle(style)
        // The widget wears the same colours.
        ma.qallidi.hadir.widget.Widgets.updateAll(context)
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }

    fun setLanguage(lang: ma.qallidi.hadir.i18n.AppLanguage) = viewModelScope.launch {
        settings.setLanguage(lang)
        // Notifications and widgets are worded at post time: refresh them in the new language.
        alerts.refresh(null)
    }

    val appLock = settings.appLock
    fun setAppLock(on: Boolean) = viewModelScope.launch { settings.setAppLock(on) }

    fun setGame(
        enabled: Boolean? = null,
        dailyGoals: Int? = null,
        onTimeBeforeMinutes: Int? = null,
        celebrations: ma.qallidi.hadir.domain.game.Celebrations? = null,
    ) = viewModelScope.launch { settings.setGame(enabled, dailyGoals, onTimeBeforeMinutes, celebrations) }

    /** v2: level and XP for the profile card. */
    val game = gameRepository.state

    fun setWeatherSky(on: Boolean) = viewModelScope.launch {
        settings.setWeatherSky(on)
        if (on) weather.refreshIfStale()
    }

    fun setPhoto(uri: Uri) = viewModelScope.launch {
        if (!profilePhoto.set(uri)) message.value = t.msgBadPhoto
    }

    fun clearPhoto() = viewModelScope.launch { profilePhoto.clear() }

    fun setExportName(name: String) = viewModelScope.launch { settings.setExportName(name) }

    private val device = MutableStateFlow(DeviceInfo(Permissions.status(context), null, false))
    private val fence = MutableStateFlow<Boolean?>(null)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<SettingsUiState> = combine(
        combine(settings.settings, device, fence, busy, message) { s, d, f, b, m ->
            SettingsUiState(s, d.setup, f, b, m, d.currentSsid, d.stidInstalled)
        },
        stidLog.recent,
    ) { st, recent -> st.copy(stidRecent = recent) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            SettingsUiState(AppSettings(), device.value.setup, null, false, null),
        )

    /** Permissions can change in system settings at any time, so re-read them on every resume. */
    fun onResume() {
        viewModelScope.launch { applyReaders() }
        viewModelScope.launch {
            device.value = DeviceInfo(
                setup = Permissions.status(context),
                currentSsid = WifiReader.currentSsid(context),
                stidInstalled = isInstalled(settings.current().stidRules().packageName),
            )
        }
        applyDetection()
    }

    fun setStid(
        enabled: Boolean? = null,
        packageName: String? = null,
        keywordMode: Boolean? = null,
        success: String? = null,
        failure: String? = null,
        ignoreOngoing: Boolean? = null,
    ) = viewModelScope.launch {
        settings.setStid(enabled, packageName, keywordMode, success, failure, ignoreOngoing)
        if (packageName != null) onResume()
    }

    fun clearStidLog() = viewModelScope.launch { stidLog.clear() }

    fun setWifiEnabled(on: Boolean) = viewModelScope.launch { settings.setWifiEnabled(on) }

    fun addCurrentWifi() = viewModelScope.launch {
        val ssid = WifiReader.currentSsid(context)
        if (ssid == null) {
            message.value = t.msgConnectWifi
            return@launch
        }
        settings.addOfficeSsid(ssid)
        message.value = t.msgWifiAdded(ssid)
        wifi.start()
        wifi.checkNow()
    }

    fun removeWifi(ssid: String) = viewModelScope.launch { settings.removeOfficeSsid(ssid) }

    private fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: Exception) {
        false
    }

    @SuppressLint("MissingPermission")
    fun useCurrentLocation() = viewModelScope.launch {
        if (!Permissions.status(context).fineLocation) {
            message.value = t.msgAllowLocation
            return@launch
        }
        busy.value = true
        try {
            val loc = LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
                .await()
            if (loc == null) {
                message.value = t.msgNoFix
            } else {
                settings.setWorkplace(loc.latitude, loc.longitude, settings.current().workplace?.radiusM ?: 150)
                message.value = t.msgWorkplaceSaved(loc.accuracy.roundToInt())
                applyDetection()
            }
        } catch (e: Exception) {
            message.value = t.msgLocationOff
        } finally {
            busy.value = false
        }
    }

    /** Accepts "33.5731, -7.5898" or a Google Maps link containing "@33.5731,-7.5898". */
    fun setFromText(text: String) = viewModelScope.launch {
        val m = COORDS.find(text)
        val lat = m?.groupValues?.get(1)?.toDoubleOrNull()
        val lng = m?.groupValues?.get(2)?.toDoubleOrNull()
        if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            message.value = t.msgBadCoords
            return@launch
        }
        settings.setWorkplace(lat, lng, settings.current().workplace?.radiusM ?: 150)
        message.value = t.msgWorkplaceSaved(null)
        applyDetection()
    }

    fun setRadius(radius: Int) = viewModelScope.launch {
        settings.setRadius(radius)
        applyDetection()
    }

    fun setRule(target: Int? = null, lunch: Int? = null, warning: Int? = null, missed: Int? = null) = viewModelScope.launch {
        settings.setRule(target, lunch, warning, missed)
        alerts.refresh(null)
    }

    fun setAlert(toggle: AlertToggle, on: Boolean) = viewModelScope.launch {
        settings.setAlert(toggle, on)
        alerts.refresh(null)
    }

    fun clearMessage() {
        message.value = null
    }

    private fun applyDetection() {
        viewModelScope.launch {
            val wp = settings.current().workplace
            val st = Permissions.status(context)
            fence.value = if (wp == null || !st.fineLocation || !st.backgroundLocation) null else registrar.register(wp)
            alerts.refresh(null)
        }
    }

    private companion object {
        val COORDS = Regex("""(-?\d{1,2}\.\d+)\s*,\s*(-?\d{1,3}\.\d+)""")
    }
}
