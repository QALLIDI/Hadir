package ma.qallidi.hadir.i18n

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

/** App language setting (v2). SYSTEM follows the phone: French or Arabic if the phone uses them, otherwise English. */
enum class AppLanguage { SYSTEM, EN, FR, AR }

/** The three languages of Hadir v2 (DAT §10). Digits are always Western and times always 24 h. */
enum class Lang {
    EN, FR, AR;

    val rtl: Boolean get() = this == AR
}

/** SYSTEM follows the phone: French or Arabic when the phone uses them, English otherwise. */
fun AppLanguage.resolve(systemLanguage: String = Locale.getDefault().language): Lang = when (this) {
    AppLanguage.EN -> Lang.EN
    AppLanguage.FR -> Lang.FR
    AppLanguage.AR -> Lang.AR
    AppLanguage.SYSTEM -> when (systemLanguage) {
        "fr" -> Lang.FR
        "ar" -> Lang.AR
        else -> Lang.EN
    }
}

fun strings(lang: Lang): Strings = when (lang) {
    Lang.EN -> StringsEn
    Lang.FR -> StringsFr
    Lang.AR -> StringsAr
}

fun AppLanguage.strings(): Strings = strings(resolve())

/**
 * Dates, durations and counts for each language. Pure Kotlin (no Android), unit-tested.
 * Arabic month names are the Moroccan ones; java.time would give Levantine names.
 */
object Formats {
    private val monthsEn = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val monthsFr = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")
    private val monthsAr = listOf("يناير", "فبراير", "مارس", "أبريل", "ماي", "يونيو", "يوليوز", "غشت", "شتنبر", "أكتوبر", "نونبر", "دجنبر")
    private val shortEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val shortFr = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")

    private val daysEn = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    private val daysFr = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")
    private val daysAr = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
    private val dayShortEn = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val dayShortFr = listOf("lun.", "mar.", "mer.", "jeu.", "ven.", "sam.", "dim.")
    private val lettersEn = listOf("M", "T", "W", "T", "F", "S", "S")
    private val lettersFr = listOf("L", "M", "M", "J", "V", "S", "D")
    private val lettersAr = listOf("ن", "ث", "ع", "خ", "ج", "س", "ح")

    fun month(lang: Lang, m: Int): String = when (lang) {
        Lang.EN -> monthsEn[m - 1]
        Lang.FR -> monthsFr[m - 1]
        Lang.AR -> monthsAr[m - 1]
    }

    fun monthShort(lang: Lang, m: Int): String = when (lang) {
        Lang.EN -> shortEn[m - 1]
        Lang.FR -> shortFr[m - 1]
        Lang.AR -> monthsAr[m - 1]
    }

    fun weekday(lang: Lang, d: DayOfWeek): String = when (lang) {
        Lang.EN -> daysEn[d.value - 1]
        Lang.FR -> daysFr[d.value - 1]
        Lang.AR -> daysAr[d.value - 1]
    }

    fun weekdayShort(lang: Lang, d: DayOfWeek): String = when (lang) {
        Lang.EN -> dayShortEn[d.value - 1]
        Lang.FR -> dayShortFr[d.value - 1]
        Lang.AR -> daysAr[d.value - 1]
    }

    fun weekdayLetter(lang: Lang, d: DayOfWeek): String = when (lang) {
        Lang.EN -> lettersEn[d.value - 1]
        Lang.FR -> lettersFr[d.value - 1]
        Lang.AR -> lettersAr[d.value - 1]
    }

    /** "Thursday 17 December" · "Jeudi 17 décembre" · "الخميس 17 دجنبر". */
    fun dayLong(lang: Lang, d: LocalDate): String =
        "${weekday(lang, d.dayOfWeek)} ${d.dayOfMonth} ${month(lang, d.monthValue)}".capFirst(lang)

    /** "Thu 17" · "jeu. 17" · "الخميس 17". */
    fun dayShort(lang: Lang, d: LocalDate): String = "${weekdayShort(lang, d.dayOfWeek)} ${d.dayOfMonth}".capFirst(lang)

    /** "Thu 17 Dec" · "Jeu. 17 déc." · "الخميس 17 دجنبر". */
    fun dayShortMonth(lang: Lang, d: LocalDate): String =
        "${weekdayShort(lang, d.dayOfWeek)} ${d.dayOfMonth} ${monthShort(lang, d.monthValue)}".capFirst(lang)

    /** "17 Dec 2026" · "17 déc. 2026" · "17 دجنبر 2026". */
    fun date(lang: Lang, d: LocalDate): String = "${d.dayOfMonth} ${monthShort(lang, d.monthValue)} ${d.year}"

    /** "17 Dec" · "17 déc." · "17 دجنبر". */
    fun dateNoYear(lang: Lang, d: LocalDate): String = "${d.dayOfMonth} ${monthShort(lang, d.monthValue)}"

    /** "December 2026" · "Décembre 2026" · "دجنبر 2026". */
    fun monthYear(lang: Lang, m: YearMonth): String = "${month(lang, m.monthValue)} ${m.year}".capFirst(lang)

    fun time(t: LocalTime): String = "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

    /** Hours and minutes: "6h12" in English and French, "6:12" in Arabic. Negative values get a real minus sign. */
    fun hm(lang: Lang, minutes: Int): String {
        val m = kotlin.math.abs(minutes)
        val sign = if (minutes < 0) "−" else ""
        val sep = if (lang == Lang.AR) ":" else "h"
        return "$sign${m / 60}$sep${(m % 60).toString().padStart(2, '0')}"
    }

    fun signedHm(lang: Lang, minutes: Int): String = (if (minutes < 0) "−" else "+") + hm(lang, kotlin.math.abs(minutes))

    /**
     * Arabic counted nouns: 1 → [one], 2 → [two], 3–10 → [few] (plural), 11+ → [many] (singular accusative).
     * Returns the number and the noun, e.g. "9 أيام", "12 يومًا"; for 1 and 2 the noun alone ("يوم واحد", "يومان").
     */
    fun arCount(n: Int, one: String, two: String, few: String, many: String): String = when {
        n == 1 -> one
        n == 2 -> two
        n % 100 in 3..10 -> "$n $few"
        else -> "$n $many"
    }

    private fun String.capFirst(lang: Lang): String =
        if (lang == Lang.AR || isEmpty()) this else replaceFirstChar { it.uppercaseChar() }
}
