package ma.qallidi.hadir.signals

import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.acknowledged
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Single entry point for every signal source and manual fix: store, fuse, then refresh alerts. */
@Singleton
class SignalRecorder @Inject constructor(
    private val repo: PresenceRepository,
    private val settings: SettingsRepository,
    private val alerts: AlertCoordinator,
    private val positions: ma.qallidi.hadir.signals.position.PositionChecker,
) {
    suspend fun record(signal: Signal, payloadJson: String? = null, readerAlone: Boolean = true): FusionChange {
        val s = settings.current()
        settings.setLastSignal(signal.at.toEpochMilli())
        val change = repo.record(signal, s.rules().copy(readerAlone = readerAlone), payloadJson)
        // Back in after "Finish the day" reopens the day — but only on a real return (a badge, or a
        // manual entry), never on a GPS/Wi-Fi blip, so lingering near the office can't resurrect a finished day.
        val realReturn = when (change) {
            is FusionChange.Added -> change.event.direction == Direction.IN && change.event.acknowledged
            is FusionChange.Merged -> change.after.direction == Direction.IN && !change.before.acknowledged && change.after.acknowledged
            else -> false
        }
        if (realReturn) reopen(repo.dayOf(signal.at))
        alerts.refresh(change)
        // Badge at the reader: ~45 s later, where the phone went tells entry from exit (desk vs door).
        // Only for the time the event now has: a second witness that moved nothing must not replace the check.
        val timed = when (change) {
            is FusionChange.Added -> change.event.at
            is FusionChange.Merged -> change.after.at
            else -> null
        }
        if (signal.kind == SignalKind.BADGE && s.places.canTellDirection && timed == signal.at) {
            positions.schedule(signal.at)
        }
        return change
    }

    suspend fun evidence(signal: Signal, payloadJson: String? = null) {
        settings.setLastSignal(signal.at.toEpochMilli())
        repo.recordEvidence(signal, payloadJson)
    }

    suspend fun addManual(direction: Direction, at: Instant, reason: String, note: String?) {
        repo.addManual(direction, at, reason, note)
        if (direction == Direction.IN) reopen(repo.dayOf(at))
        alerts.refresh(null)
    }

    suspend fun flip(event: PresenceEvent) {
        repo.flip(event.id, repo.dayOf(event.at))
        if (event.direction == Direction.OUT) reopen(repo.dayOf(event.at))
        alerts.refresh(null)
    }

    suspend fun remove(event: PresenceEvent) {
        repo.remove(event.id, repo.dayOf(event.at))
        alerts.refresh(null)
    }

    /** "Finish the day" before the target, or undo it. Stops the running timer right away. */
    suspend fun setDayEnded(day: java.time.LocalDate, ended: Boolean) {
        settings.setDayEnded(day, ended)
        alerts.refresh(null)
    }

    private suspend fun reopen(day: java.time.LocalDate) {
        if (day.toString() in settings.current().endedDays) settings.setDayEnded(day, false)
    }
}
