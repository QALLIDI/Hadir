package ma.qallidi.hadir.signals.stid

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.domain.engine.StidMatcher
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.signals.SignalRecorder
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Classifies STid notifications one at a time (so duplicates are caught) and records badges. */
@Singleton
class StidProcessor @Inject constructor(
    private val settings: SettingsRepository,
    private val log: StidLog,
    private val recorder: SignalRecorder,
) {
    private val lock = Mutex()

    /** [read] is only called for the STid package, so other apps' notifications are never read. */
    suspend fun handle(packageName: String, read: () -> StidNotice) = lock.withLock {
        val s = settings.current()
        if (!s.stidEnabled) return@withLock
        val rules = s.stidRules()
        if (!packageName.equals(rules.packageName, ignoreCase = true)) return@withLock

        val notice = read()
        val recent = log.current()
        val lastBadgeAt = recent.firstOrNull { it.verdict.isBadge }?.notice?.at
        val verdict = StidMatcher.classify(notice, rules, recent.firstOrNull()?.notice, lastBadgeAt)
        log.add(StidLogEntry(notice, verdict))

        if (verdict.isBadge) {
            val payload = JSONObject()
                .put("title", notice.title)
                .put("text", notice.text)
                .put("ongoing", notice.ongoing)
                .toString()
            recorder.record(Signal(SignalSource.STID, SignalKind.BADGE, notice.at), payload)
        }
    }
}
