package ma.qallidi.hadir.domain.game

import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.IsoFields

/**
 * Hadir v2 gamification (DAT §2.4). Pure and deterministic: everything is recomputed from day records,
 * nothing is stored, nothing can be edited. Rewards punctuality and honest badging, never extra hours:
 * no XP for overtime, none for manual events.
 */
/** What happens when a goal or trophy is reached. */
enum class Celebrations { VIBRATE, OFF }

enum class GoalKind { ON_TIME, LUNCH, EVERY_BADGE }

enum class GoalState { MET, PENDING, MISSED }

enum class TrophyKind { EARLY_BIRD, FULL_WEEK, LUNCH_MASTER, EVERY_BADGE, BALANCED_MONTH, RAMADAN_READY }

data class GameRules(
    /** "Arrive on time" = badged first entry strictly before this time. */
    val onTimeBefore: LocalTime = LocalTime.of(9, 0),
    /** Number of goals that count (1–3), in [GoalKind] order. */
    val goals: Int = 3,
)

data class DayGame(
    val date: LocalDate,
    /** Only the goals that count; empty on neutral days (off, leave, holiday, untracked, no events). */
    val goals: Map<GoalKind, GoalState>,
    val xp: Int,
    val onTarget: Boolean,
    val endedEarly: Boolean,
)

data class Level(val number: Int, val startXp: Int, val nextXp: Int) {
    val toNext: Int get() = nextXp - startXp
}

data class Streaks(val onTime: Int, val lunch: Int, val everyBadge: Int)

data class Trophy(val kind: TrophyKind, val unlocked: Boolean, val progress: Int, val goal: Int)

data class GameState(
    val days: Map<LocalDate, DayGame>,
    val totalXp: Int,
    val level: Level,
    val streaks: Streaks,
    val trophies: List<Trophy>,
    val today: DayGame?,
) {
    fun xpBetween(from: LocalDate, to: LocalDate): Int =
        days.values.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sumOf { it.xp }

    companion object {
        val EMPTY = GameState(emptyMap(), 0, GameEngine.levelFor(0), Streaks(0, 0, 0), emptyList(), null)
    }
}

object GameEngine {
    const val XP_PER_GOAL = 20
    private val levelStarts = listOf(0, 100, 250, 450, 700, 950, 1200, 1500)
    private const val STEP_AFTER = 350

    fun levelStart(level: Int): Int =
        if (level <= levelStarts.size) levelStarts[level - 1] else levelStarts.last() + (level - levelStarts.size) * STEP_AFTER

    fun levelFor(xp: Int): Level {
        var n = 1
        while (levelStart(n + 1) <= xp) n++
        return Level(n, levelStart(n), levelStart(n + 1))
    }

    /** A day counts for the game when it is a tracked work day with at least one event. */
    private fun DayRecord.counts() = tracked && plan.type == DayType.WORK && events > 0

    fun day(r: DayRecord, rules: GameRules, isToday: Boolean): DayGame {
        val onTarget = r.plan.targetMinutes > 0 && r.insideMinutes >= r.plan.targetMinutes
        if (!r.counts()) return DayGame(r.date, emptyMap(), 0, onTarget, r.endedEarly)
        val open = isToday && !r.finished
        val all = linkedMapOf<GoalKind, GoalState>()
        all[GoalKind.ON_TIME] = when {
            r.firstIn != null && r.firstInBadged && r.firstIn.isBefore(rules.onTimeBefore) -> GoalState.MET
            open && r.firstIn == null -> GoalState.PENDING
            else -> GoalState.MISSED
        }
        all[GoalKind.LUNCH] = when {
            r.plan.ramadan -> GoalState.MET
            r.lunchMinutes != null && r.lunchIn != null -> if (r.lunchMinutes <= r.lunchLimitMinutes) GoalState.MET else GoalState.MISSED
            r.lunchMinutes != null -> if (r.lunchMinutes > r.lunchLimitMinutes) GoalState.MISSED else if (open) GoalState.PENDING else GoalState.MET
            open -> GoalState.PENDING
            else -> GoalState.MET // a finished day without a lunch break never went over
        }
        all[GoalKind.EVERY_BADGE] = when {
            open && r.allBadged -> GoalState.PENDING
            r.finished && r.allBadged -> GoalState.MET
            open -> GoalState.PENDING // a detected move can still be confirmed by a badge
            else -> GoalState.MISSED
        }
        val goals = all.entries.take(rules.goals.coerceIn(1, 3)).associate { it.key to it.value }
        val manualOnly = r.manualEvents >= r.events
        val xp = if (manualOnly) 0 else goals.values.count { it == GoalState.MET } * XP_PER_GOAL
        return DayGame(r.date, goals, xp, onTarget, r.endedEarly)
    }

