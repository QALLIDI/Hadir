package ma.qallidi.hadir.data.backup

import androidx.room.withTransaction
import ma.qallidi.hadir.data.db.DayTypeEntity
import ma.qallidi.hadir.data.db.HadirDatabase
import ma.qallidi.hadir.data.db.PresenceEventEntity
import ma.qallidi.hadir.data.db.PresenceEventRevisionEntity
import ma.qallidi.hadir.data.db.RamadanEntity
import ma.qallidi.hadir.data.db.RawSignalEntity
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.backup.HistoryMerge
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** The database part of the backup file: raw signals, events, audit trail and calendar. The merge rules are in [HistoryMerge]. */
@Singleton
class HistoryBackup @Inject constructor(
    private val db: HadirDatabase,
    private val presence: PresenceRepository,
    private val clock: Clock,
) {
    private val signals = db.rawSignalDao()
    private val events = db.presenceEventDao()
    private val calendar = db.calendarDao()

    suspend fun export(): JSONObject = db.withTransaction {
        JSONObject()
            .put("signals", array(signals.allOrdered()) {
                JSONObject().put("source", it.source).put("kind", it.kind).put("at", it.atUtc).put("payload", it.payloadJson)
                    .put("created", it.createdAt).put("prev", it.prevHash).put("hash", it.hash)
            })
            .put("events", array(events.all()) {
                JSONObject().put("id", it.id).put("day", it.day).put("dir", it.direction).put("at", it.atUtc).put("badge", it.badgeAtUtc)
                    .put("sources", it.sources).put("manual", it.isManual).put("reason", it.manualReason).put("note", it.note)
                    .put("created", it.createdAt).put("updated", it.updatedAt)
            })
            .put("revisions", array(events.allRevisions()) {
                JSONObject().put("event", it.eventId).put("old", it.oldJson).put("new", it.newJson).put("at", it.changedAt).put("reason", it.reason)
            })
            .put("dayTypes", array(calendar.dayTypes()) { JSONObject().put("day", it.day).put("type", it.type).put("note", it.note) })
            .put("ramadan", array(calendar.ramadan()) {
                JSONObject().put("year", it.year).put("start", it.startDay).put("end", it.endDay)
                    .put("target", it.targetMinutes).put("confirmed", it.confirmed)
            })
    }

    /** All or nothing. @return the number of days in the backup's history. */
    suspend fun restore(json: JSONObject): Int {
        val backup = HistoryMerge.History(
            list(json, "signals") {
                HistoryMerge.Signal(it.getString("source"), it.getString("kind"), it.getLong("at"), it.text("payload"), it.getLong("created"), it.text("prev"), it.text("hash"))
            },
            list(json, "events") {
                HistoryMerge.Event(
                    it.getLong("id"), it.getString("day"), it.getString("dir"), it.getLong("at"), if (it.isNull("badge")) null else it.getLong("badge"),
                    it.getString("sources"), it.getBoolean("manual"), it.text("reason"), it.text("note"), it.getLong("created"), it.getLong("updated"),
                )
            },
            list(json, "revisions") {
                HistoryMerge.Revision(it.getLong("event"), it.text("old"), it.getString("new"), it.getLong("at"), it.text("reason"))
            },
        )
        val types = list(json, "dayTypes") { DayTypeEntity(it.getString("day"), it.getString("type"), it.text("note")) }
        val ramadan = list(json, "ramadan") {
            RamadanEntity(it.getInt("year"), it.getString("start"), it.getString("end"), it.getInt("target"), it.getBoolean("confirmed"))
        }

        db.withTransaction {
            HistoryMerge.merge(backup, current())?.let { write(it) }
            // Days already set on this phone win.
            val ownDays = calendar.dayTypes().map { it.day }.toSet()
            types.filter { it.day !in ownDays }.forEach { calendar.setDayType(it) }
            val ownYears = calendar.ramadan().map { it.year }.toSet()
            ramadan.filter { it.year !in ownYears }.forEach { calendar.setRamadan(it) }
        }
        presence.cleanDay(presence.dayOf(clock.instant()))
        return backup.events.map { it.day }.distinct().size
    }

    private suspend fun current() = HistoryMerge.History(
        signals.allOrdered().map { HistoryMerge.Signal(it.source, it.kind, it.atUtc, it.payloadJson, it.createdAt, it.prevHash, it.hash) },
        events.all().map {
            HistoryMerge.Event(
                it.id, it.day, it.direction, it.atUtc, it.badgeAtUtc, it.sources, it.isManual, it.manualReason, it.note, it.createdAt, it.updatedAt,
            )
        },
        events.allRevisions().map { HistoryMerge.Revision(it.eventId, it.oldJson, it.newJson, it.changedAt, it.reason) },
    )

    private suspend fun write(h: HistoryMerge.History) {
        signals.clearForRestore()
        events.clearForRestore()
        events.clearRevisionsForRestore()
        signals.insertAll(
            h.signals.map {
                RawSignalEntity(
                    source = it.source, kind = it.kind, atUtc = it.atUtc, payloadJson = it.payload, createdAt = it.createdAt,
                    prevHash = it.prevHash, hash = it.hash,
                )
            },
        )
        events.insertAll(
            h.events.map {
                PresenceEventEntity(
                    it.id, it.day, it.direction, it.atUtc, it.badgeAtUtc, it.sources, it.manual, it.reason, it.note, it.createdAt, it.updatedAt,
                )
            },
        )
        events.insertAllRevisions(
            h.revisions.map {
                PresenceEventRevisionEntity(eventId = it.eventId, oldJson = it.oldJson, newJson = it.newJson, changedAt = it.changedAt, reason = it.reason)
            },
        )
    }

    private fun <T> array(items: List<T>, toJson: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(toJson(it)) } }

    private fun <T> list(json: JSONObject, key: String, read: (JSONObject) -> T): List<T> {
        val a = json.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { read(a.getJSONObject(it)) }
    }

    /** Null values are simply absent from the file. */
    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)
}
