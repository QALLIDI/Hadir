package ma.qallidi.hadir.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.qallidi.hadir.data.prefs.AlertToggle
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.domain.model.AppStyle
import ma.qallidi.hadir.data.prefs.ThemeMode
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.asImageBitmap
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.ui.lock.AppLock
import ma.qallidi.hadir.ui.lock.fragmentActivity
import ma.qallidi.hadir.ui.components.softShadow
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.OnHero
import ma.qallidi.hadir.ui.theme.paletteOf
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onOpenBadge: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    vm: SettingsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { }
    }
    SettingsScreen(state, vm, onOpenBadge, onOpenPrivacy, onOpenHealth)
}

/** Badge & detection: reader, exact positions, Wi-Fi and the badge log (design: Badge & detection). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BadgeRoute(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { }
    }
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    ma.qallidi.hadir.ui.components.HadirScreen(t.badgeDetection, onBack = onBack) {
        Message(state, vm)
        // Which signals are live right now.
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SignalChip(t.sigReader, s.readerEnabled && s.readers.isNotEmpty() && state.setup.bluetoothOn)
            SignalChip(t.sigStid, s.stidEnabled && state.setup.stidRunning)
            SignalChip(t.sigWifi, s.wifiEnabled && s.officeSsids.isNotEmpty())
            SignalChip(t.sigGps, s.workplace != null && state.setup.backgroundLocation)
        }
        Section(t.readerTitle, t.readerRule)
        ReaderCard(state, vm)
        Section(t.placesTitle, t.placesSub)
        PlacesCard(state, vm)
        StidCard(state, vm)
        Section(t.wifiTitle, t.wifiSub)
        WifiCard(state, vm)
        Text(t.everythingStays, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(8.dp))
    }
}

/** Privacy & backup: what stays on the phone and how to keep settings across a reinstall. */
@Composable
fun PrivacyRoute(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val c = Hadir.colors
    val t = Hadir.strings
    ma.qallidi.hadir.ui.components.HadirScreen(t.privacyBackup, onBack = onBack) {
        Message(state, vm)
        OnHero {
            val c = Hadir.colors
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.hero)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Lock, null, tint = c.insideText, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.storedOnly, fontWeight = FontWeight.SemiBold, color = c.ink)
                    Text(t.storedOnlySub, fontSize = 12.sp, color = c.ink2)
                }
            }
        }
        Section(t.keptTitle, null)
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                t.keptItems.forEach { item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, null, tint = c.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(item, color = c.ink, fontSize = 14.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, null, tint = c.outsideText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(t.neverKept, color = c.ink2, fontSize = 13.sp)
                }
            }
        }
        if (vm.historyFilesSupported) {
            Section(t.historyFilesTitle, null)
            Card {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Toggle(t.historyFilesAuto, state.settings.historyFiles) { vm.setHistoryFiles(it) }
                    Text(t.historyFilesText, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        ma.qallidi.hadir.ui.components.HButton(
                            t.saveHistoryNow, onClick = { vm.saveHistoryNow() }, kind = ma.qallidi.hadir.ui.components.ButtonKind.OUTLINE,
                        )
                    }
                }
            }
        }
        Section(t.keepAfterReinstall, null)
        BackupCard(vm)
        Text(
            t.weatherPrivacy,
            fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SignalChip(label: String, on: Boolean) {
    val c = Hadir.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) c.goldTint else c.track)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.Info, null, tint = if (on) c.insideText else c.muted, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 12.sp, color = if (on) c.insideText else c.muted, maxLines = 1)
    }
}

/** Short status line shared by Settings and its sub-screens. */
@Composable
private fun Message(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    state.message?.let { msg ->
        Card {
            Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, null, tint = c.insideText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(msg, color = c.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::clearMessage) { Text(Hadir.strings.ok, color = c.insideText) }
            }
        }
    }
}

/** A row that opens a sub-screen. */
@Composable
private fun LinkRow(title: String, sub: String, onClick: () -> Unit) {
    val c = Hadir.colors
    Card {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(sub, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.muted)
        }
    }
}

