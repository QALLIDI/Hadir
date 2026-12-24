package ma.qallidi.hadir.ui.screens.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ma.qallidi.hadir.domain.health.DetectionHealth
import ma.qallidi.hadir.domain.health.DetectionHealth.Issue
import ma.qallidi.hadir.domain.health.DetectionHealth.Level
import ma.qallidi.hadir.signals.DetectionHealthRepository
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.theme.Hadir
import javax.inject.Inject

@HiltViewModel
class HealthViewModel @Inject constructor(
    private val repo: DetectionHealthRepository,
) : ViewModel() {
    private val _findings = MutableStateFlow<List<DetectionHealth.Finding>>(emptyList())
    val findings: StateFlow<List<DetectionHealth.Finding>> = _findings.asStateFlow()

    fun refresh() {
        viewModelScope.launch { _findings.value = repo.findings() }
    }
}

/** Opens the right system screen to fix each issue; in-app issues go back to Settings. */
private fun fixIssue(context: Context, issue: Issue, onOpenSettings: () -> Unit) {
    val appUri = Uri.fromParts("package", context.packageName, null)
    val intent: Intent? = when (issue) {
        Issue.BATTERY_RESTRICTED ->
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri)
        Issue.STID_OFF, Issue.STID_STUCK -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        Issue.BLUETOOTH_DISABLED -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        Issue.NOTIFICATIONS_OFF -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        Issue.EXACT_ALARMS_OFF ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri)
            else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
        Issue.BACKGROUND_LOCATION_OFF, Issue.BLUETOOTH_OFF ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
        Issue.NO_WORKPLACE, Issue.NO_READER, Issue.STALE -> null
    }
    if (intent == null) {
        onOpenSettings()
    } else {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}

@Composable
fun HealthRoute(onBack: () -> Unit, onOpenSettings: () -> Unit, vm: HealthViewModel = hiltViewModel()) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    HealthScreen(findings, onBack = onBack, onRecheck = vm::refresh, onOpenSettings = onOpenSettings)
}

@Composable
fun HealthScreen(
    findings: List<DetectionHealth.Finding>,
    onBack: () -> Unit,
    onRecheck: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = Hadir.colors
    val t = Hadir.strings
    val context = LocalContext.current

    HadirScreen(title = t.healthTitle, subtitle = t.healthSubtitle, onBack = onBack) {
        if (findings.isEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.CheckCircle, null, tint = c.gold, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(t.healthReady, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            findings.forEach { f ->
                val (title, desc) = t.hIssue(f.issue)
                val critical = f.level == Level.CRITICAL
                val accent = if (critical) c.outsideText else c.gold
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (critical) Icons.Filled.Warning else Icons.Filled.Info,
                            null, tint = accent, modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(title, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(desc, color = c.muted, fontSize = 13.sp)
                    Spacer(Modifier.size(12.dp))
                    HButton(t.hFix, { fixIssue(context, f.issue, onOpenSettings) }, Modifier.fillMaxWidth(), kind = if (critical) ButtonKind.GOLD else ButtonKind.OUTLINE)
                }
            }
        }
        Spacer(Modifier.size(4.dp))
        HButton(t.hRecheck, onRecheck, Modifier.fillMaxWidth(), kind = ButtonKind.OUTLINE)
    }
}

/** A compact banner for the Today screen; renders nothing when detection is healthy. */
@Composable
fun DetectionHealthBanner(onOpen: () -> Unit, vm: HealthViewModel = hiltViewModel()) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val level = DetectionHealth.overall(findings)
    if (level == Level.OK) return
    val c = Hadir.colors
    val t = Hadir.strings
    val critical = level == Level.CRITICAL
    val accent = if (critical) c.outsideText else c.gold
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card).clickable { onOpen() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (critical) Icons.Filled.Warning else Icons.Filled.Info, null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t.healthBanner, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(t.hIssue(findings.first().issue).first, color = c.muted, fontSize = 12.sp)
        }
        Text(t.hFix, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
