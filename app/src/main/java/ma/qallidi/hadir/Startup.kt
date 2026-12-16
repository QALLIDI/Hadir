package ma.qallidi.hadir

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.alerts.Notifier
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.di.ApplicationScope
import ma.qallidi.hadir.signals.geofence.GeofenceRegistrar
import ma.qallidi.hadir.signals.wifi.WifiMonitor
import ma.qallidi.hadir.signals.reader.ReaderScanner
import javax.inject.Inject
import javax.inject.Singleton

/** Runs once per process start. Cheap and idempotent, so a missed boot broadcast is harmless. */
@Singleton
class Startup @Inject constructor(
    private val notifier: Notifier,
    private val settings: SettingsRepository,
    private val registrar: GeofenceRegistrar,
    private val alerts: AlertCoordinator,
    private val wifi: WifiMonitor,
    private val reader: ReaderScanner,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun run() {
        notifier.createChannels()
        wifi.start()
        scope.launch {
            registrar.register(settings.current().workplace)
            settings.current().let { if (it.readerEnabled) reader.startBackground(it.readers) }
            alerts.refresh(null)
        }
    }
}
