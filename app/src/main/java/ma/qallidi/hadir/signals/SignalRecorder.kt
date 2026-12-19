package ma.qallidi.hadir.signals

import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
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
    suspend fun record(signal: Signal, payloadJson: String? = null): FusionChange {
        val s = settings.current()
        val change = repo.record(signal, s.rules(), payloadJson)
        // Back in after "Finish the day": the day is open again.
        if (change is FusionChange.Added && change.event.direction == Direction.IN) reopen(repo.dayOf(signal.at))
        alerts.refresh(change)
        // Badge at the reader: ~45 s later, where the phone went tells entry from exit (desk vs door).
        if (signal.kind == SignalKind.BADGE && s.places.canTellDirection &&
            (change is FusionChange.Added || change is FusionChange.Merged)
        ) {
            positions.schedule(signal.at)
        }
        return change
    }

    suspend fun evidence(signal: Signal, payloadJson: String? = null) = repo.recordEvidence(signal, payloadJson)

    suspend fun addManual(direction: Direction, at: Instant, reason: String, note: String?) {
        repo.addManual(direction, at, reason, note)
        if (direction == Direction.IN) reopen(repo.dayOf(at))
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
