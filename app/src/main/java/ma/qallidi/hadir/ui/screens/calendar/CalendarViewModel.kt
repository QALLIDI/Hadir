package ma.qallidi.hadir.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ma.qallidi.hadir.data.prefs.AppSettings
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.GameRepository
import ma.qallidi.hadir.domain.game.GameState
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.PeriodTotals
import ma.qallidi.hadir.domain.model.RamadanPeriod
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class CalendarUiState(
    val month: YearMonth,
    val today: LocalDate,
    /** Every day of the month: past days have a record, future days only a plan. */
    val plans: List<DayPlan>,
    val records: Map<LocalDate, DayRecord>,
    val totals: PeriodTotals,
    val ramadan: RamadanPeriod?,
    val settings: AppSettings,
    val game: GameState = GameState.EMPTY,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val calendar: CalendarRepository,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
    private val game: GameRepository,
    clock: Clock,
    zone: ZoneId,
) : ViewModel() {

    private val today = LocalDate.now(clock.withZone(zone))
    private val month = MutableStateFlow(YearMonth.from(today))

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<CalendarUiState> = month.flatMapLatest { m ->
        combine(calendar.context, history.observe(m.atDay(1), m.atEndOfMonth()), settings.settings, game.state) { ctx, records, s, g ->
            CalendarUiState(
                month = m,
                today = today,
                plans = (1..m.lengthOfMonth()).map { ctx.plan(m.atDay(it)) },
                records = records.associateBy { it.date },
                totals = DayPlanner.totals(records),
                ramadan = ctx.ramadan(m.year),
                settings = s,
                game = g,
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CalendarUiState(YearMonth.from(today), today, emptyList(), emptyMap(), DayPlanner.totals(emptyList()), null, AppSettings()),
    )

    fun move(step: Long) {
        month.value = month.value.plusMonths(step)
    }

    fun setDayType(day: LocalDate, type: DayType?) = viewModelScope.launch { calendar.setDayType(day, type) }

    fun toggleWorkDay(d: DayOfWeek) = viewModelScope.launch {
        val cur = settings.current().workDays
        settings.setSchedule(workDays = if (d in cur) cur - d else cur + d)
    }

    fun setRamadanEnabled(on: Boolean) = viewModelScope.launch { settings.setSchedule(ramadanEnabled = on) }

    fun setHijriOffset(offset: Int) = viewModelScope.launch { settings.setSchedule(hijriOffset = offset) }

    /** Any change to the dates or target saves the period, which also marks it as the user's own. */
    fun updateRamadan(p: RamadanPeriod, startShift: Long = 0, endShift: Long = 0, targetStep: Int = 0, confirm: Boolean = p.confirmed) =
        viewModelScope.launch {
            val target = (p.targetMinutes + targetStep).coerceIn(180, 480)
            if (targetStep != 0) settings.setSchedule(ramadanTargetMinutes = target)
            calendar.saveRamadan(
                p.copy(
                    start = p.start.plusDays(startShift),
                    end = p.end.plusDays(endShift),
                    targetMinutes = target,
                    confirmed = confirm,
                ),
            )
        }
}
