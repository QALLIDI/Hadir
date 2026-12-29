package ma.qallidi.hadir.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.BuildConfig
import ma.qallidi.hadir.domain.engine.DurationFormatter
import ma.qallidi.hadir.domain.game.DayGame
import ma.qallidi.hadir.domain.game.GoalKind
import ma.qallidi.hadir.domain.game.GoalState
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.realBadge
import ma.qallidi.hadir.domain.model.unconfirmedAtReader
import ma.qallidi.hadir.domain.model.acknowledged
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.i18n.Strings
import ma.qallidi.hadir.signals.Permissions
import ma.qallidi.hadir.ui.components.Bar
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.ui.components.FitText
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.components.Pill
import ma.qallidi.hadir.ui.components.V2Card
import ma.qallidi.hadir.ui.components.rememberScreenSpec
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.OnHero
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

@Composable
fun TodayRoute(
    onOpenSettings: () -> Unit,
    onOpenProgress: () -> Unit = onOpenSettings,
    onOpenHealth: () -> Unit = onOpenSettings,
    quickFix: Boolean = false,
    onQuickFixHandled: () -> Unit = {},
    vm: TodayViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionsReady by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        permissionsReady = Permissions.status(context).ready
        onPauseOrDispose { }
    }
    TodayScreen(
        state,
        setupNeeded = !permissionsReady || !state.hasWorkplace,
        onOpenSettings = onOpenSettings,
        onOpenProgress = onOpenProgress,
        onOpenHealth = onOpenHealth,
        onEvent = vm::onEvent,
        quickFix = quickFix,
        onQuickFixHandled = onQuickFixHandled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    setupNeeded: Boolean,
    onOpenSettings: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenHealth: () -> Unit = onOpenSettings,
    onEvent: (TodayEvent) -> Unit,
    quickFix: Boolean = false,
    onQuickFixHandled: () -> Unit = {},
) {
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.summary
    val fmt = { i: Instant -> Formats.time(i.atZone(state.zone).toLocalTime()) }
    var sheetFor by remember { mutableStateOf<Direction?>(null) }
    var fixing by remember { mutableStateOf<PresenceEvent?>(null) }
    var confirmFinish by remember { mutableStateOf(false) }
    LaunchedEffect(quickFix) {
        if (quickFix) {
            sheetFor = if (s.isInside) Direction.OUT else Direction.IN
            onQuickFixHandled()
        }
    }
    val screen = rememberScreenSpec()
    val today = state.now.atZone(state.zone).toLocalDate()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = screen.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header: date · temperature, title, avatar with the level ring.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    Formats.dayLong(Hadir.lang, today) + (state.weather?.temperatureC?.let { " · $it°" } ?: ""),
                    color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(t.navToday, style = MaterialTheme.typography.headlineLarge, color = c.ink)
            }
            Avatar(state, if (state.gameOn) onOpenProgress else onOpenSettings)
        }
        dayLabel(state, t)?.let { Text(it, color = c.insideText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

        if (setupNeeded) SetupBanner(onOpenSettings)
        ma.qallidi.hadir.ui.screens.health.DetectionHealthBanner(onOpenHealth)

        OnHero { Hero(state, fmt, onResume = { onEvent(TodayEvent.SetDayEnded(false)) }) }

        if (state.events.isNotEmpty() && !s.isInside && !s.finished) {
            HButton(t.finishDay, onClick = { confirmFinish = true }, kind = ButtonKind.PRIMARY, icon = Icons.Filled.Check)
        }

        state.missedBadge?.let { ev ->
            MissedBadgeCard(t.missedText(ev.direction == Direction.IN, fmt(ev.at))) { sheetFor = ev.direction }
        }

        if (state.gameOn) {
            StreakCard(state, today, onOpenProgress)
            state.game.today?.takeIf { it.goals.isNotEmpty() }?.let { GoalsCard(it, state) }
        }

        // Today's moves: every entry and exit, badge or detected only.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.movesTitle, fontWeight = FontWeight.SemiBold, color = c.muted, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
            TextButton(onClick = { sheetFor = if (s.isInside) Direction.OUT else Direction.IN }) {
                Icon(Icons.Filled.Edit, null, Modifier.size(16.dp), tint = c.insideText)
                Spacer(Modifier.width(4.dp))
                Text(t.addMissed, color = c.insideText, fontSize = 13.sp)
            }
        }
        V2Card {
            if (state.events.isEmpty()) {
                Text(t.noMoves, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
            state.events.asReversed().forEachIndexed { i, e -> MoveRow(e, fmt, last = i == state.events.size - 1) { fixing = e } }
        }

        if (BuildConfig.DEBUG) TestSignals(onEvent)
        Spacer(Modifier.height(8.dp))
    }

    if (confirmFinish) {
        val missing = Formats.hm(Hadir.lang, s.remaining.toMinutes().toInt())
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            containerColor = c.card,
            title = { Text(t.finishTitle, color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    t.finishBody(
                        Formats.hm(Hadir.lang, s.inside.toMinutes().toInt()),
                        Formats.hm(Hadir.lang, state.rules.dailyTarget.toMinutes().toInt()),
                        missing,
                    ),
                    color = c.ink2,
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmFinish = false; onEvent(TodayEvent.SetDayEnded(true)) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = c.onGold),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(t.finishDay, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(t.cancel, color = c.ink2) } },
        )
    }

    fixing?.let { e ->
        FixMoveSheet(
            e, fmt(e.at),
            onDismiss = { fixing = null },
            onFlip = { fixing = null; onEvent(TodayEvent.Flip(e)) },
            onRemove = { fixing = null; onEvent(TodayEvent.Remove(e)) },
        )
    }

    sheetFor?.let { dir ->
        AddEventSheet(
            initialDirection = dir,
            now = state.now,
            zone = state.zone,
            onDismiss = { sheetFor = null },
            onSave = { d, at, reason, note ->
                onEvent(TodayEvent.AddManual(d, at, reason, note))
                sheetFor = null
            },
        )
    }
}

