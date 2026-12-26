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

/**
 * A clear plastic box protector over a cover, the kind collectors keep their games in:
 * - a gloss that is brighter at the top and a little darker at the bottom;
 * - a diagonal glare with a thin second streak beside it (front and back face of the plastic);
 * - a bevelled edge that catches the light top-left and fades bottom-right.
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
        val strength = if (focused) 1f else 0.42f
        when (caseFinish) {
            OzCaseFinish.PLASTIC -> drawPlastic(glare, corner, strength, drawRim = focused)
            OzCaseFinish.GLASS -> drawGlass(glare, corner, strength, drawRim = focused)
        }
    }
}

private const val REST_GLARE = 0.22f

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
 * Glass: no milky gloss. A crisp, narrow glare with a hard bright core, a thin reflection along
 * the top edge, and a sharp rim that is bright top-left and still visible bottom-right.
 */
private fun DrawScope.drawGlass(glare: Float, corner: Dp, strength: Float, drawRim: Boolean) {
    val w = size.width
    val h = size.height
    // Thin reflection of the room along the top.
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.16f * strength),
            0.06f to Color.White.copy(alpha = 0.03f * strength),
            0.07f to Color.Transparent,
            0.88f to Color.Transparent,
            1f to Color.Black.copy(alpha = if (drawRim) 0.10f else 0.05f),
        ),
    )
    // Crisp glare: a soft halo with a hard core, and a hairline echo.
    diagonalBand(glare, 0.075f, 0.16f * strength)
    diagonalBand(glare, 0.018f, 0.34f * strength)
    diagonalBand(glare + 0.10f, 0.006f, 0.30f * strength)
    if (drawRim) {
        // Subtle edge sheen only while focused — zero static double wireframe at rest.
        val outer = 1.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.42f * strength),
                0.5f to Color.White.copy(alpha = 0.10f),
                1f to Color.White.copy(alpha = 0.18f * strength),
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

private fun DrawScope.drawPlastic(glare: Float, corner: Dp, strength: Float, drawRim: Boolean) {
    val w = size.width
    val h = size.height
    // 1. Gloss: the plastic catches light at the top, shades a touch at the bottom.
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.12f * strength),
            0.38f to Color.Transparent,
            0.80f to Color.Transparent,
            1f to Color.Black.copy(alpha = if (drawRim) 0.12f else 0.06f),
        ),
    )
    // 2. Diagonal glare + a thinner echo (front and back face of the plastic).
    diagonalBand(glare, 0.10f, 0.24f * strength)
    diagonalBand(glare + 0.13f, 0.025f, 0.14f * strength)
    // 3. Bevelled edge only while focused.
    if (drawRim) {
        val stroke = 1.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.34f * strength),
                0.45f to Color.White.copy(alpha = 0.08f),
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
