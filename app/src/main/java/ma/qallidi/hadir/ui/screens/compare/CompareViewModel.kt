package ma.qallidi.hadir.ui.screens.compare

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ma.qallidi.hadir.i18n.strings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.HistoryRepository
import ma.qallidi.hadir.data.repository.HrReport
import ma.qallidi.hadir.data.repository.HrRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.DayComparison
import ma.qallidi.hadir.domain.engine.HrColumnMapping
import ma.qallidi.hadir.domain.engine.HrMatcher
import ma.qallidi.hadir.domain.engine.HrParser
import ma.qallidi.hadir.evidence.ExportRequest
import ma.qallidi.hadir.evidence.ReportExporter
import ma.qallidi.hadir.evidence.SpreadsheetReader
import java.time.ZoneId
import javax.inject.Inject

/** A picked file waiting for the user to say which column is which. */
data class PendingImport(val fileName: String, val rows: List<List<String>>, val mapping: HrColumnMapping) {
    val columns: List<String>
        get() {
            val width = rows.take(10).maxOfOrNull { it.size } ?: 0
            val header = rows.firstOrNull().orEmpty()
            return List(width) { i ->
                val name = if (mapping.headerRows > 0) header.getOrNull(i)?.trim().orEmpty() else ""
                name.ifEmpty { "#${i + 1}" }
            }
        }
    val preview get() = HrParser.parse(rows, mapping).take(3)
}

data class CompareUiState(
    val report: HrReport?,
    val comparison: List<DayComparison>,
    val pending: PendingImport?,
    val busy: Boolean,
    val message: String?,
)

@HiltViewModel
class CompareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val hr: HrRepository,
    private val history: HistoryRepository,
    private val presence: PresenceRepository,
    private val settings: SettingsRepository,
    private val zone: ZoneId,
) : ViewModel() {

    private val pending = MutableStateFlow<PendingImport?>(null)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val compared: Flow<Pair<HrReport?, List<DayComparison>>> = hr.latest.flatMapLatest { report ->
        val from = report?.records?.minOfOrNull { it.day }
        val to = report?.records?.maxOfOrNull { it.day }
        if (report == null || from == null || to == null) {
            flowOf(report to emptyList<DayComparison>())
        } else {
            history.observe(from, to).map { days -> report to HrMatcher.compare(report.records, days) }
        }
    }

    val state: StateFlow<CompareUiState> = combine(compared, pending, busy, message) { (report, comp), p, b, m ->
        CompareUiState(report, comp, p, b, m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompareUiState(null, emptyList(), null, false, null))

    fun onFilePicked(uri: Uri) = viewModelScope.launch {
        busy.value = true
        message.value = null
        try {
            val (name, rows) = withContext(Dispatchers.IO) {
                SpreadsheetReader.fileName(context, uri) to SpreadsheetReader.read(context, uri)
            }
            if (rows.isEmpty()) {
                message.value = t().msgEmptyFile
                return@launch
            }
            val width = rows.take(10).maxOf { it.size }
            val saved = settings.current().hrMapping?.takeIf { m ->
                listOf(m.date, m.inTime, m.lunchOut, m.lunchIn, m.outTime).all { it < width }
            }
            pending.value = PendingImport(name, rows, saved ?: guess(rows))
        } catch (e: SpreadsheetReader.UnsupportedFormat) {
            message.value = e.message
        } catch (e: Exception) {
            message.value = t().msgUnreadable(e.javaClass.simpleName)
        } finally {
            busy.value = false
        }
    }

    fun updateMapping(m: HrColumnMapping) {
        pending.value = pending.value?.copy(mapping = m)
    }

    fun cancelImport() {
        pending.value = null
    }

    fun confirmImport() = viewModelScope.launch {
        val p = pending.value ?: return@launch
        val records = HrParser.parse(p.rows, p.mapping)
        if (records.isEmpty()) {
            message.value = t().msgNoDatesFound
            return@launch
        }
        hr.replace(p.fileName, records)
        settings.setHrMapping(p.mapping)
        pending.value = null
        message.value = t().msgImported(records.size, p.fileName)
    }

    fun clearReport() = viewModelScope.launch { hr.clear() }

    fun exportPdf() = viewModelScope.launch {
        val s = state.value
        val report = s.report ?: return@launch
        val from = report.records.minOfOrNull { it.day } ?: return@launch
        val to = report.records.maxOfOrNull { it.day } ?: return@launch
        busy.value = true
        try {
            val file = withContext(Dispatchers.IO) {
                val days = history.load(from, to)
                ReportExporter.pdf(
                    context,
                    ExportRequest(from, to, settings.current().exportName, days, presence.eventsBetween(from, to), HrMatcher.compare(report.records, days)),
                    zone,
                    t(),
                )
            }
            ReportExporter.share(context, file, "application/pdf", t().rptShare)
        } catch (e: Exception) {
            message.value = t().msgPdfFailed(e.javaClass.simpleName)
        } finally {
            busy.value = false
        }
    }

    private suspend fun t() = settings.current().language.strings()

    fun clearMessage() {
        message.value = null
    }

    /** Guesses columns from French or English headers. */
    private fun guess(rows: List<List<String>>): HrColumnMapping {
        val header = rows.first().map { it.lowercase() }
        val hasHeader = HrParser.parseDate(rows.first().firstOrNull()) == null
        fun find(vararg keys: String, exclude: Set<Int> = emptySet()): Int =
            header.indices.firstOrNull { i -> i !in exclude && keys.any { header[i].contains(it) } } ?: -1
        val date = find("date", "jour", "day").takeIf { it >= 0 } ?: 0
        val lunchOut = find("sortie pause", "début pause", "debut pause", "lunch out", "pause d")
        val lunchIn = find("retour", "fin pause", "lunch in", "pause f")
        val used = setOf(date, lunchOut, lunchIn)
        val inT = find("entrée", "entree", "arrivée", "arrivee", "in", "début", "debut", exclude = used).takeIf { it >= 0 } ?: (date + 1)
        val outT = find("sortie", "départ", "depart", "out", "fin", exclude = used + inT)
        return HrColumnMapping(date, inT, lunchOut, lunchIn, outT, if (hasHeader) 1 else 0)
    }
}
