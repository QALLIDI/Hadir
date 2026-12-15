package ma.qallidi.hadir.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.data.db.HadirDatabase
import ma.qallidi.hadir.data.db.HrRecordEntity
import ma.qallidi.hadir.data.db.HrReportEntity
import ma.qallidi.hadir.domain.engine.HrRecord
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

data class HrReport(val fileName: String, val importedAt: Long, val records: List<HrRecord>)

/** Keeps the latest imported HR report (a new import replaces the previous one). */
@Singleton
class HrRepository @Inject constructor(private val db: HadirDatabase, private val clock: Clock) {
    private val dao = db.hrDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    val latest: Flow<HrReport?> = dao.observeLatestReport().flatMapLatest { report ->
        if (report == null) {
            flowOf(null)
        } else {
            dao.observeRecords(report.id).map { rows -> HrReport(report.fileName, report.importedAt, rows.map { it.toDomain() }) }
        }
    }

    suspend fun replace(fileName: String, records: List<HrRecord>) = db.withTransaction {
        dao.clearRecords()
        dao.clearReports()
        val id = dao.insertReport(
            HrReportEntity(
                fileName = fileName,
                importedAt = clock.millis(),
                periodStart = records.minOfOrNull { it.day }?.toString(),
                periodEnd = records.maxOfOrNull { it.day }?.toString(),
            ),
        )
        dao.insertRecords(
            records.map {
                HrRecordEntity(
                    reportId = id,
                    day = it.day.toString(),
                    inTime = it.inTime?.toString(),
                    lunchOut = it.lunchOut?.toString(),
                    lunchIn = it.lunchIn?.toString(),
                    outTime = it.outTime?.toString(),
                )
            },
        )
    }

    suspend fun clear() = db.withTransaction {
        dao.clearRecords()
        dao.clearReports()
    }

    private fun HrRecordEntity.toDomain() = HrRecord(
        day = LocalDate.parse(day),
        inTime = inTime?.let(LocalTime::parse),
        lunchOut = lunchOut?.let(LocalTime::parse),
        lunchIn = lunchIn?.let(LocalTime::parse),
        outTime = outTime?.let(LocalTime::parse),
    )
}
