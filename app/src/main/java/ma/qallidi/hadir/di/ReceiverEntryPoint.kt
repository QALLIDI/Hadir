package ma.qallidi.hadir.di

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import java.time.ZoneId
import ma.qallidi.hadir.signals.SignalRecorder
import ma.qallidi.hadir.signals.geofence.GeofenceRegistrar
import ma.qallidi.hadir.signals.stid.StidProcessor
import ma.qallidi.hadir.signals.wifi.WifiMonitor
import ma.qallidi.hadir.signals.reader.ReaderProcessor
import ma.qallidi.hadir.signals.reader.ReaderScanner
import ma.qallidi.hadir.signals.position.PositionChecker
import java.time.Clock

/** Dependencies for broadcast receivers, which Android creates itself. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReceiverEntryPoint {
    fun recorder(): SignalRecorder
    fun alerts(): AlertCoordinator
    fun registrar(): GeofenceRegistrar
    fun settings(): SettingsRepository
    fun stid(): StidProcessor
    fun wifi(): WifiMonitor
    fun reader(): ReaderProcessor
    fun readerScanner(): ReaderScanner
    fun positions(): PositionChecker
    fun presence(): PresenceRepository
    fun calendar(): CalendarRepository
    fun history(): HistoryRepository
    fun game(): ma.qallidi.hadir.data.repository.GameRepository
    fun zone(): ZoneId
    fun clock(): Clock

    @ApplicationScope
    fun scope(): CoroutineScope
}

fun Context.receiverEntryPoint(): ReceiverEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, ReceiverEntryPoint::class.java)
