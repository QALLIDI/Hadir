package ma.qallidi.hadir.ui.screens.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.evidence.label
import ma.qallidi.hadir.ui.components.FitText
import ma.qallidi.hadir.ui.components.HadirCard
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.StatRow
import ma.qallidi.hadir.ui.components.hm
import ma.qallidi.hadir.ui.components.signedHm
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val ROW_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)
private val HM = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HistoryRoute(onExport: () -> Unit, onCompare: () -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    HistoryScreen(state, vm::setMode, vm::move, onExport, onCompare)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryScreen(
    state: HistoryUiState,
    onMode: (HistoryMode) -> Unit,
    onMove: (Int) -> Unit,
    onExport: () -> Unit,
    onCompare: () -> Unit,
) {
    val c = Hadir.colors
    val t = state.totals
    HadirScreen("History") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            HistoryMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = state.mode == m,
                    onClick = { onMode(m) },
                    shape = SegmentedButtonDefaults.itemShape(i, HistoryMode.entries.size),
                ) { Text(if (m == HistoryMode.WEEK) "Week" else "Month") }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onMove(-1) }) { Text("‹", fontSize = 22.sp, color = c.ink) }
            Text(
                if (state.mode == HistoryMode.WEEK) "${state.from.format(SHORT)} – ${state.to.format(SHORT)} ${state.to.year}" else state.from.format(MONTH),
                modifier = Modifier.weight(1f),
                color = c.ink,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            TextButton(onClick = { onMove(1) }, enabled = state.to.isBefore(state.today)) { Text("›", fontSize = 22.sp, color = c.ink) }
        }

        HadirCard {
            Column(Modifier.padding(vertical = 8.dp)) {
                StatRow("Inside" to hm(t.insideMinutes), "Target" to hm(t.targetMinutes), "Balance" to signedHm(t.balanceMinutes))
                StatRow(
                    "Avg arrival" to (t.avgArrival?.format(HM) ?: "—"),
                    "Avg lunch" to (t.avgLunchMinutes?.let { "$it min" } ?: "—"),
                    "Days present" to "${t.daysPresent}/${t.workDays}",
                )
                if (t.leaveDays + t.sickDays + t.holidays + t.remoteDays > 0) {
                    Text(
                        listOfNotNull(
                            t.leaveDays.takeIf { it > 0 }?.let { "$it leave" },
                            t.sickDays.takeIf { it > 0 }?.let { "$it sick" },
                            t.holidays.takeIf { it > 0 }?.let { "$it holiday" },
                            t.remoteDays.takeIf { it > 0 }?.let { "$it remote" },
                        ).joinToString(" · "),
                        fontSize = 12.sp,
                        color = c.muted,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }

        if (state.days.isNotEmpty()) {
            HadirCard { Bars(state.days, Modifier.padding(16.dp)) }
        }

        HadirCard {
            Column(Modifier.padding(vertical = 6.dp)) {
                if (state.days.isEmpty()) {
                    Text("Nothing recorded in this period.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                }
                state.days.asReversed().forEach { DayRow(it) }
            }
        }

        Button(
            onClick = onExport,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
        ) { Text("Export evidence (PDF / CSV)", fontWeight = FontWeight.SemiBold, maxLines = 1) }
        OutlinedButton(onClick = onCompare, modifier = Modifier.fillMaxWidth().height(50.dp), shape = CircleShape) {
            Text("Compare with HR report", color = c.ink, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Bars(days: List<DayRecord>, modifier: Modifier) {
    val c = Hadir.colors
    val maxMin = maxOf(600, days.maxOf { maxOf(it.insideMinutes, it.plan.targetMinutes) })
    val inside = c.inside
    val track = c.track
    val gold = c.gold
    val muted = c.muted
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = days.size
            val slot = size.width / n
            val barW = (slot * 0.6f).coerceAtMost(28.dp.toPx())
            days.forEachIndexed { i, d ->
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(6.dp.toPx()))
                val hBar = size.height * d.insideMinutes / maxMin
                if (hBar > 0) {
                    drawRoundRect(
                        if (d.plan.type == DayType.WORK) inside else muted,
                        Offset(x, size.height - hBar), Size(barW, hBar), CornerRadius(6.dp.toPx()),
                    )
                }
                if (d.plan.targetMinutes > 0) {
                    val y = size.height - size.height * d.plan.targetMinutes / maxMin
                    drawLine(gold, Offset(x - 2f, y), Offset(x + barW + 2f, y), strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                }
            }
        }
        if (days.size <= 7) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                days.forEach { d ->
                    Text(d.date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                        Modifier.weight(1f), fontSize = 11.sp, color = c.muted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        Text("Gold line: target", fontSize = 11.sp, color = c.muted, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DayRow(d: DayRecord) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(72.dp)) {
            FitText(d.date.format(ROW_DAY), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
            if (d.plan.type != DayType.WORK || d.plan.ramadan) {
                Text(if (d.plan.ramadan && d.plan.type == DayType.WORK) "Ramadan" else d.plan.type.label(), fontSize = 11.sp, color = c.insideText)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (d.events == 0) "—" else "${d.firstIn?.format(HM) ?: "?"} → ${d.lastOut?.format(HM) ?: if (d.missingExit) "no exit" else "now"}",
                color = c.ink, fontSize = 13.sp,
            )
            val extra = listOfNotNull(
                d.lunchMinutes?.let { "lunch $it min" },
                d.manualEvents.takeIf { it > 0 }?.let { "$it manual" },
                d.plan.holidayName,
            ).joinToString(" · ")
            if (extra.isNotEmpty()) Text(extra, fontSize = 11.sp, color = c.muted)
        }
        if (!d.tracked) {
            Text("not tracked", fontSize = 12.sp, color = c.muted)
        } else Column(horizontalAlignment = Alignment.End) {
            Text(hm(d.insideMinutes), style = NumberStyle, color = c.ink, fontSize = 14.sp)
            if (d.plan.type == DayType.WORK && d.events > 0) {
                Text(signedHm(d.balanceMinutes), style = NumberStyle, fontSize = 12.sp,
                    color = if (d.balanceMinutes < 0) c.outsideText else c.insideText)
            }
        }
    }
}
