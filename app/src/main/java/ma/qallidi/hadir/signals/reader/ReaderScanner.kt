package ma.qallidi.hadir.signals.reader

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import ma.qallidi.hadir.data.prefs.SavedReader
import ma.qallidi.hadir.signals.Permissions
import javax.inject.Inject
import javax.inject.Singleton

/** A Bluetooth device seen while looking for the reader. */
data class SeenDevice(val address: String, val name: String, val rssi: Int, val bestRssi: Int)

/**
 * Bluetooth scanning for the office STid reader (observe-only: Hadir never connects to it).
 * Background: a hardware-filtered scan (only the saved readers) delivered to [ReaderReceiver], which
 * keeps working with the screen off and the app closed.
 */
@Singleton
class ReaderScanner @Inject constructor(@ApplicationContext private val context: Context) {

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun bluetoothOn(): Boolean = adapter?.isEnabled == true

    private fun allowed(): Boolean {
        val s = Permissions.status(context)
        return s.nearbyDevices && s.fineLocation
    }

    /** Replaces the background scan with one for [readers]; stops it when the list is empty. */
    @SuppressLint("MissingPermission")
    fun startBackground(readers: List<SavedReader>): Boolean {
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: return false
        if (!allowed()) return false
        return try {
            scanner.stopScan(wakeIntent())
            if (readers.isEmpty()) return true
            val filters = readers.map { ScanFilter.Builder().setDeviceAddress(it.address).build() }
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                .setReportDelay(0)
                .build()
            scanner.startScan(filters, settings, wakeIntent()) == 0
        } catch (e: Exception) {
            false
        }
    }

    /** Foreground search used by "Find my reader": every device around, strongest first. */
    @SuppressLint("MissingPermission")
    fun discover(): Flow<List<SeenDevice>> = callbackFlow {
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null || !allowed()) {
            close()
            return@callbackFlow
        }
        val seen = LinkedHashMap<String, SeenDevice>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val addr = result.device.address
                val name = result.scanRecord?.deviceName?.trim().orEmpty()
                val prev = seen[addr]
                seen[addr] = SeenDevice(addr, name.ifEmpty { prev?.name.orEmpty() }, result.rssi, maxOf(result.rssi, prev?.bestRssi ?: -127))
                trySend(seen.values.sortedByDescending { it.rssi })
            }
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(null, settings, callback)
        } catch (e: Exception) {
            close(e)
        }
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }

    private fun wakeIntent(): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, 6, Intent(context, ReaderReceiver::class.java), flags)
    }
}
