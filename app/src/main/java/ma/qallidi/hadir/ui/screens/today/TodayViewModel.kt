package ma.qallidi.hadir.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.signals.SignalRecorder
import ma.qallidi.hadir.domain.engine.DayCalculator
import ma.qallidi.hadir.domain.engine.FusionEngine
import ma.qallidi.hadir.domain.model.DaySummary
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class TodayUiState(
    val now: Instant,
    val zone: ZoneId,
    val rules: WorkRules,
    val events: List<PresenceEvent>,
    val summary: DaySummary,
    val missedBadge: PresenceEvent?,
    val hasWorkplace: Boolean = true,
    /** "Ramadan · 6h target", "Holiday · Throne Day"… null on a normal work day. */
    val dayLabel: String? = null,
)

sealed interface TodayEvent {
    /** Debug-only buttons until real detection lands (M2 geofence, M3 STid + Wi-Fi). */
    data class TestSignal(val source: SignalSource, val kind: SignalKind) : TodayEvent
    data class AddManual(val direction: Direction, val at: Instant, val reason: String, val note: String?) : TodayEvent
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repo: PresenceRepository,
    private val settings: SettingsRepository,
    private val recorder: SignalRecorder,
    private val calendar: CalendarRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(clock.instant())
            delay(1_000)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayEvents = ticker
        .map { repo.dayOf(it) }
        .distinctUntilChanged()
        .flatMapLatest { repo.observeDay(it) }

    val state: StateFlow<TodayUiState> = combine(ticker, dayEvents, settings.settings, calendar.context) { now, events, appSettings, ctx ->
        val plan = ctx.plan(repo.dayOf(now))
        val rules = DayPlanner.rulesFor(plan, appSettings.rules())
        TodayUiState(
            now = now,
            zone = zone,
            rules = rules,
            events = events,
            summary = DayCalculator.summarize(events, now, zone, rules),
            missedBadge = events.lastOrNull()?.takeIf { FusionEngine.missedBadgeDue(it, now, rules) },
            hasWorkplace = appSettings.workplace != null,
            dayLabel = when {
                plan.type == DayType.HOLIDAY -> "Holiday" + (plan.holidayName?.let { " · $it" } ?: "")
                plan.type == DayType.OFF -> "Day off"
                plan.type == DayType.LEAVE -> "Leave"
                plan.type == DayType.SICK -> "Sick leave"
                plan.type == DayType.REMOTE -> "Remote day"
                plan.ramadan -> "Ramadan · ${plan.targetMinutes / 60}h${(plan.targetMinutes % 60).toString().padStart(2, '0')} target"
                else -> null
            },
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        clock.instant().let { now ->
            val rules = WorkRules()
            TodayUiState(now, zone, rules, emptyList(), DayCalculator.summarize(emptyList(), now, zone, rules), null)
        },
    )

    fun onEvent(event: TodayEvent) {
        viewModelScope.launch {
            when (event) {
                is TodayEvent.TestSignal -> recorder.record(Signal(event.source, event.kind, clock.instant()))
                is TodayEvent.AddManual -> recorder.addManual(event.direction, event.at, event.reason, event.note)
            }
        }
    }
}
