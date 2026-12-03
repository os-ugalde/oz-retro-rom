package cl.gakuto.kizuna.ui.compose.screens

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadNavigationAndTestDialogTest {

    @Test
    fun `ControllerTestLogState retains at least 32 events and never truncates to 14`() {
        val log = ControllerTestLogState()
        assertTrue("Default capacity must be >= 32", log.maxEvents >= 32)

        repeat(40) { idx ->
            log.recordKey(KeyEvent.KEYCODE_BUTTON_A + (idx % 4), "DOWN")
        }
        assertEquals(40, log.events.size)

        repeat(20) {
            log.recordAxis("L2", 0.95f)
        }
        assertEquals(log.maxEvents, log.events.size)
        assertEquals("L2", log.events.first().buttonName)
    }

    @Test
    fun `shouldConsumeControllerTestKey never blocks A or Enter when Close button is focused`() {
        assertFalse(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_BUTTON_A, isCloseButtonFocused = true))
        assertFalse(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_ENTER, isCloseButtonFocused = true))
        assertFalse(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_DPAD_CENTER, isCloseButtonFocused = true))

        // Directional navigation must never be blocked so user can reach Close
        assertFalse(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_DPAD_DOWN, isCloseButtonFocused = false))
        assertFalse(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_DPAD_UP, isCloseButtonFocused = false))

        // When Close is not focused, action buttons are consumed for diagnostics
        assertTrue(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_BUTTON_A, isCloseButtonFocused = false))
        assertTrue(shouldConsumeControllerTestKey(KeyEvent.KEYCODE_BUTTON_X, isCloseButtonFocused = false))
    }

    @Test
    fun `AnalogTriggerEdgeDetector fires once per press with hysteresis for L2 and R2`() {
        val detector = AnalogTriggerEdgeDetector()
        assertTrue(detector.update(0.10f, 0.0f).isEmpty())
        assertEquals(listOf(GamepadTriggerEdge.L2_PRESSED), detector.update(0.75f, 0.0f))
        // Holding above threshold must not re-fire
        assertTrue(detector.update(0.80f, 0.0f).isEmpty())
        // Releasing below 0.20 resets hysteresis
        assertTrue(detector.update(0.05f, 0.0f).isEmpty())
        assertEquals(listOf(GamepadTriggerEdge.R2_PRESSED), detector.update(0.0f, 0.90f))
    }

    @Test
    fun `GamepadAxisSnapshot summarizes active sticks and L2 R2 triggers`() {
        val snap = GamepadAxisSnapshot(leftX = -0.82f, l2 = 0.65f, r2 = 0.02f)
        val summary = snap.activeAxesSummary()
        assertEquals(listOf("LS X -0.82", "L2 0.65"), summary)
    }

    @Test
    fun `resolveLibraryFocusTargetIndex restores focus in Grid and List and clamps fallback`() {
        val ids = listOf("nes-mario", "snes-chrono", "ps1-ff7", "gba-metroid")

        // Grid focus restoration
        LibraryFocusMemory.record("ps1-ff7", index = 2, isGridView = true)
        assertEquals(2, resolveLibraryFocusTargetIndex(ids, LibraryFocusMemory.lastFocusedGameId, LibraryFocusMemory.lastFocusedIndex))
        assertTrue(LibraryFocusMemory.lastIsGridView)

        // List focus restoration
        LibraryFocusMemory.record("snes-chrono", index = 1, isGridView = false)
        assertEquals(1, resolveLibraryFocusTargetIndex(ids, LibraryFocusMemory.lastFocusedGameId, LibraryFocusMemory.lastFocusedIndex))
        assertFalse(LibraryFocusMemory.lastIsGridView)

        // Filtered-out game falls back cleanly to clamped index
        assertEquals(3, resolveLibraryFocusTargetIndex(ids, "deleted-game", fallbackIndex = 9))
        assertEquals(-1, resolveLibraryFocusTargetIndex(emptyList(), "snes-chrono", fallbackIndex = 0))

        // Section switching via L2/R2 clamps cleanly
        assertEquals(0, nextLibrarySectionIndex(0, -1, 5))
        assertEquals(1, nextLibrarySectionIndex(0, +1, 5))
        assertEquals(4, nextLibrarySectionIndex(4, +1, 5))

        LibraryFocusMemory.clear()
    }
}
