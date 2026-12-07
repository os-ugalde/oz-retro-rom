package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OzSystemStatusClusterTest {

    @Test
    fun computeBatteryPercentHandlesValidAndInvalidInputs() {
        assertEquals(84, OzSystemStatusFormatter.computeBatteryPercent(level = 84, scale = 100))
        assertEquals(50, OzSystemStatusFormatter.computeBatteryPercent(level = 1, scale = 2))
        assertEquals(0, OzSystemStatusFormatter.computeBatteryPercent(level = 0, scale = 100))
        // Unknown level is reported as unknown, never as a fake 100%.
        assertEquals(null, OzSystemStatusFormatter.computeBatteryPercent(level = -1, scale = 100))
        assertEquals(null, OzSystemStatusFormatter.computeBatteryPercent(level = 50, scale = 0))
    }

    @Test
    fun lowBatteryThresholdRespectsChargingState() {
        assertTrue(OzSystemStatusFormatter.isLowBattery(percent = 15, isCharging = false))
        assertTrue(OzSystemStatusFormatter.isLowBattery(percent = 20, isCharging = false))
        assertFalse(OzSystemStatusFormatter.isLowBattery(percent = 15, isCharging = true))
        assertFalse(OzSystemStatusFormatter.isLowBattery(percent = 21, isCharging = false))
    }

    @Test
    fun formatClockProducesHhMmPattern() {
        val formatted = OzSystemStatusFormatter.formatClock(System.currentTimeMillis())
        assertTrue("Expected HH:mm format, got: $formatted", Regex("""^\d{2}:\d{2}$""").matches(formatted))
    }

    @Test
    fun batteryCellsAndMinuteAlignment() {
        assertEquals(0, OzSystemStatusFormatter.batteryCells(null))
        assertEquals(0, OzSystemStatusFormatter.batteryCells(5))
        assertEquals(1, OzSystemStatusFormatter.batteryCells(20))
        assertEquals(2, OzSystemStatusFormatter.batteryCells(50))
        assertEquals(3, OzSystemStatusFormatter.batteryCells(70))
        assertEquals(4, OzSystemStatusFormatter.batteryCells(100))
        assertEquals(60_000L, OzSystemStatusFormatter.millisToNextMinute(120_000L))
        assertEquals(1_000L, OzSystemStatusFormatter.millisToNextMinute(119_000L))
        assertFalse(OzSystemStatusFormatter.isLowBattery(percent = null, isCharging = false))
    }

    @Test
    fun landscapeHudPolicyMatchesModeMenuAndSelectKeysOnly() {
        assertTrue(OzLandscapeHudPolicy.isHudToggleKey(Key.ButtonMode))
        assertTrue(OzLandscapeHudPolicy.isHudToggleKey(Key.Menu))
        assertTrue(OzLandscapeHudPolicy.isHudToggleKey(Key.ButtonSelect))
        assertFalse(OzLandscapeHudPolicy.isHudToggleKey(Key.ButtonA))
        assertFalse(OzLandscapeHudPolicy.isHudToggleKey(Key.ButtonB))
        assertFalse(OzLandscapeHudPolicy.isHudToggleKey(Key.ButtonStart))
    }
}
