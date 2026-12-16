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
import ma.qallidi.hadir.domain.model.Direction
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

    suspend fun refresh(change: FusionChange?) = lock.withLock {
        val s = settings.current()
        val now = clock.instant()
        val events = repo.eventsOn(repo.dayOf(now))

        if (s.alertMove) {
            when (change) {
                is FusionChange.Added -> change.event.let { notifier.move(it.direction == Direction.IN, it.at, it.badgeAt != null) }
                is FusionChange.Merged -> if (change.before.badgeAt == null && change.after.badgeAt != null) {
                    change.after.let { notifier.move(it.direction == Direction.IN, it.at, true) }
                }
                else -> Unit
            }
        }
        if (events.lastOrNull()?.badgeAt != null && change == null) {
            notifier.cancelAlert(AlertType.MISSED_BADGE)
            notifier.cancelMove()
        } else if (events.lastOrNull()?.badgeAt != null) {
            notifier.cancelAlert(AlertType.MISSED_BADGE)
        }

        val rules = calendar.rulesFor(repo.dayOf(now))
        val last = events.lastOrNull()
        val finished = DayCalculator.summarize(events, now, zone, rules).finished
        // No running timer once the day is done (left after reaching the target).
        if (last == null || finished) notifier.cancelTracking() else notifier.tracking(last.direction == Direction.IN, last.at)

        scheduler.replaceAll(AlertPlanner.plan(events, now, zone, rules).filter { s.enabled(it.type) })
        Widgets.updateAll(context)
    }

    suspend fun onAlarm(type: AlertType) {
        val s = settings.current()
        val now = clock.instant()
        val events = repo.eventsOn(repo.dayOf(now))
        val rules = calendar.rulesFor(repo.dayOf(now))
        if (s.enabled(type) && AlertPlanner.isDue(type, events, now, zone, rules)) {
            val summary = DayCalculator.summarize(events, now, zone, rules)
            val lunch = summary.lunch?.duration
            val text = when (type) {
                AlertType.LUNCH_WARNING ->
                    "${DurationFormatter.minutes(rules.lunchLimit.minus(lunch ?: rules.lunchLimit))} left of your lunch break"
                AlertType.LUNCH_EXCEEDED -> "You've been out ${DurationFormatter.minutes(lunch ?: rules.lunchLimit)}"
                AlertType.TARGET_REACHED -> "${DurationFormatter.hoursMinutes(summary.inside)} inside today. You can go home."
                AlertType.MISSED_BADGE -> "No STid badge after your last move. Badge now or fix it in Hadir."
            }
            notifier.alert(type, text)
        }
        refresh(null)
    }

    private fun AppSettings.enabled(type: AlertType) = when (type) {
        AlertType.LUNCH_WARNING, AlertType.LUNCH_EXCEEDED -> alertLunch
        AlertType.TARGET_REACHED -> alertTarget
        AlertType.MISSED_BADGE -> alertMissedBadge
    }
}
