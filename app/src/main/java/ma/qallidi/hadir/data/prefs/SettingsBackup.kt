package ma.qallidi.hadir.data.prefs

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.data.backup.HistoryBackup
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps everything (settings, history with its evidence, calendar) safe across an uninstall, in one file:
 * - an automatic copy in Downloads/Hadir/hadir-backup.json, rewritten after every change (Android 10+);
 * - manual export/import to a file the user picks.
 * Restore needs the user to pick the file, because a reinstalled app can't read the old copy on its own.
 * Files from before V2.9 (hadir-settings.json, settings only) can still be restored.
 */
@Singleton
class SettingsBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val history: HistoryBackup,
) {
    private var autoUri: Uri? = null

    /** The test app keeps its own copy, so it never mixes with the real app's settings. */
    private val fileName = if (context.packageName.endsWith(".test")) "hadir-test-backup.json" else FILE_NAME

    /** Writes the automatic copy. Silent on failure (it's a convenience, not the source of truth). */
    suspend fun saveAutoCopy() = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext
        runCatching {
            val json = content()
            val resolver = context.contentResolver
            val uri = autoUri ?: findOwnCopy() ?: resolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Hadir")
                },
            )
            if (uri != null) {
                resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                autoUri = uri
            }
        }.onFailure { autoUri = null } // e.g. the file was deleted by hand: look again next time
    }

    /** The copy this install created earlier (MediaStore only shows an app its own files). */
    private fun findOwnCopy(): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        return context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, arrayOf(fileName, "%Hadir%"), null,
        )?.use { c ->
            if (c.moveToFirst()) Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0).toString()) else null
        }
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val json = content()
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
            ?: error("Couldn't write the file")
    }

    private suspend fun content(): String =
        JSONObject(settings.exportJson()).put("version", 2).put("history", history.export()).toString()

    data class Restored(val settings: Int, val days: Int)

    /** History first: if it is refused, nothing has changed. */
    suspend fun importFrom(uri: Uri): Restored = withContext(Dispatchers.IO) {
        val json = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Couldn't read the file")
        val root = JSONObject(json)
        require(root.optString("app") == "hadir") { "Not a Hadir backup" }
        val days = root.optJSONObject("history")?.let { history.restore(it) } ?: 0
        Restored(settings.importJson(json), days)
    }

    companion object {
        const val FILE_NAME = "hadir-backup.json"
    }
}
