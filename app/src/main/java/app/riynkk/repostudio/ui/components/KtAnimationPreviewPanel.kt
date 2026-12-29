package app.riynkk.repostudio.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riynkk.repostudio.data.KtAnimationSpec
import app.riynkk.repostudio.ui.theme.StudioColors

@Composable
fun KtAnimationPreviewPanel(
    specs: List<KtAnimationSpec>,
    modifier: Modifier = Modifier
) {
    if (specs.isEmpty()) return
    var selectedIdx by remember(specs) { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    val active = specs[selectedIdx.coerceIn(0, specs.lastIndex)]

    val easing = when {
        active.easing.contains("Linear", ignoreCase = true) -> LinearEasing
        else -> FastOutSlowInEasing
    }
    val transition = rememberInfiniteTransition(label = "ktAnimPreview")
    val animProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = active.durationMillis.coerceIn(180, 4000), easing = easing),
            repeatMode = if (active.reverseRepeat || !active.isInfinite) RepeatMode.Reverse else RepeatMode.Restart
        ),
        label = "ktAnimProgress"
    )
    val animatedColor by transition.animateColor(
        initialValue = StudioColors.Cyan,
        targetValue = StudioColors.Violet,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = active.durationMillis.coerceIn(220, 4000), easing = easing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ktAnimColor"
    )
    val p = if (playing) animProgress else 0.5f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E131E))
            .border(1.dp, StudioColors.Violet.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Animation, null, tint = StudioColors.Violet, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Simulasi Animasi Kotlin (${specs.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextPrimary
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioColors.SurfaceElevated)
                    .clickable { playing = !playing }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Jeda" else "Putar",
                    tint = StudioColors.Cyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (playing) "Jeda" else "Putar",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StudioColors.Cyan
                )
            }
        }

        if (specs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                specs.forEachIndexed { idx, spec ->
                    val selected = idx == selectedIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) StudioColors.Violet else StudioColors.SurfaceElevated)
                            .clickable { selectedIdx = idx }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${spec.api} :${spec.lineNumber}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) StudioColors.DarkOnAccent else StudioColors.TextMuted
                        )
                    }
                }
            }
        }

        // Interactive live visual stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF070A10))
                .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            val previewBrush = if (active.propertyHint == "color") {
                Brush.linearGradient(listOf(animatedColor, animatedColor.copy(alpha = 0.72f)))
            } else {
                Brush.linearGradient(listOf(StudioColors.Cyan, StudioColors.Violet))
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .graphicsLayer {
                        when (active.propertyHint) {
                            "rotation" -> rotationZ = p * 360f
                            "scale" -> {
                                val s = 0.65f + (p * 0.65f)
                                scaleX = s
                                scaleY = s
                            }
                            "translate" -> translationX = (p - 0.5f) * 160f
                            "alpha" -> alpha = 0.2f + (p * 0.8f)
                            else -> Unit
                        }
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(previewBrush),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Kt",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StudioColors.DarkOnAccent
                )
            }
        }

        Text(
            text = "${active.api} · ${active.durationMillis}ms · ${active.easing} · tipe: ${active.propertyHint}${if (active.isInfinite) " · loop" else ""}",
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = StudioColors.TextMuted
        )
    }
}
