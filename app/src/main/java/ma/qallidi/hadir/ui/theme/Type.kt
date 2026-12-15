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

val Headline = Urbanist

/**
 * Numbers use Inter's tabular figures so live timers never jump.
 * (Urbanist has no tabular digits, so it is kept for words.)
 */
val NumberStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

private val base = Typography()

private fun TextStyle.inter() = copy(fontFamily = Inter)
private fun TextStyle.urbanist() = copy(fontFamily = Urbanist, fontWeight = FontWeight.Bold)

val HadirTypography = Typography(
    displayLarge = base.displayLarge.urbanist(),
    displayMedium = base.displayMedium.urbanist(),
    displaySmall = base.displaySmall.urbanist(),
    headlineLarge = TextStyle(fontFamily = Urbanist, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.4).sp),
    headlineMedium = base.headlineMedium.urbanist(),
    headlineSmall = base.headlineSmall.urbanist(),
    titleLarge = base.titleLarge.urbanist(),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = base.titleSmall.inter(),
    bodyLarge = base.bodyLarge.inter(),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = Inter, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = base.labelMedium.inter(),
    labelSmall = base.labelSmall.inter(),
)
