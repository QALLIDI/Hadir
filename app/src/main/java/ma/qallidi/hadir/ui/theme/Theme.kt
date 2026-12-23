package ma.qallidi.hadir.ui.theme

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ma.qallidi.hadir.domain.model.AppStyle
import ma.qallidi.hadir.i18n.Lang
import ma.qallidi.hadir.i18n.Strings
import ma.qallidi.hadir.i18n.StringsEn
import ma.qallidi.hadir.i18n.strings

/**
 * Hadir v2 design tokens (DAT §9): gold, coral and ink. "inside" is the gold family (at the office, primary
 * actions, XP), "outside" the coral family (outside, lunch, short days). No raw hex in screens.
 */
@Immutable
data class HadirColors(
    val bg: Color,
    val glowGold: Brush,
    val glowCoral: Brush,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val surface: Color,
    val card: Color,
    val line: Color,
    val border: Color,
    val track: Color,
    /** Gold fill (on-target dots, active tab, primary buttons). Text on it uses [onGold]. */
    val inside: Color,
    val insideText: Color,
    val outside: Color,
    val outsideText: Color,
    val insideContainer: Brush,
    val outsideContainer: Brush,
    val gold: Color,
    val onGold: Color,
    val goldTint: Color,
    val coralTint: Color,
    val hero: Brush,
    val button: Color,
    val buttonInk: Color,
    val navPill: Color,
    val navInk: Color,
    val dashed: Color,
    /** Selected tab of the bottom bar. */
    val navOn: Color,
    val navOnInk: Color,
    /** Soft shadow under cards; 0 = flat cards with a hairline only. */
    val cardShadow: Dp = 0.dp,
    /** Pastel backgrounds for small tiles, in turn; empty = plain cards. */
    val tiles: List<Color> = emptyList(),
    /** Far end of the day's progress bar, which starts at [gold]. */
    val barEnd: Color = outside,
    val cardRadius: Dp = 20.dp,
    /** "Entry" pills in the list of moves. */
    val entryTint: Color = goldTint,
    val entryText: Color = insideText,
    /** Colours for content on [hero], when the hero is too dark for the normal ones (see [OnHero]). */
    val onHero: HadirColors? = null,
) {
    fun tile(index: Int): Brush? = if (tiles.isEmpty()) null else SolidColor(tiles[index % tiles.size])
}

private val GoldDark = HadirColors(
    bg = Color(0xFF0E0D16),
    glowGold = Brush.radialGradient(listOf(Color(0x33F7B32B), Color.Transparent), center = Offset(0f, 0f), radius = 1100f),
    glowCoral = Brush.radialGradient(listOf(Color(0x2EEE6049), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 1000f),
    ink = Color(0xFFFBF6EE), ink2 = Color(0xFFD8D2CA), muted = Color(0xFFA9A3AE),
    surface = Color(0xFF1A1923), card = Color(0xFF262433), line = Color(0x14FFFFFF), border = Color(0x2EFFFFFF),
    track = Color(0x1AFFFFFF),
    inside = Color(0xFFF7B32B), insideText = Color(0xFFFFC94D),
    outside = Color(0xFFEE6049), outsideText = Color(0xFFF2735C),
    insideContainer = Brush.linearGradient(listOf(Color(0xFF2B2116), Color(0xFF1A1923))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFF2E1A1A), Color(0xFF1A1923))),
    gold = Color(0xFFF7B32B), onGold = Color(0xFF1A1206), goldTint = Color(0x26F7B32B), coralTint = Color(0x2BEE6049),
    hero = Brush.linearGradient(listOf(Color(0xFF2B2116), Color(0xFF1A1923))),
    button = Color(0xFFFBF6EE), buttonInk = Color(0xFF0E0D16),
    navPill = Color(0xFF1A1923), navInk = Color(0xFFA9A3AE),
    dashed = Color(0x47FFFFFF),
    navOn = Color(0xFFF7B32B), navOnInk = Color(0xFF1A1206),
)

private val GoldLight = HadirColors(
    bg = Color(0xFFFBF7EF),
    glowGold = Brush.radialGradient(listOf(Color(0x40F7B32B), Color.Transparent), center = Offset(0f, 0f), radius = 1100f),
    glowCoral = Brush.radialGradient(listOf(Color(0x30EE6049), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 1000f),
    ink = Color(0xFF16141F), ink2 = Color(0xFF3A3645), muted = Color(0xFF6B6575),
    surface = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF), line = Color(0x1416141F), border = Color(0x2616141F),
    track = Color(0x1416141F),
    inside = Color(0xFFF7B32B), insideText = Color(0xFF8A5A00),
    outside = Color(0xFFEE6049), outsideText = Color(0xFFB83A24),
    insideContainer = Brush.linearGradient(listOf(Color(0xFFFFF1D2), Color(0xFFFFFFFF))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFFFFE3DC), Color(0xFFFFFFFF))),
    gold = Color(0xFFF7B32B), onGold = Color(0xFF1A1206), goldTint = Color(0x33F7B32B), coralTint = Color(0x26EE6049),
    hero = Brush.linearGradient(listOf(Color(0xFFFFF1D2), Color(0xFFFFFFFF))),
    button = Color(0xFF16141F), buttonInk = Color(0xFFFBF6EE),
    navPill = Color(0xFF16141F), navInk = Color(0xB3FFFFFF),
    dashed = Color(0x5216141F),
    navOn = Color(0xFFF7B32B), navOnInk = Color(0xFF1A1206),
)

