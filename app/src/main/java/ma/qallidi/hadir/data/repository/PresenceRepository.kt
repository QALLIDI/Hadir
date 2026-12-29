package ma.qallidi.hadir.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.data.db.HadirDatabase
import ma.qallidi.hadir.data.db.PresenceEventEntity
import ma.qallidi.hadir.data.db.PresenceEventRevisionEntity
import ma.qallidi.hadir.data.db.RawSignalEntity
import ma.qallidi.hadir.domain.engine.DoubleBadge
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.engine.FusionEngine
import ma.qallidi.hadir.domain.engine.ManualMatch
import ma.qallidi.hadir.domain.evidence.IntegrityChain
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

    /** First day with any event: tracking started then. Null before the first event. */
    val firstDay: Flow<LocalDate?> = events.observeFirstDay().map { it?.let(LocalDate::parse) }

    suspend fun eventsBetween(from: LocalDate, to: LocalDate): List<PresenceEvent> =
        events.getRange(from.toString(), to.toString()).map { it.toDomain() }

    suspend fun eventsOn(day: LocalDate): List<PresenceEvent> = events.getDay(day.toString()).map { it.toDomain() }

    /** Records a raw signal (always kept) and updates the day's presence events through the fusion engine. */
    suspend fun record(signal: Signal, rules: WorkRules = WorkRules(), payloadJson: String? = null): FusionChange = db.withTransaction {
        val now = clock.millis()
        val prevHash = signals.lastHash() ?: IntegrityChain.GENESIS
        signals.insert(
            RawSignalEntity(
                source = signal.source.name,
                kind = signal.kind.name,
                atUtc = signal.at.toEpochMilli(),
                payloadJson = payloadJson,
                createdAt = now,
                prevHash = prevHash,
                hash = IntegrityChain.link(prevHash, signal.source.name, signal.kind.name, signal.at.toEpochMilli(), now),
            ),
        )
        val day = dayOf(signal.at).toString()
        dropRedundant(day, now)
        val rows = events.getDay(day)
        val current = rows.map { it.toDomain() }
        val change = FusionEngine.apply(current, signal, rules)
        when (change) {
            is FusionChange.Added -> events.insert(change.event.toEntity(day, now))
            is FusionChange.Merged -> {
                val row = rows.first { it.id == change.before.id }
                events.update(
                    row.copy(
                        atUtc = change.after.at.toEpochMilli(),
                        badgeAtUtc = change.after.badgeAt?.toEpochMilli(),
                        sources = change.after.sources.joinToString(",") { it.name },
                        isManual = change.after.manual,
                        updatedAt = now,
                    ),
                )
            }
            is FusionChange.FlapCancelled -> events.delete(rows.first { it.id == change.removed.id })
            is FusionChange.Ignored -> Unit
        }
        change
    }

    /** Cleans the phantom moves an older version may have stored today. */
    suspend fun cleanDay(day: LocalDate) = db.withTransaction {
        repairDoubles(day, clock.millis())
        repairPasses(day, clock.millis())
        matchManual(day, clock.millis())
        dropRedundant(day.toString(), clock.millis())
    }

    /** One badge stored as two moves (reader + STid screen). The signals say what saw each badge; every change is audited. */
    private suspend fun repairDoubles(day: LocalDate, now: Long) {
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val via = signals.find(SignalSource.STID.name, SignalKind.BADGE.name, from, to).mapNotNull { s ->
            val payload = s.payloadJson.orEmpty()
            listOf("reader", "screen").firstOrNull { "\"via\":\"$it\"" in payload }?.let { Instant.ofEpochMilli(s.atUtc) to it }
        }.toMap()
        val rows = events.getDay(day.toString())
        apply(DoubleBadge.repair(rows.map { it.toDomain() }, via), rows, now, "Same badge seen by the reader and by STid's screen")
    }

    private suspend fun matchManual(day: LocalDate, now: Long) {
        val rows = events.getDay(day.toString())
        apply(ManualMatch.repair(rows.map { it.toDomain() }), rows, now, "Same move as the badge next to it")
    }

    /** "It was an entry / an exit": turns a move round. MANUAL joins its sources, so exports show it was corrected. */
    suspend fun flip(id: Long, day: LocalDate) = db.withTransaction {
        val row = events.getDay(day.toString()).firstOrNull { it.id == id } ?: return@withTransaction
        val now = clock.millis()
        val turned = if (row.direction == Direction.IN.name) Direction.OUT.name else Direction.IN.name
        val sources = (row.sources.split(',').filter { it.isNotBlank() } + SignalSource.MANUAL.name).distinct().joinToString(",")
        events.update(row.copy(direction = turned, sources = sources, updatedAt = now))
        events.insertRevision(
            PresenceEventRevisionEntity(
                eventId = row.id, oldJson = "{\"direction\":\"${row.direction}\",\"sources\":\"${row.sources}\"}",
                newJson = "{\"direction\":\"$turned\",\"sources\":\"$sources\"}", changedAt = now, reason = "Direction corrected by me",
            ),
        )
    }

    /** Removes a wrong move. A badge STid confirmed stays; the raw signals and an audit revision are always kept. */
    suspend fun remove(id: Long, day: LocalDate) = db.withTransaction {
        val row = events.getDay(day.toString()).firstOrNull { it.id == id } ?: return@withTransaction
        if (SignalSource.STID.name in row.sources.split(',')) return@withTransaction
        events.delete(row)
        events.insertRevision(
            PresenceEventRevisionEntity(
                eventId = row.id, oldJson = "{\"direction\":\"${row.direction}\",\"atUtc\":${row.atUtc},\"sources\":\"${row.sources}\"}",
                newJson = "{\"deleted\":true}", changedAt = clock.millis(), reason = "Removed by me",
            ),
        )
    }

    /** Reader passes V2.10 stored as moves while STid's screen was being read. Those kept on purpose say "stid_off". */
    private suspend fun repairPasses(day: LocalDate, now: Long) {
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val passes = signals.find(SignalSource.READER.name, SignalKind.BADGE.name, from, to)
            .filter { "stid_off" !in it.payloadJson.orEmpty() }.map { Instant.ofEpochMilli(it.atUtc) }.toSet()
        if (passes.isEmpty()) return
        val rows = events.getDay(day.toString())
        val repair = DoubleBadge.repairPasses(rows.map { it.toDomain() }, passes, WorkRules().badgeConfirmWindow)
        apply(repair, rows, now, "Walked past the reader, no badge on STid's screen")
    }

    private suspend fun apply(repair: DoubleBadge.Repair, rows: List<PresenceEventEntity>, now: Long, reason: String) {
        repair.removed.forEach { e ->
            val row = rows.first { it.id == e.id }
            events.delete(row)
            events.insertRevision(
                PresenceEventRevisionEntity(
                    eventId = row.id, oldJson = "{\"direction\":\"${row.direction}\",\"atUtc\":${row.atUtc},\"sources\":\"${row.sources}\"}",
                    newJson = "{\"deleted\":true}", changedAt = now, reason = reason,
                ),
            )
        }
        repair.flipped.forEach { e ->
            val row = rows.first { it.id == e.id }
            events.update(row.copy(direction = e.direction.name, updatedAt = now))
            events.insertRevision(
                PresenceEventRevisionEntity(
                    eventId = row.id, oldJson = "{\"direction\":\"${row.direction}\"}", newJson = "{\"direction\":\"${e.direction.name}\"}",
                    changedAt = now, reason = "Direction was swapped by a move that was not one",
                ),
            )
        }
    }

    /** The raw signals behind a dropped event are kept, and the removal is written to the audit trail. */
    private suspend fun dropRedundant(day: String, now: Long) {
        val rows = events.getDay(day)
        val ids = FusionEngine.redundant(rows.map { it.toDomain() }).map { it.id }.toSet()
        rows.filter { it.id in ids }.forEach { row ->
            events.delete(row)
            events.insertRevision(
                PresenceEventRevisionEntity(
                    eventId = row.id,
                    oldJson = "{\"direction\":\"${row.direction}\",\"atUtc\":${row.atUtc},\"sources\":\"${row.sources}\"}",
                    newJson = "{\"deleted\":true}",
                    changedAt = now,
                    reason = "Late detection repeating the previous move",
                ),
            )
        }
    }

    /** Keeps a signal as evidence only, without changing presence (e.g. office Wi-Fi lost, which is too noisy to mean an exit). */
    suspend fun recordEvidence(signal: Signal, payloadJson: String? = null) = db.withTransaction {
        val now = clock.millis()
        val prevHash = signals.lastHash() ?: IntegrityChain.GENESIS
        signals.insert(
            RawSignalEntity(
                source = signal.source.name,
                kind = signal.kind.name,
                atUtc = signal.at.toEpochMilli(),
                payloadJson = payloadJson,
                createdAt = now,
                prevHash = prevHash,
                hash = IntegrityChain.link(prevHash, signal.source.name, signal.kind.name, signal.at.toEpochMilli(), now),
            ),
        )
        Unit
    }

    /** Verifies the tamper-evident chain over all raw signals, for the export and the privacy screen. */
    suspend fun verifyIntegrity(): IntegrityChain.Result = IntegrityChain.verify(
        signals.allOrdered().map { IntegrityChain.Row(it.source, it.kind, it.atUtc, it.createdAt, it.prevHash, it.hash) },
    )

    suspend fun signalCount(): Int = signals.count()

    /**
     * Where the phone was ~45 s after a badge says whether it was an entry or an exit. Fixes the badge's
     * event when the simple in/out switch got it wrong; removes it when it was only a walk past the reader
     * (you stayed on the same side). Every change gets an audit revision.
     * @return what happened, for the badge log.
     */
    suspend fun applyPositionDirection(badgeAt: Instant, dir: Direction): String = db.withTransaction {
        val rows = events.getDay(dayOf(badgeAt).toString())
        val idx = rows.indexOfLast { !it.isManual && it.atUtc == badgeAt.toEpochMilli() }
        if (idx < 0) return@withTransaction "no event to check"
        val row = rows[idx]
        val label = if (dir == Direction.IN) "entry" else "exit"
        if (row.direction == dir.name) return@withTransaction "$label confirmed by position"
        if (SignalSource.MANUAL.name in row.sources.split(',')) return@withTransaction "kept (direction set by hand)"
        // GPS or Wi-Fi saw the same move as the badge: two signals agree, a single indoor fix doesn't overrule them.
        if (row.sources.split(',').any { it == SignalSource.GEOFENCE.name || it == SignalSource.WIFI.name }) {
            return@withTransaction "kept (GPS agrees with the badge)"
        }
        val now = clock.millis()
        val before = rows.getOrNull(idx - 1)?.direction ?: Direction.OUT.name
        // A badge STid accepted is never a walk-past: the move before it was missed, so only the direction is fixed.
        val passBy = idx == rows.lastIndex && before == dir.name && SignalSource.STID.name !in row.sources.split(',')
        if (passBy) {
            events.delete(row)
            events.insertRevision(
                PresenceEventRevisionEntity(
                    eventId = row.id,
                    oldJson = "{\"direction\":\"${row.direction}\",\"atUtc\":${row.atUtc}}",
                    newJson = "{\"deleted\":true}",
                    changedAt = now,
                    reason = "Walked past the reader: position says still ${if (dir == Direction.IN) "inside" else "outside"}",
                ),
            )
            "walk past the reader, ignored"
        } else {
            events.update(row.copy(direction = dir.name, updatedAt = now))
            events.insertRevision(
                PresenceEventRevisionEntity(
                    eventId = row.id,
                    oldJson = "{\"direction\":\"${row.direction}\"}",
                    newJson = "{\"direction\":\"${dir.name}\"}",
                    changedAt = now,
                    reason = "Direction from position after the badge",
                ),
            )
            "corrected to $label by position"
        }
    }

    /**
     * "I badged" from the missed-badge notification: marks today's last un-badged event as badged at its own
     * time, adds MANUAL to its sources and writes an audit revision (it's my word, not STid's).
     */
    suspend fun confirmBadge(day: LocalDate): Boolean = db.withTransaction {
        val row = events.getDay(day.toString()).lastOrNull()?.takeIf { it.badgeAtUtc == null } ?: return@withTransaction false
        val now = clock.millis()
        // "I badged" is my own word, not STid, so it does NOT become a real badge (badgeAt stays null).
        // Adding MANUAL marks it acknowledged, which silences the missed-badge alert without faking a badge time.
        val sources = (row.sources.split(',').filter { it.isNotBlank() } + SignalSource.MANUAL.name).distinct().joinToString(",")
        val updated = row.copy(sources = sources, updatedAt = now)
        events.update(updated)
        events.insertRevision(
            PresenceEventRevisionEntity(
                eventId = row.id,
                oldJson = "{\"sources\":\"${row.sources}\"}",
                newJson = "{\"sources\":\"$sources\",\"acknowledged\":true}",
                changedAt = now,
                reason = "Marked acknowledged by me (not a real badge)",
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
        matchManual(dayOf(at), now)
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
