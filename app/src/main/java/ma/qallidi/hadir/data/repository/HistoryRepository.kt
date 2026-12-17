package ma.qallidi.hadir.data.repository

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.domain.engine.CalendarContext
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.WorkRules
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Day-by-day records for any period: calendar plan + measured presence. Days after today are left out. */
@Singleton
class HistoryRepository @Inject constructor(
    private val presence: PresenceRepository,
    private val calendar: CalendarRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    private val minuteTicker = flow {
        while (true) {
            emit(clock.instant())
            delay(60_000)
        }
    }

    fun observe(from: LocalDate, to: LocalDate): Flow<List<DayRecord>> =
        combine(presence.observeRange(from, to), calendar.context, settings.settings, minuteTicker, presence.firstDay) { events, ctx, s, now, first ->
            build(from, to, events, ctx, s.rules(), now, first)
        }

    suspend fun load(from: LocalDate, to: LocalDate): List<DayRecord> =
        build(
            from, to, presence.eventsBetween(from, to), calendar.currentContext(), settings.current().rules(), clock.instant(),
            presence.firstDay.first(),
        )

    private fun build(
        from: LocalDate,
        to: LocalDate,
        events: List<PresenceEvent>,
        ctx: CalendarContext,
        base: WorkRules,
        now: Instant,
        firstDay: LocalDate?,
    ): List<DayRecord> {
        val today = now.atZone(zone).toLocalDate()
        val byDay = events.groupBy { it.at.atZone(zone).toLocalDate() }
        val last = minOf(to, today)
        if (last.isBefore(from)) return emptyList()
        return generateSequence(from) { it.plusDays(1) }
            .takeWhile { !it.isAfter(last) }
            .map { day ->
                val r = DayPlanner.record(ctx.plan(day), byDay[day].orEmpty(), now, zone, base)
                // Days before the first ever event were before Hadir: not tracked, not owed.
                if (firstDay == null || day.isBefore(firstDay)) r.copy(tracked = false) else r
            }
            .toList()
    }
}
