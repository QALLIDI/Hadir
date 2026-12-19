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
import ma.qallidi.hadir.ui.components.hmL
import ma.qallidi.hadir.ui.components.signedHmL
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.i18n.Formats
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SwitchDefaults
import ma.qallidi.hadir.ui.theme.Hadir
import java.time.format.DateTimeFormatter
import java.util.Locale


@Composable
fun ExportRoute(onBack: () -> Unit, vm: ExportViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ExportScreen(state, vm, onBack)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportScreen(state: ExportUiState, vm: ExportViewModel, onBack: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    var name by remember(state.name) { mutableStateOf(state.name) }
    HadirScreen(t.exportTitle, onBack = onBack) {
        SectionTitle(t.period, "${Formats.date(lang, state.from)} → ${Formats.date(lang, state.to)}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExportPeriod.entries.forEach { p ->
                FilterChip(
                    selected = state.period == p,
                    onClick = { vm.setPeriod(p) },
                    label = { Text(t.periods[p.ordinal]) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.gold, selectedLabelColor = c.onGold, labelColor = c.ink2),
                )
            }
        }
        HadirCard {
            Column(Modifier.padding(vertical = 8.dp)) {
                StatRow(t.daysLabel to "${state.days}", t.insideLabel to hmL(state.totals.insideMinutes), t.balance to signedHmL(state.totals.balanceMinutes))
            }
        }

        SectionTitle(t.report)
        HadirCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(t.nameOnReport) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { TextButton(onClick = { vm.setName(name) }, enabled = name != state.name) { Text(t.save) } },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.addHr, color = c.ink)
                        Text(
                            if (state.hasHrReport) t.hrUses else t.hrFirst,
                            fontSize = 12.sp, color = c.muted,
                        )
                    }
                    Switch(
                        checked = state.includeHr && state.hasHrReport, enabled = state.hasHrReport, onCheckedChange = { vm.setIncludeHr(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.gold, checkedThumbColor = c.onGold),
                    )
                }
                Text(
                    t.reportNote,
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }

        state.error?.let { Text(t.fileError(it), color = c.outsideText, fontSize = 13.sp) }

        HButton(
            if (state.busy) t.preparing else t.sharePdf,
            onClick = { vm.export(ExportFormat.PDF) },
            enabled = !state.busy && state.days > 0,
            kind = ButtonKind.GOLD,
        )
        HButton(t.shareCsv, onClick = { vm.export(ExportFormat.CSV) }, enabled = !state.busy && state.days > 0, kind = ButtonKind.OUTLINE)
        Text(t.filesStay, fontSize = 12.sp, color = c.muted)
    }
}
