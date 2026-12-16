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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import ma.qallidi.hadir.data.prefs.ThemeMode
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.asImageBitmap
import ma.qallidi.hadir.domain.engine.StidVerdict
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { }
    }
    SettingsScreen(state, vm)
}

@Composable
private fun SettingsScreen(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val context = LocalContext.current
    val st = state.setup
    val s = state.settings

    // The result is re-read in onResume, so the callbacks only need to trigger a refresh.
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.onResume() }
    val singleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onResume() }
    val pkg = Uri.parse("package:${context.packageName}")

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge, color = c.ink)

        state.message?.let { msg ->
            Card {
                Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, null, tint = c.insideText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(msg, color = c.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearMessage) { Text("OK") }
                }
            }
        }

        // 0. Profile and appearance
        Section("Appearance", null)
        AppearanceCard(state, vm)

        // 1. Setup checklist
        Section("Setup", if (st.ready && s.workplace != null) "Detection is ready" else "Finish these so Hadir works in the background")
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Step(
                    "Precise location", "Needed to know when you reach the office", st.fineLocation,
                ) {
                    locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Step(
                        "Location all the time",
                        if (st.fineLocation) "Choose “Allow all the time” so detection works with the app closed" else "Do step 1 first",
                        st.backgroundLocation,
                        enabled = st.fineLocation,
                    ) { singleLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Step("Notifications", "Timer, entries and alerts", st.notifications) {
                        singleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Step("Alerts on time", "Otherwise Android may delay alerts by a few minutes", st.exactAlarms, optional = true) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
                    }
                }
                Step(
                    "See STid badges",
                    "Settings opens: Installed apps › Hadir · STid badge › On. If Android says \u201CRestricted setting\u201D: App info › ⋮ › Allow restricted settings.",
                    st.stidScreen,
                ) { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Step("Nearby devices", "Lets Hadir notice the office STid reader when you badge", st.nearbyDevices) {
                        singleLauncher.launch(Manifest.permission.BLUETOOTH_SCAN)
                    }
                }
                Step("Read STid notifications", "So Hadir sees when you badge. If Android says \u201CRestricted setting\u201D: App info › ⋮ › Allow restricted settings, then try again.", st.notificationAccess, optional = true) {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                Step("No battery limits", "Stops Android from pausing detection", st.batteryUnrestricted, optional = true) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
                }
            }
        }

        // 2. Workplace
        Section("Workplace", "Stand at the office entrance and use your current location")
        WorkplaceCard(state, vm)

        // 3. Badge and Wi-Fi
        Section("Badge", "Each \u201CSuccessful identification\u201D in STid counts as a badge. The reader below is an optional backup.")
        ReaderCard(state, vm)
        Section("STid notifications", "Backup, for STid versions that show a notification")
        StidCard(state, vm)
        Section("Office Wi-Fi", "Connecting to it confirms you're inside")
        WifiCard(state, vm)

        // 4. Rules
        Section("Work rules", "Used for remaining time and alerts")
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Stepper("Daily target", hm(s.targetMinutes)) { d -> vm.setRule(target = s.targetMinutes + d * 15) }
                Stepper("Lunch limit", "${s.lunchLimitMinutes} min") { d -> vm.setRule(lunch = s.lunchLimitMinutes + d * 5) }
                Stepper("Warn before lunch ends", "${s.lunchWarningMinutes} min") { d -> vm.setRule(warning = s.lunchWarningMinutes + d * 5) }
                Stepper("Missed badge after", "${s.missedBadgeMinutes} min") { d -> vm.setRule(missed = s.missedBadgeMinutes + d) }
            }
        }

        // 5. Alerts
        Section("Alerts", null)
        Card {
            Column(Modifier.padding(vertical = 6.dp)) {
                Toggle("Entered / left the office", s.alertMove) { vm.setAlert(AlertToggle.MOVE, it) }
                Toggle("Lunch warning and limit", s.alertLunch) { vm.setAlert(AlertToggle.LUNCH, it) }
                Toggle("Daily target reached", s.alertTarget) { vm.setAlert(AlertToggle.TARGET, it) }
                Toggle("Missed badge", s.alertMissedBadge) { vm.setAlert(AlertToggle.MISSED_BADGE, it) }
            }
        }

        Text(
            "Your location stays on this phone. Hadir never uploads it.",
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
    val wp = state.settings.workplace
    var radius by remember(wp?.radiusM) { mutableFloatStateOf((wp?.radiusM ?: 150).toFloat()) }
    var pasted by remember { mutableStateOf("") }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (wp != null) c.inside else c.track),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.LocationOn, null, tint = if (wp != null) androidx.compose.ui.graphics.Color.White else c.muted) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (wp != null) "Office zone set" else "No office set yet", fontWeight = FontWeight.SemiBold, color = c.ink)
                    Text(
                        when {
                            wp == null -> "Detection starts once this is set"
                            state.fenceActive == true -> "Detection active · ${String.format(Locale.US, "%.5f, %.5f", wp.lat, wp.lng)}"
                            state.fenceActive == false -> "Couldn't start detection. Check Google Play services and location."
                            else -> "Waiting for location permission"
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
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.buttonInk),
            ) { Text(if (state.busy) "Getting your location…" else "Use my current location", fontWeight = FontWeight.SemiBold) }

            OutlinedTextField(
                value = pasted,
                onValueChange = { pasted = it },
                label = { Text("Or paste coordinates / Maps link") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    TextButton(onClick = { vm.setFromText(pasted); pasted = "" }, enabled = pasted.isNotBlank()) { Text("Set") }
                },
            )

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Zone radius", color = c.ink, modifier = Modifier.weight(1f))
                    Text("${radius.roundToInt()} m", style = NumberStyle, color = c.ink)
                }
                Slider(
                    value = radius,
                    onValueChange = { radius = (it / 25f).roundToInt() * 25f },
                    valueRange = 100f..300f,
                    steps = 7,
                    enabled = wp != null,
                    onValueChangeFinished = { vm.setRadius(radius.roundToInt()) },
                )
                Text("150 m suits most buildings. Go bigger if exits are missed, smaller if the café next door counts as inside.", fontSize = 12.sp, color = c.muted)
            }
        }
    }
}