@Composable
private fun SettingsScreen(state: SettingsUiState, vm: SettingsViewModel, onOpenBadge: () -> Unit, onOpenPrivacy: () -> Unit, onOpenHealth: () -> Unit = {}) {
    val c = Hadir.colors
    val t = Hadir.strings
    val context = LocalContext.current
    val st = state.setup
    val s = state.settings
    val game by vm.game.collectAsStateWithLifecycle(initialValue = ma.qallidi.hadir.domain.game.GameState.EMPTY)

    // The result is re-read in onResume, so the callbacks only need to trigger a refresh.
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.onResume() }
    val singleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onResume() }
    val pkg = Uri.parse("package:${context.packageName}")

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ma.qallidi.hadir.ui.components.rememberScreenSpec().gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Text(t.navSettings, style = MaterialTheme.typography.headlineLarge, color = c.ink)

        Message(state, vm)

        // 0. Profile: photo, name, level
        ProfileCard(state, vm, if (s.gameEnabled) t.levelXp(game.level.number, game.totalXp) else null)

        // A new install: offer the backup before anything else.
        if (s.workplace == null && s.readers.isEmpty()) LinkRow(t.reinstalledTitle, t.reinstalledSub, onOpenPrivacy)

        // 1. Setup checklist
        val setupDone = st.ready && s.workplace != null
        var setupOpen by remember { mutableStateOf(false) }
        Section(t.setup, if (setupDone) null else t.setupTodo)
        Card {
            if (setupDone && !setupOpen) {
                Row(
                    Modifier.fillMaxWidth().clickable { setupOpen = true }.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(c.gold), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CheckCircle, null, tint = c.onGold, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(t.setupReady, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(t.showSteps, color = c.insideText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else Column(Modifier.padding(vertical = 6.dp)) {
                Step(
                    t.stepLocation, t.stepLocationText, st.fineLocation,
                ) {
                    locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Step(
                        t.stepBackground,
                        if (st.fineLocation) t.stepBackgroundText else t.stepBackgroundFirst,
                        st.backgroundLocation,
                        enabled = st.fineLocation,
                    ) { singleLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Step(t.stepNotifications, t.stepNotificationsText, st.notifications) {
                        singleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Step(t.stepAlarms, t.stepAlarmsText, st.exactAlarms, optional = true) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
                    }
                }
                Step(
                    t.stepStid,
                    t.stepStidText,
                    st.stidScreen,
                ) { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Step(t.stepNearby, t.stepNearbyText, st.nearbyDevices) {
                        singleLauncher.launch(Manifest.permission.BLUETOOTH_SCAN)
                    }
                }
                Step(t.stepBattery, t.stepBatteryText, st.batteryUnrestricted, optional = true) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
                }
                if (setupDone) {
                    TextButton(onClick = { setupOpen = false }, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(t.hideSteps, color = c.insideText)
                    }
                }
            }
        }

        // 2. Work: rules, workplace, badge
        Section(t.workRules, t.workRulesSub)
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Stepper(t.dailyTarget, ma.qallidi.hadir.ui.components.hmL(s.targetMinutes)) { d -> vm.setRule(target = s.targetMinutes + d * 15) }
                Stepper(t.lunchLimit, t.minutes(s.lunchLimitMinutes)) { d -> vm.setRule(lunch = s.lunchLimitMinutes + d * 5) }
                Stepper(t.lunchWarning, t.minutes(s.lunchWarningMinutes)) { d -> vm.setRule(warning = s.lunchWarningMinutes + d * 5) }
                Stepper(t.missedAfter, t.minutes(s.missedBadgeMinutes)) { d -> vm.setRule(missed = s.missedBadgeMinutes + d) }
            }
        }
        LinkRow(t.healthTitle, t.healthSubtitle, onOpenHealth)
        LinkRow(t.badgeDetection, if (state.settings.readers.isEmpty()) t.badgeLinkSetup else t.badgeLinkReady, onOpenBadge)
        Section(t.workplace, t.workplaceSub)
        WorkplaceCard(state, vm)

        // 3. Game
        Section(t.game, null)
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Toggle(t.gamePoints, s.gameEnabled) { vm.setGame(enabled = it) }
                if (s.gameEnabled) {
                    Stepper(t.gameGoals, "${s.dailyGoals}") { d -> vm.setGame(dailyGoals = s.dailyGoals + d) }
                    Stepper(t.gameOnTime, ma.qallidi.hadir.i18n.Formats.time(java.time.LocalTime.of(s.onTimeBeforeMinutes / 60, s.onTimeBeforeMinutes % 60))) { d ->
                        vm.setGame(onTimeBeforeMinutes = s.onTimeBeforeMinutes + d * 15)
                    }
                    Text(t.celebrations, color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                    Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ma.qallidi.hadir.domain.game.Celebrations.entries.forEach { m ->
                            GoldChip(s.celebrations == m, if (m == ma.qallidi.hadir.domain.game.Celebrations.VIBRATE) t.celebVibrate else t.celebOff) {
                                vm.setGame(celebrations = m)
                            }
                        }
                    }
                }
            }
        }

        // 4. Alerts
        Section(t.alerts, null)
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Toggle(t.alertMove, s.alertMove) { vm.setAlert(AlertToggle.MOVE, it) }
                Toggle(t.alertLunch, s.alertLunch) { vm.setAlert(AlertToggle.LUNCH, it) }
                Toggle(t.alertTarget, s.alertTarget) { vm.setAlert(AlertToggle.TARGET, it) }
                Toggle(t.alertMissed, s.alertMissedBadge) { vm.setAlert(AlertToggle.MISSED_BADGE, it) }
            }
        }

        // 5. Appearance: theme, language, weather
        Section(t.appearance, null)
        AppearanceCard(state, vm)

        // 6. Privacy & backup
        LinkRow(t.privacyBackup, t.privacyLink, onOpenPrivacy)

        Text(
            t.locationFooter,
            fontSize = 12.sp,
            color = c.muted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WorkplaceCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val wp = state.settings.workplace
    var radius by remember(wp?.radiusM) { mutableFloatStateOf((wp?.radiusM ?: 150).toFloat()) }
    var pasted by remember { mutableStateOf("") }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (wp != null) c.gold else c.track),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.LocationOn, null, tint = if (wp != null) c.onGold else c.muted) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (wp != null) t.officeSet else t.noOffice, fontWeight = FontWeight.SemiBold, color = c.ink)
                    Text(
                        when {
                            wp == null -> t.startsWhenSet
                            state.fenceActive == true -> t.detectionActive(String.format(Locale.US, "%.5f, %.5f", wp.lat, wp.lng))
                            state.fenceActive == false -> t.detectionFailed
                            else -> t.waitingPermission
                        },
                        fontSize = 12.sp,
                        color = if (state.fenceActive == false) c.outsideText else c.muted,
                    )
                }
            }

            Button(
                onClick = { vm.useCurrentLocation() },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
            ) { Text(if (state.busy) t.gettingLocation else t.useMyLocation, fontWeight = FontWeight.Bold) }

            OutlinedTextField(
                value = pasted,
                onValueChange = { pasted = it },
                label = { Text(t.pasteHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    TextButton(onClick = { vm.setFromText(pasted); pasted = "" }, enabled = pasted.isNotBlank()) { Text(t.set) }
                },
            )

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.zoneRadius, color = c.ink, modifier = Modifier.weight(1f))
                    Text("${radius.roundToInt()} m", style = NumberStyle, color = c.ink)
                }
                Slider(
                    value = radius,
                    onValueChange = { radius = (it / 25f).roundToInt() * 25f },
                    valueRange = 100f..300f,
                    enabled = wp != null,
                    colors = goldSlider(),
                    onValueChangeFinished = { vm.setRadius(radius.roundToInt()) },
                )
                Text(t.radiusNote, fontSize = 12.sp, color = c.muted)
            }
        }
    }
}

