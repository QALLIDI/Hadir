package ma.qallidi.hadir.signals.reader

import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.launch
import ma.qallidi.hadir.di.receiverEntryPoint

/** Receives background scan results for the saved readers (even when Hadir was closed). */
class ReaderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val results: List<ScanResult> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT, ScanResult::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<ScanResult>(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT)
        }.orEmpty()
        if (results.isEmpty()) return
        val deps = context.receiverEntryPoint()
        val now = deps.clock().instant()
        val pending = goAsync()
        deps.scope().launch {
            try {
                results.forEach { deps.reader().onSample(it.device.address, it.rssi, now) }
            } finally {
                pending.finish()
            }
        }
    }
}
