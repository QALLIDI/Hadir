package ma.qallidi.hadir.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.domain.game.DayGame
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.ui.components.FitText
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.Pill
import ma.qallidi.hadir.ui.components.V2Card
import ma.qallidi.hadir.ui.components.hhmm
import ma.qallidi.hadir.ui.components.hmL
import ma.qallidi.hadir.ui.components.signedHmL
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.YearMonth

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
    val t = Hadir.strings
    val lang = Hadir.lang
    val tot = state.totals
    HadirScreen(t.navHistory) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            HistoryMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = state.mode == m,
                    onClick = { onMode(m) },
                    shape = SegmentedButtonDefaults.itemShape(i, HistoryMode.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = c.button, activeContentColor = c.buttonInk,
                        inactiveContainerColor = Color.Transparent, inactiveContentColor = c.ink2,
                    ),
                ) { Text(if (m == HistoryMode.WEEK) t.week else t.month, fontWeight = FontWeight.SemiBold) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMove(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, t.back, tint = c.ink)
            }
            Text(
                if (state.mode == HistoryMode.WEEK) {
                    "${Formats.dateNoYear(lang, state.from)} – ${Formats.dateNoYear(lang, state.to)} ${state.to.year}"
                } else {
                    Formats.monthYear(lang, YearMonth.from(state.from))
                },
                modifier = Modifier.weight(1f),
                color = c.ink,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            val canNext = state.to.isBefore(state.today)
            IconButton(onClick = { onMove(1) }, enabled = canNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (canNext) c.ink else c.track)
            }
        }

        // Summary: worked / target, days on target, points
        val tracked = state.days.filter { it.tracked && it.plan.type == DayType.WORK && it.events > 0 }
        val onTarget = tracked.count { it.finished && it.insideMinutes >= it.plan.targetMinutes }
        val finishedDays = tracked.count { it.finished }
        V2Card {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Summary(t.worked, hmL(tot.insideMinutes), "/ ${hmL(tot.targetMinutes)}", c.ink, Modifier.weight(1f))
                Summary(t.onTarget, t.countOf(onTarget, finishedDays), null, c.insideText, Modifier.weight(1f))
                if (state.gameOn) {
                    Summary(t.points, t.xpPlus(state.game.xpBetween(state.from, state.to)), null, c.gold, Modifier.weight(1f))
                } else {
                    Summary(t.daysPresent, "${tot.daysPresent}/${tot.workDays}", null, c.ink, Modifier.weight(1f))
                }
            }
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                Summary(t.avgArrival, hhmm(tot.avgArrival), null, c.ink, Modifier.weight(1f))
                Summary(t.avgLunch, tot.avgLunchMinutes?.let { t.minutes(it) } ?: "—", null, c.ink, Modifier.weight(1f))
                Summary(t.balance, signedHmL(tot.balanceMinutes), null, if (tot.balanceMinutes < 0) c.outsideText else c.insideText, Modifier.weight(1f))
            }
            val neutral = t.neutralDays(tot.leaveDays, tot.sickDays, tot.holidays, tot.remoteDays)
            if (neutral.isNotEmpty()) {
                Text(neutral, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            }
        }

        V2Card {
            if (state.days.isEmpty()) {
                Text(t.nothingRecorded, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
            val rows = state.days.asReversed()
            rows.forEachIndexed { i, d ->
                DayRow(d, state.game.days[d.date], d.date == state.today, state.gameOn)
                if (i < rows.size - 1) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(c.line))
            }
        }

        HButton(t.exportEvidence, onClick = onExport, kind = ButtonKind.PRIMARY, icon = Icons.Filled.Share)
        HButton(t.compareHr, onClick = onCompare, kind = ButtonKind.OUTLINE, icon = Icons.Filled.Refresh)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Summary(label: String, value: String, sub: String?, color: Color, modifier: Modifier) {
    val c = Hadir.colors
    Column(modifier.padding(end = 6.dp)) {
        FitText(label, fontSize = 12.sp, color = c.muted)
        FitText(value, fontSize = 19.sp, style = NumberStyle, fontWeight = FontWeight.Bold, color = color)
        sub?.let { FitText(it, fontSize = 12.sp, color = c.muted) }
    }
}

@Composable
private fun DayRow(d: DayRecord, game: DayGame?, isToday: Boolean, gameOn: Boolean) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(Formats.dayShort(lang, d.date), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ink)
            val range = when {
                d.events == 0 -> if (d.plan.type == DayType.WORK) "—" else t.dayType(d.plan.type) + (d.plan.holidayName?.let { " · $it" } ?: "")
                else -> {
                    val arrow = if (lang.rtl) "←" else "→"
                    "${hhmm(d.firstIn)} $arrow ${d.lastOut?.let { hhmm(it) } ?: if (d.missingExit) t.noExit else t.now}"
                }
            }
            Text(range, fontSize = 12.sp, color = c.muted)
            val extra = listOfNotNull(
                d.lunchMinutes?.let { t.lunchMin(it) },
                d.manualEvents.takeIf { it > 0 }?.let { t.manualCount(it) },
            ).joinToString(" · ")
            if (extra.isNotEmpty()) Text(extra, fontSize = 12.sp, color = c.muted)
        }
        if (!d.tracked) {
            Text(t.notTracked, fontSize = 12.sp, color = c.muted)
        } else if (d.events > 0) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(hmL(d.insideMinutes), style = NumberStyle, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                val xp = game?.xp ?: 0
                val xpPart = if (gameOn) " · ${t.xpPlus(xp)}" else ""
                when {
                    isToday && !d.finished -> Pill(t.inProgress, c.insideText, c.goldTint)
                    d.endedEarly -> Pill(t.endedEarlyChip + xpPart, c.outsideText, c.coralTint)
                    d.plan.type == DayType.WORK && d.insideMinutes < d.plan.targetMinutes -> Pill(t.shortChip + xpPart, c.outsideText, c.coralTint)
                    gameOn -> Pill(t.xpPlus(xp), c.gold, c.goldTint)
                    d.plan.type == DayType.WORK -> Pill(signedHmL(d.balanceMinutes), c.insideText, c.goldTint)
                }
            }
        }
    }
}
