package ma.qallidi.hadir.alerts

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import ma.qallidi.hadir.widget.Widgets
import kotlinx.coroutines.sync.withLock
import ma.qallidi.hadir.data.prefs.AppSettings
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.repository.CalendarRepository
import ma.qallidi.hadir.data.repository.PresenceRepository
import ma.qallidi.hadir.domain.engine.AlertPlanner
import ma.qallidi.hadir.domain.engine.AlertType
import ma.qallidi.hadir.domain.engine.DayCalculator
import ma.qallidi.hadir.domain.engine.DurationFormatter
import ma.qallidi.hadir.domain.engine.FusionChange
import ma.qallidi.hadir.domain.health.DetectionHealth
import ma.qallidi.hadir.signals.Permissions
import ma.qallidi.hadir.signals.stid.StidScreenService
import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.acknowledged
import ma.qallidi.hadir.domain.game.GameEngine
import ma.qallidi.hadir.domain.game.Celebrations
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.i18n.strings
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps notifications and alarms in step with the presence log. Called after every change
 * (signal, manual fix, settings change, boot) and when an alarm fires.
 */
@Singleton
class AlertCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: PresenceRepository,
    private val settings: SettingsRepository,
    private val calendar: CalendarRepository,
    private val notifier: Notifier,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    private val lock = Mutex()

    /** v2 celebration: one short double buzz when a goal is earned. No sound, nothing on screen. */
    private fun celebrate(xp: Int, s: AppSettings) {
        if (xp <= 0 || s.celebrations != Celebrations.VIBRATE) return
        runCatching {
            val v = if (android.os.Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION") context.getSystemService(android.os.Vibrator::class.java)
            }
            v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), -1))
        }
    }

    suspend fun refresh(change: FusionChange?) = lock.withLock {
        val s = settings.current()
        val t = s.language.strings()
        notifier.createChannels(t)
        val now = clock.instant()
        val events = repo.eventsOn(repo.dayOf(now))

        // v2 game: a badged first entry before the on-time limit earns the on-time goal.
        fun xpFor(e: PresenceEvent): Int {
            val first = events.firstOrNull { it.direction == Direction.IN }
            val onTime = s.gameRules().onTimeBefore
            return if (s.gameEnabled && e.direction == Direction.IN && e.badgeAt != null && !e.manual && first?.at == e.at &&
                e.at.atZone(zone).toLocalTime().isBefore(onTime)
            ) GameEngine.XP_PER_GOAL else 0
        }

        if (s.alertMove) {
            when (change) {
                is FusionChange.Added -> change.event.let { notifier.move(it.direction == Direction.IN, it.at, it.badgeAt != null, t, xpFor(it)); celebrate(xpFor(it), s) }
                is FusionChange.Merged -> if (change.before.badgeAt == null && change.after.badgeAt != null) {
                    change.after.let { notifier.move(it.direction == Direction.IN, it.at, true, t, xpFor(it)); celebrate(xpFor(it), s) }
                }
                else -> Unit
            }
        }
        if (events.lastOrNull()?.acknowledged == true && change == null) {
            notifier.cancelAlert(AlertType.MISSED_BADGE)
            notifier.cancelMove()
        } else if (events.lastOrNull()?.acknowledged == true) {
            notifier.cancelAlert(AlertType.MISSED_BADGE)
        }

        val rules = calendar.rulesFor(repo.dayOf(now))
        val summary = DayCalculator.summarize(events, now, zone, rules)
        // The day is over: quiet until tomorrow, or until a new entry.
        StidScreenService.quietUntil = if (summary.over) {
            repo.dayOf(now).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            0L
        }
        if (summary.over) {
            AlertType.entries.forEach { notifier.cancelAlert(it) }
            if (change == null) notifier.cancelMove()
        }
        // On a work day, say so at once: every badge made meanwhile is lost.
        if (!summary.over && s.stidEnabled && s.workplace != null && !rules.dailyTarget.isZero && !Permissions.status(context).stidScreen) {
            t.hIssue(DetectionHealth.Issue.STID_OFF).let { (title, text) -> notifier.stidOff(title, text) }
        } else {
            notifier.cancelStidOff()
        }
        val last = events.lastOrNull()
        val finished = summary.finished
        // No running timer once the day is done (left after reaching the target).
        if (last == null || finished) notifier.cancelTracking() else notifier.tracking(last.direction == Direction.IN, last.at, t)

        scheduler.replaceAll(AlertPlanner.plan(events, now, zone, rules).filter { s.enabled(it.type) })
        Widgets.updateAll(context)
    }

    suspend fun onAlarm(type: AlertType) {
        val s = settings.current()
        val now = clock.instant()
        val events = repo.eventsOn(repo.dayOf(now))
        val rules = calendar.rulesFor(repo.dayOf(now))
        if (s.enabled(type) && AlertPlanner.isDue(type, events, now, zone, rules)) {
            val t = s.language.strings()
            val summary = DayCalculator.summarize(events, now, zone, rules)
            val lunch = summary.lunch?.duration
            val text = when (type) {
                AlertType.LUNCH_WARNING -> t.lunchLeftText(rules.lunchLimit.minus(lunch ?: rules.lunchLimit).toMinutes().toInt().coerceAtLeast(0))
                AlertType.LUNCH_EXCEEDED -> t.lunchOutText((lunch ?: rules.lunchLimit).toMinutes().toInt())
                AlertType.TARGET_REACHED -> t.targetText(Formats.hm(t.lang, summary.inside.toMinutes().toInt()))
                AlertType.MISSED_BADGE -> t.missedText
                AlertType.DAY_CLOSED -> t.endedNote
            }
            notifier.alert(type, text, t)
        }
        refresh(null)
    }

    private fun AppSettings.enabled(type: AlertType) = when (type) {
        AlertType.LUNCH_WARNING, AlertType.LUNCH_EXCEEDED -> alertLunch
        AlertType.TARGET_REACHED -> alertTarget
        AlertType.MISSED_BADGE -> alertMissedBadge
        AlertType.DAY_CLOSED -> true
    }
}
