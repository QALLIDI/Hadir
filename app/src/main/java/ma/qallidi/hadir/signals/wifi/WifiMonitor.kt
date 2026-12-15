package ma.qallidi.hadir.signals.wifi

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.di.ApplicationScope
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.signals.SignalRecorder
import org.json.JSONObject
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Office Wi-Fi as a second presence signal (DAT §3).
 * - Connecting to an office network records ENTER (fused like any signal: merged with GPS, drift-filtered).
 * - Losing it is kept as evidence only: phones drop Wi-Fi inside buildings too often for it to mean "left".
 * Two hooks: an in-process callback (precise, while Hadir runs) and a PendingIntent that wakes Hadir
 * when Wi-Fi connects after the process was killed.
 */
@Singleton
class WifiMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val recorder: SignalRecorder,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val lock = Mutex()
    private val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()

    private var started = false
    private var onOffice = false
    private var officeNetwork: Network? = null

    fun start() {
        if (started) return
        started = true
        try {
            cm.registerNetworkCallback(
                request,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Callback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO) else Callback(),
            )
            cm.registerNetworkCallback(request, wakeIntent())
        } catch (e: RuntimeException) {
            started = false // too many callbacks or missing permission: try again on next start
        }
    }

    /** Called when the wake-up PendingIntent fires. */
    suspend fun checkNow() = onSsid(null, WifiReader.currentSsid(context))

    private suspend fun onSsid(network: Network?, ssid: String?) = lock.withLock {
        val s = settings.current()
        if (!s.wifiEnabled || s.officeSsids.isEmpty()) return@withLock
        val isOffice = ssid != null && ssid in s.officeSsids
        when {
            isOffice && !onOffice -> {
                onOffice = true
                officeNetwork = network
                recorder.record(Signal(SignalSource.WIFI, SignalKind.ENTER, clock.instant()), payload(ssid))
            }
            !isOffice && onOffice && ssid != null -> lost(ssid)
            else -> Unit
        }
    }

    private suspend fun onLost(network: Network) = lock.withLock {
        if (onOffice && (officeNetwork == null || officeNetwork == network)) lost(null)
    }

    private suspend fun lost(now: String?) {
        onOffice = false
        officeNetwork = null
        recorder.evidence(Signal(SignalSource.WIFI, SignalKind.EXIT, clock.instant()), now?.let { payload(it) })
    }

    private fun payload(ssid: String?) = JSONObject().put("ssid", ssid).toString()

    private fun wakeIntent(): PendingIntent {
        // Mutable: the system adds the network to the intent.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, 2, Intent(context, WifiReceiver::class.java), flags)
    }

    private inner class Callback : ConnectivityManager.NetworkCallback {
        constructor() : super()

        @RequiresApi(Build.VERSION_CODES.S)
        constructor(flags: Int) : super(flags)

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val fromCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                (caps.transportInfo as? WifiInfo)?.ssid?.let(WifiReader::clean)
            } else {
                null
            }
            scope.launch { onSsid(network, fromCaps ?: WifiReader.currentSsid(context)) }
        }

        override fun onLost(network: Network) {
            scope.launch { onLost(network) }
        }
    }
}

object WifiReader {
    /** Current Wi-Fi name, or null if not on Wi-Fi or location permission is missing. */
    @Suppress("DEPRECATION")
    fun currentSsid(context: Context): String? =
        context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid?.let(::clean)

    fun clean(raw: String): String? = raw.removeSurrounding("\"").takeIf { it.isNotBlank() && it != "<unknown ssid>" }
}
