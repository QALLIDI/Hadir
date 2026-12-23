package ma.qallidi.hadir.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle

/** The theme's card shadow; does nothing in the flat themes. */
@Composable
fun Modifier.softShadow(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val c = Hadir.colors
    if (c.cardShadow == 0.dp) return this
    val tint = c.gold.copy(alpha = 0.35f)
    return this.shadow(c.cardShadow, shape, ambientColor = tint, spotColor = tint)
}

/** Scrollable screen body with the standard title. */
@Composable
fun HadirScreen(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Hadir.colors
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = rememberScreenSpec().gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        onBack?.let { BackLink(it) }
        subtitle?.let { Text(it, color = c.muted, fontSize = 13.sp) }
        Text(title, style = MaterialTheme.typography.headlineLarge, color = c.ink)
        content()
    }
}

@Composable
fun HadirCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .softShadow(RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Hadir.colors.surface)
            .border(1.dp, Hadir.colors.line, RoundedCornerShape(22.dp)),
    ) { content() }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Hadir.colors.ink)
        subtitle?.let { Text(it, fontSize = 12.sp, color = Hadir.colors.muted) }
    }
}

/** Small figure with a label, used in summary grids. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Hadir.colors.ink) {
    Column(modifier.padding(end = 4.dp)) {
        FitText(label, fontSize = 12.sp, color = Hadir.colors.muted)
        FitText(value, fontSize = 18.sp, style = NumberStyle, color = color)
    }
}

@Composable
fun StatRow(vararg stats: Pair<String, String>) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
        stats.forEach { (l, v) -> Stat(l, v, Modifier.weight(1f)) }
    }
}

fun hm(minutes: Int): String = "${minutes / 60}h${(kotlin.math.abs(minutes) % 60).toString().padStart(2, '0')}"

fun signedHm(minutes: Int): String = (if (minutes < 0) "−" else "+") + hm(kotlin.math.abs(minutes))

/** Hours:minutes in the app language ("6h12", Arabic "6:12"). */
@Composable
fun hmL(minutes: Int): String = ma.qallidi.hadir.i18n.Formats.hm(Hadir.lang, minutes)

@Composable
fun signedHmL(minutes: Int): String = ma.qallidi.hadir.i18n.Formats.signedHm(Hadir.lang, minutes)

fun hhmm(t: java.time.LocalTime?): String = t?.let { ma.qallidi.hadir.i18n.Formats.time(it) } ?: "—"

/** "‹ Back" with a mirrored arrow in Arabic. */
@Composable
fun BackLink(onBack: () -> Unit) {
    val c = Hadir.colors
    TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowLeft, null,
            tint = c.insideText, modifier = Modifier.size(22.dp),
        )
        Text(Hadir.strings.back, color = c.insideText, fontWeight = FontWeight.SemiBold)
    }
}

/** v2 card: surface, hairline border, the theme's corners (20 dp in the original). */
@Composable
fun V2Card(modifier: Modifier = Modifier, brush: androidx.compose.ui.graphics.Brush? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Hadir.colors
    val shape = RoundedCornerShape(c.cardRadius)
    Column(
        modifier
            .fillMaxWidth()
            .softShadow(shape)
            .clip(shape)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(c.surface))
            .border(1.dp, c.line, shape),
        content = content,
    )
}

/** Small grey section title above a card. */
@Composable
fun SectionLabel(text: String, trailing: String? = null) {
    val c = Hadir.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, color = c.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Filled pill used for status, XP and chips. */
@Composable
fun Pill(text: String, fg: Color, bg: Color, modifier: Modifier = Modifier, dot: Boolean = false, dashed: Boolean = false) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .clip(shape)
            .background(bg)
            .then(if (dashed) Modifier.border(1.dp, Hadir.colors.dashed, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(fg))
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        }
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Rounded progress bar; fills from the start side (right in Arabic). */
@Composable
fun Bar(progress: Float, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 10.dp, fill: androidx.compose.ui.graphics.Brush? = null) {
    val c = Hadir.colors
    val shape = RoundedCornerShape(999.dp)
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(c.track)) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .clip(shape)
                .background(fill ?: androidx.compose.ui.graphics.SolidColor(c.gold)),
        )
    }
}

enum class ButtonKind { PRIMARY, GOLD, OUTLINE }

/** v2 button: 48 dp, 16 dp corners. PRIMARY = ink on light, GOLD = main action, OUTLINE = secondary. */
@Composable
fun HButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    enabled: Boolean = true,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val c = Hadir.colors
    val shape = RoundedCornerShape(16.dp)
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        icon?.let {
            androidx.compose.material3.Icon(it, null, modifier = Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
    }
    when (kind) {
        ButtonKind.OUTLINE -> androidx.compose.material3.OutlinedButton(
            onClick = onClick, enabled = enabled, shape = shape,
            border = androidx.compose.foundation.BorderStroke(1.dp, c.border),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = c.ink),
            modifier = modifier.fillMaxWidth().height(48.dp), content = content,
        )
        else -> androidx.compose.material3.Button(
            onClick = onClick, enabled = enabled, shape = shape,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = if (kind == ButtonKind.GOLD) c.gold else c.button,
                contentColor = if (kind == ButtonKind.GOLD) c.onGold else c.buttonInk,
            ),
            modifier = modifier.fillMaxWidth().height(48.dp), content = content,
        )
    }
}

/**
 * Screen metrics for responsive layout. The Honor X8a is ~392 dp wide; a larger system font or display size
 * leaves less room, so "compact" switches to tighter gutters and smaller fixed elements.
 */
data class ScreenSpec(val widthDp: Int, val fontScale: Float) {
    val compact: Boolean get() = widthDp < 400 || fontScale > 1.1f
    val gutter get() = if (compact) 14.dp else 18.dp
}

@Composable
fun rememberScreenSpec(): ScreenSpec {
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    return androidx.compose.runtime.remember(conf.screenWidthDp, density.fontScale) {
        ScreenSpec(conf.screenWidthDp, density.fontScale)
    }
}

/**
 * One-line text that shrinks (down to [minFontSize]) instead of wrapping or being cut, for numbers and short
 * labels in tight spots. Hidden until it fits, so it never flashes at the wrong size.
 */
@Composable
fun FitText(
    text: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Hadir.colors.ink,
    style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    minFontSize: androidx.compose.ui.unit.TextUnit = 9.sp,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
) {
    var scale by androidx.compose.runtime.remember(text, fontSize) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    var ready by androidx.compose.runtime.remember(text, fontSize) { androidx.compose.runtime.mutableStateOf(false) }
    Text(
        text,
        modifier.drawWithContent { if (ready) drawContent() },
        color = color,
        fontSize = fontSize * scale,
        fontWeight = fontWeight,
        style = style,
        maxLines = 1,
        softWrap = false,
        textAlign = textAlign,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && fontSize * scale > minFontSize) scale *= 0.9f else ready = true
        },
    )
}
