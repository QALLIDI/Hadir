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
    /** Tamper-evident chain (DB v3): SHA-256 of prevHash + this row's immutable fields. */
    val prevHash: String? = null,
    val hash: String? = null,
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

// ---- v2 (M4–M5) ----

/** A day type the user chose. Days without a row follow the work week, holidays and Ramadan. */
@Entity(tableName = "day_type")
data class DayTypeEntity(
    @PrimaryKey val day: String,
    val type: String,
    val note: String?,
)

/** Ramadan dates and target for one year (estimated from the Hijri calendar until confirmed). */
@Entity(tableName = "ramadan_period")
data class RamadanEntity(
    @PrimaryKey val year: Int,
    val startDay: String,
    val endDay: String,
    val targetMinutes: Int,
    val confirmed: Boolean,
)

@Entity(tableName = "hr_report")
data class HrReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val importedAt: Long,
    val periodStart: String?,
    val periodEnd: String?,
)

/** One day of an imported HR report; times are ISO HH:mm:ss strings. */
@Entity(tableName = "hr_record", indices = [Index("reportId"), Index("day")])
data class HrRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reportId: Long,
    val day: String,
    val inTime: String?,
    val lunchOut: String?,
    val lunchIn: String?,
    val outTime: String?,
)
