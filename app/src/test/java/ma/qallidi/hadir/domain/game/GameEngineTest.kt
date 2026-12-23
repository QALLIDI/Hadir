package ma.qallidi.hadir.domain.game

import ma.qallidi.hadir.domain.model.DayPlan
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class GameEngineTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val rules = GameRules()

    private fun day(
        date: LocalDate,
        firstIn: String? = "08:45",
        lunch: Int? = 25,
        inside: Int = 480,
        badged: Boolean = true,
        manual: Int = 0,
        events: Int = 4,
        type: DayType = DayType.WORK,
        finished: Boolean = true,
        ramadan: Boolean = false,
    ) = DayRecord(
        plan = DayPlan(date, type, if (type == DayType.WORK) 480 else 0, null, ramadan, false),
        insideMinutes = inside,
        outsideMinutes = lunch ?: 0,
        lunchMinutes = lunch,
        firstIn = firstIn?.let(LocalTime::parse),
        lastOut = LocalTime.of(17, 30),
        lunchOut = lunch?.let { LocalTime.of(12, 0) },
        lunchIn = lunch?.let { LocalTime.of(12, 0).plusMinutes(it.toLong()) },
        events = events,
        manualEvents = manual,
        missingExit = false,
        firstInBadged = badged,
        allBadged = badged && manual == 0,
        finished = finished,
        lunchLimitMinutes = 30,
    )

    @Test fun `a perfect day earns 40 XP`() {
        val g = GameEngine.day(day(monday), rules, isToday = false)
        assertEquals(40, g.xp)
        assertTrue(g.goals.values.all { it == GoalState.MET })
    }

    @Test fun `a late arrival earns only the badge goal, whatever the break`() {
        val g = GameEngine.day(day(monday, firstIn = "09:12", lunch = 45), rules, isToday = false)
        assertEquals(GoalState.MISSED, g.goals[GoalKind.ON_TIME])
        assertEquals(20, g.xp)
    }

    @Test fun `a GPS-only arrival is not on time`() {
        val g = GameEngine.day(day(monday, badged = false), rules, isToday = false)
        assertEquals(GoalState.MISSED, g.goals[GoalKind.ON_TIME])
        assertEquals(GoalState.MISSED, g.goals[GoalKind.EVERY_BADGE])
    }

    @Test fun `overtime earns nothing extra`() {
        assertEquals(
            GameEngine.day(day(monday, inside = 480), rules, false).xp,
            GameEngine.day(day(monday, inside = 600), rules, false).xp,
        )
    }

    @Test fun `a day of manual events earns no XP`() {
        assertEquals(0, GameEngine.day(day(monday, manual = 4, events = 4, badged = false), rules, false).xp)
    }

    @Test fun `today in progress keeps goals pending`() {
        val g = GameEngine.day(day(monday, lunch = null, finished = false), rules, isToday = true)
        assertEquals(GoalState.MET, g.goals[GoalKind.ON_TIME])
        assertEquals(GoalState.PENDING, g.goals[GoalKind.EVERY_BADGE])
        assertEquals(20, g.xp)
    }

    @Test fun `leave and holidays are neutral for streaks`() {
        val days = listOf(
            day(monday),
            day(monday.plusDays(1), type = DayType.LEAVE, events = 0, firstIn = null, lunch = null),
            day(monday.plusDays(2)),
        )
        val s = GameEngine.compute(days, rules, monday.plusDays(2))
        assertEquals(2, s.streaks.onTime)
    }

    @Test fun `a late day breaks the on-time streak`() {
        val days = listOf(day(monday), day(monday.plusDays(1), firstIn = "09:30"), day(monday.plusDays(2)))
        assertEquals(1, GameEngine.compute(days, rules, monday.plusDays(2)).streaks.onTime)
    }

    @Test fun `level table`() {
        assertEquals(1, GameEngine.levelFor(0).number)
        assertEquals(2, GameEngine.levelFor(100).number)
        assertEquals(7, GameEngine.levelFor(1240).number)
        assertEquals(1500, GameEngine.levelFor(1240).nextXp)
        assertEquals(9, GameEngine.levelFor(1850).number)
    }

    @Test fun `the break never changes the points`() {
        val xp = listOf(null, 10, 30, 90).map { GameEngine.day(day(monday, lunch = it), rules, false).xp }
        assertEquals(listOf(40, 40, 40, 40), xp)
    }

    @Test fun `an old setting of three goals still means every goal`() {
        assertEquals(2, GameEngine.day(day(monday), GameRules(goals = 3), false).goals.size)
    }

    @Test fun `fewer goals count fewer points`() {
        assertEquals(20, GameEngine.day(day(monday), GameRules(goals = 1), false).xp)
    }

    @Test fun `early bird unlocks after ten on-time arrivals`() {
        val days = (0L until 14L).map { monday.plusDays(it) }.filter { it.dayOfWeek.value <= 5 }.map { day(it) }
        val s = GameEngine.compute(days, rules, days.last().date)
        val early = s.trophies.first { it.kind == TrophyKind.EARLY_BIRD }
        assertTrue(early.unlocked)
        assertFalse(s.trophies.first { it.kind == TrophyKind.BALANCED_MONTH }.unlocked)
    }
}
