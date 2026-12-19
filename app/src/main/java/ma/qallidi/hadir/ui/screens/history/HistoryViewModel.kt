package ma.qallidi.hadir.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.GameRepository
import ma.qallidi.hadir.domain.game.GameState
import kotlinx.coroutines.flow.stateIn
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.PeriodTotals
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class HistoryMode { WEEK, MONTH }

data class HistoryUiState(
    val mode: HistoryMode,
    val from: LocalDate,
    val to: LocalDate,
    val today: LocalDate,
    val days: List<DayRecord>,
    val totals: PeriodTotals,
    val game: GameState = GameState.EMPTY,
    val gameOn: Boolean = true,
)

private data class Period(val mode: HistoryMode, val anchor: LocalDate) {
    val from: LocalDate
        get() = if (mode == HistoryMode.WEEK) anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else anchor.withDayOfMonth(1)
    val to: LocalDate
        get() = if (mode == HistoryMode.WEEK) from.plusDays(6) else anchor.with(TemporalAdjusters.lastDayOfMonth())
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val history: HistoryRepository,
    game: GameRepository,
    settings: SettingsRepository,
    clock: Clock,
    zone: ZoneId,
) : ViewModel() {

    private val today = LocalDate.now(clock.withZone(zone))
    private val period = MutableStateFlow(Period(HistoryMode.WEEK, today))

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HistoryUiState> = period.flatMapLatest { p ->
        combine(history.observe(p.from, p.to), game.state, settings.settings) { days, g, s ->
            HistoryUiState(p.mode, p.from, p.to, today, days, DayPlanner.totals(days), g, s.gameEnabled)
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        Period(HistoryMode.WEEK, today).let { HistoryUiState(it.mode, it.from, it.to, today, emptyList(), DayPlanner.totals(emptyList())) },
    )

    fun setMode(mode: HistoryMode) {
        period.value = period.value.copy(mode = mode)
    }

    fun move(step: Int) {
        val p = period.value
        val next = if (p.mode == HistoryMode.WEEK) p.anchor.plusWeeks(step.toLong()) else p.anchor.plusMonths(step.toLong())
        if (!next.isAfter(today.with(TemporalAdjusters.lastDayOfMonth()))) period.value = p.copy(anchor = next)
    }
}
