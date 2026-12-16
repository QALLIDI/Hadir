package ma.qallidi.hadir.ui.theme

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import ma.qallidi.hadir.R
import ma.qallidi.hadir.domain.model.Weather
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The design's animated weather sky (real cloud, rain, fog and star textures), drawn on one Canvas.
 * Only the draw phase reads the clock, so animation never recomposes the screen. With system animations
 * turned off, the sky stays still.
 */
@Composable
fun WeatherSky(weather: Weather, dark: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val time = remember { mutableFloatStateOf(0f) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) withFrameMillis { time.floatValue = (it - start) / 1000f }
        }
    }

    val fair = img(R.drawable.sky_clouds_fair)
    val over = img(R.drawable.sky_clouds_overcast)
    val rain = img(R.drawable.sky_clouds_rain)
    val storm = img(R.drawable.sky_clouds_storm)
    val fog = img(R.drawable.sky_fog)
    val stars = img(R.drawable.sky_stars)
    val rainFar = img(R.drawable.sky_rain_far)
    val rainNear = img(R.drawable.sky_rain_near)
    val dim = remember { dimFilter() }

    Canvas(modifier.fillMaxSize()) {
        val t = time.floatValue
        drawRect(baseBrush(weather, dark, size.height))
        when (weather) {
            Weather.SUNNY -> if (!dark) {
                sun(t)
                panLayer(fair, top = 40f, h = 360f, tile = 1170f, dur = 260f, t = t, alpha = 0.55f)
                panLayer(fair, top = -10f, h = 380f, tile = 780f, dur = 150f, t = t)
            } else {
                tiled(stars, tile = 780f, t = t, dur = 0f, vx = 0f, vy = 0f, alpha = 1f)
                val twinkle = 0.25f + 0.65f * wave(t, 5f)
                tiled(stars, tile = 520f, t = t, dur = 0f, vx = 0f, vy = 0f, alpha = twinkle, ox = 130f, oy = 90f)
                moon(t)
            }
            Weather.CLOUDY -> {
                val f = if (dark) dim else null
                panLayer(over, top = 30f, h = 560f, tile = 1170f, dur = 240f, t = t, alpha = 0.7f, filter = f)
                panLayer(over, top = -20f, h = 580f, tile = 780f, dur = 150f, t = t, filter = f)
            }
            Weather.RAINY, Weather.STORMY -> {
                val stormy = weather == Weather.STORMY
                val clouds = if (stormy) storm else rain
                val f = if (dark) dim else null
                panLayer(clouds, top = 20f, h = 600f, tile = 1170f, dur = 200f, t = t, alpha = 0.8f, filter = f)
                panLayer(clouds, top = -30f, h = 620f, tile = 780f, dur = if (stormy) 80f else 120f, t = t, filter = f)
                tiled(rainFar, tile = 200f, t = t, dur = if (stormy) 0.4f else 0.55f, vx = -44f, vy = 200f, alpha = if (dark) 0.35f else 0.55f)
                tiled(rainNear, tile = 260f, t = t, dur = if (stormy) 0.28f else 0.38f, vx = -56f, vy = 260f, alpha = if (dark) 0.4f else 0.6f)
                if (stormy) flash(t)
            }
            Weather.FOGGY -> {
                panLayer(fog, top = 0f, h = 520f, tile = 1170f, dur = 200f, t = t, alpha = if (dark) 0.12f else 0.85f)
                panLayer(fog, top = 260f, h = 560f, tile = 780f, dur = 120f, t = t, alpha = if (dark) 0.1f else 0.75f)
                panLayer(fog, top = 520f, h = 420f, tile = 1170f, dur = 170f, t = t, alpha = if (dark) 0.08f else 0.6f, reverse = true)
            }
        }
        if (!dark) {
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent), endY = 190f * density),
                size = Size(size.width, 190f * density),
            )
        }
    }
}

@Composable
private fun img(@DrawableRes id: Int): ImageBitmap = ImageBitmap.imageResource(id)

