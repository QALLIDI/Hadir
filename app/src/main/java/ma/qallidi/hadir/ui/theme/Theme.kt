package ma.qallidi.hadir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Design tokens from DAT §9 (names match CLAUDE.md). No raw hex in screens. */
@Immutable
data class HadirColors(
    val sky: Brush,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val surface: Color,
    val card: Color,
    val line: Color,
    val border: Color,
    val track: Color,
    val inside: Color = Color(0xFF5B7CFA),
    val insideText: Color,
    val outside: Color = Color(0xFFFF9F43),
    val outsideText: Color,
    val insideContainer: Brush,
    val outsideContainer: Brush,
    val gold: Color = Color(0xFFE9B949),
    val button: Color,
    val buttonInk: Color,
    val navPill: Color,
    val navInk: Color,
)

private val Light = HadirColors(
    sky = Brush.verticalGradient(listOf(Color(0xFF9CC6F2), Color(0xFFD3E7FA), Color(0xFFF4F6FB))),
    ink = Color(0xFF0E1116), ink2 = Color(0xFF2B3240), muted = Color(0xFF5F6675),
    surface = Color(0xC7FFFFFF), card = Color(0xF2FFFFFF), line = Color(0x140F172A), border = Color(0x210F172A),
    track = Color(0x170F172A), insideText = Color(0xFF3557D6), outsideText = Color(0xFFB45309),
    insideContainer = Brush.linearGradient(listOf(Color(0xFFDCE6FF), Color(0xFFF0E4FF))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFFFFE7D6), Color(0xFFFFE0EC))),
    button = Color(0xFF0E1116), buttonInk = Color.White, navPill = Color(0xFF111318), navInk = Color(0x9EFFFFFF),
)

private val Dark = HadirColors(
    sky = Brush.verticalGradient(listOf(Color(0xFF16205A), Color(0xFF0F1536), Color(0xFF0B0D14))),
    ink = Color(0xFFF4F6FB), ink2 = Color(0xFFCBD2DE), muted = Color(0xFF9AA3B2),
    surface = Color(0x12FFFFFF), card = Color(0xEB1C1F2A), line = Color(0x14FFFFFF), border = Color(0x24FFFFFF),
    track = Color(0x1AFFFFFF), insideText = Color(0xFF9DB4FF), outsideText = Color(0xFFFFB47A),
    insideContainer = Brush.linearGradient(listOf(Color(0x4D5B7CFA), Color(0x2EBE78FF))),
    outsideContainer = Brush.linearGradient(listOf(Color(0x42FF9F43), Color(0x29FF6EA0))),
    button = Color.White, buttonInk = Color(0xFF0B0D14), navPill = Color(0xF51E212C), navInk = Color(0x99FFFFFF),
)

val LocalHadirColors = staticCompositionLocalOf { Light }

object Hadir {
    val colors: HadirColors @Composable get() = LocalHadirColors.current
}

@Composable
fun HadirTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Dark else Light
    val scheme = if (dark) {
        darkColorScheme(primary = c.inside, background = Color(0xFF0B0D14), surface = Color(0xFF1C1F2A))
    } else {
        lightColorScheme(primary = c.inside, background = Color(0xFFF4F6FB), surface = Color.White)
    }
    CompositionLocalProvider(LocalHadirColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = HadirTypography, content = content)
    }
}