    /** [records] in any order; days after [today] are ignored. */
    fun compute(records: List<DayRecord>, rules: GameRules, today: LocalDate): GameState {
        val sorted = records.filter { !it.date.isAfter(today) }.sortedBy { it.date }
        val games = sorted.associate { it.date to day(it, rules, it.date == today) }
        val total = games.values.sumOf { it.xp }
        val counting = sorted.filter { it.counts() }

        fun streak(kind: GoalKind): Int {
            var n = 0
            for (r in counting.asReversed()) {
                when (games.getValue(r.date).goals[kind]) {
                    GoalState.MET -> n++
                    GoalState.PENDING -> continue
                    else -> return n
                }
            }
            return n
        }

        fun count(kind: GoalKind) = counting.count { games.getValue(it.date).goals[kind] == GoalState.MET }

        fun bestRun(kind: GoalKind): Int {
            var best = 0
            var run = 0
            for (r in counting) {
                when (games.getValue(r.date).goals[kind]) {
                    GoalState.MET -> { run++; best = maxOf(best, run) }
                    GoalState.PENDING -> Unit
                    else -> run = 0
                }
            }
            return best
        }

        val onTargetByWeek = counting.filter { games.getValue(it.date).onTarget }
            .groupBy { it.date.get(IsoFields.WEEK_BASED_YEAR) * 100 + it.date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) }
            .values.maxOfOrNull { it.size } ?: 0

        val thisMonth = YearMonth.from(today)
        val balancedMonth = sorted.filter { it.tracked && YearMonth.from(it.date).isBefore(thisMonth) }
            .groupBy { YearMonth.from(it.date) }
            .any { (_, days) -> days.count { it.counts() } >= 10 && kotlin.math.abs(days.sumOf { it.balanceMinutes }) <= 15 }

        val ramadanOnTarget = counting.filter { it.plan.ramadan && games.getValue(it.date).onTarget }.size

        val trophies = listOf(
            trophy(TrophyKind.EARLY_BIRD, count(GoalKind.ON_TIME), 10),
            trophy(TrophyKind.FULL_WEEK, onTargetByWeek, 5),
            trophy(TrophyKind.LUNCH_MASTER, count(GoalKind.LUNCH), 20),
            trophy(TrophyKind.EVERY_BADGE, bestRun(GoalKind.EVERY_BADGE), 10),
            Trophy(TrophyKind.BALANCED_MONTH, balancedMonth, if (balancedMonth) 1 else 0, 1),
            trophy(TrophyKind.RAMADAN_READY, ramadanOnTarget, 5),
        )

        return GameState(
            days = games,
            totalXp = total,
            level = levelFor(total),
            streaks = Streaks(streak(GoalKind.ON_TIME), streak(GoalKind.LUNCH), streak(GoalKind.EVERY_BADGE)),
            trophies = trophies,
            today = games[today],
        )
    }

    private fun trophy(kind: TrophyKind, progress: Int, goal: Int) =
        Trophy(kind, progress >= goal, progress.coerceAtMost(goal), goal)
}