/** CSS `brightness(0.32) saturate(0.7)` for clouds at night. */
private fun dimFilter(): ColorFilter {
    val m = ColorMatrix().apply { setToSaturation(0.7f) }
    val b = ColorMatrix().apply { setToScale(0.32f, 0.32f, 0.32f, 1f) }
    m.timesAssign(b)
    return ColorFilter.colorMatrix(m)
}

private fun baseBrush(w: Weather, dark: Boolean, h: Float): Brush {
    fun g(vararg stops: Pair<Float, Long>) = Brush.verticalGradient(
        *stops.map { it.first to Color(it.second) }.toTypedArray(),
        endY = h,
    )
    return if (!dark) {
        when (w) {
            Weather.SUNNY -> g(0f to 0xFF5E9FE6, 0.30f to 0xFF93C3F0, 0.58f to 0xFFD3E7FA, 0.85f to 0xFFF4F6FB)
            Weather.CLOUDY -> g(0f to 0xFF98A9C0, 0.42f to 0xFFC6D0DE, 0.82f to 0xFFEBEEF3)
            Weather.RAINY -> g(0f to 0xFF74839A, 0.40f to 0xFFA9B5C6, 0.85f to 0xFFDFE4EB)
            Weather.STORMY -> g(0f to 0xFF454C63, 0.38f to 0xFF737C93, 0.85f to 0xFFC4CAD5)
            Weather.FOGGY -> g(0f to 0xFFBCC3CD, 0.45f to 0xFFD8DDE4, 0.85f to 0xFFF1F2F4)
        }
    } else {
        when (w) {
            Weather.SUNNY -> g(0f to 0xFF0B1238, 0.40f to 0xFF0C1230, 1f to 0xFF0A0C16)
            Weather.CLOUDY -> g(0f to 0xFF1A2131, 0.50f to 0xFF121722, 1f to 0xFF0B0D14)
            Weather.RAINY -> g(0f to 0xFF121D2C, 0.55f to 0xFF0E151F, 1f to 0xFF0A0D13)
            Weather.STORMY -> g(0f to 0xFF17172C, 0.55f to 0xFF0F101B, 1f to 0xFF090A10)
            Weather.FOGGY -> g(0f to 0xFF20242E, 0.55f to 0xFF161922, 1f to 0xFF0D0F15)
        }
    }
}

/** 0→1→0 smooth wave with the given period (CSS ease-in-out keyframes 0%, 50%, 100%). */
private fun wave(t: Float, period: Float): Float = (0.5f - 0.5f * cos(2 * PI * (t / period)).toFloat())

/** A band of clouds/fog repeated horizontally and panning left by one tile per [dur] seconds. Sizes in dp. */
private fun DrawScope.panLayer(
    image: ImageBitmap,
    top: Float,
    h: Float,
    tile: Float,
    dur: Float,
    t: Float,
    alpha: Float = 1f,
    filter: ColorFilter? = null,
    reverse: Boolean = false,
) {
    val d = density
    val tw = tile * d
    val th = tw * image.height / image.width
    val y = top * d
    var phase = (t % dur) / dur
    if (reverse) phase = 1f - phase
    var x = -phase * tw
    clipRect(top = y, bottom = y + h * d) {
        while (x < size.width) {
            drawImage(
                image, srcOffset = IntOffset.Zero, srcSize = IntSize(image.width, image.height),
                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()), dstSize = IntSize(ceil(tw).toInt() + 1, th.roundToInt()),
                alpha = alpha, colorFilter = filter,
            )
            x += tw
        }
    }
}

