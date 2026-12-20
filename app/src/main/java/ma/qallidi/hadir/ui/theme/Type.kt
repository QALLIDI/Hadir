package ma.qallidi.hadir.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.LineHeightStyle
import ma.qallidi.hadir.R

/** Headings (design: Urbanist). */
val Urbanist = FontFamily(
    Font(R.font.urbanist_semibold, FontWeight.SemiBold),
    Font(R.font.urbanist_bold, FontWeight.Bold),
    Font(R.font.urbanist_extrabold, FontWeight.ExtraBold),
)

/** Body and numbers (design: Inter). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/** Arabic (design: Cairo), headings and body. */
val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_regular, FontWeight.Medium),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold),
)

val Headline = Urbanist

/**
 * Numbers use Inter's tabular figures so live timers never jump.
 * (Urbanist has no tabular digits, so it is kept for words.)
 */
val NumberStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")


/** v2 type scale: Urbanist titles + Inter body for English and French, Cairo for Arabic. Numbers keep [NumberStyle]. */
fun hadirTypography(lang: ma.qallidi.hadir.i18n.Lang): Typography {
    val head = if (lang.rtl) Cairo else Urbanist
    val body = if (lang.rtl) Cairo else Inter
    fun TextStyle.b() = copy(fontFamily = body)
    fun TextStyle.h() = copy(fontFamily = head, fontWeight = FontWeight.Bold)
    // Latin: Inter for everything people read (cleaner than Urbanist at small sizes), Urbanist only for big titles.
    // Arabic: Cairo needs more line height and no negative tracking.
    // Line height and tracking are relative (em), so a Text that only sets fontSize keeps tight, even lines
    // instead of inheriting the 24sp line height and 0.5sp tracking of Material's defaults.
    val lh = if (lang.rtl) 1.5 else 1.25
    fun st(f: FontFamily, w: FontWeight, size: Int, track: Double = 0.0) = TextStyle(
        fontFamily = f, fontWeight = w, fontSize = size.sp, lineHeight = lh.em,
        letterSpacing = if (lang.rtl) 0.em else (track / size).em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    return Typography(
        displayLarge = st(head, FontWeight.Bold, 44, -0.8),
        displayMedium = st(head, FontWeight.Bold, 36, -0.6),
        displaySmall = st(head, FontWeight.Bold, 30, -0.4),
        headlineLarge = st(head, FontWeight.Bold, 28, -0.4),
        headlineMedium = st(head, FontWeight.Bold, 24, -0.3),
        headlineSmall = st(head, FontWeight.Bold, 21, -0.2),
        titleLarge = st(head, FontWeight.Bold, 19, -0.1),
        titleMedium = st(body, FontWeight.SemiBold, 16),
        titleSmall = st(body, FontWeight.SemiBold, 14),
        bodyLarge = st(body, FontWeight.Normal, 15),
        bodyMedium = st(body, FontWeight.Normal, 14),
        bodySmall = st(body, FontWeight.Normal, 13),
        labelLarge = st(body, FontWeight.SemiBold, 14, 0.1),
        labelMedium = st(body, FontWeight.Medium, 13, 0.1),
        labelSmall = st(body, FontWeight.Medium, 12, 0.2),
    )
}

val HadirTypography = hadirTypography(ma.qallidi.hadir.i18n.Lang.EN)
