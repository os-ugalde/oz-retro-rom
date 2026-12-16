package cl.gakuto.kizuna.ui.compose.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Root view of the overlay window. While the menu is collapsed it turns a finger drag on the
 * OZ button into window moves, using raw screen coordinates (the window moves under the finger,
 * so view-local coordinates would jitter). A touch that doesn't travel past the touch slop is
 * left to the Compose button as a normal tap.
 */
class OverlayDragFrame(context: Context) : FrameLayout(context) {

    /** True while the menu is collapsed to the button; dragging is off when the menu is open. */
    var draggable: Boolean = true

    var onTouchDown: () -> Unit = {}
    var onDragStart: () -> Unit = {}
    var onDragBy: (dx: Int, dy: Int) -> Unit = { _, _ -> }
    var onDragEnd: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragging = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) onTouchDown()
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!draggable) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                lastRawX = ev.rawX
                lastRawY = ev.rawY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && (abs(ev.rawX - downRawX) > touchSlop || abs(ev.rawY - downRawY) > touchSlop)) {
                    dragging = true
                    lastRawX = ev.rawX
                    lastRawY = ev.rawY
                    onDragStart()
                    return true
                }
            }
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!draggable || !dragging) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = (ev.rawX - lastRawX).toInt()
                val dy = (ev.rawY - lastRawY).toInt()
                if (dx != 0 || dy != 0) {
                    lastRawX += dx
                    lastRawY += dy
                    onDragBy(dx, dy)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                onDragEnd()
            }
        }
        return true
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Keep Android's edge back-gesture from stealing touches on the button.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            systemGestureExclusionRects = if (draggable) listOf(Rect(0, 0, width, height)) else emptyList()
        }
    }
}