/** Velvet: the same design in deep burgundy, with a champagne accent and rose for "outside". Always dark. */
private val Velvet = HadirColors(
    bg = Color(0xFF16080F),
    glowGold = Brush.radialGradient(listOf(Color(0x73A3123F), Color.Transparent), center = Offset(0f, 0f), radius = 1200f),
    glowCoral = Brush.radialGradient(listOf(Color(0x596B2378), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 1100f),
    ink = Color(0xFFFCF2F0), ink2 = Color(0xFFE6D0D5), muted = Color(0xFFBFA0AB),
    surface = Color(0xFF2A1120), card = Color(0xFF38182B), line = Color(0x1AFFE4EC), border = Color(0x3DFFE4EC),
    track = Color(0x1FFFE4EC),
    inside = Color(0xFFE9C08A), insideText = Color(0xFFF2D3A6),
    outside = Color(0xFFEC5F88), outsideText = Color(0xFFFF8AAB),
    insideContainer = Brush.linearGradient(listOf(Color(0xFF611833), Color(0xFF2A1120))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFF5A1238), Color(0xFF2A1120))),
    gold = Color(0xFFE9C08A), onGold = Color(0xFF2A0F18), goldTint = Color(0x2BE9C08A), coralTint = Color(0x33EC5F88),
    hero = Brush.linearGradient(listOf(Color(0xFF6B1A38), Color(0xFF2F1224))),
    button = Color(0xFFFCF2F0), buttonInk = Color(0xFF2A0F18),
    navPill = Color(0xFF2A1120), navInk = Color(0xFFBFA0AB),
    dashed = Color(0x52FFE4EC),
    navOn = Color(0xFFE9C08A), navOnInk = Color(0xFF2A0F18),
)

/** Violet: white rounded cards on lavender, a saturated violet hero with white text, green entries. Always light. */
private val VioletBase = HadirColors(
    bg = Color(0xFFF1F0F8),
    glowGold = Brush.radialGradient(listOf(Color(0x247A00E6), Color.Transparent), center = Offset(0f, 0f), radius = 1100f),
    glowCoral = Brush.radialGradient(listOf(Color(0x1A9A3FFF), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 1000f),
    ink = Color(0xFF17131F), ink2 = Color(0xFF403A4D), muted = Color(0xFF676172),
    surface = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF), line = Color(0x1217131F), border = Color(0x4D7A00E6),
    track = Color(0x147A00E6),
    inside = Color(0xFF7A00E6), insideText = Color(0xFF6B00CC),
    outside = Color(0xFFD6275A), outsideText = Color(0xFFB91C4A),
    insideContainer = Brush.linearGradient(listOf(Color(0xFFEEDFFF), Color(0xFFFFFFFF))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFFFFE3EB), Color(0xFFFFFFFF))),
    gold = Color(0xFF7A00E6), onGold = Color(0xFFFFFFFF), goldTint = Color(0x1F7A00E6), coralTint = Color(0x1FD6275A),
    hero = Brush.linearGradient(listOf(Color(0xFF8E30FA), Color(0xFF7414DB), Color(0xFF5600A3))),
    button = Color(0xFF17131F), buttonInk = Color(0xFFFFFFFF),
    navPill = Color(0xFFFFFFFF), navInk = Color(0xFF6F697B),
    dashed = Color(0x5217131F),
    navOn = Color(0xFF7A00E6), navOnInk = Color(0xFFFFFFFF),
    cardShadow = 3.dp,
    cardRadius = 26.dp,
    entryTint = Color(0xFFE3F6EA), entryText = Color(0xFF0B7538),
)

private val Violet = VioletBase.copy(
    onHero = VioletBase.copy(
        ink = Color(0xFFFFFFFF), ink2 = Color(0xFFF5EBFF), muted = Color(0xFFEFE2FF),
        surface = Color(0xFF7414DB), line = Color(0x33FFFFFF), border = Color(0x80FFFFFF), track = Color(0x38FFFFFF),
        inside = Color(0xFFFFFFFF), insideText = Color(0xFFFFFFFF), outsideText = Color(0xFFFFFFFF),
        gold = Color(0xFFFFFFFF), onGold = Color(0xFF5600A3), goldTint = Color(0x30FFFFFF), coralTint = Color(0x30FFFFFF),
        barEnd = Color(0xFFE0C4FF),
    ),
)

