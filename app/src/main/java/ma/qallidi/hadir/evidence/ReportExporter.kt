package ma.qallidi.hadir.evidence

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import ma.qallidi.hadir.domain.engine.Csv
import ma.qallidi.hadir.domain.engine.DayComparison
import ma.qallidi.hadir.domain.engine.DayPlanner
import ma.qallidi.hadir.domain.engine.HrStatus
import ma.qallidi.hadir.domain.model.DayRecord
import ma.qallidi.hadir.domain.model.DayType
import ma.qallidi.hadir.domain.model.PresenceEvent
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import ma.qallidi.hadir.i18n.Formats
import ma.qallidi.hadir.i18n.Strings
import ma.qallidi.hadir.i18n.StringsEn
import java.util.Locale

data class ExportRequest(
    val from: LocalDate,
    val to: LocalDate,
    val name: String,
    val days: List<DayRecord>,
    val events: List<PresenceEvent>,
    val comparison: List<DayComparison>?,
)

/** Evidence files (DAT §6.5). Written to cache/exports and shared through FileProvider; nothing is uploaded. */
object ReportExporter {

    private val dayFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val hm = DateTimeFormatter.ofPattern("HH:mm")
    private val stamp = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val fileStamp = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun pdf(context: Context, r: ExportRequest, zone: ZoneId, s: Strings = StringsEn, integrity: String? = null): File {
        fun day(d: java.time.LocalDate) = "${Formats.weekdayShort(s.lang, d.dayOfWeek)} ${d.format(dayFmt)}"
        val file = target(context, r, "pdf")
        val doc = PdfDocument()
        val w = 595
        val h = 842
        val m = 36f
        val text = Paint().apply { isAntiAlias = true; textSize = 8.5f; color = Color.rgb(14, 17, 22) }
        val bold = Paint(text).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val muted = Paint(text).apply { color = Color.rgb(95, 102, 117) }
        val title = Paint(bold).apply { textSize = 16f }
        val line = Paint().apply { color = Color.rgb(220, 224, 232); strokeWidth = 0.6f }
        val accent = Paint().apply { color = Color.rgb(247, 179, 43) }

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun footer() {
            val p = page ?: return
            p.canvas.drawText(s.rptFooter(pageNo), m, h - 20f, muted)
            doc.finishPage(p)
            page = null
        }

        fun newPage() {
            footer()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
            y = m
        }

        fun ensure(space: Float) {
            if (page == null || y + space > h - 40f) newPage()
        }

        // Header
        newPage()
        val c0 = requireNotNull(page).canvas
        c0.drawRect(m, y, m + 4f, y + 34f, accent)
        c0.drawText(s.rptTitle, m + 12f, y + 14f, title)
        val who = r.name.ifBlank { "—" }
        c0.drawText("$who · ${r.from.format(dayFmt)} → ${r.to.format(dayFmt)}", m + 12f, y + 30f, muted)
        c0.drawText(s.rptGenerated(LocalDateTime.now(zone).format(stamp)), w - m - 140f, y + 14f, muted)
        y += 54f

        // Day table
        val cols = floatArrayOf(m, m + 92f, m + 150f, m + 190f, m + 240f, m + 290f, m + 330f, m + 380f, m + 430f, m + 475f)
        val heads = s.rptHeads
        fun row(values: List<String>, paint: Paint) {
            ensure(14f)
            val c = requireNotNull(page).canvas
            values.forEachIndexed { i, v -> c.drawText(v, cols[i], y, paint) }
            c.drawLine(m, y + 4f, w - m, y + 4f, line)
            y += 14f
        }
        row(heads, bold)
        r.days.forEach { d ->
            val notes = buildList {
                if (d.manualEvents > 0) add(s.manualCount(d.manualEvents))
                if (d.missingExit) add(s.noExit)
                if (d.endedEarly) add(s.endedEarlyChip)
                d.plan.holidayName?.let { add(it) }
            }.joinToString(", ")
            row(
                listOf(
                    day(d.date), s.dayType(d.plan.type), t(d.firstIn), t(d.lunchOut), t(d.lunchIn), t(d.lastOut),
                    hhmm(d.insideMinutes), if (d.plan.targetMinutes > 0) hhmm(d.plan.targetMinutes) else "",
                    if (d.plan.type == DayType.WORK) signed(d.balanceMinutes) else "", notes.take(28),
                ),
                text,
            )
        }

        // Totals
        val tot = DayPlanner.totals(r.days)
        ensure(70f)
        y += 10f
        val c1 = requireNotNull(page).canvas
        c1.drawText(s.rptTotals, m, y, bold)
        y += 14f
        listOf(
            s.rptInside(hhmm(tot.insideMinutes), hhmm(tot.targetMinutes), signed(tot.balanceMinutes)),
            s.rptDays(tot.workDays, tot.daysPresent, tot.leaveDays, tot.sickDays, tot.holidays),
            s.rptAverages(t(tot.avgArrival), t(tot.avgDeparture), tot.avgLunchMinutes?.let { s.minutes(it) } ?: "—"),
        ).forEach { line ->
            requireNotNull(page).canvas.drawText(line, m, y, text)
            y += 13f
        }
        requireNotNull(page).canvas.drawText(s.rptManualNote, m, y, muted)
        y += 13f
        integrity?.let { requireNotNull(page).canvas.drawText(it, m, y, muted); y += 13f }

        // Comparison with HR
        r.comparison?.takeIf { it.isNotEmpty() }?.let { comp ->
            ensure(40f)
            y += 12f
            requireNotNull(page).canvas.drawText(s.rptCompareTitle, m, y, bold)
            y += 16f
            val ccols = floatArrayOf(m, m + 92f, m + 160f, m + 250f, m + 340f, m + 430f)
            fun crow(values: List<String>, paint: Paint) {
                ensure(14f)
                val c = requireNotNull(page).canvas
                values.forEachIndexed { i, v -> c.drawText(v, ccols[i], y, paint) }
                c.drawLine(m, y + 4f, w - m, y + 4f, line)
                y += 14f
            }
            crow(s.rptCompareHeads, bold)
            comp.forEach { dc ->
                fun pair(label: String) = dc.checks.firstOrNull { it.label == label }?.let { "${t(it.hr)} / ${t(it.app)}" } ?: "—"
                val lunch = dc.checks.filter { it.label.startsWith("Lunch") }
                    .joinToString("  ") { "${t(it.hr)}/${t(it.app)}" }.ifBlank { "—" }
                crow(
                    listOf(day(dc.day), s.hrStatus(dc.status), pair("In"), lunch, pair("Out"),
                        if (dc.status == HrStatus.DIFF) s.minutes(dc.worstDiffMinutes.toInt()) else ""),
                    text,
                )
            }
        }

        footer()
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Two sections in one file: one line per day, then one line per entry/exit. `;` for French Excel. */
    fun csv(context: Context, r: ExportRequest, zone: ZoneId): File {
        val file = target(context, r, "csv")
        val sb = StringBuilder("﻿")
        fun line(vararg v: String) = sb.append(v.joinToString(";") { Csv.escape(it) }).append("\r\n")
        line("date", "type", "first_in", "lunch_out", "lunch_in", "last_out", "inside_min", "target_min", "balance_min", "manual_events", "missing_exit", "holiday")
        r.days.forEach { d ->
            line(
                d.date.toString(), d.plan.type.name, t(d.firstIn, ""), t(d.lunchOut, ""), t(d.lunchIn, ""), t(d.lastOut, ""),
                d.insideMinutes.toString(), d.plan.targetMinutes.toString(), d.balanceMinutes.toString(),
                d.manualEvents.toString(), d.missingExit.toString(), d.plan.holidayName.orEmpty(),
            )
        }
        sb.append("\r\n")
        line("date", "time", "direction", "badge_time", "sources", "manual", "reason")
        r.events.sortedBy { it.at }.forEach { e ->
            val z = e.at.atZone(zone)
            line(
                z.toLocalDate().toString(), z.toLocalTime().withNano(0).toString(), e.direction.name,
                e.badgeAt?.atZone(zone)?.toLocalTime()?.withNano(0)?.toString().orEmpty(),
                e.sources.joinToString("+") { it.name }, e.manual.toString(), e.reason.orEmpty(),
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun share(context: Context, file: File, mime: String, title: String = "Share") {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "$title ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun target(context: Context, r: ExportRequest, ext: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only the latest export is kept
        return File(dir, "Hadir_${r.from.format(fileStamp)}-${r.to.format(fileStamp)}.$ext")
    }

    private fun t(time: LocalTime?, empty: String = "—") = time?.format(hm) ?: empty
    private fun hhmm(min: Int) = "${min / 60}h${(min % 60).toString().padStart(2, '0')}"
    private fun signed(min: Int) = (if (min < 0) "−" else "+") + hhmm(kotlin.math.abs(min))
}

fun DayType.label() = when (this) {
    DayType.WORK -> "Work"
    DayType.REMOTE -> "Remote"
    DayType.LEAVE -> "Leave"
    DayType.SICK -> "Sick"
    DayType.HOLIDAY -> "Holiday"
    DayType.OFF -> "Off"
}

fun HrStatus.label() = when (this) {
    HrStatus.MATCH -> "Match"
    HrStatus.DIFF -> "Difference"
    HrStatus.MISSING_IN_HR -> "Not in HR"
    HrStatus.MISSING_IN_APP -> "Not in Hadir"
}
