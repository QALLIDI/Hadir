package ma.qallidi.hadir.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import ma.qallidi.hadir.domain.engine.AlertType
import ma.qallidi.hadir.domain.engine.PlannedAlert
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One alarm per alert type; rescheduling replaces it. Exact when the user allowed it, otherwise
 * inexact-while-idle (may fire a few minutes late, which Settings explains).
 */
@Singleton
class AlarmScheduler @Inject constructor(@ApplicationContext private val context: Context) {

    private val am = context.getSystemService(AlarmManager::class.java)

    fun replaceAll(planned: List<PlannedAlert>) {
        AlertType.entries.forEach { am.cancel(intentFor(it)) }
        planned.forEach { set(it) }
    }

    private fun set(alert: PlannedAlert) {
        val pi = intentFor(alert.type)
        val at = alert.at.toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun intentFor(type: AlertType): PendingIntent = PendingIntent.getBroadcast(
        context,
        100 + type.ordinal,
        Intent(context, AlarmReceiver::class.java).setAction(ACTION).putExtra(EXTRA_TYPE, type.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val ACTION = "ma.qallidi.hadir.ALERT"
        const val EXTRA_TYPE = "type"
    }
}
