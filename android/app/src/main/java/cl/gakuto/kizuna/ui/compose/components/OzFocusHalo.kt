package cl.gakuto.kizuna.ui.compose.components

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import kotlin.math.roundToInt

/**
 * Animated 0->1 focus progress, shared by every focus treatment so cards, buttons and sagas move
 * with the same spring.
 */
@Composable
fun ozFocusProgress(focused: Boolean, label: String = "oz-focus"): Float {
    val progress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = label,
    )
    return progress
}

/**
 * Antigravity 120fps Focus Engine: zero `composed {}`, zero per-frame `BlurMaskFilter` or `Paint`
 * allocations. Uses `drawWithCache` to reuse native paint, gradient shader, and rotation matrix
 * across frames so LazyGrid/LazyRow scrolling stays locked at 120fps.
 */
@Composable
fun Modifier.ozFocusHalo(
    progress: Float,
    corner: Dp,
    accent: Color = OzColors.AccentPrimary,
    scale: Float = 1.07f,
    lift: Dp = 4.dp,
    ringWidth: Dp = 3.dp,
    gap: Dp = 3.dp,
    glow: Dp = 14.dp,
    dimmed: Boolean = false,
): Modifier {
    val live = progress > 0.01f
    val phase: Float
    val breath: Float
    if (live) {
        val transition = rememberInfiniteTransition(label = "oz-focus-light")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3_600, easing = LinearEasing)),
            label = "oz-focus-spark",
        )
        val b by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "oz-focus-breath",
        )
        phase = p
        breath = b
    } else {
        phase = 0f
        breath = 0f
    }

    val cachedPaint = remember {
        Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.STROKE
        }
    }
    val rotationMatrix = remember { Matrix() }
    val lastMaskRadiusBucket = remember { intArrayOf(-1) }

    return this
        .graphicsLayer {
            val s = 1f + (scale - 1f) * progress
            scaleX = s
            scaleY = s
            translationY = -lift.toPx() * progress
            alpha = if (dimmed) 0.58f else 1f
        }
        .drawWithCache {
            val ring = (ringWidth.toPx() * 0.72f).coerceAtLeast(1.5.dp.toPx())
            val inset = gap.toPx() + ring / 2f
            val glowPx = glow.toPx()
            val left = -inset
            val top = -inset
            val right = size.width + inset
            val bottom = size.height + inset
            val radius = corner.toPx() + inset
            val cx = size.width / 2f
            val cy = size.height / 2f

            val hot = lerp(accent, Color.White, 0.85f)
            val warm = lerp(accent, Color.White, 0.35f)
            val base = accent.copy(alpha = 0.72f)
            val sweep = SweepGradient(
                cx,
                cy,
                intArrayOf(
                    base.toArgb(), warm.toArgb(), hot.toArgb(), warm.toArgb(), base.toArgb(),
                    base.toArgb(), warm.copy(alpha = 0.9f).toArgb(), base.toArgb(), base.toArgb(),
                ),
                floatArrayOf(0f, 0.06f, 0.12f, 0.18f, 0.27f, 0.52f, 0.61f, 0.70f, 1f),
            )
            val ringStroke = Stroke(width = ring)
            val innerInset = gap.toPx() * 0.35f
            val innerCorner = corner.toPx() + innerInset
            val innerStroke = Stroke(width = 1.dp.toPx().coerceAtMost(1.5f * density))

            onDrawBehind {
                if (!live) return@onDrawBehind

                val bloomAlpha = (0.55f + 0.25f * breath) * progress
                if (glowPx > 0f) {
                    val targetRadius = (glowPx * (0.85f + 0.25f * breath)).coerceAtLeast(1f)
                    // Quantize blur radius to integer pixels to avoid recreating native BlurMaskFilter every frame.
                    val bucket = targetRadius.roundToInt()
                    if (lastMaskRadiusBucket[0] != bucket) {
                        lastMaskRadiusBucket[0] = bucket
                        cachedPaint.maskFilter = BlurMaskFilter(bucket.toFloat(), BlurMaskFilter.Blur.NORMAL)
                    }
                    cachedPaint.strokeWidth = ring * 2.4f + glowPx * 0.35f
                    cachedPaint.color = accent.copy(alpha = bloomAlpha).toArgb()
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawRoundRect(left, top, right, bottom, radius, radius, cachedPaint)
                    }
                }

                rotationMatrix.setRotate(phase * 360f, cx, cy)
                sweep.setLocalMatrix(rotationMatrix)
                drawRoundRect(
                    brush = ShaderBrush(sweep),
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(radius),
                    style = ringStroke,
                    alpha = progress,
                )

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f * progress),
                    topLeft = Offset(-innerInset, -innerInset),
                    size = Size(size.width + innerInset * 2, size.height + innerInset * 2),
                    cornerRadius = CornerRadius(innerCorner),
                    style = innerStroke,
                )
            }
        }
}

/** Gradient "light bar" used under a focused title. */
fun ozFocusBarBrush(accent: Color): Brush =
    Brush.horizontalGradient(listOf(accent, OzColors.AccentSecondary))
