package ma.qallidi.hadir.domain.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class Direction { IN, OUT }

enum class SignalSource {
    GEOFENCE, WIFI,

    /** STid itself said the badge worked (its success screen). Before V2.10 a pass at the reader was stored as this too. */
    STID,
    MANUAL,

    /** The phone was right next to the badge reader (Bluetooth): probably a badge, not proof of one. */
    READER,
}

enum class SignalKind { ENTER, EXIT, BADGE }

/** One raw observation from the phone. Raw signals are append-only evidence (see CLAUDE.md rule 3). */
data class Signal(
    val source: SignalSource,
    val kind: SignalKind,
    val at: Instant,
)

/** An entry into or exit from the building, built from one or more signals. */
data class PresenceEvent(
    val id: Long = 0,
    val direction: Direction,
    val at: Instant,
    val badgeAt: Instant? = null,
    val sources: Set<SignalSource>,
    val manual: Boolean = false,
    val reason: String? = null,
)

/** Business rules (defaults from DAT §2.1). */
data class WorkRules(
    val dailyTarget: Duration = Duration.ofHours(8),
    val lunchLimit: Duration = Duration.ofMinutes(60),
    val lunchWarning: Duration = Duration.ofMinutes(10),
    val lunchWindowStart: LocalTime = LocalTime.of(11, 30),
    val lunchWindowEnd: LocalTime = LocalTime.of(15, 0),
    val minLunch: Duration = Duration.ofMinutes(15),
    val flapThreshold: Duration = Duration.ofMinutes(3),
    /** After a confirmed (badge/manual) exit, a detected-only re-entry this soon is lingering near the reader, not a real return. */
    val lingerWindow: Duration = Duration.ofMinutes(10),
    val mergeWindow: Duration = Duration.ofMinutes(5),
    /** A badge this soon after an entry or exit that was only detected (GPS, Wi-Fi) is that same move. */
    val badgeConfirmWindow: Duration = Duration.ofMinutes(20),
    val missedBadgeDelay: Duration = Duration.ofMinutes(2),
    /** False on Ramadan days: no lunch alerts. */
    val expectLunch: Boolean = true,
    /** Days the user ended early with "Finish the day" (before reaching the target). */
    val endedDays: Set<LocalDate> = emptySet(),
    /** This day was ended early: once outside, the day is finished whatever the hours. */
    val dayEnded: Boolean = false,
    /** Outside this long with no new entry: the day closes by itself. Null = never. */
    val autoEndAfter: Duration? = Duration.ofMinutes(30),
    /** May a pass at the reader make a move by itself? Only while Hadir can't read STid's screen; otherwise no badge = no move. */
    val readerAlone: Boolean = true,
)

/** A real badge: STid's success screen was seen. Being near the reader, GPS, Wi-Fi and a manual "I badged" never count. */
val PresenceEvent.realBadge: Boolean get() = SignalSource.STID in sources

/** Next to the reader, but STid's success screen was not seen. */
val PresenceEvent.unconfirmedAtReader: Boolean get() = SignalSource.READER in sources && !realBadge

/** Backed by a badge or the reader, or by me (a hand-added event, or "I badged" on the alert): don't nag, don't treat as drift. */
val PresenceEvent.acknowledged: Boolean get() = realBadge || SignalSource.READER in sources || manual || SignalSource.MANUAL in sources

data class Interval(val start: Instant, val end: Instant, val open: Boolean) {
    val duration: Duration get() = Duration.between(start, end)
}

data class DaySummary(
    val inside: Duration,
    val outside: Duration,
    val lunch: Interval?,
    val isInside: Boolean,
    val currentSince: Instant?,
    val remaining: Duration,
    val doneAt: Instant?,
    /** Left after reaching the target, or ended early with "Finish the day": no timer runs and outside time stops counting. */
    val finished: Boolean = false,
    /** Closed by itself after [WorkRules.autoEndAfter] outside: only a new entry reopens it, there is nothing to resume. */
    val autoEnded: Boolean = false,
    /** Finished for good, not just a long break: no more notifications, and STid's screen is not read. A new entry undoes it. */
    val over: Boolean = false,
)
