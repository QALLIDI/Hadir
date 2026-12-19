package ma.qallidi.hadir.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.i18n.strings
import ma.qallidi.hadir.domain.model.PresenceEvent
import java.time.ZoneId
import ma.qallidi.hadir.MainActivity
import ma.qallidi.hadir.R
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.model.Direction
import java.time.format.DateTimeFormatter

/** Quick-settings tile: shows inside/outside, tap opens "Add a missed event". */
class HadirTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val deps = applicationContext.receiverEntryPoint()
        deps.scope().launch {
            val now = deps.clock().instant()
            val last = deps.presence().eventsOn(deps.presence().dayOf(now)).lastOrNull()
            val t = deps.settings().current().language.strings()
            withContext(Dispatchers.Main) { show(last, deps.zone(), t) }
        }
    }

    private fun show(last: PresenceEvent?, zone: ZoneId, t: ma.qallidi.hadir.i18n.Strings) {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this@HadirTileService, R.drawable.ic_stat_hadir)
        tile.label = "Hadir"
        if (last == null) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = t.tileAdd
        } else {
            val inside = last.direction == Direction.IN
            tile.state = if (inside) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = (if (inside) t.insideShort else t.outsideShort) + " · " +
                    last.at.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
            }
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = MainActivity.quickFixIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 5, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
