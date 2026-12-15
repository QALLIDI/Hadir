package ma.qallidi.hadir.ui.screens.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.ui.components.HadirCard
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.SectionTitle
import ma.qallidi.hadir.ui.components.StatRow
import ma.qallidi.hadir.ui.components.hm
import ma.qallidi.hadir.ui.components.signedHm
import ma.qallidi.hadir.ui.theme.Hadir
import java.time.format.DateTimeFormatter
import java.util.Locale

private val D = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

@Composable
fun ExportRoute(onBack: () -> Unit, vm: ExportViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ExportScreen(state, vm, onBack)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportScreen(state: ExportUiState, vm: ExportViewModel, onBack: () -> Unit) {
    val c = Hadir.colors
    var name by remember(state.name) { mutableStateOf(state.name) }
    HadirScreen("Export evidence", onBack = onBack) {
        SectionTitle("Period", "${state.from.format(D)} → ${state.to.format(D)}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExportPeriod.entries.forEach { p ->
                FilterChip(selected = state.period == p, onClick = { vm.setPeriod(p) }, label = { Text(p.label) })
            }
        }
        HadirCard {
            Column(Modifier.padding(vertical = 8.dp)) {
                StatRow("Days" to "${state.days}", "Inside" to hm(state.totals.insideMinutes), "Balance" to signedHm(state.totals.balanceMinutes))
            }
        }

        SectionTitle("Report")
        HadirCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name on the report") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { TextButton(onClick = { vm.setName(name) }, enabled = name != state.name) { Text("Save") } },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Add comparison with HR", color = c.ink)
                        Text(
                            if (state.hasHrReport) "Uses the last imported HR report" else "Import an HR report first (History › Compare)",
                            fontSize = 12.sp, color = c.muted,
                        )
                    }
                    Switch(checked = state.includeHr && state.hasHrReport, enabled = state.hasHrReport, onCheckedChange = { vm.setIncludeHr(it) })
                }
                Text(
                    "Each day: arrival, lunch, departure, time inside, target and balance. Manual entries are marked. " +
                        "The CSV adds every entry and exit with its sources.",
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }

        state.error?.let { Text(it, color = c.outsideText, fontSize = 13.sp) }

        Button(
            onClick = { vm.export(ExportFormat.PDF) },
            enabled = !state.busy && state.days > 0,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
        ) { Text(if (state.busy) "Preparing…" else "Share PDF", fontWeight = FontWeight.SemiBold) }
        OutlinedButton(
            onClick = { vm.export(ExportFormat.CSV) },
            enabled = !state.busy && state.days > 0,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
        ) { Text("Share CSV (Excel)", color = c.ink) }
        Text("Files stay on your phone until you share them.", fontSize = 12.sp, color = c.muted)
    }
}
