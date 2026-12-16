package ma.qallidi.hadir.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ma.qallidi.hadir.MainActivity
import java.time.format.DateTimeFormatter

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val Bg = Color(0xF0111318)
private val Ink = ColorProvider(Color(0xFFF4F6FB))
private val Muted = ColorProvider(Color(0xFF9AA3B2))
private val Blue = ColorProvider(Color(0xFF9DB4FF))
private val Orange = ColorProvider(Color(0xFFFFB47A))
private val Gold = ColorProvider(Color(0xFFE9B949))

private fun hm(m: Int) = "${m / 60}h${(kotlin.math.abs(m) % 60).toString().padStart(2, '0')}"
private fun signed(m: Int) = (if (m < 0) "−" else "+") + hm(kotlin.math.abs(m))

@Composable
private fun Frame(content: @Composable () -> Unit) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(Bg)
            .cornerRadius(22.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) { content() }
}

/** Large: status, worked vs target, progress, lunch, done at. */
class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetData.load(context)
        provideContent {
            Frame {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Text("Hadir", style = TextStyle(color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        when {
                            !d.hasEvents -> d.dayLabel ?: "Not arrived yet"
                            d.finished -> "Day finished · left ${d.since?.format(HM) ?: "—"}"
                            d.inside -> "Inside since ${d.since?.format(HM) ?: "—"}"
                            else -> "Outside since ${d.since?.format(HM) ?: "—"}"
                        },
                        style = TextStyle(color = if (d.inside || d.finished) Blue else Orange, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(hm(d.insideMinutes), style = TextStyle(color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold))
                    if (d.targetMinutes > 0) Text("  of ${hm(d.targetMinutes)}", style = TextStyle(color = Muted, fontSize = 13.sp))
                }
                Spacer(GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = d.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = ColorProvider(Color(0xFF5B7CFA)),
                    backgroundColor = ColorProvider(Color(0x33FFFFFF)),
                )
                Spacer(GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        d.lunchMinutes?.let { "Lunch $it/${d.lunchLimit} min" } ?: "No lunch yet",
                        style = TextStyle(color = Muted, fontSize = 12.sp),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Text(
                        when {
                            d.targetMinutes == 0 -> ""
                            d.remainingMinutes == 0 -> "Done ✓"
                            d.doneAt != null -> "Done at ${d.doneAt.format(HM)}"
                            else -> "${hm(d.remainingMinutes)} left"
                        },
                        style = TextStyle(color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }
}

/** Small: time left today. */
class TimeLeftWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetData.load(context)
        provideContent {
            Frame {
                Text("Time left", style = TextStyle(color = Muted, fontSize = 12.sp))
                Text(
                    when {
                        d.targetMinutes == 0 -> "—"
                        d.remainingMinutes == 0 -> "Done"
                        else -> hm(d.remainingMinutes)
                    },
                    style = TextStyle(color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    d.doneAt?.let { "until ${it.format(HM)}" } ?: (d.dayLabel ?: if (d.inside) "inside" else "outside"),
                    style = TextStyle(color = if (d.inside) Blue else Orange, fontSize = 12.sp),
                )
            }
        }
    }
}

/** Small: this month's balance. */
class BalanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetData.load(context)
        provideContent {
            Frame {
                Text("Month balance", style = TextStyle(color = Muted, fontSize = 12.sp))
                Text(
                    signed(d.monthBalance),
                    style = TextStyle(color = if (d.monthBalance < 0) Orange else Blue, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                )
                Text("vs your targets", style = TextStyle(color = Muted, fontSize = 12.sp))
            }
        }
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}

class TimeLeftWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimeLeftWidget()
}

class BalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BalanceWidget()
}

object Widgets {
    /** Called after every presence change and alarm. Cheap when no widget is placed. */
    suspend fun updateAll(context: Context) {
        runCatching {
            StatusWidget().updateAll(context)
            TimeLeftWidget().updateAll(context)
            BalanceWidget().updateAll(context)
        }
    }
}
