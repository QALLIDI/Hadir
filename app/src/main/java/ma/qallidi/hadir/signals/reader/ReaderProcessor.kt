package ma.qallidi.hadir.signals.reader

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.signals.Permissions
import ma.qallidi.hadir.signals.stid.StidScreenService
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.StidLog
import ma.qallidi.hadir.data.prefs.StidLogEntry
import ma.qallidi.hadir.domain.engine.ReaderProximity
import ma.qallidi.hadir.domain.engine.ReaderRules
import ma.qallidi.hadir.domain.engine.ReaderState
import ma.qallidi.hadir.domain.engine.StidNotice
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.signals.SignalRecorder
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import org.json.JSONObject
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Turns reader sightings into passes at the reader, one at a time. */
@Singleton
class ReaderProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val recorder: SignalRecorder,
    private val log: StidLog,
) {
    private val lock get() = log.badgeLock
    private var state = ReaderState()
    private var restored = false

    suspend fun onSample(address: String, rssi: Int, at: Instant) = lock.withLock {
        val s = settings.current()
        if (!s.readerEnabled) return@withLock
        val reader = s.readers.firstOrNull { it.address.equals(address, ignoreCase = true) } ?: return@withLock
        if (!restored) {
            // A fresh process: start from the last badge we logged so one pass is never counted twice.
            restored = true
            val last = log.current().firstOrNull { it.notice.packageName == SOURCE }?.notice?.at
            state = ReaderState(near = last != null, lastStrongAt = last, lastBadgeAt = last)
        }
        val (next, badge) = ReaderProximity.onSample(state, rssi, at, ReaderRules(thresholdDbm = s.readerThresholdDbm))
        state = next
        if (!badge) return@withLock
        StidScreenService.wake()

        // Next to the reader. While STid's screen is read, only a badge seen there makes a move; otherwise this is all we have.
        val stidRead = s.stidEnabled && Permissions.status(context).stidRunning
        val signal = Signal(SignalSource.READER, SignalKind.BADGE, at)
        val payload = JSONObject().put("via", StidLog.READER).put("rssi", rssi).put("reader", reader.name)
            .apply { if (!stidRead) put("stid_off", true) }.toString()
        val title = "Reader ${reader.name.ifBlank { address.takeLast(5) }}"
        // STid's screen already recorded this badge: extra evidence, not another move.
        if (log.alreadySeen(StidLog.READER, at)) {
            recorder.evidence(signal, payload)
            log.add(StidLogEntry(StidNotice(SOURCE, address, title, "$rssi dBm · same badge as STid's screen", false, at), StidVerdict.DUPLICATE))
            return@withLock
        }
        val change = recorder.record(signal, payload, readerAlone = !stidRead)
        val what = when (change) {
            is FusionChange.Added -> if (change.event.direction == Direction.IN) "entry recorded" else "exit recorded"
            is FusionChange.Merged -> "confirmed your move"
            else -> "not a move without STid's screen"
        }
        log.add(
            StidLogEntry(
                StidNotice(SOURCE, address, title, "$rssi dBm · $what", false, at),
                StidVerdict.AT_READER,
            ),
        )
    }

    companion object {
        /** Marks reader entries in the shared badge log. */
        const val SOURCE = StidLog.READER
    }
}
