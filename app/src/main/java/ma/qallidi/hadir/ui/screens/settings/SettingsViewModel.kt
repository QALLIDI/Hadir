package ma.qallidi.hadir.ui.screens.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.lifecycle.HiltViewModel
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
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val registrar: GeofenceRegistrar,
    private val alerts: AlertCoordinator,
) : ViewModel() {

    private val setup = MutableStateFlow(Permissions.status(context))
    private val fence = MutableStateFlow<Boolean?>(null)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<SettingsUiState> = combine(settings.settings, setup, fence, busy, message) { s, st, f, b, m ->
        SettingsUiState(s, st, f, b, m)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SettingsUiState(AppSettings(), setup.value, null, false, null),
    )

    /** Permissions can change in system settings at any time, so re-read them on every resume. */
    fun onResume() {
        setup.value = Permissions.status(context)
        applyDetection()
    }

    @SuppressLint("MissingPermission")
    fun useCurrentLocation() = viewModelScope.launch {
        if (!Permissions.status(context).fineLocation) {
            message.value = "Allow precise location first (step 1 above)."
            return@launch
        }
        busy.value = true
        try {
            val loc = LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
                .await()
            if (loc == null) {
                message.value = "Couldn't get a GPS fix. Try near a window or outside the entrance."
            } else {
                settings.setWorkplace(loc.latitude, loc.longitude, settings.current().workplace?.radiusM ?: 150)
                message.value = "Workplace saved (GPS accuracy ±${loc.accuracy.roundToInt()} m)."
                applyDetection()
            }
        } catch (e: Exception) {
            message.value = "Location unavailable. Is location turned on?"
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
            message.value = "Couldn't read coordinates. Paste them like 33.5731, -7.5898."
            return@launch
        }
        settings.setWorkplace(lat, lng, settings.current().workplace?.radiusM ?: 150)
        message.value = "Workplace saved."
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
