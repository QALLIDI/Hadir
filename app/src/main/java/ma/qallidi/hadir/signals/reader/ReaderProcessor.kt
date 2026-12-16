package ma.qallidi.hadir.signals.reader

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.domain.engine.ReaderProximity
import ma.qallidi.hadir.domain.engine.ReaderRules
import ma.qallidi.hadir.domain.engine.ReaderState
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.signals.SignalRecorder
import org.json.JSONObject
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Turns reader sightings into badges, one at a time. */
@Singleton
class ReaderProcessor @Inject constructor(
    private val settings: SettingsRepository,
    private val recorder: SignalRecorder,
    private val log: StidLog,
) {
    private val lock = Mutex()
    private var state = ReaderState()
    private var restored = false

    suspend fun onSample(address: String, rssi: Int, at: Instant) = lock.withLock {
        val s = settings.current()
        if (!s.readerEnabled) return@withLock
        val reader = s.readers.firstOrNull { it.address.equals(address, ignoreCase = true) } ?: return@withLock
        if (!restored) {
            // A fresh process: start from the last badge we logged so one pass is never counted twice.
            restored = true
            val last = log.current().firstOrNull { it.notice.packageName == SOURCE && it.verdict.isBadge }?.notice?.at
            state = ReaderState(near = last != null, lastStrongAt = last, lastBadgeAt = last)
        }
        val (next, badge) = ReaderProximity.onSample(state, rssi, at, ReaderRules(thresholdDbm = s.readerThresholdDbm))
        state = next
        if (!badge) return@withLock

        val change = recorder.readerBadge(
            at,
            JSONObject().put("via", "reader").put("rssi", rssi).put("reader", reader.name).toString(),
        )
        log.add(
            StidLogEntry(
                StidNotice(SOURCE, address, "Reader ${reader.name.ifBlank { address.takeLast(5) }}", "$rssi dBm" +
                    if (change == null) " · waiting for GPS/Wi-Fi" else " · confirmed your move", false, at),
                StidVerdict.BADGE,
            ),
        )
    }

    companion object {
        /** Marks reader entries in the shared badge log. */
        const val SOURCE = "reader"
    }
}