/** A texture repeated in both directions, moving by (vx, vy) dp every [dur] seconds (0 = still). */
private fun DrawScope.tiled(
    image: ImageBitmap,
    tile: Float,
    t: Float,
    dur: Float,
    vx: Float,
    vy: Float,
    alpha: Float,
    ox: Float = 0f,
    oy: Float = 0f,
) {
    val d = density
    val tw = tile * d
    val th = tw * image.height / image.width
    val phase = if (dur > 0f) (t % dur) / dur else 0f
    val sx = ox * d + vx * d * phase
    val sy = oy * d + vy * d * phase
    // Start one tile before the visible area so movement never shows a gap.
    val x0 = sx - ceil(sx / tw) * tw - tw
    val y0 = sy - ceil(sy / th) * th - th
    var y = y0
    while (y < size.height) {
        var x = x0
        while (x < size.width) {
            drawImage(
                image, srcOffset = IntOffset.Zero, srcSize = IntSize(image.width, image.height),
                dstOffset = IntOffset(floor(x).toInt(), floor(y).toInt()), dstSize = IntSize(ceil(tw).toInt() + 1, ceil(th).toInt() + 1),
                alpha = alpha,
            )
            x += tw
        }
        y += th
    }
}

/** Sun glow in the top-right corner, gently pulsing (7 s). */
private fun DrawScope.sun(t: Float) {
    val d = density
    val r = 160f * d
    val center = Offset(size.width + 50f * d, 50f * d)
    val pulse = wave(t, 7f)
    scale(1f + 0.06f * pulse, pivot = center) {
        drawCircle(
            Brush.radialGradient(
                0f to Color.White,
                0.09f to Color(255, 250, 225, 242),
                0.22f to Color(255, 228, 150, 140),
                0.45f to Color(255, 214, 140, 46),
                0.70f to Color(255, 214, 140, 0),
                center = center,
                radius = r,
            ),
            radius = r,
            center = center,
            alpha = 0.92f + 0.08f * pulse,
        )
    }
}

/** Full moon top-right, below the status bar, with a soft halo (design: dark + clear). */
private fun DrawScope.moon(t: Float) {
    val d = density
    val r = 30f * d
    val center = Offset(size.width - 76f * d, 104f * d)
    val pulse = wave(t, 9f)
    drawCircle(
        Brush.radialGradient(
            0f to Color(240, 232, 200, 70),
            0.45f to Color(240, 232, 200, 25),
            1f to Color.Transparent,
            center = center,
            radius = r * 3.2f,
        ),
        radius = r * 3.2f,
        center = center,
        alpha = 0.85f + 0.15f * pulse,
    )
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFFDF4),
            0.7f to Color(0xFFE9E3CF),
            1f to Color(0xFFD9D2BC),
            center = Offset(center.x - r * 0.3f, center.y - r * 0.3f),
            radius = r * 1.3f,
        ),
        radius = r,
        center = center,
    )
    // A few soft "maria" so it reads as the moon, not a dot.
    val mare = Color(0xFFC9C1A8).copy(alpha = 0.55f)
    drawCircle(mare, radius = r * 0.22f, center = Offset(center.x - r * 0.25f, center.y - r * 0.15f))
    drawCircle(mare, radius = r * 0.15f, center = Offset(center.x + r * 0.3f, center.y + r * 0.2f))
    drawCircle(mare, radius = r * 0.1f, center = Offset(center.x - r * 0.05f, center.y + r * 0.45f))
}

/** Lightning: two quick flashes every 9 s. */
private fun DrawScope.flash(t: Float) {
    val p = (t % 9f) / 9f
    val a = when {
        p < 0.88f -> 0f
        p < 0.89f -> (p - 0.88f) / 0.01f * 0.55f
        p < 0.92f -> 0.55f * (1f - (p - 0.89f) / 0.03f)
        p < 0.93f -> (p - 0.92f) / 0.01f * 0.3f
        else -> 0.3f * (1f - (p - 0.93f) / 0.07f)
    }
    if (a <= 0f) return
    drawRect(
        Brush.radialGradient(
            0f to Color.White,
            0.4f to Color(220, 225, 255, 153),
            0.75f to Color.Transparent,
            center = Offset(size.width * 0.6f, 0f),
            radius = size.width * 1.2f,
        ),
        alpha = a,
    )
}
