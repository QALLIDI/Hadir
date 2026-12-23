package ma.qallidi.hadir

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.alerts.Notifier
import ma.qallidi.hadir.data.prefs.SettingsBackup
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import ma.qallidi.hadir.di.ApplicationScope
import ma.qallidi.hadir.signals.geofence.GeofenceRegistrar
import ma.qallidi.hadir.signals.wifi.WifiMonitor
import ma.qallidi.hadir.signals.reader.ReaderScanner
import java.time.Clock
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
    private val backup: SettingsBackup,
    private val presence: PresenceRepository,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) {
    @OptIn(FlowPreview::class)
    fun run() {
        notifier.createChannels()
        wifi.start()
        scope.launch {
            registrar.register(settings.current().workplace)
            settings.current().let { if (it.readerEnabled) reader.startBackground(it.readers) }
            runCatching { presence.cleanDay(presence.dayOf(clock.instant())) }
            alerts.refresh(null)
        }
        // Keep Downloads/Hadir/hadir-settings.json up to date, so a reinstall can restore everything.
        scope.launch {
            settings.settings.distinctUntilChanged().drop(1).debounce(3_000).collect { backup.saveAutoCopy() }
        }
        scope.launch {
            val s = settings.current()
            // Only once something worth keeping is set (a fresh install must not add an empty copy).
            if (s.readers.isNotEmpty() || s.workplace != null) backup.saveAutoCopy()
        }
    }
}
