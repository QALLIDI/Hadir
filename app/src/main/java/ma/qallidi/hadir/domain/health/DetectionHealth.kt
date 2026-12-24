package ma.qallidi.hadir.domain.health

/**
 * Decides whether Hadir's detection is actually able to run, from the phone's current state.
 * Pure and testable: the Android side gathers the flags (permissions, battery, last signal) and
 * this turns them into a prioritised list of problems the user can fix. A reliable record depends
 * first on the app being allowed to run, so these checks are the backbone of the evidence.
 */
object DetectionHealth {

    /** How much a problem hurts the record. CRITICAL = detection is probably broken right now. */
    enum class Level { OK, WARN, CRITICAL }

    enum class Issue {
        /** Honor/OEM battery saver can kill the app, so alarms and scans stop. */
        BATTERY_RESTRICTED,

        /** The STid accessibility reader is off, so badges aren't captured. */
        STID_OFF,

        /** The STid reader is allowed in the settings, but Android isn't running it (after an update, OEM killers). */
        STID_STUCK,

        /** Notifications are blocked, so alerts never show. */
        NOTIFICATIONS_OFF,

        /** No background-location permission, so the geofence can't fire while the app is closed. */
        BACKGROUND_LOCATION_OFF,

        /** No Bluetooth-scan permission, so the reader can't be noticed. */
        BLUETOOTH_OFF,

        /** Bluetooth itself is switched off. */
        BLUETOOTH_DISABLED,

        /** Exact alarms not allowed, so lunch/target alerts can run late. */
        EXACT_ALARMS_OFF,

        /** No workplace set yet, so there is nothing to detect around. */
        NO_WORKPLACE,

        /** Reader detection on but no reader saved yet. */
        NO_READER,

        /** During work hours, at the office, but nothing has been detected for too long. */
        STALE,
    }

    data class Finding(val issue: Issue, val level: Level)

    /**
     * @param minutesSinceLastSignal null means no signal has ever been recorded.
     * @param staleThresholdMinutes how long without a signal, during work hours, counts as stale.
     */
    data class Input(
        val batteryUnrestricted: Boolean,
        val stidExpected: Boolean,
        val stidServiceOn: Boolean,
        val notificationsOn: Boolean,
        val backgroundLocationOn: Boolean,
        val readerExpected: Boolean,
        val bluetoothScanOn: Boolean,
        val exactAlarmsOn: Boolean,
        val workplaceSet: Boolean,
        val readerSaved: Boolean,
        val withinWorkHours: Boolean,
        val minutesSinceLastSignal: Long?,
        val staleThresholdMinutes: Long = 180,
        val stidServiceRunning: Boolean = true,
        val bluetoothOn: Boolean = true,
    )

    /** Findings, most severe first; empty when everything needed is in place. */
    fun evaluate(i: Input): List<Finding> {
        val out = mutableListOf<Finding>()

        // CRITICAL: things that stop detection outright.
        if (i.stidExpected && !i.stidServiceOn) out += Finding(Issue.STID_OFF, Level.CRITICAL)
        if (i.stidExpected && i.stidServiceOn && !i.stidServiceRunning) out += Finding(Issue.STID_STUCK, Level.CRITICAL)
        if (i.readerExpected && i.bluetoothScanOn && !i.bluetoothOn) out += Finding(Issue.BLUETOOTH_DISABLED, Level.CRITICAL)
        if (!i.batteryUnrestricted) out += Finding(Issue.BATTERY_RESTRICTED, Level.CRITICAL)
        if (!i.notificationsOn) out += Finding(Issue.NOTIFICATIONS_OFF, Level.CRITICAL)
        if (i.workplaceSet && i.withinWorkHours &&
            (i.minutesSinceLastSignal == null || i.minutesSinceLastSignal >= i.staleThresholdMinutes)
        ) {
            out += Finding(Issue.STALE, Level.CRITICAL)
        }

        // WARN: detection degraded but not dead.
        if (!i.workplaceSet) out += Finding(Issue.NO_WORKPLACE, Level.WARN)
        if (i.workplaceSet && !i.backgroundLocationOn) out += Finding(Issue.BACKGROUND_LOCATION_OFF, Level.WARN)
        if (i.readerExpected && !i.bluetoothScanOn) out += Finding(Issue.BLUETOOTH_OFF, Level.WARN)
        if (i.readerExpected && i.readerSaved.not() && i.bluetoothScanOn) out += Finding(Issue.NO_READER, Level.WARN)
        if (!i.exactAlarmsOn) out += Finding(Issue.EXACT_ALARMS_OFF, Level.WARN)

        return out.sortedByDescending { it.level.ordinal }
    }

    /** Worst level across all findings. OK when there are none. */
    fun overall(findings: List<Finding>): Level =
        findings.maxByOrNull { it.level.ordinal }?.level ?: Level.OK
}
