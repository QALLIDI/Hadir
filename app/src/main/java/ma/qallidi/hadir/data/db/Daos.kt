package ma.qallidi.hadir.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RawSignalDao {
    @Insert
    suspend fun insert(signal: RawSignalEntity): Long

    @Query("SELECT * FROM raw_signal WHERE atUtc BETWEEN :fromUtc AND :toUtc ORDER BY atUtc")
    fun observeBetween(fromUtc: Long, toUtc: Long): Flow<List<RawSignalEntity>>
}

@Dao
interface PresenceEventDao {
    @Query("SELECT * FROM presence_event WHERE day = :day ORDER BY atUtc")
    fun observeDay(day: String): Flow<List<PresenceEventEntity>>

    @Query("SELECT * FROM presence_event WHERE day = :day ORDER BY atUtc")
    suspend fun getDay(day: String): List<PresenceEventEntity>

    @Insert
    suspend fun insert(event: PresenceEventEntity): Long

    @Update
    suspend fun update(event: PresenceEventEntity)

    /** Only used to cancel a GPS-drift exit; the raw signals behind it are kept. */
    @Delete
    suspend fun delete(event: PresenceEventEntity)

    @Insert
    suspend fun insertRevision(revision: PresenceEventRevisionEntity): Long
}