@Composable
private fun ProfileCard(state: SettingsUiState, vm: SettingsViewModel, levelLine: String?) {
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    val photo by vm.photo.collectAsStateWithLifecycle()
    var name by remember(s.exportName) { mutableStateOf(s.exportName) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.setPhoto(it) } }

    Card {
        Column(Modifier.padding(vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(c.track)
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    val p = photo
                    if (p != null) {
                        androidx.compose.foundation.Image(
                            p.asImageBitmap(), null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Filled.Person, null, tint = c.muted)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.exportName.ifBlank { t.profilePhoto }, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (levelLine != null) {
                        Text(levelLine, fontSize = 13.sp, color = c.gold, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(t.staysOnPhone, fontSize = 12.sp, color = c.muted)
                    }
                    Row {
                        TextButton(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                        ) { Text(if (photo == null) t.choose else t.change, color = c.insideText) }
                        if (photo != null) {
                            Spacer(Modifier.width(16.dp))
                            TextButton(
                                onClick = { vm.clearPhoto() },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                            ) { Text(t.remove, color = c.muted) }
                        }
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(t.yourName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            )
            if (name != s.exportName) {
                ma.qallidi.hadir.ui.components.HButton(
                    t.save, { vm.setExportName(name) },
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    kind = ma.qallidi.hadir.ui.components.ButtonKind.GOLD,
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppearanceCard(state: SettingsUiState, vm: SettingsViewModel) {
    val appLock by vm.appLock.collectAsStateWithLifecycle(initialValue = false)
    val context = LocalContext.current
    var lockNote by remember { mutableStateOf<String?>(null) }
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    Card {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(t.language, color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            androidx.compose.foundation.layout.FlowRow(
                Modifier.padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ma.qallidi.hadir.i18n.AppLanguage.SYSTEM to t.languagePhone,
                    ma.qallidi.hadir.i18n.AppLanguage.EN to "English",
                    ma.qallidi.hadir.i18n.AppLanguage.FR to "Français",
                    ma.qallidi.hadir.i18n.AppLanguage.AR to "العربية",
                ).forEach { (l, label) -> GoldChip(s.language == l, label) { vm.setLanguage(l) } }
            }
            Text(t.theme, color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppStyle.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { st -> StyleTile(st, s.style == st, Modifier.weight(1f)) { vm.setStyle(st) } }
                    }
                }
            }
            // The other themes have a single, fixed look, so the mode only applies to the original.
            if (s.style == AppStyle.GOLD) androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    GoldChip(s.theme == m, when (m) { ThemeMode.SYSTEM -> t.themeSystem; ThemeMode.LIGHT -> t.themeLight; ThemeMode.DARK -> t.themeDark }) {
                        vm.setTheme(m)
                    }
                }
            }
            Toggle(t.showWeather, s.weatherSky) { vm.setWeatherSky(it) }
            Toggle(t.appLockLabel, appLock) { on ->
                val activity = context.fragmentActivity()
                when {
                    !on -> vm.setAppLock(false)
                    activity == null || !AppLock.available(context) -> lockNote = t.lockNeedsScreenLock
                    else -> {
                        lockNote = null
                        // Prove it works before turning it on.
                        AppLock.ask(activity, t, t.appLockLabel) { vm.setAppLock(true) }
                    }
                }
            }
            (lockNote ?: AppLock.error)?.let {
                Text(it, fontSize = 12.sp, color = c.outsideText, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp))
            }
            Text(t.weatherNote, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp))
        }
    }
}

/** A small preview of a colour theme, drawn with that theme's own colours. */
@Composable
private fun StyleTile(style: AppStyle, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val p = paletteOf(style, androidx.compose.foundation.isSystemInDarkTheme())
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.gold else c.border, shape)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(p.bg).background(p.glowGold).padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(7.dp)).background(p.hero)) {
                Box(Modifier.padding(6.dp).size(12.dp).clip(CircleShape).background((p.onHero ?: p).gold))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.weight(1f).height(9.dp).clip(CircleShape).background(p.gold))
                Box(Modifier.weight(1f).height(9.dp).clip(CircleShape).background(p.outside))
            }
        }
        Text(
            t.styleName(style), color = c.ink, fontSize = 13.sp, maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun GoldChip(selected: Boolean, label: String, onClick: () -> Unit) {
    val c = Hadir.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            selectedContainerColor = c.gold, selectedLabelColor = c.onGold, labelColor = c.ink2,
        ),
    )
}

