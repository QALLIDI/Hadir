package ma.qallidi.hadir.ui.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.GameRepository
import ma.qallidi.hadir.domain.game.GameState
import ma.qallidi.hadir.domain.game.Trophy
import ma.qallidi.hadir.ui.components.Bar
import ma.qallidi.hadir.ui.components.HadirScreen
import ma.qallidi.hadir.ui.components.Pill
import ma.qallidi.hadir.ui.components.SectionLabel
import ma.qallidi.hadir.ui.components.V2Card
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.OnHero
import ma.qallidi.hadir.ui.theme.NumberStyle
import javax.inject.Inject

data class ProgressUiState(val game: GameState = GameState.EMPTY, val enabled: Boolean = true)

@HiltViewModel
class ProgressViewModel @Inject constructor(game: GameRepository, settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<ProgressUiState> = combine(game.state, settings.settings) { g, s -> ProgressUiState(g, s.gameEnabled) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())
}

@Composable
fun ProgressRoute(vm: ProgressViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ProgressScreen(state)
}

@Composable
private fun ProgressScreen(state: ProgressUiState) {
    val c = Hadir.colors
    val t = Hadir.strings
    val g = state.game
    HadirScreen(t.progressTitle) {
        if (!state.enabled) {
            V2Card { Text(t.gameOff, color = c.ink2, fontSize = 14.sp, modifier = Modifier.padding(16.dp)) }
            return@HadirScreen
        }
        g.today?.let { Pill(t.xpToday(it.xp), c.gold, c.goldTint) }

        // Level card
        val level = g.level
        OnHero {
            val c = Hadir.colors
            V2Card(brush = c.hero) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(c.gold), contentAlignment = Alignment.Center) {
                            Text("${level.number}", style = NumberStyle, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onGold)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(t.levelN(level.number), color = c.insideText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(t.rank(level.number), color = c.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Bar(if (level.toNext == 0) 0f else (g.totalXp - level.startXp).toFloat() / level.toNext)
                    Row {
                        Text(t.xpOf(g.totalXp, level.nextXp), color = c.ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(t.xpToNext(level.nextXp - g.totalXp, level.number + 1), color = c.muted, fontSize = 12.sp)
                    }
                }
            }
        }

        // Streaks
        SectionLabel(t.streaksTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StreakTile(g.streaks.onTime, t.streakOnTime, c.gold, Modifier.weight(1f), c.tile(0))
            StreakTile(g.streaks.everyBadge, t.streakBadge, c.insideText, Modifier.weight(1f), c.tile(1))
        }

        // Trophies, three per row
        val trophies = g.trophies
        SectionLabel(t.trophiesTitle, t.trophiesCount(trophies.count { it.unlocked }, trophies.size))
        trophies.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { TrophyTile(it, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(t.fairPlay, color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StreakTile(n: Int, label: String, color: Color, modifier: Modifier, brush: androidx.compose.ui.graphics.Brush?) {
    val c = Hadir.colors
    val t = Hadir.strings
    V2Card(modifier, brush) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$n", style = NumberStyle, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = color)
                Spacer(Modifier.width(4.dp))
                Text(t.daysUnit(n), fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            Text(label, fontSize = 12.sp, color = c.ink2, maxLines = 2)
        }
    }
}

@Composable
private fun TrophyTile(tr: Trophy, modifier: Modifier) {
    val c = Hadir.colors
    val t = Hadir.strings
    V2Card(modifier.alpha(if (tr.unlocked) 1f else 0.62f), if (tr.unlocked) c.tile(tr.kind.ordinal) else null) {
        Column(Modifier.padding(10.dp).heightIn(min = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(if (tr.unlocked) c.gold else c.track),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (tr.unlocked) Icons.Filled.Star else Icons.Filled.Lock, null,
                    tint = if (tr.unlocked) c.onGold else c.muted, modifier = Modifier.size(16.dp),
                )
            }
            Text(t.trophyName(tr.kind), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 2)
            Text(
                if (tr.unlocked || tr.goal <= 1) t.trophyRule(tr.kind) else t.progressOf(tr.progress, tr.goal),
                fontSize = 12.sp, color = c.muted, maxLines = 3,
            )
        }
    }
}
