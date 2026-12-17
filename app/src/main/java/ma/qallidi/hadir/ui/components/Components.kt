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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.NumberStyle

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
        onBack?.let { TextButton(onClick = it) { Text("‹ Back", color = c.insideText) } }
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
    style: androidx.compose.ui.text.TextStyle = androidx.compose.ui.text.TextStyle.Default,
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
