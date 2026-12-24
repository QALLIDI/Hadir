package ma.qallidi.hadir.evidence

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.HistoryCsv
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Readable copies of the history in Downloads/Hadir/history (Android 10+), kept up to date by themselves:
 * - `hadir-2026-12.csv`: one file per month, with its days and every entry and exit;
 * - `hadir-months.csv`: one line per month.
 * The database stays the source of truth; these files are never read back.
 */
@Singleton
class HistoryFiles @Inject constructor(
    @ApplicationContext private val context: Context,
    private val history: HistoryRepository,
    private val presence: PresenceRepository,
    private val calendar: CalendarRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    private val lock = Mutex()

    /** The test app writes next to the real one, never over it. */
    private val folder = if (context.packageName.endsWith(".test")) "Hadir/history-test" else "Hadir/history"

    val supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Emits at start and whenever something that shows in the files may have changed. */
    val changes: Flow<Unit> = combine(
        presence.observeRange(LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1)), calendar.context, settings.settings,
    ) { _, _, _ -> }

    /** The automatic copy: silent, and only when the user keeps it on. */
    suspend fun autoSave() {
        if (settings.current().historyFiles) runCatching { save() }
    }

    /** @return the number of months saved. Files whose content is already right are left alone. */
    suspend fun save(): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            check(supported) { "Android 10+" }
            val first = presence.firstDay.first() ?: return@withLock 0
            val current = YearMonth.from(clock.instant().atZone(zone))
            val months = generateSequence(YearMonth.from(first)) { it.plusMonths(1) }
                .takeWhile { !it.isAfter(current) }
                .toList()
                // Days before Hadir was installed are left out.
                .map { m -> m to history.load(m.atDay(1), m.atEndOfMonth()).filter { it.tracked } }
            months.forEach { (m, days) ->
                write("hadir-$m.csv", HistoryCsv.days(days, presence.eventsBetween(m.atDay(1), m.atEndOfMonth()), zone))
            }
            write("hadir-months.csv", HistoryCsv.months(months))
            months.size
        }
    }

    private fun write(name: String, text: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = context.contentResolver
        val bytes = text.toByteArray(Charsets.UTF_8)
        fun put(uri: Uri) = requireNotNull(resolver.openOutputStream(uri, "wt")) { "Couldn't write $name" }.use { it.write(bytes) }

        val own = findOwn(name)
        if (own != null) {
            val old = runCatching { resolver.openInputStream(own)?.use { it.readBytes() } }.getOrNull()
            if (old != null && old.contentEquals(bytes)) return
            // The file may have been deleted by hand since: then write a new one below.
            if (runCatching { put(own) }.isSuccess) return
        }
        val created = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$folder")
            },
        )
        put(requireNotNull(created) { "Couldn't create $name" })
    }

    /** The file this install created earlier (MediaStore only shows an app its own files). */
    private fun findOwn(name: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf(name, "%$folder/"),
            null,
        )?.use { c ->
            if (c.moveToFirst()) Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0).toString()) else null
        }
    }
}