private fun dayLabel(state: TodayUiState, t: Strings): String? {
    val plan = state.plan ?: return null
    return when {
        plan.type == DayType.HOLIDAY -> t.holiday(plan.holidayName)
        plan.type == DayType.OFF -> t.dayOff
        plan.type == DayType.LEAVE -> t.onLeave
        plan.type == DayType.SICK -> t.sickLeave
        plan.type == DayType.REMOTE -> t.remoteDay
        plan.ramadan -> t.ramadanTarget(Formats.hm(t.lang, plan.targetMinutes))
        else -> null
    }
}

/** The big card: live timer, day finished / ended early, or not arrived yet. */
@Composable
private fun Hero(state: TodayUiState, fmt: (Instant) -> String, onResume: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val lang = Hadir.lang
    val s = state.summary
    val since = s.currentSince
    val target = state.rules.dailyTarget.toMinutes().toInt()
    val insideMin = s.inside.toMinutes().toInt()
    when {
        since == null -> V2Card {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconDisc(Icons.Filled.LocationOn, c.track, c.ink2)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(t.notAtWork, fontWeight = FontWeight.SemiBold, color = c.ink, fontSize = 16.sp)
                    Text(t.waitingForArrival, fontSize = 13.sp, color = c.muted)
                }
            }
        }
        s.finished -> V2Card(brush = c.hero) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val early = !s.remaining.isZero
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconDisc(Icons.Filled.CheckCircle, c.gold, c.onGold, 48)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (early) t.dayEndedEarly else t.dayFinished, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.ink)
                        Text(
                            if (early) t.endedSub(fmt(since), Formats.hm(lang, s.remaining.toMinutes().toInt())) else t.finishedSub(fmt(since)),
                            fontSize = 13.sp, color = c.ink2,
                        )
                    }
                    Text(Formats.hm(lang, insideMin), style = NumberStyle, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = c.gold)
                }
                Bar(if (target == 0) 1f else insideMin.toFloat() / target)
                if (early) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.endedNote, fontSize = 12.sp, color = c.muted, modifier = Modifier.weight(1f))
                        // Undo for "Finish the day"; gone once the day has closed by itself.
                        if (!s.autoEnded) {
                            OutlinedButton(onClick = onResume, shape = CircleShape, border = BorderStroke(1.dp, c.border)) {
                                Text(t.resumeDay, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        else -> {
            val inside = s.isInside
            val lunchOpen = s.lunch?.open == true
            val last = state.events.last()
            val elapsed = Duration.between(since, state.now)
            V2Card(brush = c.hero) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(
                            text = if (inside) t.atOffice else if (lunchOpen) t.outForLunch else t.outside,
                            fg = if (inside) c.insideText else c.outsideText,
                            bg = if (inside) c.goldTint else c.coralTint,
                            dot = true,
                        )
                        val badged = last.realBadge
                        val line = when {
                            last.manual -> if (inside) t.sinceManual(fmt(since)) else t.leftManual(fmt(since))
                            inside && badged -> t.sinceBadge(fmt(since))
                            inside -> t.sinceDetected(fmt(since))
                            badged -> t.leftBadge(fmt(since))
                            else -> t.leftDetected(fmt(since))
                        }
                        val lunchLine = if (lunchOpen) {
                            val left = state.rules.lunchLimit.minus(elapsed)
                            if (left.isNegative) t.lunchOver(left.abs().toMinutes().toInt()) else t.lunchLeft(left.toMinutes().toInt())
                        } else null
                        Text(line, fontSize = 13.sp, color = c.ink2)
                        lunchLine?.let { Text(it, fontSize = 13.sp, color = c.outsideText, fontWeight = FontWeight.SemiBold) }
                    }
                    Column {
                        Text(t.workedToday, fontSize = 12.sp, color = c.muted)
                        Row(verticalAlignment = Alignment.Bottom) {
                            FitText(
                                DurationFormatter.clock(s.inside), fontSize = 50.sp, style = NumberStyle,
                                fontWeight = FontWeight.Bold, color = c.ink, modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(t.ofTarget(Formats.hm(lang, target)), fontSize = 14.sp, color = c.muted, modifier = Modifier.padding(bottom = 8.dp))
                        }
                    }
                    Bar(
                        if (target == 0) 0f else insideMin.toFloat() / target,
                        fill = Brush.horizontalGradient(listOf(c.gold, c.barEnd)),
                    )
                    Row {
                        HeroStat(t.remaining, Formats.hm(lang, s.remaining.toMinutes().toInt()), c.ink, Modifier.weight(1f))
                        if (inside) {
                            HeroStat(
                                t.doneAt,
                                s.doneAt?.let(fmt) ?: if (s.remaining.isZero) t.done else "—",
                                c.insideText, Modifier.weight(1f),
                            )
                        } else {
                            HeroStat(t.outsideLabel, DurationFormatter.clock(elapsed).substringBeforeLast(':'), c.outsideText, Modifier.weight(1f))
                        }
                        HeroStat(
                            t.lunch,
                            s.lunch?.let { t.lunchValue(it.duration.toMinutes().toInt(), state.rules.lunchLimit.toMinutes().toInt()) } ?: "—",
                            c.ink, Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.padding(end = 6.dp)) {
        FitText(label, fontSize = 12.sp, color = Hadir.colors.muted)
        FitText(value, fontSize = 19.sp, style = NumberStyle, fontWeight = FontWeight.Bold, color = color)
    }
}

/** Flame, streak, XP today and the week's dots. */
@Composable
private fun StreakCard(state: TodayUiState, today: LocalDate, onOpenProgress: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val g = state.game
    val streak = g.streaks.onTime
    V2Card(Modifier.clickable(onClick = onOpenProgress)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(c.gold), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Star, null, tint = c.onGold, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (streak > 0) t.streakDays(streak) else t.streakNone, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.ink, maxLines = 1)
                    if (streak > 0) Text(t.streakSub, fontSize = 12.sp, color = c.muted, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Pill(t.xpToday(g.today?.xp ?: 0), c.gold, c.goldTint)
                }
            }
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0L until 5L).map { monday.plusDays(it) }.forEach { d ->
                    val met = g.days[d]?.goals?.get(GoalKind.ON_TIME) == GoalState.MET
                    val letter = Formats.weekdayLetter(Hadir.lang, d.dayOfWeek)
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(shape)
                            .background(if (met) c.gold else c.track)
                            .then(if (d == today && !met) Modifier.border(2.dp, c.gold, shape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            letter, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = when {
                                met -> c.onGold
                                d == today -> c.gold
                                else -> c.muted
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsCard(day: DayGame, state: TodayUiState) {
    val c = Hadir.colors
    val t = Hadir.strings
    val met = day.goals.values.count { it == GoalState.MET }
    V2Card {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.goalsTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.ink, modifier = Modifier.weight(1f))
                Text(t.goalsCount(met, day.goals.size), color = c.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            day.goals.forEach { (kind, st) ->
                val title = when (kind) {
                    GoalKind.ON_TIME -> t.goalOnTime(Formats.time(state.onTimeBefore))
                    GoalKind.EVERY_BADGE -> t.goalBadge
                }
                val sub = when (st) {
                    GoalState.MET -> t.goalMet(ma.qallidi.hadir.domain.game.GameEngine.XP_PER_GOAL)
                    GoalState.PENDING -> when (kind) {
                        GoalKind.EVERY_BADGE -> t.badgesSoFar(state.events.count { it.realBadge }, state.events.size)
                        else -> t.goalPending
                    }
                    GoalState.MISSED -> t.goalMissed
                }
                Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    when (st) {
                        GoalState.MET -> Box(Modifier.size(26.dp).clip(CircleShape).background(c.gold), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, null, tint = c.onGold, modifier = Modifier.size(16.dp))
                        }
                        GoalState.PENDING -> Box(Modifier.size(26.dp).border(2.dp, c.insideText, CircleShape))
                        GoalState.MISSED -> Box(Modifier.size(26.dp).clip(CircleShape).background(c.track))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (st == GoalState.MISSED) c.muted else c.ink)
                        Text(
                            sub, fontSize = 12.sp,
                            color = when (st) {
                                GoalState.MET -> c.gold
                                GoalState.PENDING -> c.insideText
                                GoalState.MISSED -> c.muted
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveRow(e: PresenceEvent, fmt: (Instant) -> String, last: Boolean, onFix: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val badged = e.realBadge
    val weak = !e.acknowledged
    val isIn = e.direction == Direction.IN
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onFix).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pill(
            text = if (isIn) t.entered else t.left,
            fg = when {
                weak -> c.muted
                isIn -> c.entryText
                else -> c.outsideText
            },
            bg = when {
                weak -> Color.Transparent
                isIn -> c.entryTint
                else -> c.coralTint
            },
            dashed = weak,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val sub = when {
                e.manual -> t.eventManual + (e.reason?.let { " · $it" } ?: "")
                badged -> t.eventBadge
                !e.acknowledged -> t.eventDetected
                e.unconfirmedAtReader && SignalSource.MANUAL !in e.sources -> t.eventAtReader
                else -> t.eventConfirmed
            }
            Text(sub, fontSize = 13.sp, color = if (e.acknowledged) c.ink2 else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.sources.joinToString(" + ") { it.label(t) }, fontSize = 12.sp, color = c.muted, maxLines = 1)
        }
        Text(fmt(e.at), style = NumberStyle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Filled.Edit, contentDescription = t.fixMove, tint = c.muted, modifier = Modifier.size(14.dp))
    }
    if (!last) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(c.line))
}

/** Tap on a move: it was the other direction, or it never happened. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixMoveSheet(e: PresenceEvent, time: String, onDismiss: () -> Unit, onFlip: () -> Unit, onRemove: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val isIn = e.direction == Direction.IN
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.card) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(t.fixMove, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp), color = c.ink)
            Text("${if (isIn) t.entered else t.left} · $time · ${e.sources.joinToString(" + ") { it.label(t) }}", color = c.ink2, fontSize = 14.sp)
            HButton(if (isIn) t.wasExit else t.wasEntry, onClick = onFlip, kind = ButtonKind.GOLD)
            if (e.realBadge) {
                Text(t.badgeStays, fontSize = 13.sp, color = c.muted)
            } else {
                OutlinedButton(onClick = onRemove, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), border = BorderStroke(1.dp, c.border)) {
                    Text(t.removeMove, color = c.outsideText, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(t.fixNote, fontSize = 13.sp, color = c.muted)
        }
    }
}

private fun SignalSource.label(t: Strings) = when (this) {
    SignalSource.GEOFENCE -> t.srcGps
    SignalSource.WIFI -> t.srcWifi
    SignalSource.STID -> t.srcBadge
    SignalSource.MANUAL -> t.srcManual
    SignalSource.READER -> t.srcReader
}

@Composable
private fun MissedBadgeCard(text: String, onFix: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    V2Card(brush = c.outsideContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconDisc(Icons.Filled.Warning, c.outside, c.onGold, 36)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(t.missedTitle, fontWeight = FontWeight.SemiBold, color = c.ink)
                    Text(text, fontSize = 13.sp, color = c.ink2)
                }
            }
            Button(
                onClick = onFix,
                colors = ButtonDefaults.buttonColors(containerColor = c.outside, contentColor = c.onGold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) { Text(t.fixIt, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Profile photo with a gold ring showing progress to the next level, and the level badge. */
@Composable
private fun Avatar(state: TodayUiState, onClick: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val level = state.game.level
    val progress = if (level.toNext == 0) 0f else (state.game.totalXp - level.startXp).toFloat() / level.toNext
    Box(
        Modifier
            .size(58.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = t.levelAria(level.number) },
        contentAlignment = Alignment.Center,
    ) {
        if (state.gameOn) {
            val track = c.track
            val gold = c.gold
            Canvas(Modifier.size(58.dp)) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                drawArc(track, 0f, 360f, false, style = stroke)
                drawArc(gold, -90f, 360f * progress.coerceIn(0f, 1f), false, style = stroke)
            }
        }
        Box(Modifier.size(48.dp).clip(CircleShape).background(c.card), contentAlignment = Alignment.Center) {
            val photo = state.photo
            if (photo != null) {
                androidx.compose.foundation.Image(
                    bitmap = photo.asImageBitmap(),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(state.initials.ifEmpty { "H" }, fontWeight = FontWeight.Bold, color = c.insideText, fontSize = 16.sp)
            }
        }
        if (state.gameOn) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(c.gold),
                contentAlignment = Alignment.Center,
            ) { Text("${level.number}", color = c.onGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, style = NumberStyle) }
        }
    }
}

@Composable
private fun SetupBanner(onOpenSettings: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    V2Card {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconDisc(Icons.Filled.LocationOn, c.goldTint, c.insideText, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.setupTitle, fontWeight = FontWeight.SemiBold, color = c.ink)
                Text(t.setupText, fontSize = 12.sp, color = c.muted)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onOpenSettings,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.gold, contentColor = c.onGold),
            ) { Text(t.setupButton, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Debug build only: simulate signals. Not translated on purpose. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestSignals(onEvent: (TodayEvent) -> Unit) {
    val c = Hadir.colors
    V2Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Test signals (test app)", fontWeight = FontWeight.SemiBold, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Enter (GPS)" to TodayEvent.TestSignal(SignalSource.GEOFENCE, SignalKind.ENTER),
                    "Exit (GPS)" to TodayEvent.TestSignal(SignalSource.GEOFENCE, SignalKind.EXIT),
                    "Badge" to TodayEvent.TestSignal(SignalSource.STID, SignalKind.BADGE),
                    "Reader" to TodayEvent.TestSignal(SignalSource.READER, SignalKind.BADGE),
                    "Wi-Fi on" to TodayEvent.TestSignal(SignalSource.WIFI, SignalKind.ENTER),
                ).forEach { (label, ev) ->
                    OutlinedButton(onClick = { onEvent(ev) }, border = BorderStroke(1.dp, c.border)) { Text(label, color = c.ink) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddEventSheet(
    initialDirection: Direction,
    now: Instant,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onSave: (Direction, Instant, String, String?) -> Unit,
) {
    val c = Hadir.colors
    val t = Hadir.strings
    var dir by remember { mutableStateOf(initialDirection) }
    var at by remember { mutableStateOf(now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES)) }
    var reason by remember { mutableStateOf(t.reasons.first()) }
    var note by remember { mutableStateOf("") }
    val time = Formats.time(at.atZone(zone).toLocalTime())

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.card) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(t.addMissed, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp), color = c.ink)
            Text(Formats.dayLong(Hadir.lang, at.atZone(zone).toLocalDate()), color = c.ink2, fontSize = 14.sp)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Direction.entries.forEachIndexed { i, d ->
                    SegmentedButton(
                        selected = dir == d,
                        onClick = { dir = d },
                        shape = SegmentedButtonDefaults.itemShape(i, Direction.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = if (d == Direction.IN) c.gold else c.outside,
                            activeContentColor = c.onGold,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = c.ink2,
                        ),
                    ) { Text(if (d == Direction.IN) t.entry else t.exit, fontWeight = FontWeight.SemiBold) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { at = at.minusSeconds(60) }, border = BorderStroke(1.dp, c.border)) { Text("−", color = c.ink, fontSize = 20.sp) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(time, style = NumberStyle.merge(TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold)), color = c.ink)
                    Text(t.adjustHint, fontSize = 12.sp, color = c.muted)
                }
                OutlinedButton(onClick = { at = at.plusSeconds(60) }, border = BorderStroke(1.dp, c.border)) { Text("+", color = c.ink, fontSize = 20.sp) }
            }
            Text(t.whatHappened, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.reasons.forEach { r ->
                    FilterChip(
                        selected = reason == r,
                        onClick = { reason = r },
                        label = { Text(r) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.button, selectedLabelColor = c.buttonInk, labelColor = c.ink2,
                        ),
                    )
                }
            }
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(t.noteOptional) }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Filled.Edit, null, tint = c.gold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(t.manualNote, fontSize = 13.sp, color = c.ink2)
            }
            HButton(t.saveEvent(dir == Direction.IN, time), onClick = { onSave(dir, at, reason, note) }, kind = ButtonKind.GOLD)
        }
    }
}

@Composable
private fun IconDisc(icon: ImageVector, bg: Color, tint: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}
