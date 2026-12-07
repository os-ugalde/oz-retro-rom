package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.delay

/**
 * The saga as a line through time: one dot per main game in order, lit in the saga's colour when
 * it's in the vault, hollow when it's missing. [reveal] (0->1) draws the line and dots in, so the
 * strip "writes itself" when the saga gets focus. Years show only when the catalog has them.
 */
@Composable
fun SagaChronologyStrip(
    chronology: SagaChronology,
    accent: Color,
    modifier: Modifier = Modifier,
    maxDots: Int = 14,
    reveal: Float = 1f,
    labelColor: Color = Color.White.copy(alpha = 0.78f),
    markerOrder: Int? = null,
    markerColor: Color = Color.White,
    /** Inside of a missing game's hollow dot: the surface the strip sits on. */
    hollowFill: Color = Color(0xFF0A0D18),
) {
    if (chronology.dots.isEmpty()) return
    BoxWithConstraints(modifier = modifier) {
        val fitLimit = ((maxWidth - 72.dp) / 14.dp).toInt().coerceIn(4, maxDots)
        val dots = chronology.compressed(fitLimit)
        val markerIndex = markerOrder?.let { sagaMarkerIndex(dots, it) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            chronology.firstYear?.let { YearLabel("$it", labelColor) }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(if (markerIndex != null) 18.dp else 12.dp),
            ) {
                val r = 3.5.dp.toPx()
                val cy = if (markerIndex != null) size.height - 5.5.dp.toPx() else size.height / 2f
                val step = if (dots.size > 1) (size.width - r * 2) / (dots.size - 1) else 0f
                val lineEnd = r + (size.width - r * 2) * reveal
                drawLine(
                    color = accent.copy(alpha = 0.45f),
                    start = Offset(r, cy),
                    end = Offset(lineEnd.coerceAtLeast(r), cy),
                    strokeWidth = 1.4.dp.toPx(),
                )
                dots.forEachIndexed { i, dot ->
                    val x = if (dots.size > 1) r + step * i else size.width / 2f
                    if (x > lineEnd + 0.5f) return@forEachIndexed
                    if (dot.owned) {
                        drawCircle(accent.copy(alpha = 0.35f), radius = r * 1.65f, center = Offset(x, cy))
                        drawCircle(accent, radius = r, center = Offset(x, cy))
                    } else {
                        drawCircle(hollowFill, radius = r, center = Offset(x, cy))
                        drawCircle(accent.copy(alpha = 0.75f), radius = r - 0.7.dp.toPx(), center = Offset(x, cy), style = Stroke(1.3.dp.toPx()))
                    }
                    if (i == markerIndex) {
                        drawCircle(markerColor, radius = r + 2.8.dp.toPx(), center = Offset(x, cy), style = Stroke(1.8.dp.toPx()))
                        val tip = cy - r - 3.5.dp.toPx()
                        val half = 3.5.dp.toPx()
                        val pointer = Path().apply {
                            moveTo(x, tip)
                            lineTo(x - half, tip - half * 1.4f)
                            lineTo(x + half, tip - half * 1.4f)
                            close()
                        }
                        drawPath(pointer, markerColor)
                    }
                }
            }
            chronology.lastYear?.takeIf { it != chronology.firstYear }?.let { YearLabel("$it", labelColor) }
        }
    }
}

internal fun sagaMarkerIndex(dots: List<SagaChronologyDot>, order: Int): Int? =
    dots.indexOfLast { it.order <= order }.takeIf { it >= 0 }

@Composable
private fun YearLabel(text: String, color: Color) {
    Text(text, style = OzTypography.hudTag.copy(fontSize = 10.sp), color = color, maxLines = 1)
}

@Composable
fun Modifier.sagaKenBurns(active: Boolean): Modifier {
    if (!active) return this
    val transition = rememberInfiniteTransition(label = "saga-ken-burns")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "saga-ken-burns-t",
    )
    return this.graphicsLayer {
        val s = 1.06f + 0.08f * t
        scaleX = s
        scaleY = s
        translationX = (t - 0.5f) * size.width * 0.05f
        translationY = (0.5f - t) * size.height * 0.03f
    }
}

/** Space so a focused card's ring is never clipped (used by the saga grid). */
val SAGA_FOCUS_ROOM = 12.dp

/**
 * Antigravity S·A·G·A·S Intro Flash: briefly flashes random saga cover art inside each letter
 * of "S A G A S" (~1.4s total, skippable with 1 tap) before revealing the franchises gallery.
 */
@Composable
fun SagaLettersIntroOverlay(
    coverPool: List<String>,
    accent: Color,
    onDone: () -> Unit,
) {
    val letters = remember { listOf("S", "A", "G", "A", "S") }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(coverPool) {
        for (i in 0 until 8) {
            tick = i
            delay(165L)
        }
        onDone()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070D).copy(alpha = 0.94f))
            .clickable(onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp),
        ) {
            val context = LocalContext.current
            val cardShape = remember { RoundedCornerShape(14.dp) }
            letters.forEachIndexed { idx, ch ->
                val url = if (coverPool.isNotEmpty()) coverPool[(tick + idx * 3) % coverPool.size] else null
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(112.dp)
                        .clip(cardShape)
                        .background(Color(0xFF0F172A))
                        .border(
                            1.2.dp,
                            accent.copy(alpha = if ((tick + idx) % 2 == 0) 0.85f else 0.35f),
                            cardShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!url.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(url).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = 0.48f },
                        )
                    }
                    Text(
                        text = ch,
                        style = OzTypography.hero.copy(fontSize = 38.sp),
                        color = Color.White,
                    )
                }
            }
        }
    }
}
