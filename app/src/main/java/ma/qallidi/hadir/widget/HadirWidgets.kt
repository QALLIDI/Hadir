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
import ma.qallidi.hadir.i18n.Formats

private val Bg = Color(0xF21A1923)
private val Ink = ColorProvider(Color(0xFFFBF6EE))
private val Muted = ColorProvider(Color(0xFFA9A3AE))
private val Gold = ColorProvider(Color(0xFFF7B32B))
private val GoldLight = ColorProvider(Color(0xFFFFC94D))
private val Coral = ColorProvider(Color(0xFFF2735C))
private val OnGold = ColorProvider(Color(0xFF1A1206))

private fun t(x: java.time.LocalTime?) = x?.let { Formats.time(it) } ?: "—"

@Composable
private fun Frame(bg: Color = Bg, content: @Composable () -> Unit) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(bg)
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) { content() }
}

/** Large: status, worked vs target, progress, lunch, done at and the streak (v2). */
class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetData.load(context)
        val s = d.strings
        fun hm(m: Int) = Formats.hm(s.lang, m)
        provideContent {
            Frame {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        when {
                            !d.hasEvents -> d.dayLabel ?: s.notArrived
                            d.finished -> s.dayFinishedLeft(t(d.since))
                            d.inside -> s.insideSince(t(d.since))
                            else -> s.outsideSince(t(d.since))
                        },
                        style = TextStyle(color = if (d.inside || d.finished) GoldLight else Coral, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    if (d.gameOn && d.streak > 0) {
                        Text("★ ${d.streak}", style = TextStyle(color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(hm(d.insideMinutes), style = TextStyle(color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold))
                    if (d.targetMinutes > 0) Text("  " + s.ofTarget(hm(d.targetMinutes)), style = TextStyle(color = Muted, fontSize = 13.sp))
                }
                Spacer(GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = d.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = Gold,
                    backgroundColor = ColorProvider(Color(0x33FFFFFF)),
                )
                Spacer(GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        d.lunchMinutes?.let { "${s.lunch} " + s.lunchValue(it, d.lunchLimit) } ?: s.noLunchYet,
                        style = TextStyle(color = Muted, fontSize = 12.sp),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Text(
                        when {
                            d.targetMinutes == 0 -> ""
                            d.remainingMinutes == 0 -> s.done
                            d.doneAt != null -> "${s.doneAt} ${t(d.doneAt)}"
                            else -> s.timeLeft(hm(d.remainingMinutes))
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
        val s = d.strings
        provideContent {
            Frame {
                Text(s.timeLeftTitle, style = TextStyle(color = Muted, fontSize = 12.sp))
                Text(
                    when {
                        d.targetMinutes == 0 -> "—"
                        d.remainingMinutes == 0 -> s.done
                        else -> Formats.hm(s.lang, d.remainingMinutes)
                    },
                    style = TextStyle(color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    d.doneAt?.let { s.until(t(it)) } ?: (d.dayLabel ?: if (d.inside) s.insideShort else s.outsideShort),
                    style = TextStyle(color = if (d.inside) GoldLight else Coral, fontSize = 12.sp),
                )
            }
        }
    }
}

/** Small: the streak in gold when the game is on, otherwise this month's balance. */
class BalanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WidgetData.load(context)
        val s = d.strings
        provideContent {
            if (d.gameOn) {
                Frame(bg = Color(0xFFF7B32B)) {
                    Text("★", style = TextStyle(color = OnGold, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                    Text("${d.streak}", style = TextStyle(color = OnGold, fontSize = 34.sp, fontWeight = FontWeight.Bold))
                    Text(s.daysUnit(d.streak) + " · " + s.streakWidget, style = TextStyle(color = OnGold, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Text(s.xpPlus(d.xpToday), style = TextStyle(color = OnGold, fontSize = 12.sp))
                }
            } else {
                Frame {
                    Text(s.monthBalance, style = TextStyle(color = Muted, fontSize = 12.sp))
                    Text(
                        Formats.signedHm(s.lang, d.monthBalance),
                        style = TextStyle(color = if (d.monthBalance < 0) Coral else GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(s.vsTargets, style = TextStyle(color = Muted, fontSize = 12.sp))
                }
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
