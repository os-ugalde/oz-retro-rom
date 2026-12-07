package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Antigravity Calibrated Micro-Haptics: consistent tactile language across gamepad navigation,
 * primary confirmations, and toggle switches.
 */
object OzHaptics {
    fun tickFocus(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun pressConfirm(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun toggleSwitch(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}
