package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.gakuto.kizuna.ui.compose.theme.OzColors

/**
 * A clear plastic box protector over a cover, the kind collectors keep their games in:
 * - a soft zenith gloss that is brighter at the top and falls off naturally into a subtle bottom shadow;
 * - a diagonal glare with a thin second streak beside it (front and back face of the plastic);
 * - a bevelled edge that catches the light top-left and fades bottom-right only while focused.
 *
 * At rest the glare sits still. While [focused], it sweeps across the cover now and then, like
 * tilting the case under a lamp. Apply it after `clip`, on the cover itself.
 */
/** How the cover's protector looks: a soft collector's plastic case, or crisp glass. */
enum class OzCaseFinish(val key: String, val label: String) {
    GLASS("glass", "Vidrio"),
    PLASTIC("plastic", "Plástico");

    companion object {
        fun fromKey(value: String?): OzCaseFinish = entries.firstOrNull { it.key == value } ?: GLASS
    }
}

/** The finish used across OZ (glass by default). One switch, so the Director can compare and pick. */
val LocalOzCaseFinish = staticCompositionLocalOf { OzCaseFinish.GLASS }

fun Modifier.ozPlasticCase(
    focused: Boolean,
    corner: Dp = 8.dp,
    finish: OzCaseFinish? = null,
): Modifier = composed {
    val caseFinish = finish ?: LocalOzCaseFinish.current
    val isLight = OzColors.isLightTheme
    val glare: Float = if (focused) {
        val transition = rememberInfiniteTransition(label = "oz-plastic-glare")
        val g by transition.animateFloat(
            initialValue = REST_GLARE,
            targetValue = REST_GLARE,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 4_200
                    REST_GLARE at 0
                    -0.35f at 300 using FastOutSlowInEasing
                    1.35f at 1_500 using FastOutSlowInEasing
                    1.35f at 1_501
                    -0.35f at 1_502
                    REST_GLARE at 2_400 using FastOutSlowInEasing
                    REST_GLARE at 4_200
                },
                RepeatMode.Restart,
            ),
            label = "oz-plastic-glare-pos",
        )
        g
    } else {
        REST_GLARE
    }
    drawWithContent {
        drawContent()
        val strength = if (focused) 1f else if (isLight) 0.48f else 0.46f
        when (caseFinish) {
            OzCaseFinish.PLASTIC -> drawPlastic(glare, corner, strength, drawRim = focused, isLight = isLight)
            OzCaseFinish.GLASS -> drawGlass(glare, corner, strength, drawRim = focused, isLight = isLight)
        }
    }
}

private const val REST_GLARE = 0.22f
private val LIGHT_SHADOW_TINT = Color(0xFF2D1B4E)

private fun DrawScope.diagonalBand(center: Float, halfWidth: Float, alpha: Float) {
    val w = size.width
    val h = size.height
    val c = center * (w + h)
    val hw = halfWidth * (w + h)
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = alpha),
            1f to Color.Transparent,
            // Along the top-left → bottom-right axis: every point with the same x + y gets the
            // same colour, so the streak runs at 45°, bottom-left to top-right.
            start = Offset((c - hw) / 2f, (c - hw) / 2f),
            end = Offset((c + hw) / 2f, (c + hw) / 2f),
        ),
    )
}

/**
 * Glass: no milky gloss. Soft zenith reflection with a natural falloff, a subtle bottom contact
 * shade for physical weight on the shelf, crisp diagonal glare (sweeps while focused), and a rim
 * drawn strictly while focused so resting cards stay free of hard borders.
 */
private fun DrawScope.drawGlass(
    glare: Float,
    corner: Dp,
    strength: Float,
    drawRim: Boolean,
    isLight: Boolean,
) {
    val w = size.width
    val h = size.height
    val topAlpha = if (isLight) 0.28f else 0.19f
    val midAlpha = if (isLight) 0.08f else 0.05f
    val shadowColor = if (isLight) LIGHT_SHADOW_TINT else Color.Black
    val bottomAlpha = if (isLight) {
        if (drawRim) 0.10f else 0.07f
    } else {
        if (drawRim) 0.16f else 0.11f
    }
    // Soft zenith light + natural falloff + subtle bottom grounding shade.
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = topAlpha * strength),
            0.09f to Color.White.copy(alpha = midAlpha * strength),
            0.30f to Color.Transparent,
            0.78f to Color.Transparent,
            1f to shadowColor.copy(alpha = bottomAlpha),
        ),
    )
    // Crisp glare: a soft halo with a bright core, and a hairline echo.
    val glareScale = if (isLight) 0.85f else 1f
    diagonalBand(glare, 0.082f, 0.15f * strength * glareScale)
    diagonalBand(glare, 0.019f, 0.33f * strength * glareScale)
    diagonalBand(glare + 0.10f, 0.006f, 0.28f * strength * glareScale)
    if (drawRim) {
        // Subtle edge sheen only while focused — zero static double wireframe at rest.
        val outer = 1.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = (if (isLight) 0.56f else 0.42f) * strength),
                0.5f to Color.White.copy(alpha = if (isLight) 0.16f else 0.10f),
                1f to Color.White.copy(alpha = (if (isLight) 0.26f else 0.18f) * strength),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            topLeft = Offset(outer / 2, outer / 2),
            size = Size(w - outer, h - outer),
            cornerRadius = CornerRadius(corner.toPx()),
            style = Stroke(width = outer),
        )
    }
}

private fun DrawScope.drawPlastic(
    glare: Float,
    corner: Dp,
    strength: Float,
    drawRim: Boolean,
    isLight: Boolean,
) {
    val w = size.width
    val h = size.height
    val topAlpha = if (isLight) 0.22f else 0.15f
    val shadowColor = if (isLight) LIGHT_SHADOW_TINT else Color.Black
    val bottomAlpha = if (isLight) {
        if (drawRim) 0.12f else 0.08f
    } else {
        if (drawRim) 0.18f else 0.12f
    }
    // 1. Soft zenith gloss: the plastic catches light at the top, falls off naturally, shades softly at the bottom.
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = topAlpha * strength),
            0.16f to Color.White.copy(alpha = (topAlpha * 0.35f) * strength),
            0.44f to Color.Transparent,
            0.74f to Color.Transparent,
            1f to shadowColor.copy(alpha = bottomAlpha),
        ),
    )
    // 2. Diagonal glare + a thinner echo (front and back face of the plastic).
    val glareScale = if (isLight) 0.85f else 1f
    diagonalBand(glare, 0.105f, 0.23f * strength * glareScale)
    diagonalBand(glare + 0.13f, 0.026f, 0.14f * strength * glareScale)
    // 3. Bevelled edge only while focused.
    if (drawRim) {
        val stroke = 1.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = (if (isLight) 0.46f else 0.34f) * strength),
                0.45f to Color.White.copy(alpha = if (isLight) 0.12f else 0.08f),
                1f to Color.White.copy(alpha = 0.02f),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(w - stroke, h - stroke),
            cornerRadius = CornerRadius(corner.toPx()),
            style = Stroke(width = stroke),
        )
    }
}
