package ma.qallidi.hadir.signals.stid

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.StidRules
import ma.qallidi.hadir.domain.engine.StidScreenMatcher

/**
 * Watches STid Mobile ID's screen only (packageNames in res/xml/stid_screen_service.xml) for the
 * "Successful identification" panel. Observe-only: never clicks, types or reads any other app.
 */
class StidScreenService : AccessibilityService() {

    /** True while the success panel is on screen, so one panel = one badge. */
    private var showing = false

    private val handler = Handler(Looper.getMainLooper())
    private var lastEventAt = 0L

    // One visit to STid, for the note in the badge log when no success message was seen.
    private var found = false
    private var mostTexts = 0
    private var hint: String? = null

    private val recheck = Runnable { check(emptyList(), null) }
    private val endOfVisit = Runnable {
        if (!found) {
            val deps = applicationContext.receiverEntryPoint()
            val at = deps.clock().instant()
            val count = mostTexts
            val seen = hint
            deps.scope().launch { deps.stid().screenWithoutSuccess(count, seen, at) }
        }
    }

    override fun onServiceConnected() {
        connected = true
        // Clears the "reading is off" notification.
        val deps = applicationContext.receiverEntryPoint()
        deps.scope().launch { deps.alerts().refresh(null) }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.packageName?.toString() != StidRules.DEFAULT_PACKAGE) return
        if (quiet()) {
            // The day is over: nothing on the screen is looked at.
            showing = false
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastEventAt > VISIT_GAP_MS) {
            found = false
            mostTexts = 0
            hint = null
            handler.removeCallbacks(endOfVisit)
            handler.postDelayed(endOfVisit, VISIT_NOTE_MS)
        }
        lastEventAt = now
        check(e.text.orEmpty().map { it.toString() } + listOfNotNull(e.contentDescription?.toString()), e.source)
        // The panel may still be filling in: look once more when things have settled.
        handler.removeCallbacks(recheck)
        handler.postDelayed(recheck, RECHECK_MS)
    }

    private fun check(eventTexts: List<String>, source: AccessibilityNodeInfo?) {
        // The window the event came from (a dialog has its own), then the one in front.
        val roots = listOfNotNull(source?.let(::top), rootInActiveWindow)
            .filter { it.packageName?.toString() == StidRules.DEFAULT_PACKAGE }
        val texts = eventTexts + roots.flatMap(::textsOf)
        if (texts.isEmpty()) return // nothing readable: says nothing about the panel
        val line = StidScreenMatcher.successLine(texts)
        if (line == null) {
            // Readable and no success message: the panel is gone, so the next one is a new badge.
            if (roots.isNotEmpty()) showing = false
            mostTexts = maxOf(mostTexts, texts.distinct().size)
            hint = hint ?: StidScreenMatcher.hint(texts)
            return
        }
        found = true
        if (showing) return
        showing = true
        val deps = applicationContext.receiverEntryPoint()
        val at = deps.clock().instant()
        deps.scope().launch { deps.stid().handleScreen(line, at) }
    }

    private fun top(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
        var n = node
        repeat(MAX_DEPTH) { n = n.parent ?: return n }
        return n
    }

    /** Texts and descriptions (some toolkits only fill the description). Read in memory, never stored. */
    private fun textsOf(root: AccessibilityNodeInfo): List<String> {
        val out = mutableListOf<String>()
        val queue = ArrayDeque(listOf(root))
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val n = queue.removeFirst()
            visited++
            n.text?.let { out += it.toString() }
            n.contentDescription?.let { out += it.toString() }
            for (i in 0 until n.childCount) n.getChild(i)?.let(queue::add)
        }
        return out
    }

    override fun onInterrupt() = Unit

    companion object {
        /** Android really runs the service. The system setting can say "on" while it is stopped (after an update, on Honor…). */
        @Volatile
        var connected = false
            private set

        /**
         * Day over: STid's screen is ignored until this time (UTC millis, next midnight). It ends by itself, unlike
         * switching the service off, which only the user could undo. A process restart just forgets it.
         */
        @Volatile
        var quietUntil = 0L

        @Volatile
        private var awakeUntil = 0L

        /** Back at the reader after the day was over: a badge may be coming. */
        fun wake() {
            awakeUntil = System.currentTimeMillis() + AWAKE_MS
        }

        private fun quiet(): Boolean = System.currentTimeMillis().let { it < quietUntil && it > awakeUntil }

        private const val AWAKE_MS = 5 * 60_000L
        private const val VISIT_GAP_MS = 60_000L
        private const val VISIT_NOTE_MS = 15_000L
        private const val RECHECK_MS = 700L
        private const val MAX_NODES = 400
        private const val MAX_DEPTH = 60
    }
}
