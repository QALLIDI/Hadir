package ma.qallidi.hadir.signals.geofence

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import ma.qallidi.hadir.BuildConfig
import ma.qallidi.hadir.data.prefs.Workplace
import ma.qallidi.hadir.signals.Permissions
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registers the office geofence with Play Services. Must be called again after boot, app update and
 * any workplace change (CLAUDE.md rule 6): Android drops geofences on reboot.
 */
@Singleton
class GeofenceRegistrar @Inject constructor(@ApplicationContext private val context: Context) {

    private val client = LocationServices.getGeofencingClient(context)

    private val pendingIntent: PendingIntent by lazy {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        PendingIntent.getBroadcast(context, 1, Intent(context, GeofenceReceiver::class.java), flags)
    }

    /** Returns false when permissions are missing or Play Services refused. */
    @SuppressLint("MissingPermission")
    suspend fun register(workplace: Workplace?): Boolean {
        if (workplace == null) return false
        val s = Permissions.status(context)
        if (!s.fineLocation || !s.backgroundLocation) return false
        val fence = Geofence.Builder()
            .setRequestId(OFFICE_ID)
            .setCircularRegion(workplace.lat, workplace.lng, workplace.radiusM.toFloat())
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .setNotificationResponsiveness(30_000)
            .build()
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(fence)
            .build()
        return try {
            client.removeGeofences(pendingIntent).await()
            client.addGeofences(request, pendingIntent).await()
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Geofence registration failed", e)
            false
        }
    }

    companion object {
        const val OFFICE_ID = "office"
        private const val TAG = "Hadir"
    }
}
