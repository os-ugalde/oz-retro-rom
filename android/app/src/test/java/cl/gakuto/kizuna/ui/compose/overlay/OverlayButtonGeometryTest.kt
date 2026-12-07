package cl.gakuto.kizuna.ui.compose.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayButtonGeometryTest {
    private val w = 1080
    private val h = 2400
    private val size = 150
    private val side = 50
    private val vertical = 60

    @Test
    fun dropOnLeftHalfSnapsToLeftMarginAwayFromGestureEdge() {
        val p = OverlayButtonGeometry.snap(x = 200, y = 900, screenWidth = w, screenHeight = h, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        assertTrue(p.onLeft)
        assertEquals(side, p.x)
        assertEquals(900, p.y)
    }

    @Test
    fun dropOnRightHalfSnapsToRightMargin() {
        val p = OverlayButtonGeometry.snap(x = 800, y = 900, screenWidth = w, screenHeight = h, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        assertFalse(p.onLeft)
        assertEquals(w - size - side, p.x)
    }

    @Test
    fun dropAboveTopOrBelowBottomIsClampedInsideMargins() {
        val top = OverlayButtonGeometry.snap(x = 10, y = -400, screenWidth = w, screenHeight = h, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        assertEquals(vertical, top.y)
        assertEquals(0f, top.yFraction)
        val bottom = OverlayButtonGeometry.snap(x = 10, y = 99_999, screenWidth = w, screenHeight = h, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        assertEquals(h - size - vertical, bottom.y)
        assertEquals(1f, bottom.yFraction)
    }

    @Test
    fun savedFractionSurvivesRotation() {
        val portrait = OverlayButtonGeometry.snap(x = 900, y = 1200, screenWidth = w, screenHeight = h, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        val landscape = OverlayButtonGeometry.place(portrait.onLeft, portrait.yFraction, screenWidth = h, screenHeight = w, buttonSize = size, sideMarginPx = side, verticalMarginPx = vertical)
        assertFalse(landscape.onLeft)
        assertEquals(h - size - side, landscape.x)
        assertTrue(landscape.y in vertical..(w - size - vertical))
    }

    @Test
    fun dragKeepsWholeButtonOnScreen() {
        assertEquals(0 to 0, OverlayButtonGeometry.clampDrag(-50, -50, w, h, size))
        assertEquals((w - size) to (h - size), OverlayButtonGeometry.clampDrag(5000, 5000, w, h, size))
    }
}
