package ma.qallidi.hadir.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.RamadanPeriod
import ma.qallidi.hadir.evidence.label
import ma.qallidi.hadir.ui.components.FitText
import ma.qallidi.hadir.ui.components.HadirCard
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.SectionTitle
import ma.qallidi.hadir.ui.components.StatRow
import ma.qallidi.hadir.ui.components.hm
import ma.qallidi.hadir.ui.components.signedHm
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val HM = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun CalendarRoute(vm: CalendarViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    CalendarScreen(state, vm)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CalendarScreen(state: CalendarUiState, vm: CalendarViewModel) {
    val c = Hadir.colors
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val t = state.totals

    HadirScreen("Calendar") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.move(-1) }) { Text("‹", fontSize = 22.sp, color = c.ink) }
            Text(state.month.atDay(1).format(MONTH), Modifier.weight(1f), color = c.ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            TextButton(onClick = { vm.move(1) }) { Text("›", fontSize = 22.sp, color = c.ink) }
        }

        HadirCard {
            Column(Modifier.padding(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                        Text(it, Modifier.weight(1f), fontSize = 11.sp, color = c.muted, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val lead = state.month.atDay(1).dayOfWeek.value - 1
                val cells: List<DayPlan?> = List(lead) { null } + state.plans
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { plan ->
                            Box(Modifier.weight(1f).padding(2.dp)) {
                                if (plan != null) DayCell(plan, state.records[plan.date], plan.date == state.today) { selected = plan.date }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Legend()
            }
        }

        HadirCard {
            Column(Modifier.padding(vertical = 8.dp)) {
                StatRow("Month balance" to signedHm(t.balanceMinutes), "Inside" to hm(t.insideMinutes), "Work days" to "${t.workDays}")
                StatRow("Leave" to "${t.leaveDays}", "Sick" to "${t.sickDays}", "Holidays" to "${t.holidays}")
            }
        }

        SectionTitle("Work week", "Days with a target")
        HadirCard {
            FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { d ->
                    FilterChip(
                        selected = d in state.settings.workDays,
                        onClick = { vm.toggleWorkDay(d) },
                        label = { Text(d.name.take(3).lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        SectionTitle("Ramadan ${state.month.year}", "Shorter target, no lunch alerts")
        RamadanCard(state, vm)
        Spacer(Modifier.height(8.dp))
    }

    selected?.let { day ->
        val plan = state.plans.firstOrNull { it.date == day }
        if (plan != null) {
            ModalBottomSheet(onDismissRequest = { selected = null }) {
                DaySheet(plan, state.records[day]) { type ->
                    vm.setDayType(day, type)
                    selected = null
                }
            }
        }
    }
}

@Composable
private fun typeColor(type: DayType): Color {
    val c = Hadir.colors
    return when (type) {
        DayType.WORK -> c.inside
        DayType.REMOTE -> c.insideText
        DayType.LEAVE -> c.gold
        DayType.SICK -> c.outside
        DayType.HOLIDAY -> c.gold
        DayType.OFF -> c.track
    }
}

@Composable
private fun DayCell(plan: DayPlan, record: DayRecord?, isToday: Boolean, onClick: () -> Unit) {
    val c = Hadir.colors
    val color = typeColor(plan.type)
    val worked = record?.takeIf { it.insideMinutes > 0 }
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.8f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (plan.type == DayType.OFF) Color.Transparent else color.copy(alpha = 0.16f))
            .then(if (isToday) Modifier.border(1.5.dp, c.inside, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        FitText("${plan.date.dayOfMonth}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (plan.type == DayType.OFF) c.muted else c.ink)
        if (worked != null) {
            FitText(hm(worked.insideMinutes), fontSize = 9.sp, minFontSize = 7.sp, style = NumberStyle, color = c.ink2)
        } else if (plan.type != DayType.WORK && plan.type != DayType.OFF) {
            FitText(plan.type.label().take(4), fontSize = 9.sp, minFontSize = 7.sp, color = c.ink2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (plan.ramadan) Box(Modifier.size(5.dp).clip(CircleShape).background(c.gold))
            if (plan.userSet) Box(Modifier.size(5.dp).clip(CircleShape).background(c.insideText))
            if (record?.missingExit == true || (record?.manualEvents ?: 0) > 0) Box(Modifier.size(5.dp).clip(CircleShape).background(c.outside))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    val c = Hadir.colors
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(DayType.WORK, DayType.LEAVE, DayType.SICK, DayType.REMOTE).forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(typeColor(t)))
                Text(" ${t.label()}", fontSize = 11.sp, color = c.muted)
            }
        }
        Text("● Ramadan  ● set by you  ● manual/no exit", fontSize = 11.sp, color = c.muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySheet(plan: DayPlan, record: DayRecord?, onSet: (DayType?) -> Unit) {
    val c = Hadir.colors
    Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(plan.date.format(LONG), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        Text(
            listOfNotNull(
                plan.type.label(),
                plan.holidayName,
                "Ramadan".takeIf { plan.ramadan },
                plan.targetMinutes.takeIf { it > 0 }?.let { "target ${hm(it)}" },
            ).joinToString(" · "),
            color = c.muted,
        )
        record?.takeIf { it.events > 0 }?.let { r ->
            Text(
                "In ${r.firstIn?.format(HM) ?: "—"} · out ${r.lastOut?.format(HM) ?: "—"} · inside ${hm(r.insideMinutes)}" +
                    (r.lunchMinutes?.let { " · lunch $it min" } ?: ""),
                color = c.ink,
            )
        }
        Text("This day is…", fontWeight = FontWeight.SemiBold, color = c.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DayType.entries.forEach { t ->
                FilterChip(selected = plan.userSet && plan.type == t, onClick = { onSet(t) }, label = { Text(t.label()) })
            }
        }
        if (plan.userSet) {
            OutlinedButton(onClick = { onSet(null) }, shape = CircleShape) { Text("Back to automatic", color = c.ink) }
        }
        Text("Leave, sick days, holidays and days off don't count against your balance.", fontSize = 12.sp, color = c.muted)
    }
}

@Composable
private fun RamadanCard(state: CalendarUiState, vm: CalendarViewModel) {
    val c = Hadir.colors
    val s = state.settings
    val p = state.ramadan
    HadirCard {
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Use Ramadan schedule", color = c.ink, modifier = Modifier.weight(1f))
                Switch(checked = s.ramadanEnabled, onCheckedChange = { vm.setRamadanEnabled(it) })
            }
            if (p == null) {
                Text("No Ramadan starts in ${state.month.year}.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
            } else {
                Text(
                    "${p.start.format(SHORT)} → ${p.end.format(SHORT)}" + if (p.confirmed) "  ✓ confirmed" else "  ≈ estimated",
                    color = if (p.confirmed) c.insideText else c.ink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
                Shift("First day", { vm.updateRamadan(p, startShift = -1) }, { vm.updateRamadan(p, startShift = 1) })
                Shift("Last day", { vm.updateRamadan(p, endShift = -1) }, { vm.updateRamadan(p, endShift = 1) })
                Shift("Daily target ${hm(p.targetMinutes)}", { vm.updateRamadan(p, targetStep = -15) }, { vm.updateRamadan(p, targetStep = 15) })
                if (!p.confirmed) {
                    OutlinedButton(
                        onClick = { vm.updateRamadan(p, confirm = true) },
                        shape = CircleShape,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    ) { Text("Confirm these dates", color = c.ink) }
                }
            }
            Shift(
                "Islamic dates shift: ${if (s.hijriOffset > 0) "+" else ""}${s.hijriOffset} day",
                { vm.setHijriOffset(s.hijriOffset - 1) },
                { vm.setHijriOffset(s.hijriOffset + 1) },
            )
            Text(
                "Eid and Mawlid holidays and the Ramadan estimate follow the Hijri calendar; Morocco is usually +1 day. Fix any single day by tapping it.",
                fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun Shift(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onMinus) { Text("−", fontSize = 20.sp, color = c.ink) }
        TextButton(onClick = onPlus) { Text("+", fontSize = 20.sp, color = c.ink) }
    }
}
