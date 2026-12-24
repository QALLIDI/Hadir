package ma.qallidi.hadir.domain.health

import ma.qallidi.hadir.domain.health.DetectionHealth.Issue
import ma.qallidi.hadir.domain.health.DetectionHealth.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionHealthTest {

    private fun healthy() = DetectionHealth.Input(
        batteryUnrestricted = true,
        stidExpected = true,
        stidServiceOn = true,
        notificationsOn = true,
        backgroundLocationOn = true,
        readerExpected = true,
        bluetoothScanOn = true,
        exactAlarmsOn = true,
        workplaceSet = true,
        readerSaved = true,
        withinWorkHours = true,
        minutesSinceLastSignal = 5,
    )

    @Test fun allGood_noFindings() {
        val f = DetectionHealth.evaluate(healthy())
        assertTrue(f.isEmpty())
        assertEquals(Level.OK, DetectionHealth.overall(f))
    }

    @Test fun stidOff_isCriticalOnlyWhenExpected() {
        val on = DetectionHealth.evaluate(healthy().copy(stidServiceOn = false))
        assertTrue(on.any { it.issue == Issue.STID_OFF && it.level == Level.CRITICAL })
        val off = DetectionHealth.evaluate(healthy().copy(stidExpected = false, stidServiceOn = false))
        assertFalse(off.any { it.issue == Issue.STID_OFF })
    }

    @Test fun stidAllowedButStopped_isItsOwnProblem() {
        val f = DetectionHealth.evaluate(healthy().copy(stidServiceRunning = false))
        assertEquals(listOf(Issue.STID_STUCK), f.map { it.issue })
        assertEquals(Level.CRITICAL, DetectionHealth.overall(f))
        // Not allowed at all: only that is reported.
        val off = DetectionHealth.evaluate(healthy().copy(stidServiceOn = false, stidServiceRunning = false))
        assertEquals(listOf(Issue.STID_OFF), off.map { it.issue })
    }

    @Test fun bluetoothSwitchedOff_isCriticalWhenTheReaderIsUsed() {
        assertEquals(listOf(Issue.BLUETOOTH_DISABLED), DetectionHealth.evaluate(healthy().copy(bluetoothOn = false)).map { it.issue })
        assertTrue(DetectionHealth.evaluate(healthy().copy(bluetoothOn = false, readerExpected = false)).isEmpty())
    }

    @Test fun batteryRestricted_isCritical() {
        val f = DetectionHealth.evaluate(healthy().copy(batteryUnrestricted = false))
        assertEquals(Level.CRITICAL, DetectionHealth.overall(f))
        assertTrue(f.any { it.issue == Issue.BATTERY_RESTRICTED })
    }

    @Test fun staleOnlyDuringWorkHoursAtOffice() {
        // Stale during work hours -> critical.
        val stale = DetectionHealth.evaluate(healthy().copy(minutesSinceLastSignal = 300))
        assertTrue(stale.any { it.issue == Issue.STALE })
        // Same gap outside work hours -> not stale.
        val offHours = DetectionHealth.evaluate(healthy().copy(minutesSinceLastSignal = 300, withinWorkHours = false))
        assertFalse(offHours.any { it.issue == Issue.STALE })
        // Never any signal, within hours, workplace set -> stale.
        val never = DetectionHealth.evaluate(healthy().copy(minutesSinceLastSignal = null))
        assertTrue(never.any { it.issue == Issue.STALE })
    }

    @Test fun noWorkplace_suppressesLocationAndStale() {
        val f = DetectionHealth.evaluate(healthy().copy(workplaceSet = false, backgroundLocationOn = false, minutesSinceLastSignal = null))
        assertTrue(f.any { it.issue == Issue.NO_WORKPLACE })
        assertFalse(f.any { it.issue == Issue.BACKGROUND_LOCATION_OFF })
        assertFalse(f.any { it.issue == Issue.STALE })
    }

    @Test fun noReaderOnlyWhenBluetoothGranted() {
        val withBt = DetectionHealth.evaluate(healthy().copy(readerSaved = false))
        assertTrue(withBt.any { it.issue == Issue.NO_READER })
        // When Bluetooth itself is off, we report that instead of "no reader".
        val noBt = DetectionHealth.evaluate(healthy().copy(readerSaved = false, bluetoothScanOn = false))
        assertTrue(noBt.any { it.issue == Issue.BLUETOOTH_OFF })
        assertFalse(noBt.any { it.issue == Issue.NO_READER })
    }

    @Test fun findingsSortedBySeverity() {
        val f = DetectionHealth.evaluate(healthy().copy(batteryUnrestricted = false, exactAlarmsOn = false))
        // First must be critical, a warn must come after.
        assertEquals(Level.CRITICAL, f.first().level)
        assertTrue(f.indexOfFirst { it.level == Level.CRITICAL } < f.indexOfFirst { it.level == Level.WARN })
    }
}
