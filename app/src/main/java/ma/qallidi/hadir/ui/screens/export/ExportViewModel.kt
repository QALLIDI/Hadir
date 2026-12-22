package ma.qallidi.hadir.ui.screens.export

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.data.repository.HrRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.engine.HrMatcher
import ma.qallidi.hadir.domain.model.PeriodTotals
import ma.qallidi.hadir.evidence.ExportRequest
import ma.qallidi.hadir.evidence.ReportExporter
import ma.qallidi.hadir.i18n.strings
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class ExportPeriod(val label: String) {
    THIS_WEEK("This week"), LAST_WEEK("Last week"), THIS_MONTH("This month"), LAST_MONTH("Last month"), LAST_3_MONTHS("Last 3 months")
}

enum class ExportFormat { PDF, CSV }

data class ExportUiState(
    val period: ExportPeriod,
    val from: LocalDate,
    val to: LocalDate,
    val totals: PeriodTotals,
    val days: Int,
    val name: String,
    val hasHrReport: Boolean,
    val includeHr: Boolean,
    val busy: Boolean,
    val error: String?,
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val history: HistoryRepository,
    private val presence: PresenceRepository,
    private val hr: HrRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) : ViewModel() {

    private val today = LocalDate.now(clock.withZone(zone))
    private val period = MutableStateFlow(ExportPeriod.THIS_MONTH)
    private val includeHr = MutableStateFlow(true)
    private val busy = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    private fun range(p: ExportPeriod): Pair<LocalDate, LocalDate> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return when (p) {
            ExportPeriod.THIS_WEEK -> monday to today
            ExportPeriod.LAST_WEEK -> monday.minusWeeks(1) to monday.minusDays(1)
            ExportPeriod.THIS_MONTH -> today.withDayOfMonth(1) to today
            ExportPeriod.LAST_MONTH -> today.minusMonths(1).withDayOfMonth(1) to today.withDayOfMonth(1).minusDays(1)
            ExportPeriod.LAST_3_MONTHS -> today.minusMonths(2).withDayOfMonth(1) to today
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val preview = period.flatMapLatest { p ->
        val (from, to) = range(p)
        history.observe(from, to)
    }

    val state: StateFlow<ExportUiState> = combine(
        combine(period, preview, settings.settings) { p, days, s -> Triple(p, days, s) },
        hr.latest, includeHr, busy, error,
    ) { (p, days, s), report, inc, b, e ->
        val (from, to) = range(p)
        ExportUiState(p, from, to, DayPlanner.totals(days), days.size, s.exportName, report != null, inc, b, e)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        range(ExportPeriod.THIS_MONTH).let { (f, t) ->
            ExportUiState(ExportPeriod.THIS_MONTH, f, t, DayPlanner.totals(emptyList()), 0, "", false, true, false, null)
        },
    )

    fun setPeriod(p: ExportPeriod) {
        period.value = p
    }

    fun setIncludeHr(on: Boolean) {
        includeHr.value = on
    }

    fun setName(name: String) = viewModelScope.launch { settings.setExportName(name) }

    fun export(format: ExportFormat) = viewModelScope.launch {
        busy.value = true
        error.value = null
        try {
            val (from, to) = range(period.value)
            val file = withContext(Dispatchers.IO) {
                val days = history.load(from, to)
                val events = presence.eventsBetween(from, to)
                val report = if (includeHr.value) hr.latest.first() else null
                val comparison = report?.let { r ->
                    HrMatcher.compare(r.records.filter { !it.day.isBefore(from) && !it.day.isAfter(to) }, days)
                }
                val request = ExportRequest(from, to, settings.current().exportName, days, events, comparison)
                val st = settings.current().language.strings()
                val integ = when (val v = presence.verifyIntegrity()) {
                    is ma.qallidi.hadir.domain.evidence.IntegrityChain.Result.Verified -> st.rptIntegrity(true, presence.signalCount())
                    is ma.qallidi.hadir.domain.evidence.IntegrityChain.Result.Broken -> st.rptIntegrity(false, presence.signalCount())
                    is ma.qallidi.hadir.domain.evidence.IntegrityChain.Result.Unchained -> null
                }
                when (format) {
                    ExportFormat.PDF -> ReportExporter.pdf(context, request, zone, st, integ)
                    ExportFormat.CSV -> ReportExporter.csv(context, request, zone)
                }
            }
            ReportExporter.share(context, file, if (format == ExportFormat.PDF) "application/pdf" else "text/csv")
        } catch (e: Exception) {
            error.value = e.message ?: e.javaClass.simpleName
        } finally {
            busy.value = false
        }
    }
}