@Composable
private fun AppearanceCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val s = state.settings
    val photo by vm.photo.collectAsStateWithLifecycle()
    val weather by vm.weatherNow.collectAsStateWithLifecycle(initialValue = null)
    var name by remember(s.exportName) { mutableStateOf(s.exportName) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.setPhoto(it) } }

    Card {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(c.track),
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
                    Text("Profile photo", color = c.ink, fontWeight = FontWeight.Medium)
                    Text("Stays on this phone", fontSize = 12.sp, color = c.muted)
                    Row {
                        TextButton(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                        ) { Text(if (photo == null) "Choose" else "Change") }
                        if (photo != null) {
                            Spacer(Modifier.width(16.dp))
                            TextButton(
                                onClick = { vm.clearPhoto() },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                            ) { Text("Remove", color = c.muted) }
                        }
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Your name (initials and reports)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                trailingIcon = { TextButton(onClick = { vm.setExportName(name) }, enabled = name != s.exportName) { Text("Save") } },
            )
            Text("Theme", color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = s.theme == m,
                        onClick = { vm.setTheme(m) },
                        label = { Text(when (m) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" }) },
                    )
                }
            }
            Toggle("Live weather sky", s.weatherSky) { vm.setWeatherSky(it) }
            Text(
                when {
                    !s.weatherSky -> "Plain background."
                    s.workplace == null -> "Set your office below to get its weather."
                    weather != null -> "Now at the office: ${weather?.weather?.name?.lowercase()}" +
                        (weather?.temperatureC?.let { ", $it°" } ?: "") + ". From Open-Meteo, location rounded to ~1 km."
                    else -> "Weather from Open-Meteo, location rounded to ~1 km."
                },
                fontSize = 12.sp, color = c.muted,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun ReaderCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val s = state.settings
    val found by vm.discovered.collectAsStateWithLifecycle()
    var threshold by remember(s.readerThresholdDbm) { mutableFloatStateOf(s.readerThresholdDbm.toFloat()) }
    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle("Detect badges at the reader", s.readerEnabled) { vm.setReaderEnabled(it) }
            if (!state.setup.nearbyDevices) {
                Text("Allow \u201CNearby devices\u201D in Setup first.", fontSize = 12.sp, color = c.outsideText,
                    modifier = Modifier.padding(horizontal = 14.dp))
            }
            s.readers.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = c.inside, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = c.ink, fontSize = 14.sp)
                        Text(r.address, color = c.muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { vm.removeReader(r.address) }) { Text("Remove") }
                }
            }
            val list = found
            if (list == null) {
                OutlinedButton(
                    onClick = { vm.findReaders() },
                    shape = CircleShape,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth(),
                ) { Text(if (s.readers.isEmpty()) "Find my reader" else "Add another reader", color = c.ink) }
                Text(
                    "Stand right in front of the STid reader at the entrance, tap Find, then pick the device with the strongest signal.",
                    fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(horizontal = 14.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Searching… strongest first", color = c.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.stopFinding() }) { Text("Stop") }
                }
                list.take(12).forEach { d ->
                    val likely = d.name.contains("stid", ignoreCase = true) || d.name.contains("arc", ignoreCase = true)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                d.name.ifBlank { "Unnamed device" } + if (likely) "  · likely STid" else "",
                                color = if (likely) c.insideText else c.ink, fontSize = 14.sp,
                            )
                            Text("${d.address} · ${d.rssi} dBm (best ${d.bestRssi})", color = c.muted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { vm.addReader(d) }) { Text("This one") }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Counts as a badge from", color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("${threshold.roundToInt()} dBm", style = NumberStyle, color = c.ink)
                }
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = -90f..-50f,
                    steps = 7,
                    onValueChangeFinished = { vm.setReaderThreshold(threshold.roundToInt()) },
                )
                Text(
                    "Closer to −50: only right at the reader. Closer to −90: from further away. If badges are missed, move it left; if walking past counts, move it right.",
                    fontSize = 12.sp, color = c.muted,
                )
            }
        }
    }
}

