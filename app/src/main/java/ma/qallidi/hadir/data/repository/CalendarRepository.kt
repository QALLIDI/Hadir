package ma.qallidi.hadir.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import ma.qallidi.hadir.data.db.DayTypeEntity
import ma.qallidi.hadir.data.db.HadirDatabase
import ma.qallidi.hadir.data.db.RamadanEntity
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.domain.engine.CalendarContext
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.RamadanPeriod
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepository @Inject constructor(
    db: HadirDatabase,
    private val settings: SettingsRepository,
) {
    private val dao = db.calendarDao()

    val context: Flow<CalendarContext> = combine(settings.settings, dao.observeDayTypes(), dao.observeRamadan()) { s, types, ramadan ->
        CalendarContext(
            userTypes = types.mapNotNull { e ->
                val type = DayType.entries.firstOrNull { it.name == e.type } ?: return@mapNotNull null
                LocalDate.parse(e.day) to type
            }.toMap(),
            storedRamadan = ramadan.map { it.toDomain() },
            schedule = s.schedule(),
            hijriOffset = s.hijriOffset,
        )
    }

    suspend fun currentContext(): CalendarContext = context.first()

    /** Rules for a given day: the plan's target, and no lunch during Ramadan. */
    suspend fun rulesFor(day: LocalDate): WorkRules =
        DayPlanner.rulesFor(currentContext().plan(day), settings.current().rules())

    suspend fun setDayType(day: LocalDate, type: DayType?) {
        if (type == null) dao.clearDayType(day.toString()) else dao.setDayType(DayTypeEntity(day.toString(), type.name, null))
    }

    suspend fun saveRamadan(p: RamadanPeriod) {
        dao.setRamadan(RamadanEntity(p.year, p.start.toString(), p.end.toString(), p.targetMinutes, p.confirmed))
    }

    private fun RamadanEntity.toDomain() =
        RamadanPeriod(year, LocalDate.parse(startDay), LocalDate.parse(endDay), targetMinutes, confirmed)
}
