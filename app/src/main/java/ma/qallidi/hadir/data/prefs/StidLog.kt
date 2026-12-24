package ma.qallidi.hadir.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.engine.StidVerdict
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private val Context.stidLogStore by preferencesDataStore(name = "stid_log")

data class StidLogEntry(val notice: StidNotice, val verdict: StidVerdict)

/**
 * The last STid notifications and how Hadir classified them. Shown in Settings so the matching rules
 * can be tuned against STid's real wording. Stays on the phone; STid notifications only.
 */
@Singleton
class StidLog @Inject constructor(@ApplicationContext private val context: Context) {

    private val key = stringPreferencesKey("recent")

    val recent: Flow<List<StidLogEntry>> = context.stidLogStore.data.map { decode(it[key]) }

    suspend fun current(): List<StidLogEntry> = recent.first()

    suspend fun add(entry: StidLogEntry) {
        context.stidLogStore.edit { p -> p[key] = encode((listOf(entry) + decode(p[key])).take(MAX)) }
    }

    /** Like [add], but keeps only the newest entry with this key. */
    suspend fun replace(entry: StidLogEntry) {
        context.stidLogStore.edit { p ->
            p[key] = encode((listOf(entry) + decode(p[key]).filter { it.notice.key != entry.notice.key }).take(MAX))
        }
    }

    suspend fun clear() {
        context.stidLogStore.edit { it.remove(key) }
    }

    private fun encode(list: List<StidLogEntry>): String = JSONArray().apply {
        list.forEach { e ->
            put(
                JSONObject()
                    .put("pkg", e.notice.packageName)
                    .put("key", e.notice.key)
                    .put("title", e.notice.title)
                    .put("text", e.notice.text)
                    .put("ongoing", e.notice.ongoing)
                    .put("at", e.notice.at.toEpochMilli())
                    .put("verdict", e.verdict.name),
            )
        }
    }.toString()

    private fun decode(json: String?): List<StidLogEntry> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StidLogEntry(
                    StidNotice(
                        packageName = o.optString("pkg"),
                        key = o.optString("key"),
                        title = o.optString("title"),
                        text = o.optString("text"),
                        ongoing = o.optBoolean("ongoing"),
                        at = Instant.ofEpochMilli(o.optLong("at")),
                    ),
                    StidVerdict.entries.firstOrNull { it.name == o.optString("verdict") } ?: StidVerdict.NO_MATCH,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val MAX = 15
    }
}
