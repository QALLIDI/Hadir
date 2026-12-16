package ma.qallidi.hadir.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.AlertType

/** An alert alarm fired: re-check against the current log before notifying. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_TYPE)
            ?.let { name -> AlertType.entries.firstOrNull { it.name == name } } ?: return
        val deps = context.receiverEntryPoint()
        val pending = goAsync()
        deps.scope().launch {
            try {
                deps.alerts().onAlarm(type)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Android forgets geofences and alarms on reboot and app update (CLAUDE.md rule 6). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val deps = context.receiverEntryPoint()
        val pending = goAsync()
        deps.scope().launch {
            try {
                val s = deps.settings().current()
                deps.registrar().register(s.workplace)
                if (s.readerEnabled) deps.readerScanner().startBackground(s.readers)
                deps.alerts().refresh(null)
            } finally {
                pending.finish()
            }
        }
    }
}