@Composable
private fun StidCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val s = state.settings
    var success by remember(s.stidSuccessKeywords) { mutableStateOf(s.stidSuccessKeywords) }
    var failure by remember(s.stidFailureKeywords) { mutableStateOf(s.stidFailureKeywords) }
    var pkg by remember(s.stidPackage) { mutableStateOf(s.stidPackage) }
    val hm = remember { DateTimeFormatter.ofPattern("dd/MM HH:mm:ss").withZone(ZoneId.of("Africa/Casablanca")) }

    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle("Detect STid badges", s.stidEnabled) { vm.setStid(enabled = it) }
            Text(
                when {
                    !state.setup.notificationAccess -> "Turn on \u201CRead STid notifications\u201D in Setup above."
                    !state.stidInstalled -> "STid app not found with this package name."
                    else -> "Listening to STid Mobile ID."
                },
                fontSize = 12.sp,
                color = if (state.setup.notificationAccess && state.stidInstalled) c.muted else c.outsideText,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            Toggle("Only count notifications with these words", s.stidKeywordMode) { vm.setStid(keywordMode = it) }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.stidKeywordMode) {
                    KeywordField("Badge words (comma separated)", success, { success = it }) { vm.setStid(success = success) }
                }
                KeywordField("Failure words (never a badge)", failure, { failure = it }) { vm.setStid(failure = failure) }
                KeywordField("STid package", pkg, { pkg = it }) { vm.setStid(packageName = pkg) }
            }
            Toggle("Ignore permanent STid notifications", s.stidIgnoreOngoing) { vm.setStid(ignoreOngoing = it) }

            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent badge detections", fontWeight = FontWeight.SemiBold, color = c.ink, modifier = Modifier.weight(1f))
                if (state.stidRecent.isNotEmpty()) TextButton(onClick = { vm.clearStidLog() }) { Text("Clear") }
            }
            if (state.stidRecent.isEmpty()) {
                Text(
                    "None yet. Badge once, then come back here to see what Hadir detected.",
                    fontSize = 12.sp,
                    color = c.muted,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                )
            }
            state.stidRecent.forEach { e ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(hm.format(e.notice.at), style = NumberStyle, fontSize = 12.sp, color = c.muted, modifier = Modifier.weight(1f))
                        Text(
                            e.verdict.label() + if (e.notice.ongoing) " · permanent" else "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (e.verdict.isBadge) c.insideText else c.outsideText,
                        )
                    }
                    Text(e.notice.title.ifBlank { "(no title)" }, fontSize = 13.sp, color = c.ink)
                    if (e.notice.text.isNotBlank()) Text(e.notice.text, fontSize = 12.sp, color = c.muted)
                }
            }
        }
    }
}

private fun StidVerdict.label() = when (this) {
    StidVerdict.BADGE -> "Badge"
    StidVerdict.FAILED -> "Failed badge"
    StidVerdict.OTHER_APP -> "Other app"
    StidVerdict.ONGOING_IGNORED -> "Ignored"
    StidVerdict.DUPLICATE -> "Duplicate"
    StidVerdict.NO_MATCH -> "No badge word"
}

@Composable
private fun KeywordField(label: String, value: String, onChange: (String) -> Unit, onSave: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = { TextButton(onClick = onSave) { Text("Save") } },
    )
}

@Composable
private fun WifiCard(state: SettingsUiState, vm: SettingsViewModel) {
    val c = Hadir.colors
    val s = state.settings
    Card {
        Column(Modifier.padding(vertical = 6.dp)) {
            Toggle("Use office Wi-Fi", s.wifiEnabled) { vm.setWifiEnabled(it) }
            s.officeSsids.sorted().forEach { ssid ->
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ssid, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (ssid == state.currentSsid) Text("connected  ", fontSize = 12.sp, color = c.insideText)
                    TextButton(onClick = { vm.removeWifi(ssid) }) { Text("Remove") }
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
                        current == null -> "Connect to the office Wi-Fi to add it"
                        current in s.officeSsids -> "\u201C$current\u201D is an office network"
                        else -> "Add \u201C$current\u201D"
                    },
                    color = c.ink,
                )
            }
            Text(
                "Leaving Wi-Fi is kept as evidence only: phones drop Wi-Fi inside buildings, so GPS and your badge decide exits.",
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
            Modifier.size(26.dp).clip(CircleShape).background(if (done) c.inside else c.track),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.CheckCircle, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title + if (optional) " (recommended)" else "", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text, color = c.muted, fontSize = 12.sp)
        }
        if (!done) {
            OutlinedButton(onClick = onFix, enabled = enabled, shape = CircleShape) { Text("Allow", color = c.ink) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = { onStep(-1) }) { Text("−", fontSize = 20.sp, color = c.ink) }
        Text(value, style = NumberStyle, color = c.ink, modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        TextButton(onClick = { onStep(1) }) { Text("+", fontSize = 20.sp, color = c.ink) }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Hadir.colors.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Hadir.colors.surface)
            .border(1.dp, Hadir.colors.line, RoundedCornerShape(22.dp)),
    ) { content() }
}

private fun hm(minutes: Int) = "${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}"
