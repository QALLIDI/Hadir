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
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val HM = DateTimeFormatter.ofPattern("HH:mm")
private fun t(x: LocalTime?) = x?.format(HM) ?: "—"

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
    HadirScreen("Compare with HR", onBack = onBack) {
        state.message?.let { msg ->
            HadirCard {
                Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, color = c.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearMessage) { Text("OK") }
                }
            }
        }

        val pending = state.pending
        when {
            pending != null -> MappingStep(pending, vm)
            state.report == null -> {
                HadirCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Check HR's badge report against Hadir", fontWeight = FontWeight.SemiBold, color = c.ink)
                        Text(
                            "Import the report HR gives you (Excel or CSV). Hadir lines it up day by day and shows every " +
                                "difference over 2 minutes, missing day or missing badge.",
                            fontSize = 13.sp, color = c.muted,
                        )
                    }
                }
                ImportButton(state.busy, "Import HR report", onPick)
            }
            else -> Results(state, vm, onPick)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ImportButton(busy: Boolean, label: String, onPick: () -> Unit) {
    val c = Hadir.colors
    Button(
        onClick = onPick,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
    ) { Text(if (busy) "Reading…" else label, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun MappingStep(p: PendingImport, vm: CompareViewModel) {
    val c = Hadir.colors
    val m = p.mapping
    val cols = p.columns
    SectionTitle("Which column is which?", p.fileName)
    HadirCard {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("First row is a header", color = c.ink, modifier = Modifier.weight(1f))
                Switch(checked = m.headerRows > 0, onCheckedChange = { vm.updateMapping(m.copy(headerRows = if (it) 1 else 0)) })
            }
            ColumnPicker("Date", cols, m.date, optional = false) { vm.updateMapping(m.copy(date = it)) }
            ColumnPicker("Arrival (in)", cols, m.inTime, optional = false) { vm.updateMapping(m.copy(inTime = it)) }
            ColumnPicker("Lunch out", cols, m.lunchOut) { vm.updateMapping(m.copy(lunchOut = it)) }
            ColumnPicker("Lunch back", cols, m.lunchIn) { vm.updateMapping(m.copy(lunchIn = it)) }
            ColumnPicker("Departure (out)", cols, m.outTime) { vm.updateMapping(m.copy(outTime = it)) }
        }
    }
    SectionTitle("Preview")
    HadirCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val preview = p.preview
            if (preview.isEmpty()) Text("No readable dates yet. Pick the Date column.", color = c.outsideText, fontSize = 13.sp)
            preview.forEach { r ->
                Text(
                    "${r.day.format(DAY)} · in ${t(r.inTime)} · lunch ${t(r.lunchOut)}–${t(r.lunchIn)} · out ${t(r.outTime)}",
                    fontSize = 13.sp, color = c.ink,
                )
            }
        }
    }
    Button(
        onClick = { vm.confirmImport() },
        enabled = p.preview.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
    ) { Text("Import", fontWeight = FontWeight.SemiBold) }
    TextButton(onClick = vm::cancelImport) { Text("Cancel", color = c.muted) }
}

@Composable
private fun ColumnPicker(label: String, columns: List<String>, selected: Int, optional: Boolean = true, onPick: (Int) -> Unit) {
    val c = Hadir.colors
    Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
        Text(label, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (optional) FilterChip(selected = selected < 0, onClick = { onPick(-1) }, label = { Text("None") })
            columns.forEachIndexed { i, name ->
                FilterChip(selected = selected == i, onClick = { onPick(i) }, label = { Text(name.take(18)) })
            }
        }
    }
}

@Composable
private fun Results(state: CompareUiState, vm: CompareViewModel, onPick: () -> Unit) {
    val c = Hadir.colors
    val r = requireNotNull(state.report)
    val comp = state.comparison
    SectionTitle(r.fileName, "${r.records.size} days in the report")
    HadirCard {
        Column(Modifier.padding(vertical = 8.dp)) {
            StatRow(
                "Match" to "${comp.count { it.status == HrStatus.MATCH }}",
                "Different" to "${comp.count { it.status == HrStatus.DIFF }}",
                "Not in HR" to "${comp.count { it.status == HrStatus.MISSING_IN_HR }}",
                "Not in Hadir" to "${comp.count { it.status == HrStatus.MISSING_IN_APP }}",
            )
        }
    }
    HadirCard {
        Column(Modifier.padding(vertical = 6.dp)) {
            comp.sortedWith(compareBy<DayComparison> { it.status == HrStatus.MATCH }.thenByDescending { it.day }).forEach { ComparisonRow(it) }
        }
    }
    Button(
        onClick = { vm.exportPdf() },
        enabled = !state.busy && comp.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
    ) { Text(if (state.busy) "Preparing…" else "Share comparison (PDF)", fontWeight = FontWeight.SemiBold) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onPick, modifier = Modifier.weight(1f), shape = CircleShape) { Text("Import another", color = c.ink) }
        OutlinedButton(onClick = { vm.clearReport() }, modifier = Modifier.weight(1f), shape = CircleShape) { Text("Remove report", color = c.ink) }
    }
}

@Composable
private fun ComparisonRow(d: DayComparison) {
    val c = Hadir.colors
    val color = when (d.status) {
        HrStatus.MATCH -> c.inside
        HrStatus.DIFF -> c.outside
        HrStatus.MISSING_IN_HR, HrStatus.MISSING_IN_APP -> c.gold
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(d.day.format(DAY), color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(
                    d.status.label() + if (d.status == HrStatus.DIFF && d.worstDiffMinutes > 0) " · ${d.worstDiffMinutes} min" else "",
                    fontSize = 12.sp, color = if (d.status == HrStatus.MATCH) c.insideText else c.outsideText,
                )
            }
            d.checks.forEach { ch ->
                val diff = ch.diffMinutes
                Text(
                    "${ch.label}: HR ${t(ch.hr)} · Hadir ${t(ch.app)}" + (diff?.takeIf { it != 0L }?.let { " (${if (it > 0) "+" else ""}$it)" } ?: ""),
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }
    }
}
