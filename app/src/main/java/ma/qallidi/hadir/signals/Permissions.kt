package ma.qallidi.hadir.signals

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ma.qallidi.hadir.signals.stid.StidScreenService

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
    /** …and Android is really running it, not just allowing it. */
    val stidRunning: Boolean = false,
    val bluetoothOn: Boolean = true,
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
        stidRunning = StidScreenService.connected ||
            c.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo?.serviceInfo?.packageName == c.packageName },
        bluetoothOn = c.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true,
        nearbyDevices = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || granted(c, Manifest.permission.BLUETOOTH_SCAN),
    )
}
