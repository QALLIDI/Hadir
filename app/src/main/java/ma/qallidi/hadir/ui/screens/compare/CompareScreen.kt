package ma.qallidi.hadir.ui.screens.compare

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.domain.engine.DayComparison
import ma.qallidi.hadir.domain.engine.HrColumnMapping
import ma.qallidi.hadir.domain.engine.HrStatus
import ma.qallidi.hadir.evidence.label
import ma.qallidi.hadir.ui.components.HadirCard
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.SectionTitle
import ma.qallidi.hadir.ui.components.StatRow
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.i18n.Formats
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun t(x: LocalTime?) = x?.let { Formats.time(it) } ?: "—"

@Composable
fun CompareRoute(onBack: () -> Unit, vm: CompareViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.onFilePicked(it) } }
    val pick = {
        picker.launch(
            arrayOf(
                "text/csv", "text/comma-separated-values", "text/plain", "application/csv",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "application/pdf",
            ),
        )
    }
    CompareScreen(state, vm, onBack, pick)
}

@Composable
private fun CompareScreen(state: CompareUiState, vm: CompareViewModel, onBack: () -> Unit, onPick: () -> Unit) {
    val c = Hadir.colors
    val s = Hadir.strings
    HadirScreen(s.compareTitle, onBack = onBack) {
        state.message?.let { msg ->
            HadirCard {
                Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, color = c.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearMessage) { Text(s.ok, color = c.insideText) }
                }
            }
        }

        val pending = state.pending
        when {
            pending != null -> MappingStep(pending, vm)
            state.report == null -> {
                HadirCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.compareIntroTitle, fontWeight = FontWeight.SemiBold, color = c.ink)
                        Text(s.compareIntro, fontSize = 13.sp, color = c.muted)
                    }
                }
                ImportButton(state.busy, s.importHr, onPick)
            }
            else -> Results(state, vm, onPick)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ImportButton(busy: Boolean, label: String, onPick: () -> Unit) {
    HButton(if (busy) Hadir.strings.reading else label, onClick = onPick, enabled = !busy, kind = ButtonKind.GOLD)
}

@Composable
private fun MappingStep(p: PendingImport, vm: CompareViewModel) {
    val c = Hadir.colors
    val s = Hadir.strings
    val m = p.mapping
    val cols = p.columns
    SectionTitle(s.whichColumn, p.fileName)
    HadirCard {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.headerRow, color = c.ink, modifier = Modifier.weight(1f))
                Switch(checked = m.headerRows > 0, onCheckedChange = { vm.updateMapping(m.copy(headerRows = if (it) 1 else 0)) })
            }
            ColumnPicker(s.colDate, cols, m.date, optional = false) { vm.updateMapping(m.copy(date = it)) }
            ColumnPicker(s.colIn, cols, m.inTime, optional = false) { vm.updateMapping(m.copy(inTime = it)) }
            ColumnPicker(s.colLunchOut, cols, m.lunchOut) { vm.updateMapping(m.copy(lunchOut = it)) }
            ColumnPicker(s.colLunchIn, cols, m.lunchIn) { vm.updateMapping(m.copy(lunchIn = it)) }
            ColumnPicker(s.colOut, cols, m.outTime) { vm.updateMapping(m.copy(outTime = it)) }
        }
    }
    SectionTitle(s.preview)
    HadirCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val preview = p.preview
            if (preview.isEmpty()) Text(s.noDates, color = c.outsideText, fontSize = 13.sp)
            preview.forEach { r ->
                Text(
                    s.previewRow(Formats.dayShortMonth(Hadir.lang, r.day), t(r.inTime), t(r.lunchOut), t(r.lunchIn), t(r.outTime)),
                    fontSize = 13.sp, color = c.ink,
                )
            }
        }
    }
    HButton(s.importLabel, onClick = { vm.confirmImport() }, enabled = p.preview.isNotEmpty(), kind = ButtonKind.GOLD)
    TextButton(onClick = vm::cancelImport) { Text(s.cancel, color = c.muted) }
}

@Composable
private fun ColumnPicker(label: String, columns: List<String>, selected: Int, optional: Boolean = true, onPick: (Int) -> Unit) {
    val c = Hadir.colors
    Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
        Text(label, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (optional) FilterChip(selected = selected < 0, onClick = { onPick(-1) }, label = { Text(Hadir.strings.none) })
            columns.forEachIndexed { i, name ->
                FilterChip(selected = selected == i, onClick = { onPick(i) }, label = { Text(name.take(18)) })
            }
        }
    }
}

@Composable
private fun Results(state: CompareUiState, vm: CompareViewModel, onPick: () -> Unit) {
    val c = Hadir.colors
    val s = Hadir.strings
    val r = requireNotNull(state.report)
    val comp = state.comparison
    SectionTitle(r.fileName, s.daysInReport(r.records.size))
    val matched = comp.count { it.status == HrStatus.MATCH }
    val pct = if (comp.isEmpty()) 0 else matched * 100 / comp.size
    HadirCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                val gold = c.gold
                val track = c.track
                androidx.compose.foundation.Canvas(Modifier.size(72.dp)) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 9.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(track, 0f, 360f, false, style = stroke)
                    drawArc(gold, -90f, 360f * pct / 100f, false, style = stroke)
                }
                Text("$pct%", style = ma.qallidi.hadir.ui.theme.NumberStyle, fontWeight = FontWeight.Bold, color = c.ink)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("${s.match}: $matched · ${s.different}: ${comp.count { it.status == HrStatus.DIFF }}", color = c.ink, fontWeight = FontWeight.SemiBold)
                Text(
                    "${s.notInHr}: ${comp.count { it.status == HrStatus.MISSING_IN_HR }} · ${s.notInHadir}: ${comp.count { it.status == HrStatus.MISSING_IN_APP }}",
                    color = c.muted, fontSize = 12.sp,
                )
            }
        }
    }
    HadirCard {
        Column(Modifier.padding(vertical = 6.dp)) {
            comp.sortedWith(compareBy<DayComparison> { it.status == HrStatus.MATCH }.thenByDescending { it.day }).forEach { ComparisonRow(it) }
        }
    }
    HButton(if (state.busy) s.preparing else s.shareComparison, onClick = { vm.exportPdf() }, enabled = !state.busy && comp.isNotEmpty(), kind = ButtonKind.PRIMARY)
    HButton(s.importAnother, onClick = onPick, kind = ButtonKind.OUTLINE)
    HButton(s.removeReport, onClick = { vm.clearReport() }, kind = ButtonKind.OUTLINE)
}

@Composable
private fun ComparisonRow(d: DayComparison) {
    val c = Hadir.colors
    val s = Hadir.strings
    val color = when (d.status) {
        HrStatus.MATCH -> c.gold
        HrStatus.DIFF -> c.outside
        HrStatus.MISSING_IN_HR, HrStatus.MISSING_IN_APP -> c.muted
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(Formats.dayShortMonth(Hadir.lang, d.day), color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(
                    s.hrStatus(d.status) + if (d.status == HrStatus.DIFF && d.worstDiffMinutes > 0) " · ${s.minutes(d.worstDiffMinutes.toInt())}" else "",
                    fontSize = 12.sp, color = if (d.status == HrStatus.MATCH) c.insideText else c.outsideText,
                )
            }
            d.checks.forEach { ch ->
                val diff = ch.diffMinutes
                Text(
                    "${s.checkLabel(ch.label)}: ${s.hr} ${t(ch.hr)} · Hadir ${t(ch.app)}" + (diff?.takeIf { it != 0L }?.let { " (${if (it > 0) "+" else ""}$it)" } ?: ""),
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }
    }
}
