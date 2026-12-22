package ma.qallidi.hadir.ui.lock

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.qallidi.hadir.R
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.theme.Hadir

/** Full-screen lock: a fingerprint with a slow halo, gold at rest and coral after a failure. */
@Composable
fun LockScreen(error: String?, onUnlock: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    val accent = if (error == null) c.insideText else c.outsideText
    val breathe = rememberInfiniteTransition(label = "lock")
    val halo by breathe.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo",
    )
    Column(
        // Opaque; the empty pointerInput stops touches from reaching the screens behind it.
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .pointerInput(Unit) { }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(184.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(168.dp)
                    .graphicsLayer { scaleX = halo; scaleY = halo }
                    .background(accent.copy(alpha = 0.10f), CircleShape),
            )
            // Same action as the button below, so screen readers only announce the button.
            Box(
                Modifier.clearAndSetSemantics { }
                    .size(132.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .clickable(onClick = onUnlock),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_fingerprint), contentDescription = null, tint = accent, modifier = Modifier.size(72.dp))
            }
        }
        Text(
            t.lockTitle, color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 28.dp),
        )
        Text(t.lockSubtitle, color = c.muted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (error != null) {
            Text(error, color = accent, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        }
        Spacer(Modifier.weight(1.4f))
        HButton(t.lockUnlock, onUnlock, kind = ButtonKind.GOLD)
    }
}
