package ma.qallidi.hadir.widget

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.appwidget.AndroidRemoteViews
import android.widget.RemoteViews
import android.os.SystemClock
import ma.qallidi.hadir.R
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ma.qallidi.hadir.MainActivity
import ma.qallidi.hadir.domain.model.AppStyle
import ma.qallidi.hadir.i18n.Formats

/** How much the widget hides the wallpaper; the text itself stays solid. */
private const val OPACITY = 0.7f

/** The widget's colours for each theme (Glance can't read the Compose theme). */
private class Paint(val bg: Color, val ink: Color, val muted: Color, val accent: Color, val star: Color, val out: Color)

private fun paintOf(style: AppStyle) = when (style) {
    AppStyle.GOLD -> Paint(Color(0xFF1A1923), Color(0xFFFBF6EE), Color(0xFFC9C4CC), Color(0xFFFFC94D), Color(0xFFF7B32B), Color(0xFFF2735C))
    AppStyle.VELVET -> Paint(Color(0xFF341226), Color(0xFFFCF2F0), Color(0xFFDCC5CD), Color(0xFFF2D3A6), Color(0xFFE9C08A), Color(0xFFFF8AAB))
    AppStyle.VIOLET -> Paint(Color(0xFF6A10CF), Color(0xFFFFFFFF), Color(0xFFF3EAFF), Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFFFFD3DF))
    AppStyle.AZURE -> Paint(Color(0xFFFFFFFF), Color(0xFF16223B), Color(0xFF3B465E), Color(0xFF1A44BF), Color(0xFF1A44BF), Color(0xFF8F3303))
}

private fun t(x: java.time.LocalTime?) = x?.let { Formats.time(it) } ?: "—"

/**
 * A live, self-ticking timer embedded in a Glance widget. The Android framework redraws a
 * Chronometer every second on its own, so the number keeps moving with no background work and
 * even while the app is asleep — which is exactly what the 30-minute widget refresh cannot do.
 * [baseRealtime] is an elapsed-realtime anchor; counting up it is (now - worked), counting down
 * it is (now + remaining). Size comes from [layout] and is fixed there: some launchers (Honor) don't
 * grow an embedded view to fit its text, which cut the big number in half.
 */
@Composable
private fun LiveTimer(context: Context, layout: Int, baseRealtime: Long, countDown: Boolean, colorArgb: Int) {
    AndroidRemoteViews(
        RemoteViews(context.packageName, layout).apply {
            setChronometerCountDown(R.id.chrono, countDown)
            setChronometer(R.id.chrono, baseRealtime, null, true)
            setTextColor(R.id.chrono, colorArgb)
        },
    )
}

@Composable
private fun Frame(bg: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(bg.copy(alpha = OPACITY))
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) { content() }
}

