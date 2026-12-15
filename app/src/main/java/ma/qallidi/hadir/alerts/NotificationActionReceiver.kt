package ma.qallidi.hadir.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint

/** "I badged" button on the missed-badge and entry/exit notifications. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CONFIRM_BADGE) return
        val deps = context.receiverEntryPoint()
        val pending = goAsync()
        deps.scope().launch {
            try {
                val today = deps.presence().dayOf(deps.clock().instant())
                deps.presence().confirmBadge(today)
                deps.alerts().refresh(null)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM_BADGE = "ma.qallidi.hadir.CONFIRM_BADGE"
    }
}
