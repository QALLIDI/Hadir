package ma.qallidi.hadir.i18n

import ma.qallidi.hadir.domain.engine.HrStatus
import ma.qallidi.hadir.domain.game.TrophyKind
import ma.qallidi.hadir.domain.model.DayType

/**
 * Every user-facing text of Hadir v2, in three languages (DAT §10). Each language object must implement
 * every member, so a missing translation is a compile error. Wording follows the canvas microcopy table:
 * short, calm and specific — what happened, then what to do.
 */
interface Strings {
    val lang: Lang

    // ---- Common
    val back: String
    val ok: String
    val cancel: String
    val save: String
    val remove: String
    val set: String
    val allow: String
    val choose: String
    val change: String
    val none: String
    val done: String
    val preparing: String
    val recommended: String
    fun minutes(n: Int): String
    fun days(n: Int): String
    /** Unit shown under a big number: "days", "jours", "أيام"/"يومًا"… */
    fun daysUnit(n: Int): String
    fun xp(n: Int): String
    fun xpPlus(n: Int): String
    fun dayType(t: DayType): String
    fun hrStatus(s: HrStatus): String

    // ---- Navigation
    val navToday: String
    val navCalendar: String
    val navHistory: String
    val navProgress: String
    val navSettings: String

    // ---- Today
    val atOffice: String
    val outside: String
    val outForLunch: String
    val notAtWork: String
    val waitingForArrival: String
    fun sinceBadge(t: String): String
    fun sinceDetected(t: String): String
    fun leftBadge(t: String): String
    fun leftDetected(t: String): String
    fun lunchLeft(n: Int): String
    fun lunchOver(n: Int): String
    val workedToday: String
    fun ofTarget(hm: String): String
    val remaining: String
    val doneAt: String
    val lunch: String
    fun lunchValue(n: Int, limit: Int): String
    val outsideLabel: String
    val finishDay: String
    val finishTitle: String
    fun finishBody(worked: String, target: String, missing: String): String
    val dayEndedEarly: String
    val dayFinished: String
    fun endedSub(left: String, missing: String): String
    fun finishedSub(left: String): String
    val resumeDay: String
    val endedNote: String
    fun streakDays(n: Int): String
    val streakSub: String
    val streakNone: String
    fun xpToday(n: Int): String
    val goalsTitle: String
    fun goalsCount(met: Int, total: Int): String
    fun goalOnTime(time: String): String
    val goalBadge: String
    fun goalMet(xp: Int): String
    val goalPending: String
    val goalMissed: String
    fun badgesSoFar(badged: Int, total: Int): String
    val movesTitle: String
    val addMissed: String
    val noMoves: String
    val entered: String
    val left: String
    val eventBadge: String
    val eventDetected: String
    val eventConfirmed: String
    val eventAtReader: String
    val fixMove: String
    val wasEntry: String
    val wasExit: String
    val removeMove: String
    val badgeStays: String
    val fixNote: String
    fun sinceManual(t: String): String
    fun leftManual(t: String): String
    val srcReader: String
    val verdictAtReader: String
    val eventManual: String
    val srcGps: String
    val srcWifi: String
    val srcBadge: String
    val srcManual: String
    val missedTitle: String
    fun missedText(entry: Boolean, t: String): String
    val fixIt: String
    val setupTitle: String
    val setupText: String
    val setupButton: String
    fun holiday(name: String?): String
    val dayOff: String
    val onLeave: String
    val sickLeave: String
    val remoteDay: String
    fun ramadanTarget(hm: String): String
    fun levelAria(n: Int): String

    // ---- Add a missed event
    val entry: String
    val exit: String
    val adjustHint: String
    val whatHappened: String
    val reasons: List<String>
    val noteOptional: String
    val manualNote: String
    fun saveEvent(entry: Boolean, t: String): String

    // ---- Progress
    val progressTitle: String
    fun levelN(n: Int): String
    fun rank(level: Int): String
    fun xpOf(current: Int, next: Int): String
    fun xpToNext(n: Int, level: Int): String
    val streaksTitle: String
    val streakOnTime: String
    val streakBadge: String
    val trophiesTitle: String
    fun trophiesCount(unlocked: Int, total: Int): String
    fun trophyName(k: TrophyKind): String
    fun trophyRule(k: TrophyKind): String
    fun progressOf(p: Int, goal: Int): String
    val fairPlay: String
    val gameOff: String

    // ---- History
    val week: String
    val month: String
    val worked: String
    val target: String
    val balance: String
    val onTarget: String
    val points: String
    val avgArrival: String
    val avgLunch: String
    val daysPresent: String
    fun countOf(a: Int, b: Int): String
    fun neutralDays(leave: Int, sick: Int, holidays: Int, remote: Int): String
    val nothingRecorded: String
    val notTracked: String
    val noExit: String
    val now: String
    val inProgress: String
    val endedEarlyChip: String
    val shortChip: String
    fun lunchMin(n: Int): String
    fun manualCount(n: Int): String
    val exportEvidence: String
    val compareHr: String

