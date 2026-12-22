package ma.qallidi.hadir.signals

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.domain.health.DetectionHealth
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gathers the live phone state (permissions, battery, last detection) and runs the pure
 * [DetectionHealth] analyzer. Read on resume and shown as a banner on Today and a full screen;
 * a reliable record depends first on the app actually being allowed to run.
 */
@Singleton
class DetectionHealthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val calendar: CalendarRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    /** Rough "you should be detectable now" window on a work day. Outside it, silence isn't a fault. */
    private val workStart = LocalTime.of(7, 0)
    private val workEnd = LocalTime.of(19, 0)

    suspend fun findings(): List<DetectionHealth.Finding> {
        val st = Permissions.status(context)
        val s = settings.current()
        val now = clock.instant()
        val today = now.atZone(zone).toLocalDate()
        val isWorkDay = runCatching { calendar.currentContext().plan(today).targetMinutes > 0 }.getOrDefault(true)
        val lt = now.atZone(zone).toLocalTime()
        val withinWorkHours = isWorkDay && !lt.isBefore(workStart) && lt.isBefore(workEnd)
        val last = settings.lastSignal()
        val minsSince = last?.let { Duration.ofMillis(now.toEpochMilli() - it).toMinutes() }

        return DetectionHealth.evaluate(
            DetectionHealth.Input(
                batteryUnrestricted = st.batteryUnrestricted,
                stidExpected = s.stidEnabled,
                stidServiceOn = st.stidScreen,
                notificationsOn = st.notifications,
                backgroundLocationOn = st.backgroundLocation,
                readerExpected = s.readerEnabled,
                bluetoothScanOn = st.nearbyDevices,
                exactAlarmsOn = st.exactAlarms,
                workplaceSet = s.workplace != null,
                readerSaved = s.readers.isNotEmpty(),
                withinWorkHours = withinWorkHours,
                minutesSinceLastSignal = minsSince,
            ),
        )
    }
}
