package ma.qallidi.hadir.alerts

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import ma.qallidi.hadir.MainActivity
import ma.qallidi.hadir.R
import ma.qallidi.hadir.domain.engine.AlertType
import ma.qallidi.hadir.signals.Permissions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** All notifications go through here (DAT §4.4). Text never includes coordinates or Wi-Fi names. */
@Singleton
class Notifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val zone: ZoneId,
) {
    private val manager = NotificationManagerCompat.from(context)
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

    fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_TRACKING, "Tracking", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows the running inside/outside timer"
                    setShowBadge(false)
                },
                NotificationChannel(CH_MOVES, "Entries and exits", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When you enter or leave the office"
                },
                NotificationChannel(CH_LUNCH, "Lunch", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Lunch ends soon and lunch limit passed"
                },
                NotificationChannel(CH_TARGET, "Daily target", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When you've done your hours"
                },
                NotificationChannel(CH_MISSED, "Missed badge", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "A move was detected without an STid badge"
                },
            ),
        )
    }

    fun tracking(inside: Boolean, since: Instant) {
        val title = if (inside) "Inside since ${time(since)}" else "Outside since ${time(since)}"
        post(
            ID_TRACKING,
            base(CH_TRACKING, title, if (inside) "At the office" else "Away from the office")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setUsesChronometer(true)
                .setShowWhen(true)
                .setWhen(since.toEpochMilli())
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build(),
        )
    }

    fun cancelTracking() = manager.cancel(ID_TRACKING)

    fun move(entered: Boolean, at: Instant, badged: Boolean) {
        val title = if (entered) "You entered the office · ${time(at)}" else "You left the office · ${time(at)}"
        val text = if (badged) "Badge detected" else "Waiting for your badge…"
        val b = base(CH_MOVES, title, text).setAutoCancel(true)
        if (!badged) b.addAction(0, "I badged", confirmBadge())
        post(ID_MOVE, b.build())
    }

    fun alert(type: AlertType, text: String) {
        val title = when (type) {
            AlertType.LUNCH_WARNING -> "Lunch ends soon"
            AlertType.LUNCH_EXCEEDED -> "Lunch limit passed"
            AlertType.TARGET_REACHED -> "Daily target reached"
            AlertType.MISSED_BADGE -> "Did you badge?"
        }
        val b = base(type.channel(), title, text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        if (type == AlertType.MISSED_BADGE) {
            b.addAction(0, "I badged", confirmBadge())
            b.addAction(0, "Fix it", quickFix())
        }
        post(ID_ALERT_BASE + type.ordinal, b.build())
    }

    private fun AlertType.channel() = when (this) {
        AlertType.LUNCH_WARNING, AlertType.LUNCH_EXCEEDED -> CH_LUNCH
        AlertType.TARGET_REACHED -> CH_TARGET
        AlertType.MISSED_BADGE -> CH_MISSED
    }

    fun cancelAlert(type: AlertType) = manager.cancel(ID_ALERT_BASE + type.ordinal)

    private fun base(channel: String, title: String, text: String) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_hadir)
            .setColor(0xFF5B7CFA.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp())

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun confirmBadge(): PendingIntent = PendingIntent.getBroadcast(
        context,
        3,
        Intent(context, NotificationActionReceiver::class.java).setAction(NotificationActionReceiver.ACTION_CONFIRM_BADGE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun quickFix(): PendingIntent = PendingIntent.getActivity(
        context,
        4,
        MainActivity.quickFixIntent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun cancelMove() = manager.cancel(ID_MOVE)

    @SuppressLint("MissingPermission")
    private fun post(id: Int, n: android.app.Notification) {
        if (Permissions.status(context).notifications) manager.notify(id, n)
    }

    private fun time(i: Instant) = hhmm.format(i.atZone(zone))

    companion object {
        const val CH_TRACKING = "tracking"
        const val CH_MOVES = "moves"
        const val CH_LUNCH = "lunch"
        const val CH_TARGET = "target"
        const val CH_MISSED = "missed_badge"
        private const val ID_TRACKING = 1
        private const val ID_MOVE = 2
        private const val ID_ALERT_BASE = 10
    }
}
