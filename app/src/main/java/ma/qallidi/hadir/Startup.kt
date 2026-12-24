package ma.qallidi.hadir

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.alerts.Notifier
import ma.qallidi.hadir.data.prefs.SettingsBackup
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import ma.qallidi.hadir.di.ApplicationScope
import ma.qallidi.hadir.evidence.HistoryFiles
import ma.qallidi.hadir.signals.geofence.GeofenceRegistrar
import ma.qallidi.hadir.signals.wifi.WifiMonitor
import ma.qallidi.hadir.signals.reader.ReaderScanner
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Runs once per process start. Cheap and idempotent, so a missed boot broadcast is harmless. */
@Singleton
class Startup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notifier: Notifier,
    private val settings: SettingsRepository,
    private val registrar: GeofenceRegistrar,
    private val alerts: AlertCoordinator,
    private val wifi: WifiMonitor,
    private val reader: ReaderScanner,
    private val backup: SettingsBackup,
    private val presence: PresenceRepository,
    private val clock: Clock,
    private val historyFiles: HistoryFiles,
    @ApplicationScope private val scope: CoroutineScope,
) {
    /** Android drops the reader scan when Bluetooth goes off: start it again when it comes back. */
    private fun watchBluetooth() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) != BluetoothAdapter.STATE_ON) return
                scope.launch { settings.current().let { if (it.readerEnabled) reader.startBackground(it.readers) } }
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED,
        )
    }

    @OptIn(FlowPreview::class)
    fun run() {
        notifier.createChannels()
        wifi.start()
        watchBluetooth()
        scope.launch {
            registrar.register(settings.current().workplace)
            settings.current().let { if (it.readerEnabled) reader.startBackground(it.readers) }
            runCatching { presence.cleanDay(presence.dayOf(clock.instant())) }
            alerts.refresh(null)
        }
        // Keep Downloads/Hadir up to date: the full backup (for a reinstall) and the readable history files.
        if (historyFiles.supported) {
            scope.launch {
                historyFiles.changes.debounce(2_000).collect {
                    val s = settings.current()
                    // Only once something worth keeping exists (a fresh install must not add an empty copy).
                    if (s.readers.isNotEmpty() || s.workplace != null || presence.firstDay.first() != null) backup.saveAutoCopy()
                    historyFiles.autoSave()
                }
            }
        }
    }
}
