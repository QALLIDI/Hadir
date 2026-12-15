package ma.qallidi.hadir.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Append-only raw evidence: never updated or deleted (CLAUDE.md rule 3). */
@Entity(tableName = "raw_signal", indices = [Index("atUtc")])
data class RawSignalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String,
    val kind: String,
    val atUtc: Long,
    val payloadJson: String? = null,
    val createdAt: Long,
)

@Entity(tableName = "presence_event", indices = [Index("day"), Index("atUtc")])
data class PresenceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Local day in Africa/Casablanca, ISO yyyy-MM-dd. */
    val day: String,
    val direction: String,
    val atUtc: Long,
    val badgeAtUtc: Long?,
    /** Comma-separated SignalSource names. */
    val sources: String,
    val isManual: Boolean,
    val manualReason: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Audit trail of every manual change to a presence event. */
@Entity(tableName = "presence_event_revision", indices = [Index("eventId")])
data class PresenceEventRevisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val oldJson: String?,
    val newJson: String,
    val changedAt: Long,
    val reason: String?,
)
