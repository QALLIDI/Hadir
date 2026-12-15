package ma.qallidi.hadir.signals.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import java.time.Instant

/** Turns Play Services geofence transitions into raw signals. */
class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        val kind = when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> SignalKind.ENTER
            Geofence.GEOFENCE_TRANSITION_EXIT -> SignalKind.EXIT
            else -> return
        }
        val deps = context.receiverEntryPoint()
        // The fix that triggered the transition is the most accurate time we have.
        val at = event.triggeringLocation?.time?.takeIf { it > 0 }?.let(Instant::ofEpochMilli) ?: deps.clock().instant()
        val pending = goAsync()
        deps.scope().launch {
            try {
                deps.recorder().record(Signal(SignalSource.GEOFENCE, kind, at))
            } finally {
                pending.finish()
            }
        }
    }
}
