package ma.qallidi.hadir.widget

import android.content.Context
import ma.qallidi.hadir.domain.model.AppStyle
import ma.qallidi.hadir.di.receiverEntryPoint
import ma.qallidi.hadir.domain.engine.DayCalculator
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.i18n.Strings
import ma.qallidi.hadir.i18n.StringsEn
import ma.qallidi.hadir.i18n.strings
import java.time.Instant
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** A snapshot for the home-screen widgets; widgets refresh on every change and every 30 minutes. */
data class WidgetData(
    val hasEvents: Boolean,
    val inside: Boolean,
    val since: LocalTime?,
    val insideMinutes: Int,
    /** Exact worked time so far, for a self-ticking Chronometer on the widget. */
    val workedMillis: Long,
    val targetMinutes: Int,
    val remainingMinutes: Int,
    val remainingMillis: Long,
    val doneAt: LocalTime?,
    /** Absolute finish instant (work + any lunch still owed), so widgets never disagree on it. */
    val doneAtEpochMillis: Long?,
    val lunchMinutes: Int?,
    val lunchLimit: Int,
    val monthBalance: Int,
    val dayLabel: String?,
    val finished: Boolean = false,
    val strings: Strings = StringsEn,
    /** v2 game; 0 when points and streaks are off. */
    val streak: Int = 0,
    val xpToday: Int = 0,
    val gameOn: Boolean = false,
    val style: AppStyle = AppStyle.GOLD,
) {
    val progress: Float get() = if (targetMinutes == 0) 0f else (insideMinutes.toFloat() / targetMinutes).coerceIn(0f, 1f)

    companion object {
        suspend fun load(context: Context): WidgetData {
            val d = context.receiverEntryPoint()
            val zone = d.zone()
            val now: Instant = d.clock().instant()
            val today = now.atZone(zone).toLocalDate()
            val events = d.presence().eventsOn(today)
            val plan = d.calendar().currentContext().plan(today)
            val rules = d.calendar().rulesFor(today)
            val s = DayCalculator.summarize(events, now, zone, rules)
            val month = d.history().load(today.with(TemporalAdjusters.firstDayOfMonth()), today)
            val settings = d.settings().current()
            val t = settings.language.strings()
            val game = if (settings.gameEnabled) runCatching { d.game().current() }.getOrNull() else null
            return WidgetData(
                hasEvents = events.isNotEmpty(),
                inside = s.isInside,
                since = s.currentSince?.atZone(zone)?.toLocalTime(),
                insideMinutes = s.inside.toMinutes().toInt(),
                workedMillis = s.inside.toMillis(),
                targetMinutes = plan.targetMinutes,
                remainingMinutes = s.remaining.toMinutes().toInt(),
                remainingMillis = s.remaining.toMillis(),
                doneAt = s.doneAt?.atZone(zone)?.toLocalTime(),
                doneAtEpochMillis = s.doneAt?.toEpochMilli(),
                lunchMinutes = s.lunch?.duration?.toMinutes()?.toInt(),
                lunchLimit = rules.lunchLimit.toMinutes().toInt(),
                monthBalance = DayPlanner.totals(month).balanceMinutes,
                finished = s.finished,
                dayLabel = when {
                    plan.targetMinutes == 0 -> plan.holidayName ?: t.dayOff
                    plan.ramadan -> t.ramadanTarget(Formats.hm(t.lang, plan.targetMinutes))
                    else -> null
                },
                strings = t,
                streak = game?.streaks?.onTime ?: 0,
                xpToday = game?.today?.xp ?: 0,
                gameOn = game != null,
                style = settings.style,
            )
        }
    }
}
