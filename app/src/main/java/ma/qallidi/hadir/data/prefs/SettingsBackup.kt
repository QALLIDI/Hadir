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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps settings (reader, office, Wi-Fi, rules, alerts, theme…) safe across an uninstall:
 * - an automatic copy in Downloads/Hadir/hadir-settings.json, rewritten after every change (Android 10+);
 * - manual export/import to a file the user picks.
 * Restore needs the user to pick the file, because a reinstalled app can't read the old copy on its own.
 */
@Singleton
class SettingsBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private var autoUri: Uri? = null

    /** The test app keeps its own copy, so it never mixes with the real app's settings. */
    private val fileName = if (context.packageName.endsWith(".test")) "hadir-test-settings.json" else FILE_NAME

    /** Writes the automatic copy. Silent on failure (it's a convenience, not the source of truth). */
    suspend fun saveAutoCopy() = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext
        runCatching {
            val json = settings.exportJson()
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
        }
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
        val json = settings.exportJson()
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
            ?: error("Couldn't write the file")
    }

    /** @return number of settings restored. */
    suspend fun importFrom(uri: Uri): Int = withContext(Dispatchers.IO) {
        val json = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Couldn't read the file")
        settings.importJson(json)
    }

    companion object {
        const val FILE_NAME = "hadir-settings.json"
    }
}
