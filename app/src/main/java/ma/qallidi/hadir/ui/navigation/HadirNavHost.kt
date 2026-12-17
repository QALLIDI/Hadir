package ma.qallidi.hadir.ui.navigation

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.List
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
import ma.qallidi.hadir.ui.screens.history.HistoryRoute
import ma.qallidi.hadir.ui.screens.settings.BadgeRoute
import ma.qallidi.hadir.ui.screens.settings.PrivacyRoute
import ma.qallidi.hadir.ui.screens.settings.SettingsRoute
import ma.qallidi.hadir.ui.screens.today.TodayRoute
import ma.qallidi.hadir.domain.model.Weather
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.WeatherSky

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Filled.Home),
    Tab("calendar", "Calendar", Icons.Filled.DateRange),
    Tab("history", "History", Icons.Filled.List),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

@Composable
fun HadirNavHost(sky: Weather?, dark: Boolean, quickFix: Boolean, onQuickFixHandled: () -> Unit) {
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
        "badge", "privacy" -> "settings"
        else -> r
    }

    Box(Modifier.fillMaxSize().background(Hadir.colors.sky)) {
        if (sky != null) WeatherSky(sky, dark)
        Column(Modifier.fillMaxSize()) {
            NavHost(nav, startDestination = "today", modifier = Modifier.weight(1f)) {
                composable("today") {
                    TodayRoute(quickFix = quickFix, onQuickFixHandled = onQuickFixHandled, onOpenSettings = {
                        nav.navigate("settings") {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
                composable("calendar") { CalendarRoute() }
                composable("history") {
                    HistoryRoute(onExport = { nav.navigate("export") }, onCompare = { nav.navigate("compare") })
                }
                composable("export") { ExportRoute(onBack = { nav.popBackStack() }) }
                composable("compare") { CompareRoute(onBack = { nav.popBackStack() }) }
                composable("settings") {
                    SettingsRoute(onOpenBadge = { nav.navigate("badge") }, onOpenPrivacy = { nav.navigate("privacy") })
                }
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
            .clip(CircleShape)
            .background(c.navPill)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { t ->
            val on = t.route == current
            Row(
                Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (on) c.inside else Color.Transparent)
                    .clickable { onSelect(t.route) }
                    .semantics { contentDescription = t.label }
                    .padding(horizontal = if (on) (if (screen.compact) 14.dp else 18.dp) else (if (screen.compact) 10.dp else 14.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon, contentDescription = null, tint = if (on) Color.White else c.navInk, modifier = Modifier.size(20.dp))
                if (on) {
                    Spacer(Modifier.width(8.dp))
                    Text(t.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
