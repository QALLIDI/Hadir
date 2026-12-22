package ma.qallidi.hadir.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RawSignalEntity::class, PresenceEventEntity::class, PresenceEventRevisionEntity::class,
        DayTypeEntity::class, RamadanEntity::class, HrReportEntity::class, HrRecordEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class HadirDatabase : RoomDatabase() {
    abstract fun rawSignalDao(): RawSignalDao
    abstract fun presenceEventDao(): PresenceEventDao
    abstract fun calendarDao(): CalendarDao
    abstract fun hrDao(): HrDao

    companion object {
        /** v1 → v2: calendar and HR tables. Existing presence data is untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `day_type` (`day` TEXT NOT NULL, `type` TEXT NOT NULL, `note` TEXT, PRIMARY KEY(`day`))")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ramadan_period` (`year` INTEGER NOT NULL, `startDay` TEXT NOT NULL, " +
                        "`endDay` TEXT NOT NULL, `targetMinutes` INTEGER NOT NULL, `confirmed` INTEGER NOT NULL, PRIMARY KEY(`year`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `hr_report` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fileName` TEXT NOT NULL, " +
                        "`importedAt` INTEGER NOT NULL, `periodStart` TEXT, `periodEnd` TEXT)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `hr_record` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `reportId` INTEGER NOT NULL, " +
                        "`day` TEXT NOT NULL, `inTime` TEXT, `lunchOut` TEXT, `lunchIn` TEXT, `outTime` TEXT)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hr_record_reportId` ON `hr_record` (`reportId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hr_record_day` ON `hr_record` (`day`)")
            }
        }

        /** v2 → v3: tamper-evident hash chain columns on raw_signal. Old rows stay unchained (null). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `raw_signal` ADD COLUMN `prevHash` TEXT")
                db.execSQL("ALTER TABLE `raw_signal` ADD COLUMN `hash` TEXT")
            }
        }
    }
}