    // ---- Calendar
    val legendOnTarget: String
    val legendShort: String
    val legendToday: String
    val legendSetByYou: String
    val statOnTarget: String
    val statShort: String
    val statXp: String
    val comingUp: String
    val nothingComing: String
    val ramadanBegins: String
    val workWeek: String
    val workWeekSub: String
    fun ramadanTitle(year: Int): String
    val ramadanSub: String
    val useRamadan: String
    fun noRamadan(year: Int): String
    val confirmed: String
    val estimated: String
    val firstDay: String
    val lastDay: String
    fun dailyTargetValue(hm: String): String
    val confirmDates: String
    fun hijriShift(n: Int): String
    val hijriNote: String
    val dayIs: String
    val backToAuto: String
    val neutralNote: String
    fun targetValue(hm: String): String
    fun dayInfo(inT: String, outT: String, inside: String, lunch: Int?): String
    val monthBalance: String
    val workDays: String
    fun hijriMonth(m: Int): String

    // ---- Settings
    fun levelXp(level: Int, xp: Int): String
    val yourName: String
    val profilePhoto: String
    val staysOnPhone: String
    val appearance: String
    val theme: String
    val themeSystem: String
    val themeLight: String
    val themeDark: String
    fun styleName(s: ma.qallidi.hadir.domain.model.AppStyle): String
    val language: String
    val languagePhone: String
    val showWeather: String
    val weatherNote: String
    val setup: String
    val setupReady: String
    val showSteps: String
    val hideSteps: String
    val setupTodo: String
    val stepLocation: String
    val stepLocationText: String
    val stepBackground: String
    val stepBackgroundText: String
    val stepBackgroundFirst: String
    val stepNotifications: String
    val stepNotificationsText: String
    val stepAlarms: String
    val stepAlarmsText: String
    val stepStid: String
    val stepStidText: String
    val stepNearby: String
    val stepNearbyText: String
    val stepBattery: String
    val stepBatteryText: String
    val workplace: String
    val workplaceSub: String
    val officeSet: String
    val noOffice: String
    fun detectionActive(coords: String): String
    val detectionFailed: String
    val waitingPermission: String
    val startsWhenSet: String
    val gettingLocation: String
    val useMyLocation: String
    val pasteHint: String
    val zoneRadius: String
    val radiusNote: String
    val badgeDetection: String
    val badgeLinkSetup: String
    val badgeLinkReady: String
    val workRules: String
    val workRulesSub: String
    val dailyTarget: String
    val lunchLimit: String
    val lunchWarning: String
    val missedAfter: String
    val alerts: String
    val alertMove: String
    val alertLunch: String
    val alertTarget: String
    val alertMissed: String
    val game: String
    val gamePoints: String
    val gameGoals: String
    val gameOnTime: String
    val celebrations: String
    val celebVibrate: String
    val celebOff: String
    val privacyBackup: String
    val privacyLink: String
    val locationFooter: String

    // ---- Badge & detection
    val sigReader: String
    val sigStid: String
    val sigGps: String
    val sigWifi: String
    val readerTitle: String
    val readerRule: String
    val detectAtReader: String
    val allowNearbyFirst: String
    val findReader: String
    val addReader: String
    val findHint: String
    val searching: String
    val stop: String
    val unnamedDevice: String
    val likelyStid: String
    val thisOne: String
    val countsFrom: String
    val thresholdNote: String
    val placesTitle: String
    val placesSub: String
    val placeReader: String
    val placeDesk: String
    val placeDoor: String
    val measuring: String
    fun savedAccuracy(m: Int): String
    val notSet: String
    val imHere: String
    val placesNeed: String
    val placesReady: String
    val detectStid: String
    val stidNotFound: String
    val stidTurnOn: String
    val stidOk: String
    fun stidSeenNoSuccess(n: Int): String
    val recentTitle: String
    val clear: String
    val recentNone: String
    fun scrollMore(n: Int): String
    val verdictBadge: String
    val verdictFailed: String
    val verdictOther: String
    val verdictIgnored: String
    val verdictDuplicate: String
    val verdictNoMatch: String
    val verdictPosition: String
    val wifiTitle: String
    val wifiSub: String
    val useWifi: String
    val connected: String
    val connectToAdd: String
    fun isOffice(ssid: String): String
    fun addSsid(ssid: String): String
    val wifiNote: String
    val everythingStays: String

