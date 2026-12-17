package ma.qallidi.hadir.signals.position

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.GeoPoint
import ma.qallidi.hadir.domain.engine.OfficePositions
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.signals.Permissions
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * After each badge, checks where the phone went (desk side = entry, door side = exit) and corrects the
 * event if needed. Runs ~45 s after the badge, from an alarm, so it works with the app closed.
 */
@Singleton
class PositionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val repo: PresenceRepository,
    private val alerts: AlertCoordinator,
    private val log: StidLog,
    private val clock: Clock,
) {
    private val fused = LocationServices.getFusedLocationProviderClient(context)

    fun schedule(badgeAt: Instant) {
        val am = context.getSystemService(AlarmManager::class.java)
        val at = badgeAt.toEpochMilli() + DELAY_MS
        val pi = PendingIntent.getBroadcast(
            context,
            130,
            Intent(context, PositionCheckReceiver::class.java).putExtra(EXTRA_BADGE_AT, badgeAt.toEpochMilli()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /** One precise fix, or null (no permission, no signal, timeout). */
    @SuppressLint("MissingPermission")
    suspend fun fix(timeoutMs: Long = 8_000): GeoPoint? {
        if (!Permissions.status(context).fineLocation) return null
        val loc = withTimeoutOrNull(timeoutMs) {
            runCatching {
                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token).await()
            }.getOrNull()
        } ?: return null
        return GeoPoint(loc.latitude, loc.longitude, loc.accuracy)
    }

    /** Best of a few fixes over ~12 s, for saving a place. */
    suspend fun bestFix(samples: Int = 4): GeoPoint? {
        var best: GeoPoint? = null
        repeat(samples) { i ->
            fix()?.let { f -> if (best == null || f.accuracyM < best!!.accuracyM) best = f }
            if (i < samples - 1) delay(3_000)
        }
        return best
    }

    suspend fun check(badgeAt: Instant) {
        val places = settings.current().places
        if (!places.canTellDirection) return
        val f = fix()
        val result = when {
            f == null -> "no GPS fix, badge kept as is"
            !OfficePositions.usable(f, places) -> "GPS too vague (±${f.accuracyM.toInt()} m), badge kept as is"
            else -> when (val dir = OfficePositions.direction(f, places)) {
                null -> "between desk and door, badge kept as is"
                else -> repo.applyPositionDirection(badgeAt, dir).also { alerts.refresh(null) }
            }
        }
        log.add(StidLogEntry(StidNotice("position", "position", "Position after badge", result, false, clock.instant()), StidVerdict.INFO))
    }

    companion object {
        const val EXTRA_BADGE_AT = "badge_at"
        private const val DELAY_MS = 45_000L
    }
}

class PositionCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val badgeAt = intent.getLongExtra(PositionChecker.EXTRA_BADGE_AT, 0L).takeIf { it > 0 } ?: return
        val deps = context.receiverEntryPoint()
        val pending = goAsync()
        deps.scope().launch {
            try {
                deps.positions().check(Instant.ofEpochMilli(badgeAt))
            } finally {
                pending.finish()
            }
        }
    }
}
