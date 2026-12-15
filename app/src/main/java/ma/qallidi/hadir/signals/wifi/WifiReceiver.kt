package ma.qallidi.hadir.signals.wifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint

/** Woken by ConnectivityManager when a Wi-Fi network connects, even if Hadir's process was dead. */
class WifiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val deps = context.receiverEntryPoint()
        val pending = goAsync()
        deps.scope().launch {
            try {
                deps.wifi().start()
                deps.wifi().checkNow()
            } finally {
                pending.finish()
            }
        }
    }
}
