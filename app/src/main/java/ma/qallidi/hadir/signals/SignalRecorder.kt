package ma.qallidi.hadir.signals

import ma.qallidi.hadir.alerts.AlertCoordinator
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Signal
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Single entry point for every signal source and manual fix: store, fuse, then refresh alerts. */
@Singleton
class SignalRecorder @Inject constructor(
    private val repo: PresenceRepository,
    private val settings: SettingsRepository,
    private val alerts: AlertCoordinator,
) {
    suspend fun record(signal: Signal, payloadJson: String? = null): FusionChange {
        val rules = settings.current().rules()
        val change = repo.record(signal, rules, payloadJson)
        // Badge at the reader a moment before GPS/Wi-Fi noticed the move: it confirms this event now.
        val confirmed = (change as? FusionChange.Added)?.let { repo.applyPendingReaderBadge(it.event, rules) }
        alerts.refresh(confirmed ?: change)
        return confirmed ?: change
    }

    /** Badge inferred from the office STid reader (Bluetooth). */
    suspend fun readerBadge(at: java.time.Instant, payloadJson: String): FusionChange? {
        val change = repo.readerBadge(at, payloadJson, settings.current().rules())
        alerts.refresh(change)
        return change
    }

    suspend fun evidence(signal: Signal, payloadJson: String? = null) = repo.recordEvidence(signal, payloadJson)

    suspend fun addManual(direction: Direction, at: Instant, reason: String, note: String?) {
        repo.addManual(direction, at, reason, note)
        alerts.refresh(null)
    }
}
