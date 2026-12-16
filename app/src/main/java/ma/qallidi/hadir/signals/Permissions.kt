package ma.qallidi.hadir.signals

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Current state of everything detection needs (DAT §6.1). Read on every resume; never cached. */
data class SetupStatus(
    val fineLocation: Boolean,
    val backgroundLocation: Boolean,
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
    /** Notification access for reading STid (optional: GPS works without it). */
    val notificationAccess: Boolean = false,
    /** Bluetooth scan for the STid reader ("Nearby devices" on Android 12+). */
    val nearbyDevices: Boolean = true,
    /** Hadir's accessibility service is on (reads STid's "Successful identification" panel). */
    val stidScreen: Boolean = false,
) {
    val ready get() = fineLocation && backgroundLocation && notifications
}

object Permissions {
    private fun granted(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

    fun status(c: Context) = SetupStatus(
        fineLocation = granted(c, Manifest.permission.ACCESS_FINE_LOCATION),
        backgroundLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            granted(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION),
        notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            granted(c, Manifest.permission.POST_NOTIFICATIONS),
        exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        batteryUnrestricted = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName),
        notificationAccess = c.packageName in NotificationManagerCompat.getEnabledListenerPackages(c),
        stidScreen = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')?.any { it.startsWith(c.packageName + "/") } == true,
        nearbyDevices = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || granted(c, Manifest.permission.BLUETOOTH_SCAN),
    )
}
