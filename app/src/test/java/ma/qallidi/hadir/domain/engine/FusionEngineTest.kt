package ma.qallidi.hadir.domain.engine

import ma.qallidi.hadir.domain.model.Direction
import ma.qallidi.hadir.domain.model.PresenceEvent
import ma.qallidi.hadir.domain.model.Signal
import ma.qallidi.hadir.domain.model.SignalKind
import ma.qallidi.hadir.domain.model.SignalSource
import ma.qallidi.hadir.domain.model.acknowledged
import ma.qallidi.hadir.domain.model.realBadge
import ma.qallidi.hadir.domain.model.unconfirmedAtReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FusionEngineTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private fun at(hhmm: String): Instant =
        LocalDate.of(2026, 12, 14).atTime(LocalTime.parse(hhmm)).atZone(zone).toInstant()

    /** Replays signals the way the repository does. */
    private fun replay(vararg signals: Signal): List<PresenceEvent> {
        val events = mutableListOf<PresenceEvent>()
        for (s in signals) {
            when (val c = FusionEngine.apply(events, s)) {
                is FusionChange.Added -> events += c.event
                is FusionChange.Merged -> events[events.indexOf(c.before)] = c.after
                is FusionChange.FlapCancelled -> events.remove(c.removed)
                is FusionChange.Ignored -> Unit
            }
        }
        return events
    }

    private fun gpsIn(t: String) = Signal(SignalSource.GEOFENCE, SignalKind.ENTER, at(t))
    private fun gpsOut(t: String) = Signal(SignalSource.GEOFENCE, SignalKind.EXIT, at(t))
    private fun badge(t: String) = Signal(SignalSource.STID, SignalKind.BADGE, at(t))
    private fun reader(t: String) = Signal(SignalSource.READER, SignalKind.BADGE, at(t))
    private fun wifiIn(t: String) = Signal(SignalSource.WIFI, SignalKind.ENTER, at(t))

    @Test fun `28-12, the success screen replaces the reader time and confirms the badge`() {
        val e = replay(badge("07:47"), reader("16:23"), badge("16:24"))
        assertEquals(listOf(Direction.IN, Direction.OUT), e.map { it.direction })
        assertEquals(at("16:24"), e[1].at)
        assertEquals(at("16:24"), e[1].badgeAt)
        assertTrue(e[1].realBadge)
        assertEquals(setOf(SignalSource.READER, SignalSource.STID), e[1].sources)
    }

    @Test fun `29-12, walking past the reader without a badge changes nothing`() {
        val stidRead = ma.qallidi.hadir.domain.model.WorkRules(readerAlone = false)
        val events = replay(badge("07:47"))
        assertTrue(FusionEngine.apply(events, reader("12:10"), stidRead) is FusionChange.Ignored)
        val exit = FusionEngine.apply(events, badge("12:15"), stidRead) as FusionChange.Added
        assertEquals(Direction.OUT, exit.event.direction)
        // It may still time a move that GPS detected, and a badge a few minutes later confirms that same move.
        val gps = events + PresenceEvent(direction = Direction.OUT, at = at("12:08"), sources = setOf(SignalSource.GEOFENCE))
        val timed = (FusionEngine.apply(gps, reader("12:10"), stidRead) as FusionChange.Merged).after
        assertFalse(timed.realBadge)
        val confirmed = (FusionEngine.apply(events + timed, badge("12:15"), stidRead) as FusionChange.Merged).after
        assertEquals(Direction.OUT to at("12:15"), confirmed.direction to confirmed.at)
    }

    @Test fun `the reader alone makes the move but not a badge`() {
        val e = replay(gpsIn("07:40"), reader("07:47"), reader("12:49"), reader("12:59"), gpsIn("13:01"))
        assertEquals(listOf(Direction.IN, Direction.OUT, Direction.IN), e.map { it.direction })
        assertEquals(listOf(at("07:47"), at("12:49"), at("12:59")), e.map { it.at })
        assertTrue(e.all { it.badgeAt == null && !it.realBadge && it.unconfirmedAtReader && it.acknowledged })
    }

    @Test fun `a badge ten minutes after a reader-only exit is the return, not its confirmation`() {
        val e = replay(badge("08:00"), reader("12:49"), badge("12:59"))
        assertEquals(listOf(Direction.IN, Direction.OUT, Direction.IN), e.map { it.direction })
        assertEquals(at("12:49"), e[1].at)
        assertFalse(e[1].realBadge)
    }

    @Test fun `the reader just after the screen moves nothing`() {
        val e = replay(badge("08:00"), reader("08:01"), badge("12:49"), reader("12:50"), reader("12:59"))
        assertEquals(listOf(Direction.IN, Direction.OUT, Direction.IN), e.map { it.direction })
        assertEquals(listOf(at("08:00"), at("12:49"), at("12:59")), e.map { it.at })
        assertEquals(listOf(true, true, false), e.map { it.realBadge })
    }

    @Test fun `badge after geofence entry is attached to it`() {
        val e = replay(gpsIn("08:45"), badge("08:46"))
        assertEquals(1, e.size)
        assertEquals(at("08:46"), e[0].badgeAt)
        assertEquals(at("08:46"), e[0].at)
        assertEquals(setOf(SignalSource.GEOFENCE, SignalSource.STID), e[0].sources)
    }

    @Test fun `badge time replaces the time GPS detected`() {
        val e = replay(gpsIn("08:41"), badge("08:47"), gpsOut("12:31"), badge("12:33"))
        assertEquals(listOf(at("08:47"), at("12:33")), e.map { it.at })
        assertEquals(listOf(Direction.IN, Direction.OUT), e.map { it.direction })
    }

    @Test fun `GPS entry long before the badge is moved to the badge, not turned into an exit`() {
        val e = replay(gpsIn("08:33"), badge("08:47"))
        assertEquals(1, e.size)
        assertEquals(Direction.IN, e[0].direction)
        assertEquals(at("08:47"), e[0].at)
    }

    @Test fun `a later badge does not move an event that is already badged`() {
        val e = replay(badge("08:47"), wifiIn("08:49"))
        assertEquals(1, e.size)
        assertEquals(at("08:47"), e[0].at)
    }

    @Test fun `badge before geofence exit becomes the exit`() {
        val e = replay(gpsIn("08:45"), badge("08:46"), badge("12:35"), gpsOut("12:36"))
        assertEquals(listOf(Direction.IN, Direction.OUT), e.map { it.direction })
        assertEquals(at("12:35"), e[1].at)
        assertEquals(at("12:35"), e[1].badgeAt)
        assertTrue(SignalSource.GEOFENCE in e[1].sources)
    }

    @Test fun `wifi confirms the same entry`() {
        val e = replay(gpsIn("08:45"), wifiIn("08:47"))
        assertEquals(1, e.size)
        assertEquals(setOf(SignalSource.GEOFENCE, SignalSource.WIFI), e[0].sources)
    }

    @Test fun `short gps exit is cancelled as drift`() {
        val e = replay(gpsIn("08:45"), badge("08:46"), gpsOut("10:15"), gpsIn("10:16"))
        assertEquals(listOf(Direction.IN), e.map { it.direction })
    }

    @Test fun `exit longer than the flap threshold is kept`() {
        val e = replay(gpsIn("08:45"), gpsOut("10:15"), gpsIn("10:20"))
        assertEquals(listOf(Direction.IN, Direction.OUT, Direction.IN), e.map { it.direction })
    }

    @Test fun `gps re-entry while lingering just outside after a badge exit is ignored`() {
        // Your screenshot: badge out at 16:18, then wait for a friend near the door. GPS bounces "in".
        val events = replay(badge("07:46"), badge("08:45"), badge("08:48"), badge("16:18"), gpsIn("16:19"))
        // The real badge exit stays; the drift entry is not added, so the day isn't reopened.
        assertEquals(Direction.OUT, events.last().direction)
        assertEquals(at("16:18"), events.last().at)
        assertFalse(FusionEngine.isInside(events))
    }

    @Test fun `several gps blips while lingering do not create phantom moves`() {
        val events = replay(badge("09:00"), badge("17:00"), gpsIn("17:01"), gpsOut("17:03"), gpsIn("17:06"))
        // Still a single clean exit at 17:00.
        assertEquals(1, events.count { it.direction == Direction.OUT })
        assertEquals(at("17:00"), events.last { it.direction == Direction.OUT }.at)
        assertFalse(FusionEngine.isInside(events))
    }

    @Test fun `a genuine badge return after an exit still reopens the day`() {
        // A real return is a badge, not a GPS blip — it must still count.
        val events = replay(badge("09:00"), badge("12:00"), badge("12:40"))
        assertTrue(FusionEngine.isInside(events))
        assertEquals(Direction.IN, events.last().direction)
    }

    @Test fun `a GPS entry delivered late, stamped just before the badge exit, adds nothing`() {
        // 23/12: in 07:47, badge out 08:44, then GPS delivers an "enter" stamped seconds before that badge.
        val e = replay(gpsIn("07:46"), badge("07:47"), badge("08:44:30"), gpsIn("08:44:10"), badge("08:48"))
        assertEquals(listOf(Direction.IN, Direction.OUT, Direction.IN), e.map { it.direction })
        assertEquals(listOf(at("07:47"), at("08:44:30"), at("08:48")), e.map { it.at })
    }

    @Test fun `a late GPS exit backs up the badge exit without moving it`() {
        val e = replay(badge("07:47"), badge("12:30"), gpsOut("12:29"))
        assertEquals(2, e.size)
        assertEquals(at("12:30"), e[1].at)
        assertTrue(SignalSource.GEOFENCE in e[1].sources)
    }

    @Test fun `a late GPS entry does not cancel a detected exit`() {
        val e = replay(badge("08:00"), gpsOut("10:15"), gpsIn("10:14"))
        assertEquals(listOf(Direction.IN, Direction.OUT), e.map { it.direction })
    }

    @Test fun `a badge handled just after GPS but stamped before it is the same move`() {
        val e = replay(gpsIn("08:46:10"), badge("08:46:05"), gpsOut("12:30:20"), badge("12:30:00"))
        assertEquals(listOf(Direction.IN, Direction.OUT), e.map { it.direction })
        assertEquals(listOf(at("08:46:05"), at("12:30:00")), e.map { it.at })
    }

    @Test fun `phantom moves already stored are found, real ones are kept`() {
        fun ev(id: Long, d: Direction, t: String, vararg s: SignalSource) = PresenceEvent(id = id, direction = d, at = at(t), sources = s.toSet())
        val day = listOf(
            ev(1, Direction.IN, "07:47", SignalSource.GEOFENCE, SignalSource.STID),
            ev(2, Direction.IN, "08:44", SignalSource.GEOFENCE),
            ev(3, Direction.OUT, "08:44:30", SignalSource.STID),
            ev(4, Direction.IN, "08:48", SignalSource.STID),
        )
        assertEquals(listOf(2L), FusionEngine.redundant(day).map { it.id })
        val now = at("10:00")
        assertEquals(
            DayCalculator.summarize(day, now, zone).inside,
            DayCalculator.summarize(day.filter { it.id != 2L }, now, zone).inside,
        )
        // Two badges in a row are never dropped: that is evidence, not noise.
        assertTrue(FusionEngine.redundant(listOf(ev(1, Direction.IN, "08:00", SignalSource.STID), ev(2, Direction.IN, "09:00", SignalSource.STID))).isEmpty())
    }

    @Test fun `exit before any entry is ignored`() {
        assertTrue(replay(gpsOut("08:00")).isEmpty())
    }

    @Test fun `missed badge is due after the delay only`() {
        val exit = replay(gpsIn("08:45"), badge("08:46"), gpsOut("12:36")).last()
        assertFalse(FusionEngine.missedBadgeDue(exit, at("12:37")))
        assertTrue(FusionEngine.missedBadgeDue(exit, at("12:38")))
        // A real badge means STid saw it (source STID), not merely a badgeAt value.
        assertFalse(FusionEngine.missedBadgeDue(exit.copy(sources = exit.sources + SignalSource.STID, badgeAt = at("12:36")), at("13:00")))
    }
}
