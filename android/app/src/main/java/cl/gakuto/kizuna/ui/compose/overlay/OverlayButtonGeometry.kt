package cl.gakuto.kizuna.ui.compose.overlay

import kotlin.math.roundToInt

/** Window position of the floating OZ button, in pixels from the top-left of the screen. */
data class OverlayButtonPlacement(val x: Int, val y: Int, val onLeft: Boolean, val yFraction: Float)

/**
 * Pure math for the draggable OZ button: where it rests, and how a drop snaps to the
 * nearest side. The button keeps [sideMarginPx] away from the screen edge, which is where
 * Android's back gesture lives, and [verticalMarginPx] away from the top and bottom.
 */
object OverlayButtonGeometry {

    fun place(
        onLeft: Boolean,
        yFraction: Float,
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int,
        sideMarginPx: Int,
        verticalMarginPx: Int,
    ): OverlayButtonPlacement {
        val fraction = yFraction.coerceIn(0f, 1f)
        val minY = verticalMarginPx
        val maxY = (screenHeight - buttonSize - verticalMarginPx).coerceAtLeast(minY)
        val x = if (onLeft) sideMarginPx else (screenWidth - buttonSize - sideMarginPx).coerceAtLeast(0)
        val y = (minY + (maxY - minY) * fraction).roundToInt()
        return OverlayButtonPlacement(x = x, y = y, onLeft = onLeft, yFraction = fraction)
    }

    /** Where a button released at ([x], [y]) comes to rest: nearest side, same height (clamped). */
    fun snap(
        x: Int,
        y: Int,
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int,
        sideMarginPx: Int,
        verticalMarginPx: Int,
    ): OverlayButtonPlacement {
        val onLeft = x + buttonSize / 2 < screenWidth / 2
        val minY = verticalMarginPx
        val maxY = (screenHeight - buttonSize - verticalMarginPx).coerceAtLeast(minY)
        val clampedY = y.coerceIn(minY, maxY)
        val fraction = if (maxY == minY) 0f else (clampedY - minY).toFloat() / (maxY - minY)
        return place(onLeft, fraction, screenWidth, screenHeight, buttonSize, sideMarginPx, verticalMarginPx)
    }

    /** Free drag: keeps the whole button on screen while the finger moves. */
    fun clampDrag(x: Int, y: Int, screenWidth: Int, screenHeight: Int, buttonSize: Int): Pair<Int, Int> =
        x.coerceIn(0, (screenWidth - buttonSize).coerceAtLeast(0)) to
            y.coerceIn(0, (screenHeight - buttonSize).coerceAtLeast(0))
}
