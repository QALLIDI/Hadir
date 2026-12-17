package ma.qallidi.hadir.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ma.qallidi.hadir.ui.components.rememberScreenSpec
import ma.qallidi.hadir.ui.components.FitText
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import ma.qallidi.hadir.signals.Permissions
import ma.qallidi.hadir.BuildConfig
import ma.qallidi.hadir.domain.engine.DurationFormatter
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

@Composable
fun TodayRoute(
    onOpenSettings: () -> Unit,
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
    onEvent: (TodayEvent) -> Unit,
    quickFix: Boolean = false,
    onQuickFixHandled: () -> Unit = {},
) {
    val c = Hadir.colors
    val s = state.summary
    val fmt = { i: Instant -> i.atZone(state.zone).format(HM) }
    var sheetFor by remember { mutableStateOf<Direction?>(null) }
    androidx.compose.runtime.LaunchedEffect(quickFix) {
        if (quickFix) {
            sheetFor = if (s.isInside) Direction.OUT else Direction.IN
            onQuickFixHandled()
        }
    }

    val screen = rememberScreenSpec()
    // Ring scales with the screen (≈36% of the width), bounded so it stays readable.
    val ring = (screen.widthDp * 0.34f).coerceIn(108f, 150f)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = screen.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.now.atZone(state.zone).format(DAY) +
                        (state.weather?.temperatureC?.let { "  ·  $it°" } ?: ""),
                    color = c.ink2,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Today", style = MaterialTheme.typography.headlineLarge, color = c.ink)
            }
            Avatar(state, onOpenSettings)
        }
        state.dayLabel?.let { Text(it, color = c.insideText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

        if (setupNeeded) SetupBanner(onOpenSettings)

        StatusCard(state, fmt)

        state.missedBadge?.let { ev ->
            MissedBadgeCard(
                text = "You ${if (ev.direction == Direction.IN) "entered" else "left"} the building at ${fmt(ev.at)} but STid didn’t confirm a badge.",
                onFix = { sheetFor = ev.direction },
            )
        }

        // Ring + remaining
        GlassCard {
            Row(
                Modifier.padding(if (screen.compact) 14.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (screen.compact) 12.dp else 18.dp),
            ) {
                Box(Modifier.size(ring.dp), contentAlignment = Alignment.Center) {
                    val pct = (s.inside.seconds.toFloat() / state.rules.dailyTarget.seconds).coerceIn(0f, 1f)
                    val track = c.track
                    val blue = c.inside
                    Canvas(Modifier.size(ring.dp)) {
                        val stroke = Stroke(width = (ring * 0.085f).dp.toPx(), cap = StrokeCap.Round)
                        drawArc(track, 0f, 360f, false, style = stroke)
                        drawArc(blue, -90f, 360f * pct, false, style = stroke)
                    }
                    Column(Modifier.width((ring * 0.68f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        FitText(DurationFormatter.hoursMinutes(s.inside), fontSize = (ring * 0.22f).sp, style = NumberStyle, color = c.ink)
                        FitText("of ${DurationFormatter.hoursMinutes(state.rules.dailyTarget)}", fontSize = 12.sp, color = c.muted)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (screen.compact) 6.dp else 10.dp)) {
                    Label("Remaining")
                    FitText(DurationFormatter.hoursMinutes(s.remaining), fontSize = 20.sp, style = NumberStyle, color = c.ink)
                    Label(if (s.lunchIncludedInDoneAt) "Day done at (incl. lunch)" else "Day done at")
                    FitText(s.doneAt?.let(fmt) ?: if (s.remaining.isZero) "Done" else "—", fontSize = 20.sp, style = NumberStyle, color = c.insideText)
                }
            }
        }

        // Tiles
        Row(horizontalArrangement = Arrangement.spacedBy(if (screen.compact) 8.dp else 10.dp)) {
            Tile("Inside", DurationFormatter.hoursMinutes(s.inside), c.insideText, Modifier.weight(1f))
            Tile("Outside", DurationFormatter.hoursMinutes(s.outside), c.outsideText, Modifier.weight(1f))
            Tile("Lunch", "${s.lunch?.duration?.toMinutes() ?: 0}/${state.rules.lunchLimit.toMinutes()}m", c.ink, Modifier.weight(1f))
        }

        // Timeline
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Timeline", fontWeight = FontWeight.SemiBold, color = c.ink, modifier = Modifier.weight(1f))
            TextButton(onClick = { sheetFor = if (s.isInside) Direction.OUT else Direction.IN }) {
                Icon(Icons.Filled.Edit, null, Modifier.size(16.dp), tint = c.insideText)
                Spacer(Modifier.width(4.dp))
                Text("Add missed event", color = c.insideText, fontSize = 13.sp)
            }
        }
        GlassCard {
            Column {
                if (state.events.isEmpty()) {
                    Text("No events yet today.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                }
                state.events.asReversed().forEach { TimelineRow(it, fmt) }
            }
        }

        if (BuildConfig.DEBUG) TestSignals(onEvent)
        Spacer(Modifier.height(8.dp))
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

@Composable
private fun StatusCard(state: TodayUiState, fmt: (Instant) -> String) {
    val c = Hadir.colors
    val s = state.summary
    val since = s.currentSince
    when {
        since == null -> GlassCard {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconDisc(Icons.Filled.LocationOn, c.track, c.ink)
                Column {
                    Text("Not at work yet", fontWeight = FontWeight.SemiBold, color = c.ink)
                    Text("Waiting for the office zone or a badge", fontSize = 12.sp, color = c.muted)
                }
            }
        }
        s.finished -> Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.insideContainer)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconDisc(Icons.Filled.CheckCircle, c.inside, Color.White)
            Column(Modifier.weight(1f)) {
                Text("Day finished", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = c.ink)
                val last = state.events.last()
                Text(
                    "Left at ${fmt(since)}" + (last.badgeAt?.let { " · badged ${fmt(it)}" } ?: ""),
                    fontSize = 12.sp, color = c.ink2,
                )
            }
            // Fixed figure: nothing ticks once the day is done.
            Text(DurationFormatter.hoursMinutes(s.inside), style = NumberStyle, fontSize = 20.sp, color = c.insideText)
        }
        else -> {
            val inside = s.isInside
            val lunchOpen = s.lunch?.open == true
            val elapsed = Duration.between(since, state.now)
            val last = state.events.last()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (inside) c.insideContainer else c.outsideContainer)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconDisc(if (inside) Icons.Filled.Home else Icons.Filled.ExitToApp, if (inside) c.inside else c.outside, Color(0xFF0E1116))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (inside) "In the building" else if (lunchOpen) "Out for lunch" else "Outside",
                        fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    val detail = buildString {
                        append(if (inside) "Since ${fmt(since)}" else "Left at ${fmt(since)}")
                        last.badgeAt?.let { append(" · badged ${fmt(it)}") }
                        if (lunchOpen) {
                            val left = state.rules.lunchLimit.minus(elapsed)
                            append(if (left.isNegative) " · ${left.abs().toMinutes()} min over" else " · ${left.toMinutes()} min left")
                        }
                    }
                    Text(detail, fontSize = 12.sp, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                FitText(
                    DurationFormatter.clock(elapsed),
                    fontSize = 20.sp, style = NumberStyle,
                    color = if (inside) c.insideText else c.outsideText,
                    modifier = Modifier.widthIn(max = 110.dp),
                )
            }
        }
    }
}

@Composable
private fun MissedBadgeCard(text: String, onFix: () -> Unit) {
    val c = Hadir.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.outsideContainer)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconDisc(Icons.Filled.Warning, c.outside, Color(0xFF0E1116), 36)
            Column {
                Text("No badge detected", fontWeight = FontWeight.SemiBold, color = c.ink)
                Text(text, fontSize = 13.sp, color = c.ink2)
            }
        }
        Button(
            onClick = onFix,
            colors = ButtonDefaults.buttonColors(containerColor = c.outside, contentColor = Color(0xFF0E1116)),
            modifier = Modifier.fillMaxWidth().height(44.dp),
        ) { Text("Fix it", fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun TimelineRow(e: PresenceEvent, fmt: (Instant) -> String) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (e.direction == Direction.IN) c.inside else c.outside))
        Column(Modifier.weight(1f)) {
            Text(
                (if (e.direction == Direction.IN) "Entered building" else "Left building") + if (e.manual) " · manual" else "",
                fontSize = 14.sp, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val sub = when {
                e.badgeAt != null -> "Badged with STid · ${fmt(e.badgeAt)}"
                e.manual -> e.reason ?: "Manual fix"
                else -> "No badge"
            }
            Text(
                sub + " · " + e.sources.joinToString(" + ") { it.label() },
                fontSize = 12.sp, color = if (e.badgeAt == null && !e.manual) c.outsideText else c.muted,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(fmt(e.at), style = NumberStyle, fontSize = 14.sp, color = c.ink)
    }
}

private fun SignalSource.label() = when (this) {
    SignalSource.GEOFENCE -> "GPS"
    SignalSource.WIFI -> "Wi-Fi"
    SignalSource.STID -> "STid"
    SignalSource.MANUAL -> "Manual"
}

@Composable
private fun Avatar(state: TodayUiState, onClick: () -> Unit) {
    val c = Hadir.colors
    Box(
        Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(c.surface)
            .border(1.5.dp, c.card, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Profile and settings" },
        contentAlignment = Alignment.Center,
    ) {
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
}

@Composable
private fun SetupBanner(onOpenSettings: () -> Unit) {
    val c = Hadir.colors
    GlassCard {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconDisc(Icons.Filled.LocationOn, c.gold.copy(alpha = 0.22f), c.outsideText, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Finish setup", fontWeight = FontWeight.SemiBold, color = c.ink)
                Text("Set your office and allow location so Hadir can track you automatically.", fontSize = 12.sp, color = c.muted)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onOpenSettings,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
            ) { Text("Set up") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestSignals(onEvent: (TodayEvent) -> Unit) {
    val c = Hadir.colors
    GlassCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Test signals (debug build)", fontWeight = FontWeight.SemiBold, color = c.ink)
            Text("Simulate signals while testing. GPS is live from M2; STid and Wi-Fi arrive in M3.", fontSize = 12.sp, color = c.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Enter (GPS)" to TodayEvent.TestSignal(SignalSource.GEOFENCE, SignalKind.ENTER),
                    "Exit (GPS)" to TodayEvent.TestSignal(SignalSource.GEOFENCE, SignalKind.EXIT),
                    "Badge (STid)" to TodayEvent.TestSignal(SignalSource.STID, SignalKind.BADGE),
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
    var dir by remember { mutableStateOf(initialDirection) }
    var at by remember { mutableStateOf(now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES)) }
    var reason by remember { mutableStateOf("Forgot to badge") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Add a missed event", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Direction.entries.forEachIndexed { i, d ->
                    SegmentedButton(
                        selected = dir == d,
                        onClick = { dir = d },
                        shape = SegmentedButtonDefaults.itemShape(i, Direction.entries.size),
                    ) { Text(if (d == Direction.IN) "Entered" else "Left") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { at = at.minusSeconds(60) }) { Text("−") }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(at.atZone(zone).format(HM), style = NumberStyle.merge(TextStyle(fontSize = 44.sp)))
                    Text("Tap − or + to adjust", fontSize = 12.sp, color = c.muted)
                }
                OutlinedButton(onClick = { at = at.plusSeconds(60) }) { Text("+") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Forgot to badge", "Reader not working", "Phone was off", "Other").forEach { r ->
                    FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) })
                }
            }
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
            Text("Saved as a manual fix — marked in your log and exports", fontSize = 12.sp, color = c.muted)
            Button(
                onClick = { onSave(dir, at, reason, note) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape,
            ) { Text("Save event", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Hadir.colors.surface)
            .border(1.dp, Hadir.colors.line, RoundedCornerShape(22.dp)),
    ) { content() }
}

@Composable
private fun Tile(label: String, value: String, color: Color, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(Hadir.colors.surface).padding(horizontal = 10.dp, vertical = 12.dp)) {
        Column {
            FitText(label, fontSize = 12.sp, color = Hadir.colors.muted)
            FitText(value, fontSize = 18.sp, style = NumberStyle, color = color)
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, fontSize = 12.sp, color = Hadir.colors.muted)

@Composable
private fun IconDisc(icon: ImageVector, bg: Color, tint: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}

