package ma.qallidi.hadir.signals.stid

import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.domain.engine.StidMatcher
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.i18n.strings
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
    private val lock get() = log.badgeLock

    /**
     * The "Successful identification" panel appeared on STid's screen: a real badge. One per appearance;
     * a second one within 20 s is the same badge.
     */
    suspend fun handleScreen(line: String, at: java.time.Instant) = lock.withLock {
        val s = settings.current()
        if (!s.stidEnabled) return@withLock
        val recent = log.current()
        // The reader's own entries don't count: this screen is what confirms them.
        val lastBadgeAt = recent.firstOrNull { it.verdict.isBadge && it.notice.packageName != StidLog.READER }?.notice?.at
        val duplicate = lastBadgeAt != null && java.time.Duration.between(lastBadgeAt, at).abs().seconds < 20
        // Reader name only; the card number shown on screen is never stored.
        val notice = StidNotice(s.stidRules().packageName, "screen", "STid screen", line, false, at)
        log.add(StidLogEntry(notice, if (duplicate) StidVerdict.DUPLICATE else StidVerdict.BADGE))
        val signal = Signal(SignalSource.STID, SignalKind.BADGE, at)
        val payload = JSONObject().put("via", StidLog.SCREEN).put("text", line).toString()
        // If the reader saw this pass first, the event takes this time and becomes a real badge (FusionEngine).
        if (!duplicate) recorder.record(signal, payload)
    }

    /**
     * STid was open but no success message was seen: a note in the badge log, to tell "Hadir can't read STid"
     * from "no badge". Only a count and one masked line, never the card or its number. The last note replaces the previous one.
     */
    suspend fun screenWithoutSuccess(texts: Int, hint: String?, at: java.time.Instant) = lock.withLock {
        val s = settings.current()
        if (!s.stidEnabled) return@withLock
        val text = s.language.strings().stidSeenNoSuccess(texts) + (hint?.let { " · “$it”" } ?: "")
        log.replace(StidLogEntry(StidNotice(s.stidRules().packageName, "screen-note", "STid screen", text, false, at), StidVerdict.NO_MATCH))
    }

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