    // ---- Privacy & backup
    val storedOnly: String
    val storedOnlySub: String
    val keptTitle: String
    val keptItems: List<String>
    val neverKept: String
    val keepAfterReinstall: String
    val backupText: String
    val saveToFile: String
    val restoreFromFile: String
    val updatesNote: String
    val historyFilesTitle: String
    val historyFilesAuto: String
    val historyFilesText: String
    val saveHistoryNow: String
    fun msgHistorySaved(n: Int): String
    val weatherPrivacy: String

    // ---- Settings messages
    val msgAllowLocation: String
    val msgNoFix: String
    fun msgPlaceSaved(place: String, m: Int): String
    val msgVague: String
    val msgSettingsSaved: String
    val msgSaveFailed: String
    fun msgRestored(n: Int, days: Int): String
    val msgBackupDamaged: String
    val reinstalledTitle: String
    val reinstalledSub: String
    val msgNotSettings: String
    val msgBluetoothOff: String
    val msgNoDevice: String
    val msgReaderSaved: String
    val msgBadPhoto: String
    val msgConnectWifi: String
    fun msgWifiAdded(ssid: String): String
    fun msgWorkplaceSaved(m: Int?): String
    val msgLocationOff: String
    val msgBadCoords: String

    // ---- Export
    val exportTitle: String
    val period: String
    val periods: List<String>
    val daysLabel: String
    val insideLabel: String
    val report: String
    val nameOnReport: String
    val addHr: String
    val hrUses: String
    val hrFirst: String
    val reportNote: String
    val sharePdf: String
    val shareCsv: String
    val filesStay: String
    fun fileError(e: String): String

    // ---- Compare
    val compareTitle: String
    val compareIntroTitle: String
    val compareIntro: String
    val importHr: String
    val reading: String
    val whichColumn: String
    val headerRow: String
    val colDate: String
    val colIn: String
    val colLunchOut: String
    val colLunchIn: String
    val colOut: String
    val preview: String
    val noDates: String
    val importLabel: String
    fun column(n: Int): String
    fun daysInReport(n: Int): String
    val match: String
    val different: String
    val notInHr: String
    val notInHadir: String
    val shareComparison: String
    val importAnother: String
    val removeReport: String
    val hr: String
    fun checkLabel(raw: String): String
    fun previewRow(day: String, inT: String, lunchOut: String, lunchIn: String, outT: String): String
    val msgEmptyFile: String
    fun msgUnreadable(e: String): String
    val msgNoDatesFound: String
    fun msgImported(n: Int, file: String): String
    fun msgPdfFailed(e: String): String

    // ---- Notifications
    val chTracking: String
    val chTrackingDesc: String
    val chMoves: String
    val chMovesDesc: String
    val chLunch: String
    val chLunchDesc: String
    val chTarget: String
    val chTargetDesc: String
    val chMissed: String
    val chMissedDesc: String
    fun insideSince(t: String): String
    fun outsideSince(t: String): String
    val awayFromOffice: String
    fun youArrived(t: String): String
    fun youLeft(t: String): String
    val badgeRealTime: String
    val detectedWaiting: String
    val iBadged: String
    val lunchEndsSoon: String
    val lunchPassed: String
    val targetReached: String
    val didYouBadge: String
    fun lunchLeftText(n: Int): String
    fun lunchOutText(n: Int): String
    fun targetText(hm: String): String
    val missedText: String
    fun onTimeXp(xp: Int): String

    // ---- Widgets and tile
    val notArrived: String
    fun dayFinishedLeft(t: String): String
    fun timeLeft(hm: String): String
    fun until(t: String): String
    val timeLeftTitle: String
    val vsTargets: String
    val streakWidget: String
    val tileAdd: String
    val insideShort: String
    val outsideShort: String

    // ---- PDF / CSV report
    val rptTitle: String
    fun rptFooter(page: Int): String
    fun rptGenerated(t: String): String
    val rptHeads: List<String>
    val rptTotals: String
    fun rptInside(inside: String, target: String, balance: String): String
    fun rptDays(work: Int, present: Int, leave: Int, sick: Int, holidays: Int): String
    fun rptAverages(arrival: String, departure: String, lunch: String): String
    val rptManualNote: String
    val rptCompareTitle: String
    val rptCompareHeads: List<String>
    val rptShare: String
    fun rptIntegrity(ok: Boolean, count: Int): String
    val lockTitle: String
    val lockSubtitle: String
    val lockUnlock: String
    val appLockLabel: String
    val lockNeedsScreenLock: String

    // ---- Detection health (v2.6)
    val healthTitle: String
    val healthSubtitle: String
    val healthReady: String
    val healthBanner: String
    val hFix: String
    val hRecheck: String
    val hOpen: String
    fun hIssue(k: ma.qallidi.hadir.domain.health.DetectionHealth.Issue): Pair<String, String>
}