@Composable
private fun ReaderCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    val found by vm.discovered.collectAsStateWithLifecycle()
    var threshold by remember(s.readerThresholdDbm) { mutableFloatStateOf(s.readerThresholdDbm.toFloat()) }
    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle(t.detectAtReader, s.readerEnabled) { vm.setReaderEnabled(it) }
            if (!state.setup.nearbyDevices) {
                Text(t.allowNearbyFirst, fontSize = 12.sp, color = c.outsideText,
                    modifier = Modifier.padding(horizontal = 14.dp))
            }
            s.readers.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = c.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = c.ink, fontSize = 14.sp)
                        Text(r.address, color = c.muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { vm.removeReader(r.address) }) { Text(t.remove, color = c.insideText) }
                }
            }
            val list = found
            if (list == null) {
                OutlinedButton(
                    onClick = { vm.findReaders() },
                    shape = CircleShape,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth(),
                ) { Text(if (s.readers.isEmpty()) t.findReader else t.addReader, color = c.ink) }
                Text(
                    t.findHint,
                    fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 14.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.searching, color = c.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.stopFinding() }) { Text(t.stop, color = c.insideText) }
                }
                list.take(12).forEach { d ->
                    val likely = d.name.contains("stid", ignoreCase = true) || d.name.contains("arc", ignoreCase = true)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                d.name.ifBlank { t.unnamedDevice } + if (likely) "  · ${t.likelyStid}" else "",
                                color = if (likely) c.insideText else c.ink, fontSize = 14.sp,
                            )
                            Text("${d.address} · ${d.rssi} dBm (best ${d.bestRssi})", color = c.muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = { vm.addReader(d) }) { Text(t.thisOne, color = c.insideText) }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.countsFrom, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("${threshold.roundToInt()} dBm", style = NumberStyle, color = c.ink)
                }
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = -90f..-50f,
                    colors = goldSlider(),
                    onValueChangeFinished = { vm.setReaderThreshold(threshold.roundToInt()) },
                )
                Text(
                    t.thresholdNote,
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }
    }
}