/** Large: status, worked vs target, progress, lunch, done at and the streak (v2). */
class StatusWidget : GlanceAppWidget() {
    // The launcher picks the biggest layout that fits. Sizes grow with the phone's text size, so text never overflows.
    private val small = DpSize(120.dp, 60.dp)
    private val big = (Resources.getSystem().configuration.fontScale).let { DpSize((296 * it).dp, (158 * it).dp) }
    override val sizeMode = SizeMode.Responsive(setOf(small, big))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val firstTick = Widgets.tick.value
        val first = WidgetData.load(context)
        // Room for the 36 sp number at the phone's own text size (48 sp, as in widget_chrono_hero.xml).
        val fontScale = context.resources.configuration.fontScale
        val heroHeight = (48 * fontScale).dp
        // The finish column needs its own size too: an embedded timer doesn't widen it, it gets cut (64 sp wide, 18 sp high).
        val finishWidth = (84 * fontScale).dp
        val countdownHeight = (18 * fontScale).dp
        provideContent {
            // Glance keeps a refreshed widget alive for a while and then only redraws it, without calling
            // provideGlance again. So the data is reloaded here on every tick (new theme, badge, language…).
            val tick by Widgets.tick.collectAsState()
            val d = produceState(first, tick) { if (tick != firstTick) value = WidgetData.load(context) }.value
            val s = d.strings
            val p = paintOf(d.style)
            fun hm(m: Int) = Formats.hm(s.lang, m)
            if (LocalSize.current.width >= big.width) {
                Frame(p.bg) { BigStatus(context, d, p, fontScale) }
                return@provideContent
            }
            Frame(p.bg) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        when {
                            !d.hasEvents -> d.dayLabel ?: s.notArrived
                            d.finished -> s.dayFinishedLeft(t(d.since))
                            d.inside -> s.insideSince(t(d.since))
                            else -> s.outsideSince(t(d.since))
                        },
                        style = TextStyle(color = ColorProvider(if (d.inside || d.finished) p.accent else p.out), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    if (d.gameOn && d.streak > 0) {
                        Text("★ ${d.streak}", style = TextStyle(color = ColorProvider(p.star), fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    }
                }
                Spacer(GlanceModifier.height(10.dp))
                // Hero: the live worked timer, with the target quietly beside it. No progress bar —
                // it only moved every 30 min and looked frozen; the live number carries the progress.
                Row(verticalAlignment = Alignment.Bottom, modifier = GlanceModifier.fillMaxWidth().height(heroHeight)) {
                    if (d.inside && !d.finished) {
                        Box(modifier = GlanceModifier.height(heroHeight), contentAlignment = Alignment.BottomStart) {
                            LiveTimer(context, R.layout.widget_chrono_hero, SystemClock.elapsedRealtime() - d.workedMillis, countDown = false, colorArgb = p.ink.toArgb())
                        }
                    } else {
                        Text(hm(d.insideMinutes), style = TextStyle(color = ColorProvider(p.ink), fontSize = 36.sp, fontWeight = FontWeight.Bold))
                    }
                    if (d.targetMinutes > 0) Text("  " + s.ofTarget(hm(d.targetMinutes)), style = TextStyle(color = ColorProvider(p.muted), fontSize = 14.sp), modifier = GlanceModifier.padding(bottom = 6.dp))
                }
                Spacer(GlanceModifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        if (d.lunchMinutes != null) {
                            Text(s.lunch, style = TextStyle(color = ColorProvider(p.muted), fontSize = 11.sp))
                            Text(s.lunchValue(d.lunchMinutes, d.lunchLimit), style = TextStyle(color = ColorProvider(p.ink), fontSize = 14.sp, fontWeight = FontWeight.Medium))
                        }
                    }
                    if (d.targetMinutes > 0 && !d.finished && d.remainingMinutes > 0 && d.doneAt != null) {
                        Column(horizontalAlignment = Alignment.End, modifier = GlanceModifier.width(finishWidth)) {
                            Text(s.doneAt, style = TextStyle(color = ColorProvider(p.muted), fontSize = 11.sp))
                            Text(t(d.doneAt), style = TextStyle(color = ColorProvider(p.accent), fontSize = 20.sp, fontWeight = FontWeight.Bold))
                            // The old "Temps restant" widget, folded in: a live countdown to the same finish.
                            val untilDone = d.doneAtEpochMillis?.minus(System.currentTimeMillis()) ?: 0L
                            if (d.inside && untilDone > 0) {
                                Box(modifier = GlanceModifier.fillMaxWidth().height(countdownHeight), contentAlignment = Alignment.CenterEnd) {
                                    LiveTimer(context, R.layout.widget_chrono, SystemClock.elapsedRealtime() + untilDone, countDown = true, colorArgb = p.muted.toArgb())
                                }
                            }
                        }
                    } else if (d.remainingMinutes == 0 && d.targetMinutes > 0) {
                        Text(s.done, style = TextStyle(color = ColorProvider(p.accent), fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

/** The roomy version (about 4 x 2 cells and up): big timer, then time left, break and finish time across the bottom. */
@Composable
private fun ColumnScope.BigStatus(context: Context, d: WidgetData, p: Paint, fontScale: Float) {
    val s = d.strings
    fun hm(m: Int) = Formats.hm(s.lang, m)
    // Embedded timers need explicit sizes around them, matching their layout files.
    fun sized(sp: Int) = (sp * fontScale).dp
    val label = TextStyle(color = ColorProvider(p.muted), fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
        Text(
            when {
                !d.hasEvents -> d.dayLabel ?: s.notArrived
                d.finished -> s.dayFinishedLeft(t(d.since))
                d.inside -> s.insideSince(t(d.since))
                else -> s.outsideSince(t(d.since))
            },
            style = TextStyle(color = ColorProvider(if (d.inside || d.finished) p.accent else p.out), fontSize = 16.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        if (d.gameOn && d.streak > 0) {
            Text("★ ${d.streak}", style = TextStyle(color = ColorProvider(p.star), fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
    }
    Spacer(GlanceModifier.defaultWeight())
    Row(verticalAlignment = Alignment.Bottom, modifier = GlanceModifier.fillMaxWidth().height(sized(62))) {
        if (d.inside && !d.finished) {
            Box(modifier = GlanceModifier.height(sized(62)), contentAlignment = Alignment.BottomStart) {
                LiveTimer(context, R.layout.widget_chrono_hero_big, SystemClock.elapsedRealtime() - d.workedMillis, countDown = false, colorArgb = p.ink.toArgb())
            }
        } else {
            Text(hm(d.insideMinutes), style = TextStyle(color = ColorProvider(p.ink), fontSize = 50.sp, fontWeight = FontWeight.Bold))
        }
        if (d.targetMinutes > 0) {
            Text(
                "  " + s.ofTarget(hm(d.targetMinutes)), maxLines = 1,
                style = TextStyle(color = ColorProvider(p.muted), fontSize = 17.sp), modifier = GlanceModifier.padding(bottom = 9.dp),
            )
        }
    }
    Spacer(GlanceModifier.defaultWeight())
    Row(verticalAlignment = Alignment.Bottom, modifier = GlanceModifier.fillMaxWidth()) {
        val open = d.targetMinutes > 0 && !d.finished && d.remainingMinutes > 0
        if (open) {
            Column(modifier = GlanceModifier.width(sized(106))) {
                Text(s.remaining, style = label, maxLines = 1)
                val untilDone = d.doneAtEpochMillis?.minus(System.currentTimeMillis()) ?: 0L
                Box(modifier = GlanceModifier.fillMaxWidth().height(sized(34)), contentAlignment = Alignment.CenterStart) {
                    if (d.inside && untilDone > 0) {
                        LiveTimer(context, R.layout.widget_chrono_mid, SystemClock.elapsedRealtime() + untilDone, countDown = true, colorArgb = p.ink.toArgb())
                    } else {
                        Text(hm(d.remainingMinutes), style = TextStyle(color = ColorProvider(p.ink), fontSize = 24.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (d.lunchMinutes != null) {
                Text(s.lunch, style = label, maxLines = 1)
                Box(modifier = GlanceModifier.height(sized(34)), contentAlignment = Alignment.CenterStart) {
                    Text(s.lunchValue(d.lunchMinutes, d.lunchLimit), style = TextStyle(color = ColorProvider(p.ink), fontSize = 16.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                }
            }
        }
        if (open && d.doneAt != null) {
            Column(horizontalAlignment = Alignment.End, modifier = GlanceModifier.width(sized(92))) {
                Text(s.doneAt, style = label, maxLines = 1)
                Box(modifier = GlanceModifier.fillMaxWidth().height(sized(34)), contentAlignment = Alignment.CenterEnd) {
                    Text(t(d.doneAt), style = TextStyle(color = ColorProvider(p.accent), fontSize = 28.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }
        } else if (d.remainingMinutes == 0 && d.targetMinutes > 0) {
            Text(s.done, style = TextStyle(color = ColorProvider(p.accent), fontSize = 24.sp, fontWeight = FontWeight.Bold))
        }
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}


object Widgets {
    /** Goes up at every refresh, so a widget that is still alive reloads its data. */
    internal val tick = MutableStateFlow(0)

    /** Called after every presence change and alarm. Cheap when no widget is placed. */
    suspend fun updateAll(context: Context) {
        tick.update { it + 1 }
        runCatching {
            StatusWidget().updateAll(context)
        }
    }
}
