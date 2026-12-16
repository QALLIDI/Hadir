package ma.qallidi.hadir.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.data.db.HadirDatabase
import ma.qallidi.hadir.data.db.PresenceEventEntity
import ma.qallidi.hadir.data.db.PresenceEventRevisionEntity
import ma.qallidi.hadir.data.db.RawSignalEntity
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.engine.FusionEngine
import ma.qallidi.hadir.domain.engine.ReaderProximity
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PresenceRepository @Inject constructor(
    private val db: HadirDatabase,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    private val signals = db.rawSignalDao()
    private val events = db.presenceEventDao()

    fun dayOf(instant: Instant): LocalDate = instant.atZone(zone).toLocalDate()

    fun observeDay(day: LocalDate): Flow<List<PresenceEvent>> =
        events.observeDay(day.toString()).map { list -> list.map { it.toDomain() } }

    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<PresenceEvent>> =
        events.observeRange(from.toString(), to.toString()).map { list -> list.map { it.toDomain() } }

    suspend fun eventsBetween(from: LocalDate, to: LocalDate): List<PresenceEvent> =
        events.getRange(from.toString(), to.toString()).map { it.toDomain() }

    suspend fun eventsOn(day: LocalDate): List<PresenceEvent> = events.getDay(day.toString()).map { it.toDomain() }

    /** Records a raw signal (always kept) and updates the day's presence events through the fusion engine. */
    suspend fun record(signal: Signal, rules: WorkRules = WorkRules(), payloadJson: String? = null): FusionChange = db.withTransaction {
        val now = clock.millis()
        signals.insert(
            RawSignalEntity(
                source = signal.source.name,
                kind = signal.kind.name,
                atUtc = signal.at.toEpochMilli(),
                payloadJson = payloadJson,
                createdAt = now,
            ),
        )
        val day = dayOf(signal.at).toString()
        val rows = events.getDay(day)
        val current = rows.map { it.toDomain() }
        val change = FusionEngine.apply(current, signal, rules)
        when (change) {
            is FusionChange.Added -> events.insert(change.event.toEntity(day, now))
            is FusionChange.Merged -> {
                val row = rows.first { it.id == change.before.id }
                events.update(
                    row.copy(
                        badgeAtUtc = change.after.badgeAt?.toEpochMilli(),
                        sources = change.after.sources.joinToString(",") { it.name },
                        updatedAt = now,
                    ),
                )
            }
            is FusionChange.FlapCancelled -> events.delete(rows.first { it.id == change.removed.id })
            is FusionChange.Ignored -> Unit
        }
        change
    }

    /** Keeps a signal as evidence only, without changing presence (e.g. office Wi-Fi lost, which is too noisy to mean an exit). */
    suspend fun recordEvidence(signal: Signal, payloadJson: String? = null) {
        signals.insert(
            RawSignalEntity(
                source = signal.source.name,
                kind = signal.kind.name,
                atUtc = signal.at.toEpochMilli(),
                payloadJson = payloadJson,
                createdAt = clock.millis(),
            ),
        )
    }

    /**
     * A badge inferred from the STid reader (Bluetooth). Always kept as evidence; it only marks today's last
     * event as badged when that event is within the merge window (it never creates or flips an event).
     * @return the change, or null when no event was close enough (yet).
     */
    suspend fun readerBadge(at: Instant, payloadJson: String, rules: WorkRules): FusionChange? = db.withTransaction {
        signals.insert(
            RawSignalEntity(
                source = SignalSource.STID.name,
                kind = SignalKind.BADGE.name,
                atUtc = at.toEpochMilli(),
                payloadJson = payloadJson,
                createdAt = clock.millis(),
            ),
        )
        confirmWith(at, rules)
    }

    /**
     * Called after a GPS/Wi-Fi event: a reader badge seen shortly *before* it (badge at the door, GPS a minute
     * later) now confirms it.
     */
    suspend fun applyPendingReaderBadge(event: PresenceEvent, rules: WorkRules): FusionChange? = db.withTransaction {
        if (event.badgeAt != null) return@withTransaction null
        val from = event.at.minus(rules.mergeWindow).toEpochMilli()
        val pending = signals.find(SignalSource.STID.name, SignalKind.BADGE.name, from, event.at.toEpochMilli())
            .lastOrNull { it.payloadJson?.contains("\"via\":\"reader\"") == true } ?: return@withTransaction null
        confirmWith(Instant.ofEpochMilli(pending.atUtc), rules)
    }

    private suspend fun confirmWith(at: Instant, rules: WorkRules): FusionChange? {
        val today = events.getDay(dayOf(at).toString())
        val target = ReaderProximity.eventToConfirm(today.map { it.toDomain() }, at, rules) ?: return null
        val row = today.last()
        val after = ReaderProximity.confirmed(target, at)
        events.update(
            row.copy(
                badgeAtUtc = at.toEpochMilli(),
                sources = after.sources.joinToString(",") { it.name },
                updatedAt = clock.millis(),
            ),
        )
        return FusionChange.Merged(target, after.copy(id = row.id))
    }

    /**
     * "I badged" from the missed-badge notification: marks today's last un-badged event as badged at its own
     * time, adds MANUAL to its sources and writes an audit revision (it's my word, not STid's).
     */
    suspend fun confirmBadge(day: LocalDate): Boolean = db.withTransaction {
        val row = events.getDay(day.toString()).lastOrNull()?.takeIf { it.badgeAtUtc == null } ?: return@withTransaction false
        val now = clock.millis()
        val sources = (row.sources.split(',').filter { it.isNotBlank() } + SignalSource.MANUAL.name).distinct().joinToString(",")
        val updated = row.copy(badgeAtUtc = row.atUtc, sources = sources, updatedAt = now)
        events.update(updated)
        events.insertRevision(
            PresenceEventRevisionEntity(
                eventId = row.id,
                oldJson = "{\"badgeAtUtc\":null,\"sources\":\"${row.sources}\"}",
                newJson = "{\"badgeAtUtc\":${row.atUtc},\"sources\":\"$sources\"}",
                changedAt = now,
                reason = "Badge confirmed by me from the notification",
            ),
        )
        true
    }

    /** A missed event added by hand: always marked manual, with an audit revision. */
    suspend fun addManual(direction: Direction, at: Instant, reason: String, note: String?) = db.withTransaction {
        val now = clock.millis()
        val entity = PresenceEventEntity(
            day = dayOf(at).toString(),
            direction = direction.name,
            atUtc = at.toEpochMilli(),
            badgeAtUtc = null,
            sources = SignalSource.MANUAL.name,
            isManual = true,
            manualReason = reason,
            note = note?.takeIf { it.isNotBlank() },
            createdAt = now,
            updatedAt = now,
        )
        val id = events.insert(entity)
        events.insertRevision(
            PresenceEventRevisionEntity(
                eventId = id,
                oldJson = null,
                newJson = "{\"direction\":\"${direction.name}\",\"at\":${at.toEpochMilli()}}",
                changedAt = now,
                reason = reason,
            ),
        )
    }
}

private fun PresenceEventEntity.toDomain() = PresenceEvent(
    id = id,
    direction = Direction.valueOf(direction),
    at = Instant.ofEpochMilli(atUtc),
    badgeAt = badgeAtUtc?.let(Instant::ofEpochMilli),
    sources = sources.split(',').filter { it.isNotBlank() }.map { SignalSource.valueOf(it) }.toSet(),
    manual = isManual,
    reason = manualReason,
)

private fun PresenceEvent.toEntity(day: String, now: Long) = PresenceEventEntity(
    day = day,
    direction = direction.name,
    atUtc = at.toEpochMilli(),
    badgeAtUtc = badgeAt?.toEpochMilli(),
    sources = sources.joinToString(",") { it.name },
    isManual = manual,
    manualReason = reason,
    note = null,
    createdAt = now,
    updatedAt = now,
)