@Composable
private fun PlacesCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val places = state.settings.places
    val busy by vm.capturing.collectAsStateWithLifecycle()
    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            listOf(
                Triple(SettingsRepository.Place.READER, t.placeReader, places.reader),
                Triple(SettingsRepository.Place.DESK, t.placeDesk, places.desk),
                Triple(SettingsRepository.Place.DOOR, t.placeDoor, places.door),
            ).forEach { (place, label, point) ->
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (point != null) Icons.Filled.CheckCircle else Icons.Filled.LocationOn, null,
                        tint = if (point != null) c.gold else c.muted, modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, color = c.ink, fontSize = 14.sp)
                        Text(
                            when {
                                busy == place -> t.measuring
                                point != null -> t.savedAccuracy(point.accuracyM.toInt())
                                else -> t.notSet
                            },
                            fontSize = 12.sp, color = c.muted,
                        )
                    }
                    TextButton(onClick = { vm.capturePlace(place) }, enabled = busy == null) { Text(t.imHere, color = c.insideText) }
                }
            }
            Text(
                when {
                    !places.canTellDirection -> t.placesNeed
                    else -> t.placesReady
                },
                fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun BackupCard(vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportSettings(it) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.restoreSettings(it) }
    }
    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t.backupText, fontSize = 12.sp, color = c.muted)
            ma.qallidi.hadir.ui.components.HButton(
                t.saveToFile, onClick = { exporter.launch("hadir-backup.json") }, kind = ma.qallidi.hadir.ui.components.ButtonKind.PRIMARY,
            )
            ma.qallidi.hadir.ui.components.HButton(
                t.restoreFromFile,
                onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                kind = ma.qallidi.hadir.ui.components.ButtonKind.OUTLINE,
            )
            Text(
                t.updatesNote,
                fontSize = 12.sp, color = c.muted,
            )
        }
    }
}

@Composable
private fun StidCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    val hm = remember { DateTimeFormatter.ofPattern("dd/MM HH:mm:ss").withZone(ZoneId.of("Africa/Casablanca")) }
    val recent = state.stidRecent

    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle(t.detectStid, s.stidEnabled) { vm.setStid(enabled = it) }
            Text(
                when {
                    !state.stidInstalled -> t.stidNotFound
                    !state.setup.stidScreen && s.readers.isEmpty() -> t.stidTurnOn
                    else -> t.stidOk
                },
                fontSize = 12.sp,
                color = if (state.stidInstalled && (state.setup.stidScreen || s.readers.isNotEmpty())) c.muted else c.outsideText,
                modifier = Modifier.padding(horizontal = 14.dp),
            )

            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.recentTitle, fontWeight = FontWeight.SemiBold, color = c.ink, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty()) TextButton(onClick = { vm.clearStidLog() }) { Text(t.clear, color = c.insideText) }
            }
            if (recent.isEmpty()) {
                Text(
                    t.recentNone,
                    fontSize = 12.sp,
                    color = c.muted,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                )
            } else {
                // Four rows visible; scroll inside the card for the rest.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = (ROW_HEIGHT * 4).dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    recent.forEach { e ->
                        Column(Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT.dp).padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(hm.format(e.notice.at), style = NumberStyle, fontSize = 12.sp, color = c.muted, modifier = Modifier.weight(1f))
                                Text(
                                    e.verdict.label(t),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (e.verdict.isBadge || e.verdict == StidVerdict.INFO || e.verdict == StidVerdict.AT_READER) c.insideText else c.outsideText,
                                )
                            }
                            Text(e.notice.title.ifBlank { "STid" }, fontSize = 13.sp, color = c.ink, maxLines = 1)
                            if (e.notice.text.isNotBlank()) Text(e.notice.text, fontSize = 12.sp, color = c.muted, maxLines = if (e.verdict == StidVerdict.NO_MATCH) 3 else 1)
                        }
                    }
                }
                if (recent.size > 4) {
                    Text(t.scrollMore(recent.size - 4), fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(start = 14.dp, bottom = 6.dp))
                }
            }
        }
    }
}

