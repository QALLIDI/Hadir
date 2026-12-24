package ma.qallidi.hadir.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RawSignalDao {
    @Insert
    suspend fun insert(signal: RawSignalEntity): Long

    @Query("SELECT * FROM raw_signal WHERE atUtc BETWEEN :fromUtc AND :toUtc ORDER BY atUtc")
    fun observeBetween(fromUtc: Long, toUtc: Long): Flow<List<RawSignalEntity>>

    @Query("SELECT * FROM raw_signal WHERE source = :source AND kind = :kind AND atUtc BETWEEN :fromUtc AND :toUtc ORDER BY atUtc")
    suspend fun find(source: String, kind: String, fromUtc: Long, toUtc: Long): List<RawSignalEntity>

    /** Latest hash in the chain, or null before the chain started. */
    @Query("SELECT hash FROM raw_signal WHERE hash IS NOT NULL ORDER BY id DESC LIMIT 1")
    suspend fun lastHash(): String?

    /** Every signal in insertion order, for integrity verification. */
    @Query("SELECT * FROM raw_signal ORDER BY id")
    suspend fun allOrdered(): List<RawSignalEntity>

    @Query("SELECT COUNT(*) FROM raw_signal")
    suspend fun count(): Int

    /** Restore only (HistoryBackup): the table is refilled in the same transaction, saved rows unchanged. */
    @Query("DELETE FROM raw_signal")
    suspend fun clearForRestore()

    @Insert
    suspend fun insertAll(signals: List<RawSignalEntity>)
}

@Dao
interface PresenceEventDao {
    @Query("SELECT * FROM presence_event WHERE day = :day ORDER BY atUtc")
    fun observeDay(day: String): Flow<List<PresenceEventEntity>>

    @Query("SELECT * FROM presence_event WHERE day = :day ORDER BY atUtc")
    suspend fun getDay(day: String): List<PresenceEventEntity>

    @Query("SELECT MIN(day) FROM presence_event")
    fun observeFirstDay(): Flow<String?>

    /** ISO day strings sort like dates, so BETWEEN works. */
    @Query("SELECT * FROM presence_event WHERE day BETWEEN :from AND :to ORDER BY atUtc")
    fun observeRange(from: String, to: String): Flow<List<PresenceEventEntity>>

    @Query("SELECT * FROM presence_event WHERE day BETWEEN :from AND :to ORDER BY atUtc")
    suspend fun getRange(from: String, to: String): List<PresenceEventEntity>

    @Insert
    suspend fun insert(event: PresenceEventEntity): Long

    @Update
    suspend fun update(event: PresenceEventEntity)

    /** Only used to cancel a GPS-drift exit; the raw signals behind it are kept. */
    @Delete
    suspend fun delete(event: PresenceEventEntity)

    @Insert
    suspend fun insertRevision(revision: PresenceEventRevisionEntity): Long

    @Query("SELECT * FROM presence_event ORDER BY id")
    suspend fun all(): List<PresenceEventEntity>

    @Query("SELECT * FROM presence_event_revision ORDER BY id")
    suspend fun allRevisions(): List<PresenceEventRevisionEntity>

    /** Restore only (HistoryBackup), like [RawSignalDao.clearForRestore]. */
    @Query("DELETE FROM presence_event")
    suspend fun clearForRestore()

    @Query("DELETE FROM presence_event_revision")
    suspend fun clearRevisionsForRestore()

    @Insert
    suspend fun insertAll(events: List<PresenceEventEntity>)

    @Insert
    suspend fun insertAllRevisions(revisions: List<PresenceEventRevisionEntity>)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM day_type")
    fun observeDayTypes(): Flow<List<DayTypeEntity>>

    @Query("SELECT * FROM day_type")
    suspend fun dayTypes(): List<DayTypeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setDayType(entity: DayTypeEntity)

    @Query("DELETE FROM day_type WHERE day = :day")
    suspend fun clearDayType(day: String)

    @Query("SELECT * FROM ramadan_period")
    fun observeRamadan(): Flow<List<RamadanEntity>>

    @Query("SELECT * FROM ramadan_period")
    suspend fun ramadan(): List<RamadanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setRamadan(entity: RamadanEntity)
}

@Dao
interface HrDao {
    @Insert
    suspend fun insertReport(report: HrReportEntity): Long

    @Insert
    suspend fun insertRecords(records: List<HrRecordEntity>)

    @Query("SELECT * FROM hr_report ORDER BY importedAt DESC LIMIT 1")
    fun observeLatestReport(): Flow<HrReportEntity?>

    @Query("SELECT * FROM hr_record WHERE reportId = :reportId ORDER BY day")
    fun observeRecords(reportId: Long): Flow<List<HrRecordEntity>>

    @Query("DELETE FROM hr_record")
    suspend fun clearRecords()

    @Query("DELETE FROM hr_report")
    suspend fun clearReports()
}
