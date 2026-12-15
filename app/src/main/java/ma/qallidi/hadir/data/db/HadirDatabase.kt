package ma.qallidi.hadir.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RawSignalEntity::class, PresenceEventEntity::class, PresenceEventRevisionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class HadirDatabase : RoomDatabase() {
    abstract fun rawSignalDao(): RawSignalDao
    abstract fun presenceEventDao(): PresenceEventDao
}
