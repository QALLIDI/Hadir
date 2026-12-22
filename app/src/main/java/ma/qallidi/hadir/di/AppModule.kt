package ma.qallidi.hadir.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ma.qallidi.hadir.data.db.HadirDatabase
import java.time.Clock
import java.time.ZoneId
import javax.inject.Qualifier
import javax.inject.Singleton

/** Scope that outlives screens: receivers, alarms and background refreshes run here. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): HadirDatabase =
        Room.databaseBuilder(context, HadirDatabase::class.java, "hadir.db")
            .addMigrations(HadirDatabase.MIGRATION_1_2, HadirDatabase.MIGRATION_2_3)
            .build()

    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    /** Day boundaries and display (CLAUDE.md rule 2): never a hard-coded offset. */
    @Provides
    @Singleton
    fun zone(): ZoneId = ZoneId.of("Africa/Casablanca")

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
