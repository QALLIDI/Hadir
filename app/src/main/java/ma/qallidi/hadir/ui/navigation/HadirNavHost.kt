package ma.qallidi.hadir.ui.navigation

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ma.qallidi.hadir.ui.screens.calendar.CalendarRoute
import ma.qallidi.hadir.ui.screens.compare.CompareRoute
import ma.qallidi.hadir.ui.screens.export.ExportRoute
import ma.qallidi.hadir.ui.screens.health.HealthRoute
import ma.qallidi.hadir.ui.screens.history.HistoryRoute
import ma.qallidi.hadir.ui.screens.settings.BadgeRoute
import ma.qallidi.hadir.ui.screens.settings.PrivacyRoute
import ma.qallidi.hadir.ui.screens.settings.SettingsRoute
import ma.qallidi.hadir.ui.screens.today.TodayRoute
import ma.qallidi.hadir.ui.screens.progress.ProgressRoute
import ma.qallidi.hadir.ui.components.softShadow
import ma.qallidi.hadir.ui.theme.Hadir

private data class Tab(val route: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", Icons.Filled.Home),
    Tab("calendar", Icons.Filled.DateRange),
    Tab("history", Icons.AutoMirrored.Filled.List),
    Tab("progress", Icons.Filled.Star),
    Tab("settings", Icons.Filled.Settings),
)

@Composable
private fun tabLabel(route: String): String {
    val t = Hadir.strings
    return when (route) {
        "today" -> t.navToday
        "calendar" -> t.navCalendar
        "history" -> t.navHistory
        "progress" -> t.navProgress
        else -> t.navSettings
    }
}

@Composable
fun HadirNavHost(quickFix: Boolean, onQuickFixHandled: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    androidx.compose.runtime.LaunchedEffect(quickFix) {
        if (quickFix && nav.currentDestination?.route != "today") {
            runCatching {
                nav.navigate("today") {
                    popUpTo(nav.graph.findStartDestination().id)
                    launchSingleTop = true
                }
            }
        }
    }
    val current = when (val r = entry?.destination?.route ?: "today") {
        "export", "compare" -> "history"
        "badge", "privacy", "health" -> "settings"
        else -> r
    }

    val c = Hadir.colors
    Box(Modifier.fillMaxSize().background(c.bg).background(c.glowGold).background(c.glowCoral)) {
        Column(Modifier.fillMaxSize()) {
            NavHost(nav, startDestination = "today", modifier = Modifier.weight(1f)) {
                composable("today") {
                    val goTab: (String) -> Unit = { route ->
                        nav.navigate(route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                    TodayRoute(
                        quickFix = quickFix,
                        onQuickFixHandled = onQuickFixHandled,
                        onOpenSettings = { goTab("settings") },
                        onOpenProgress = { goTab("progress") },
                        onOpenHealth = { nav.navigate("health") },
                    )
                }
                composable("calendar") { CalendarRoute() }
                composable("progress") { ProgressRoute() }
                composable("history") {
                    HistoryRoute(onExport = { nav.navigate("export") }, onCompare = { nav.navigate("compare") })
                }
                composable("export") { ExportRoute(onBack = { nav.popBackStack() }) }
                composable("compare") { CompareRoute(onBack = { nav.popBackStack() }) }
                composable("settings") {
                    SettingsRoute(onOpenBadge = { nav.navigate("badge") }, onOpenPrivacy = { nav.navigate("privacy") }, onOpenHealth = { nav.navigate("health") })
                }
                composable("health") { HealthRoute(onBack = { nav.popBackStack() }, onOpenSettings = { nav.navigate("settings") }) }
                composable("badge") { BadgeRoute(onBack = { nav.popBackStack() }) }
                composable("privacy") { PrivacyRoute(onBack = { nav.popBackStack() }) }
            }
            PillNav(current) { route ->
                nav.navigate(route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
}

@Composable
private fun PillNav(current: String, onSelect: (String) -> Unit) {
    val c = Hadir.colors
    val screen = ma.qallidi.hadir.ui.components.rememberScreenSpec()
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(start = screen.gutter, end = screen.gutter, top = 6.dp, bottom = if (screen.compact) 10.dp else 14.dp)
            .fillMaxWidth()
            .softShadow(CircleShape)
            .clip(CircleShape)
            .background(c.navPill)
            .border(1.dp, c.line, CircleShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { t ->
            val on = t.route == current
            val label = tabLabel(t.route)
            Row(
                Modifier
                    .height(48.dp)
                    .then(if (on) Modifier else Modifier.width(if (screen.compact) 42.dp else 46.dp))
                    .clip(CircleShape)
                    .background(if (on) c.navOn else Color.Transparent)
                    .clickable { onSelect(t.route) }
                    .semantics { contentDescription = label }
                    .padding(horizontal = if (on) (if (screen.compact) 12.dp else 14.dp) else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(t.icon, contentDescription = null, tint = if (on) c.navOnInk else c.navInk, modifier = Modifier.size(20.dp))
                if (on) {
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = c.navOnInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
