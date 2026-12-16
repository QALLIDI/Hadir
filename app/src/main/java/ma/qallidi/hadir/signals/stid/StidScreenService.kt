package ma.qallidi.hadir.signals.stid

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.StidScreenMatcher

/**
 * Watches STid Mobile ID's screen only (packageNames in res/xml/stid_screen_service.xml) for the
 * "Successful identification" panel. Observe-only: never clicks, types or reads any other app.
 */
class StidScreenService : AccessibilityService() {

    /** True while the success panel is on screen, so one panel = one badge. */
    private var showing = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val texts = buildList {
            e.text?.forEach { add(it.toString()) }
            e.contentDescription?.let { add(it.toString()) }
            rootInActiveWindow?.let { root ->
                root.findAccessibilityNodeInfosByText("identification").forEach { node ->
                    node.text?.let { add(it.toString()) }
                }
            }
        }
        val line = StidScreenMatcher.successLine(texts)
        if (line == null) {
            if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) showing = false
            return
        }
        if (showing) return
        showing = true
        val deps = applicationContext.receiverEntryPoint()
        val at = deps.clock().instant()
        deps.scope().launch { deps.stid().handleScreen(line, at) }
    }

    override fun onInterrupt() = Unit
}
