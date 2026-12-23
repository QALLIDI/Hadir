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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.ui.components.FitText
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.SectionLabel
import ma.qallidi.hadir.ui.components.V2Card
import ma.qallidi.hadir.ui.components.hhmm
import ma.qallidi.hadir.ui.components.hmL
import ma.qallidi.hadir.ui.components.signedHmL
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

@Composable
fun CalendarRoute(vm: CalendarViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    CalendarScreen(state, vm)
}

/** "Jumada II – Rajab 1448": the Hijri months a Gregorian month covers (with the Morocco shift). */
@Composable
private fun hijriLine(state: CalendarUiState): String? {
    val t = Hadir.strings
    return runCatching {
        val shift = state.settings.hijriOffset.toLong()
        val a = HijrahDate.from(state.month.atDay(1).minusDays(shift))
        val b = HijrahDate.from(state.month.atEndOfMonth().minusDays(shift))
        val ma = a.get(ChronoField.MONTH_OF_YEAR)
        val mb = b.get(ChronoField.MONTH_OF_YEAR)
        val year = b.get(ChronoField.YEAR)
        if (ma == mb) "${t.hijriMonth(ma)} $year" else "${t.hijriMonth(ma)} – ${t.hijriMonth(mb)} $year"
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CalendarScreen(state: CalendarUiState, vm: CalendarViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val tot = state.totals

    HadirScreen(t.navCalendar) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NavSquare(Icons.AutoMirrored.Filled.KeyboardArrowLeft) { vm.move(-1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Formats.monthYear(lang, state.month), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                hijriLine(state)?.let { Text(it, color = c.muted, fontSize = 12.sp) }
            }
            NavSquare(Icons.AutoMirrored.Filled.KeyboardArrowRight) { vm.move(1) }
        }

        V2Card {
            Column(Modifier.padding(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    DayOfWeek.values().forEach {
                        Text(Formats.weekdayLetter(lang, it), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.muted, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val lead = state.month.atDay(1).dayOfWeek.value - 1
                val cells: List<DayPlan?> = List(lead) { null } + state.plans
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { plan ->
                            Box(Modifier.weight(1f).padding(2.dp)) {
                                if (plan != null) DayCell(plan, state.records[plan.date], plan.date == state.today, plan.date.isAfter(state.today)) { selected = plan.date }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                FlowRow(Modifier.padding(top = 10.dp, start = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LegendDot(c.gold, t.legendOnTarget)
                    LegendDot(c.outside, t.legendShort)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).border(2.dp, c.insideText, RoundedCornerShape(3.dp)))
                        Text(" ${t.legendToday}", fontSize = 12.sp, color = c.ink2)
                    }
                    LegendDot(c.insideText, t.legendSetByYou)
                }
            }
        }

        // Stat tiles: days on target, short days, XP (or balance when the game is off)
        val past = state.records.values.filter { it.tracked && it.plan.type == DayType.WORK && it.events > 0 && it.finished }
        val onTarget = past.count { it.insideMinutes >= it.plan.targetMinutes }
        val short = past.size - onTarget
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("$onTarget", t.statOnTarget, c.gold, Modifier.weight(1f), c.tile(0))
            StatTile("$short", t.statShort, c.outsideText, Modifier.weight(1f), c.tile(2))
            if (state.settings.gameEnabled) {
                StatTile("+${state.game.xpBetween(state.month.atDay(1), state.month.atEndOfMonth())}", t.statXp, c.gold, Modifier.weight(1f), c.tile(3))
            } else {
                StatTile(signedHmL(tot.balanceMinutes), t.monthBalance, c.insideText, Modifier.weight(1f), c.tile(3))
            }
        }

        // Coming up: holidays left in this month and the Ramadan start
        SectionLabel(t.comingUp)
        val upcoming = buildList {
            state.plans.filter { it.date.isAfter(state.today) && it.type == DayType.HOLIDAY }.forEach {
                add(Formats.dateNoYear(lang, it.date) to t.holiday(it.holidayName))
            }
            state.ramadan?.takeIf { it.start.isAfter(state.today) }?.let { add(Formats.dateNoYear(lang, it.start) to t.ramadanBegins) }
        }
        V2Card {
            if (upcoming.isEmpty()) Text(t.nothingComing, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            upcoming.forEach { (d, label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d, color = c.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                    Text(label, color = c.ink2, fontSize = 13.sp)
                }
            }
        }

        SectionLabel(t.workWeek)
        V2Card {
            Text(t.workWeekSub, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp))
            FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { d ->
                    FilterChip(
                        selected = d in state.settings.workDays,
                        onClick = { vm.toggleWorkDay(d) },
                        label = { Text(Formats.weekdayShort(lang, d)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.gold, selectedLabelColor = c.onGold, labelColor = c.ink2),
                    )
                }
            }
        }

        SectionLabel(t.ramadanTitle(state.month.year))
        RamadanCard(state, vm)
        Spacer(Modifier.height(8.dp))
    }

    selected?.let { day ->
        val plan = state.plans.firstOrNull { it.date == day }
        if (plan != null) {
            ModalBottomSheet(onDismissRequest = { selected = null }, containerColor = c.card) {
                DaySheet(plan, state.records[day]) { type ->
                    vm.setDayType(day, type)
                    selected = null
                }
            }
        }
    }
}

@Composable
private fun NavSquare(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val c = Hadir.colors
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(14.dp)),
    ) { Icon(icon, null, tint = c.ink) }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(" $label", fontSize = 12.sp, color = Hadir.colors.ink2)
    }
}