private const val ROW_HEIGHT = 70

private fun StidVerdict.label(t: ma.qallidi.hadir.i18n.Strings) = when (this) {
    StidVerdict.BADGE -> t.verdictBadge
    StidVerdict.FAILED -> t.verdictFailed
    StidVerdict.OTHER_APP -> t.verdictOther
    StidVerdict.ONGOING_IGNORED -> t.verdictIgnored
    StidVerdict.DUPLICATE -> t.verdictDuplicate
    StidVerdict.NO_MATCH -> t.verdictNoMatch
    StidVerdict.INFO -> t.verdictPosition
    StidVerdict.AT_READER -> t.verdictAtReader
}


@Composable
private fun WifiCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val t = Hadir.strings
    val s = state.settings
    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle(t.useWifi, s.wifiEnabled) { vm.setWifiEnabled(it) }
            s.officeSsids.sorted().forEach { ssid ->
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ssid, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (ssid == state.currentSsid) Text(t.connected + "  ", fontSize = 12.sp, color = c.insideText)
                    TextButton(onClick = { vm.removeWifi(ssid) }) { Text(t.remove, color = c.insideText) }
                }
            }
            val current = state.currentSsid
            OutlinedButton(
                onClick = { vm.addCurrentWifi() },
                enabled = current != null && current !in s.officeSsids,
                shape = CircleShape,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth(),
            ) {
                Text(
                    when {
                        current == null -> t.connectToAdd
                        current in s.officeSsids -> t.isOffice(current)
                        else -> t.addSsid(current)
                    },
                    color = c.ink,
                )
            }
            Text(
                t.wifiNote,
                fontSize = 12.sp,
                color = c.muted,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String, subtitle: String?) {
    Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Hadir.colors.ink)
        subtitle?.let { Text(it, fontSize = 12.sp, color = Hadir.colors.muted) }
    }
}

@Composable
private fun Step(title: String, text: String, done: Boolean, enabled: Boolean = true, optional: Boolean = false, onFix: () -> Unit) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (done) c.gold else c.track),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.CheckCircle, null, tint = c.onGold, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title + if (optional) " (${Hadir.strings.recommended})" else "", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text, color = c.muted, fontSize = 12.sp)
        }
        if (!done) {
            OutlinedButton(onClick = onFix, enabled = enabled, shape = CircleShape) { Text(Hadir.strings.allow, color = c.ink) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) {
    val c = Hadir.colors
    // Small round − / + buttons, so the label keeps most of the width (one line in FR on a 6.7" phone).
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        StepButton("−") { onStep(-1) }
        Text(value, style = NumberStyle, color = c.ink, modifier = Modifier.width(60.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton("+") { onStep(1) }
    }
}

@Composable
private fun StepButton(sign: String, onClick: () -> Unit) {
    val c = Hadir.colors
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(c.track).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(sign, fontSize = 18.sp, color = c.ink, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun goldSlider() = androidx.compose.material3.SliderDefaults.colors(
    thumbColor = Hadir.colors.gold,
    activeTrackColor = Hadir.colors.gold,
    inactiveTrackColor = Hadir.colors.track,
    activeTickColor = androidx.compose.ui.graphics.Color.Transparent,
    inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
)

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Hadir.colors.ink, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(
            checked = on, onCheckedChange = onChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Hadir.colors.gold, checkedThumbColor = Hadir.colors.onGold),
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .softShadow(RoundedCornerShape(Hadir.colors.cardRadius))
            .clip(RoundedCornerShape(Hadir.colors.cardRadius))
            .background(Hadir.colors.surface)
            .border(1.dp, Hadir.colors.line, RoundedCornerShape(Hadir.colors.cardRadius)),
    ) { content() }
}

private fun hm(minutes: Int) = "${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}"
