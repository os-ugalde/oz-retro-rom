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
    scale: Float = 1.05f,
    lift: Dp = 2.dp,
    ringWidth: Dp = 2.5.dp,
    gap: Dp = 2.5.dp,
    glow: Dp = 10.dp,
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
            val ring = (ringWidth.toPx() * 0.55f).coerceAtLeast(1.2.dp.toPx())
            val inset = gap.toPx() + ring / 2f
            val glowPx = glow.toPx()
            val left = -inset
            val top = -inset
            val right = size.width + inset
            val bottom = size.height + inset
            val radius = corner.toPx() + inset
            val cx = size.width / 2f
            val cy = size.height / 2f

            val hot = lerp(accent, Color.White, 0.72f)
            val warm = lerp(accent, Color.White, 0.25f)
            val base = accent.copy(alpha = 0.58f)
            val sweep = SweepGradient(
                cx,
                cy,
                intArrayOf(
                    base.toArgb(), warm.toArgb(), hot.toArgb(), warm.toArgb(), base.toArgb(),
                    base.toArgb(), warm.copy(alpha = 0.75f).toArgb(), base.toArgb(), base.toArgb(),
                ),
                floatArrayOf(0f, 0.08f, 0.14f, 0.20f, 0.30f, 0.52f, 0.62f, 0.72f, 1f),
            )
            val ringStroke = Stroke(width = ring)
            val ambientRadius = (maxOf(size.width, size.height) * 0.78f + glowPx * 1.4f).coerceAtLeast(1f)
            val ambientBrush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.32f),
                    accent.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = ambientRadius,
            )
            val innerInset = gap.toPx() * 0.3f
            val innerCorner = corner.toPx() + innerInset
            val innerStroke = Stroke(width = 0.9.dp.toPx().coerceAtMost(1.3f * density))

            onDrawBehind {
                if (!live) return@onDrawBehind

                // Soft, organic radial ambient bloom (no harsh boxy neon outline)
                drawRoundRect(
                    brush = ambientBrush,
                    topLeft = Offset(-glowPx, -glowPx),
                    size = Size(size.width + glowPx * 2f, size.height + glowPx * 2f),
                    cornerRadius = CornerRadius(corner.toPx() + glowPx),
                    alpha = (0.78f + 0.22f * breath) * progress,
                )

                if (glowPx > 0f) {
                    val targetRadius = (glowPx * (0.95f + 0.18f * breath)).coerceAtLeast(1f)
                    val bucket = targetRadius.roundToInt()
                    if (lastMaskRadiusBucket[0] != bucket) {
                        lastMaskRadiusBucket[0] = bucket
                        cachedPaint.maskFilter = BlurMaskFilter(bucket.toFloat(), BlurMaskFilter.Blur.NORMAL)
                    }
                    cachedPaint.strokeWidth = ring * 1.6f + glowPx * 0.22f
                    cachedPaint.color = accent.copy(alpha = (0.36f + 0.14f * breath) * progress).toArgb()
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
                    alpha = progress * 0.85f,
                )

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f * progress),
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
