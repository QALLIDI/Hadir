package ma.qallidi.hadir.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// TODO(M8): bundle Urbanist (headings/numbers) + Inter (body) in res/font, as in the design.
val Headline = FontFamily.Default

/** Numbers use tabular figures so live timers never jump. */
val NumberStyle = TextStyle(fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

val HadirTypography = Typography(
    headlineLarge = TextStyle(fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
)
