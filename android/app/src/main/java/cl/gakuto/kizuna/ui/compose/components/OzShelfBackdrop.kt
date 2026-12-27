package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.gakuto.kizuna.ui.compose.theme.OzColors

/**
 * Lightweight collector shelf drawn strictly behind a horizontal carousel (`drawBehind`, zero extra
 * bitmaps, 120 fps scroll safe).
 *
 * Aligns its top lip directly beneath the cards (at `height - bottomOffset`, matching the row's
 * vertical focus room) so games look physically seated on a display ledge with:
 * - a soft contact shadow right under the boxes,
 * - a delicate `1.dp` lit top edge fading softly at the sides,
 * - a `10–14.dp` tonal shelf face (`SurfaceElevated` → `Bg`),
 * - a subtle downward reflection wash beneath the ledge.
 */
@Composable
fun OzShelfBackdrop(
    modifier: Modifier = Modifier,
    horizontalPad: Dp = 14.dp,
    bottomOffset: Dp = 12.dp,
    shelfHeight: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val isLight = OzColors.isLightTheme
    val surfaceElevated = OzColors.SurfaceElevated
    val bgColor = OzColors.Bg
    val accent = OzColors.AccentPrimary
    val lightWash = OzColors.LightLilacWash

    Box(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val padPx = horizontalPad.toPx().coerceAtMost(w * 0.2f)
            val shelfSpan = (w - padPx * 2f).coerceAtLeast(0f)
            if (shelfSpan <= 0f || h <= 0f) return@drawBehind

            val ledgeH = shelfHeight.toPx().coerceIn(8.dp.toPx(), 16.dp.toPx())
            val shelfTopY = (h - bottomOffset.toPx()).coerceIn(0f, h)
            val ledgeTopY = (shelfTopY - 1.dp.toPx()).coerceAtLeast(0f)
            val edgePx = 1.dp.toPx()

            val shadowTint = if (isLight) Color(0xFF2D1B4E) else Color.Black

            // 1. Soft contact shadow directly under the game cases resting on the shelf lip.
            val contactTop = (ledgeTopY - 5.dp.toPx()).coerceAtLeast(0f)
            val contactHeight = (ledgeTopY - contactTop) + 2.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.65f to shadowTint.copy(alpha = if (isLight) 0.11f else 0.34f),
                    1f to shadowTint.copy(alpha = if (isLight) 0.04f else 0.16f),
                    startY = contactTop,
                    endY = contactTop + contactHeight,
                ),
                topLeft = Offset(padPx, contactTop),
                size = Size(shelfSpan, contactHeight),
            )

            // 2. Tonal shelf ledge (10–14dp): catches subtle room tone at the top, settles into Bg.
            val ledgeStart = if (isLight) {
                lightWash.copy(alpha = 0.92f)
            } else {
                surfaceElevated.copy(alpha = 0.92f)
            }
            val ledgeMid = if (isLight) {
                Color(0xFFE7DDF8).copy(alpha = 0.72f)
            } else {
                surfaceElevated.copy(alpha = 0.48f)
            }
            val ledgeBottom = bgColor.copy(alpha = 0.96f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to ledgeStart,
                    0.32f to ledgeMid,
                    0.78f to ledgeBottom,
                    1f to Color.Transparent,
                    startY = ledgeTopY,
                    endY = ledgeTopY + ledgeH,
                ),
                topLeft = Offset(padPx, ledgeTopY),
                size = Size(shelfSpan, ledgeH),
            )

            // 3. Soft 1dp lit top edge fading gracefully at left and right ends.
            val edgeColor = if (isLight) {
                Color.White.copy(alpha = 0.92f)
            } else {
                Color.White.copy(alpha = 0.18f)
            }
            val edgeMidTint = if (isLight) {
                accent.copy(alpha = 0.18f)
            } else {
                accent.copy(alpha = 0.14f)
            }
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.06f to edgeMidTint,
                    0.18f to edgeColor,
                    0.82f to edgeColor,
                    0.94f to edgeMidTint,
                    1f to Color.Transparent,
                    startX = padPx,
                    endX = padPx + shelfSpan,
                ),
                topLeft = Offset(padPx, ledgeTopY),
                size = Size(shelfSpan, edgePx),
            )

            // 4. Subtle downward reflection / ambient drop shadow fading beneath the shelf lip.
            val reflectStartY = ledgeTopY + edgePx
            val reflectH = (ledgeH * 0.75f).coerceAtMost(h - reflectStartY).coerceAtLeast(0f)
            if (reflectH > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to if (isLight) {
                            shadowTint.copy(alpha = 0.08f)
                        } else {
                            Color.White.copy(alpha = 0.06f)
                        },
                        0.45f to if (isLight) {
                            accent.copy(alpha = 0.04f)
                        } else {
                            accent.copy(alpha = 0.035f)
                        },
                        1f to Color.Transparent,
                        startY = reflectStartY,
                        endY = reflectStartY + reflectH,
                    ),
                    topLeft = Offset(padPx, reflectStartY),
                    size = Size(shelfSpan, reflectH),
                )
            }
        },
        content = content,
    )
}