@Composable
private fun StatTile(value: String, label: String, color: Color, modifier: Modifier, brush: androidx.compose.ui.graphics.Brush?) {
    V2Card(modifier, brush) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            FitText(value, fontSize = 22.sp, style = NumberStyle, fontWeight = FontWeight.Bold, color = color)
            Text(label, fontSize = 12.sp, color = Hadir.colors.ink2, maxLines = 2)
        }
    }
}

@Composable
private fun DayCell(plan: DayPlan, record: DayRecord?, isToday: Boolean, future: Boolean, onClick: () -> Unit) {
    val c = Hadir.colors
    val off = plan.type == DayType.OFF
    val worked = record?.takeIf { it.events > 0 && it.tracked }
    val dot: Color? = when {
        plan.type == DayType.HOLIDAY || plan.type == DayType.LEAVE || plan.type == DayType.SICK || plan.type == DayType.REMOTE -> c.muted
        worked == null || future -> null
        isToday && !worked.finished -> c.insideText
        worked.plan.type == DayType.WORK && worked.insideMinutes >= worked.plan.targetMinutes -> c.gold
        else -> c.outside
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .then(if (isToday) Modifier.border(2.dp, c.insideText, shape) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "${plan.date.dayOfMonth}",
            style = NumberStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            color = when {
                isToday -> c.insideText
                off -> c.track
                future -> c.muted
                else -> c.ink
            },
        )
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(dot ?: Color.Transparent))
            if (plan.userSet) Box(Modifier.size(5.dp).clip(CircleShape).background(c.insideText))
            if (plan.ramadan) Box(Modifier.size(5.dp).clip(CircleShape).background(c.gold.copy(alpha = 0.5f)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySheet(plan: DayPlan, record: DayRecord?, onSet: (DayType?) -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Formats.dayLong(lang, plan.date), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
        Text(
            listOfNotNull(
                t.dayType(plan.type),
                plan.holidayName,
                t.ramadanTitle(plan.date.year).takeIf { plan.ramadan },
                plan.targetMinutes.takeIf { it > 0 }?.let { t.targetValue(Formats.hm(lang, it)) },
            ).joinToString(" · "),
            color = c.muted,
        )
        record?.takeIf { it.events > 0 }?.let { r ->
            Text(t.dayInfo(hhmm(r.firstIn), hhmm(r.lastOut), Formats.hm(lang, r.insideMinutes), r.lunchMinutes), color = c.ink)
        }
        Text(t.dayIs, fontWeight = FontWeight.SemiBold, color = c.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DayType.entries.forEach { type ->
                FilterChip(
                    selected = plan.userSet && plan.type == type,
                    onClick = { onSet(type) },
                    label = { Text(t.dayType(type)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.gold, selectedLabelColor = c.onGold, labelColor = c.ink2),
                )
            }
        }
        if (plan.userSet) {
            OutlinedButton(onClick = { onSet(null) }, shape = CircleShape) { Text(t.backToAuto, color = c.ink) }
        }
        Text(t.neutralNote, fontSize = 12.sp, color = c.muted)
    }
}

@Composable
private fun RamadanCard(state: CalendarUiState, vm: CalendarViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    val s = state.settings
    val p = state.ramadan
    V2Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Text(t.ramadanSub, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.useRamadan, color = c.ink, modifier = Modifier.weight(1f))
                Switch(
                    checked = s.ramadanEnabled, onCheckedChange = { vm.setRamadanEnabled(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.gold, checkedThumbColor = c.onGold),
                )
            }
            if (p == null) {
                Text(t.noRamadan(state.month.year), color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
            } else {
                Text(
                    "${Formats.dayShortMonth(lang, p.start)} → ${Formats.dayShortMonth(lang, p.end)}  · " + if (p.confirmed) t.confirmed else t.estimated,
                    color = if (p.confirmed) c.insideText else c.ink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
                Shift(t.firstDay, { vm.updateRamadan(p, startShift = -1) }, { vm.updateRamadan(p, startShift = 1) })
                Shift(t.lastDay, { vm.updateRamadan(p, endShift = -1) }, { vm.updateRamadan(p, endShift = 1) })
                Shift(t.dailyTargetValue(hmL(p.targetMinutes)), { vm.updateRamadan(p, targetStep = -15) }, { vm.updateRamadan(p, targetStep = 15) })
                if (!p.confirmed) {
                    OutlinedButton(
                        onClick = { vm.updateRamadan(p, confirm = true) },
                        shape = CircleShape,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    ) { Text(t.confirmDates, color = c.ink) }
                }
            }
            Shift(t.hijriShift(s.hijriOffset), { vm.setHijriOffset(s.hijriOffset - 1) }, { vm.setHijriOffset(s.hijriOffset + 1) })
            Text(t.hijriNote, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp))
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
