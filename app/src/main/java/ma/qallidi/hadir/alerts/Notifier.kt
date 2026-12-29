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
import ma.qallidi.hadir.i18n.Strings
import ma.qallidi.hadir.i18n.StringsEn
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

    /** Channel names follow the app language; calling again renames them (Android keeps the user's choices). */
    fun createChannels(t: Strings = StringsEn) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_TRACKING, t.chTracking, NotificationManager.IMPORTANCE_LOW).apply {
                    description = t.chTrackingDesc
                    setShowBadge(false)
                },
                NotificationChannel(CH_MOVES, t.chMoves, NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = t.chMovesDesc
                },
                NotificationChannel(CH_LUNCH, t.chLunch, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = t.chLunchDesc
                },
                NotificationChannel(CH_TARGET, t.chTarget, NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = t.chTargetDesc
                },
                NotificationChannel(CH_MISSED, t.chMissed, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = t.chMissedDesc
                },
            ),
        )
    }

    fun tracking(inside: Boolean, since: Instant, t: Strings = StringsEn) {
        val title = if (inside) t.insideSince(time(since)) else t.outsideSince(time(since))
        post(
            ID_TRACKING,
            base(CH_TRACKING, title, if (inside) t.atOffice else t.awayFromOffice)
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

    /** [xp] > 0 when this badge earned the on-time goal (v2 game). */
    fun move(entered: Boolean, at: Instant, badged: Boolean, t: Strings = StringsEn, xp: Int = 0) {
        val title = if (entered) t.youArrived(time(at)) else t.youLeft(time(at))
        val text = when {
            !badged -> t.detectedWaiting
            xp > 0 -> t.onTimeXp(xp) + " · " + t.badgeRealTime
            else -> t.badgeRealTime
        }
        val b = base(CH_MOVES, title, text).setAutoCancel(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        if (!badged) b.addAction(0, t.iBadged, confirmBadge())
        post(ID_MOVE, b.build())
    }

    fun alert(type: AlertType, text: String, t: Strings = StringsEn) {
        val title = when (type) {
            AlertType.LUNCH_WARNING -> t.lunchEndsSoon
            AlertType.LUNCH_EXCEEDED -> t.lunchPassed
            AlertType.TARGET_REACHED -> t.targetReached
            AlertType.MISSED_BADGE -> t.didYouBadge
            AlertType.DAY_CLOSED -> t.dayFinished
        }
        val b = base(type.channel(), title, text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        if (type == AlertType.MISSED_BADGE) {
            b.addAction(0, t.iBadged, confirmBadge())
            b.addAction(0, t.fixIt, quickFix())
        }
        post(ID_ALERT_BASE + type.ordinal, b.build())
    }

    private fun AlertType.channel() = when (this) {
        AlertType.LUNCH_WARNING, AlertType.LUNCH_EXCEEDED -> CH_LUNCH
        AlertType.TARGET_REACHED -> CH_TARGET
        AlertType.MISSED_BADGE -> CH_MISSED
        AlertType.DAY_CLOSED -> CH_TRACKING
    }

    fun cancelAlert(type: AlertType) = manager.cancel(ID_ALERT_BASE + type.ordinal)

    private fun base(channel: String, title: String, text: String) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_hadir)
            .setColor(0xFFF7B32B.toInt())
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

    /** STid's screen can't be read any more (Android or Honor turned the service off): opens the right settings page. */
    fun stidOff(title: String, text: String) {
        val open = PendingIntent.getActivity(
            context, 5, Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        post(
            ID_STID_OFF,
            base(CH_MISSED, title, text).setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text)).build(),
        )
    }

    fun cancelStidOff() = manager.cancel(ID_STID_OFF)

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
        private const val ID_STID_OFF = 5
        private const val ID_ALERT_BASE = 10
    }
}