/** Azure: white cards with soft shadows, blue accent, pastel tiles. Always light. */
private val Azure = HadirColors(
    bg = Color(0xFFF7F9FD),
    glowGold = Brush.radialGradient(listOf(Color(0x1F2563EB), Color.Transparent), center = Offset(0f, 0f), radius = 1100f),
    glowCoral = Brush.radialGradient(listOf(Color(0x147C6CF0), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 1000f),
    ink = Color(0xFF16223B), ink2 = Color(0xFF3D4A66), muted = Color(0xFF56627C),
    surface = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF), line = Color(0x120F2A5C), border = Color(0x662563EB),
    track = Color(0x140F2A5C),
    inside = Color(0xFF2563EB), insideText = Color(0xFF1D4ED8),
    outside = Color(0xFFC94F0E), outsideText = Color(0xFFA83D06),
    insideContainer = Brush.linearGradient(listOf(Color(0xFFDCE8FF), Color(0xFFF4F8FF))),
    outsideContainer = Brush.linearGradient(listOf(Color(0xFFFFEBDC), Color(0xFFFFFFFF))),
    gold = Color(0xFF2563EB), onGold = Color(0xFFFFFFFF), goldTint = Color(0x1A2563EB), coralTint = Color(0x1FF97316),
    hero = Brush.linearGradient(listOf(Color(0xFFF1F6FF), Color(0xFFDCE8FF))),
    button = Color(0xFF16223B), buttonInk = Color(0xFFFFFFFF),
    navPill = Color(0xFFFFFFFF), navInk = Color(0xFF66738E),
    dashed = Color(0x5216223B),
    navOn = Color(0xFFE3EDFF), navOnInk = Color(0xFF1D4ED8),
    cardShadow = 6.dp,
    barEnd = Color(0xFF60A5FA),
    tiles = listOf(Color(0xFFE8F6F0), Color(0xFFE1EDFD), Color(0xFFFFF4E3), Color(0xFFEFECFD)),
)

/** [dark] only matters for the original look: Velvet is always dark, Violet and Azure always light. */
fun paletteOf(style: AppStyle, dark: Boolean): HadirColors = when (style) {
    AppStyle.GOLD -> if (dark) GoldDark else GoldLight
    AppStyle.VELVET -> Velvet
    AppStyle.VIOLET -> Violet
    AppStyle.AZURE -> Azure
}

fun AppStyle.isDark(modeDark: Boolean): Boolean = when (this) {
    AppStyle.GOLD -> modeDark
    AppStyle.VELVET -> true
    AppStyle.VIOLET -> false
    AppStyle.AZURE -> false
}

val LocalHadirColors = staticCompositionLocalOf { GoldDark }
val LocalStrings = staticCompositionLocalOf<Strings> { StringsEn }

object Hadir {
    val colors: HadirColors @Composable get() = LocalHadirColors.current
    val strings: Strings @Composable get() = LocalStrings.current
    val lang: Lang @Composable get() = LocalStrings.current.lang
}

@Composable
fun HadirTheme(dark: Boolean = isSystemInDarkTheme(), style: AppStyle = AppStyle.GOLD, lang: Lang = Lang.EN, content: @Composable () -> Unit) {
    val c = paletteOf(style, dark)
    val scheme = if (style.isDark(dark)) {
        darkColorScheme(
            primary = c.gold, onPrimary = c.onGold, secondary = c.outside,
            background = c.bg, surface = c.card, onSurface = c.ink, onSurfaceVariant = c.muted, outline = c.border,
        )
    } else {
        lightColorScheme(
            primary = c.gold, onPrimary = c.onGold, secondary = c.outside,
            background = c.bg, surface = Color.White, onSurface = c.ink, onSurfaceVariant = c.muted, outline = c.border,
        )
    }
    CompositionLocalProvider(
        LocalHadirColors provides c,
        LocalStrings provides strings(lang),
        LocalLayoutDirection provides if (lang.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalDensity provides fittedDensity(),
    ) {
        MaterialTheme(colorScheme = scheme, typography = hadirTypography(lang), content = content)
    }
}

/** Wrap a card painted with [HadirColors.hero]: inside, `Hadir.colors` are readable on it. */
@Composable
fun OnHero(content: @Composable () -> Unit) {
    val c = Hadir.colors
    CompositionLocalProvider(LocalHadirColors provides (c.onHero ?: c), content = content)
}

/**
 * Text that fits the phone (reference: Honor X8a, 6.7", ~392 dp wide).
 * - The system font size can make text smaller, never bigger than the design (big text broke tiles and chips).
 * - On narrower screens (big "display size") text shrinks a little, down to 88 %.
 */
@Composable
private fun fittedDensity(): Density {
    val d = LocalDensity.current
    val width = LocalConfiguration.current.screenWidthDp.coerceAtLeast(1)
    val widthFactor = (width / 392f).coerceIn(0.88f, 1f)
    // Text is drawn at the design size: a larger system font would wrap tiles, chips and the nav pill.
    val scale = d.fontScale.coerceIn(0.85f, 1f) * widthFactor
    return Density(d.density, scale)
}
