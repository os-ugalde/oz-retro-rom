package cl.gakuto.kizuna.ui.compose.screens

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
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
 * Antigravity S·A·G·A·S Intro:
 * Reveals the letters S - A - G - A - S one by one using the historical serif typeface
 * Cinzel Decorative Black, clipping a sharp game cover inside each thick letter glyph
 * with a glowing neon-orange + dark contrast outline. Skippable on tap.
 */
@Composable
fun SagaLettersIntroOverlay(
    coverPool: List<String>,
    accent: Color,
    initialRevealedCount: Int = 1,
    onDone: () -> Unit,
) {
    val letters = remember { listOf("S", "A", "G", "A", "S") }
    var revealedCount by remember { mutableIntStateOf(initialRevealedCount.coerceIn(1, letters.size)) }
    var flashTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(coverPool, initialRevealedCount) {
        if (initialRevealedCount < letters.size) {
            for (step in initialRevealedCount..letters.size) {
                revealedCount = step
                flashTick = step - 1
                delay(190L)
            }
            delay(680L)
            onDone()
        }
    }
    val context = LocalContext.current
    val sagaTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.cinzel_decorative_black) }.getOrNull()
            ?: Typeface.SERIF
    }
    val neonOutline = remember(accent) { Color(0xFFFF8A2B) }

    val skipFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { skipFocus.requestFocus() }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070D).copy(alpha = 0.94f))
            .focusRequester(skipFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key in setOf(
                        Key.ButtonA,
                        Key.ButtonB,
                        Key.ButtonStart,
                        Key.Enter,
                        Key.DirectionCenter,
                        Key.Spacebar,
                        Key.Escape,
                        Key.Back,
                    )
                ) {
                    onDone()
                    true
                } else {
                    false
                }
            }
            .clickable(onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            letters.forEachIndexed { idx, ch ->
                val isVisible = idx < revealedCount
                val url = if (coverPool.isNotEmpty()) {
                    coverPool[(idx * 3 + if (idx == revealedCount - 1) flashTick else 0) % coverPool.size]
                } else {
                    null
                }
                MaskedSagaLetter(
                    letter = ch,
                    coverUrl = url,
                    typeface = sagaTypeface,
                    neonColor = neonOutline,
                    visible = isVisible,
                    modifier = Modifier
                        .weight(1f)
                        .height(156.dp),
                )
            }
        }
    }
}

@Composable
private fun MaskedSagaLetter(
    letter: String,
    coverUrl: String?,
    typeface: Typeface,
    neonColor: Color,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "saga-letter-alpha",
    )
    val animScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "saga-letter-scale",
    )
    val painter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(context)
            .data(coverUrl)
            .allowHardware(false)
            .build(),
    )

    Canvas(
        modifier = modifier.graphicsLayer {
            alpha = animAlpha
            scaleX = animScale
            scaleY = animScale
        },
    ) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        val rawPath = AndroidPath()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = 180f
        }
        paint.getTextPath(letter, 0, letter.length, 0f, 0f, rawPath)

        val bounds = RectF()
        rawPath.computeBounds(bounds, true)
        if (bounds.width() <= 0f || bounds.height() <= 0f) return@Canvas

        val targetW = size.width * 0.84f
        val targetH = size.height * 0.84f
        val scale = minOf(targetW / bounds.width(), targetH / bounds.height())
        val matrix = Matrix().apply {
            postTranslate(-bounds.centerX(), -bounds.centerY())
            postScale(scale, scale)
            postTranslate(size.width * 0.5f, size.height * 0.5f)
        }
        rawPath.transform(matrix)
        val composePath = rawPath.asComposePath()

        val rimUnit = (size.minDimension * 0.030f).coerceIn(2.dp.toPx(), 3.8.dp.toPx())

        // 1. Outer neon glow & crisp solid neon-orange outline drawn BEFORE clipPath
        // so the inner half of the stroke never eats into the game artwork area.
        drawPath(
            path = composePath,
            color = neonColor.copy(alpha = 0.38f),
            style = Stroke(width = rimUnit * 4.2f, join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        drawPath(
            path = composePath,
            color = Color(0xFF070A12),
            style = Stroke(width = rimUnit * 2.5f, join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        drawPath(
            path = composePath,
            color = neonColor,
            style = Stroke(width = rimUnit * 1.6f, join = StrokeJoin.Round, cap = StrokeCap.Round),
        )

        // 2. Sharp game cover clipped strictly inside the full thick serif letter silhouette
        clipPath(composePath) {
            drawRect(Color(0xFF151B2B))
            val intrinsic = painter.intrinsicSize
            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                val glyphW = size.width * 0.90f
                val glyphH = size.height * 0.90f
                val coverScale = maxOf(glyphW / intrinsic.width, glyphH / intrinsic.height)
                val drawW = intrinsic.width * coverScale
                val drawH = intrinsic.height * coverScale
                translate(
                    left = (size.width - drawW) * 0.5f,
                    top = (size.height - drawH) * 0.5f,
                ) {
                    with(painter) {
                        draw(size = Size(drawW, drawH), alpha = 0.98f)
                    }
                }
            }
        }
    }
}
