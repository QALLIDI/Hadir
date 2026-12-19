package ma.qallidi.hadir.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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

private val base = Typography()

/** v2 type scale: Urbanist titles + Inter body for English and French, Cairo for Arabic. Numbers keep [NumberStyle]. */
fun hadirTypography(lang: ma.qallidi.hadir.i18n.Lang): Typography {
    val head = if (lang.rtl) Cairo else Urbanist
    val body = if (lang.rtl) Cairo else Inter
    fun TextStyle.b() = copy(fontFamily = body)
    fun TextStyle.h() = copy(fontFamily = head, fontWeight = FontWeight.Bold)
    return Typography(
        displayLarge = base.displayLarge.h(),
        displayMedium = base.displayMedium.h(),
        displaySmall = base.displaySmall.h(),
        headlineLarge = TextStyle(fontFamily = head, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.3).sp),
        headlineMedium = base.headlineMedium.h(),
        headlineSmall = base.headlineSmall.h(),
        titleLarge = base.titleLarge.h(),
        titleMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        titleSmall = base.titleSmall.b(),
        bodyLarge = base.bodyLarge.b(),
        bodyMedium = TextStyle(fontFamily = body, fontSize = 14.sp),
        bodySmall = TextStyle(fontFamily = body, fontSize = 12.sp),
        labelLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        labelMedium = base.labelMedium.b(),
        labelSmall = base.labelSmall.b(),
    )
}

val HadirTypography = hadirTypography(ma.qallidi.hadir.i18n.Lang.EN)
