package ma.qallidi.hadir.signals.stid

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.StidNotice
import java.time.Instant

/**
 * Reads STid Mobile ID notifications (DAT §6.3). Observe-only: never cancels, snoozes or answers them,
 * and never reads the content of other apps' notifications.
 */
class StidListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val deps = applicationContext.receiverEntryPoint()
        val pkg = sbn.packageName
        deps.scope().launch {
            deps.stid().handle(pkg) {
                val extras = sbn.notification.extras
                StidNotice(
                    packageName = pkg,
                    key = sbn.key,
                    title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
                        ?.toString().orEmpty(),
                    ongoing = sbn.isOngoing,
                    at = Instant.ofEpochMilli(sbn.postTime),
                )
            }
        }
    }
}
