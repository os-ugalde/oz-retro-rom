package cl.gakuto.kizuna.ui.compose.overlay

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RetroArchSaveStateScannerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun scansOccupiedSlotsWithThumbnailsAndLeavesEmptyOnesHonest() {
        val dir = tempFolder.newFolder("Snes9x")
        val state0 = File(dir, "Chrono Trigger (USA).state").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val thumb0 = File(dir, "Chrono Trigger (USA).state.png").apply { writeBytes(byteArrayOf(9, 8, 7)) }
        val state2 = File(dir, "Chrono Trigger (USA).state2").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        // No thumbnail for slot 2.

        val slots = RetroArchSaveStateScanner.scanDirectory(dir, "Chrono Trigger (USA)", maxSlots = 4)
        assertEquals(4, slots.size)

        assertTrue(slots[0].occupied)
        assertEquals(thumb0.absolutePath, slots[0].thumbnailPath)
        assertFalse(slots[0].timestampLabel == "Vacío")

        assertFalse(slots[1].occupied)
        assertNull(slots[1].thumbnailPath)
        assertEquals("Vacío", slots[1].timestampLabel)

        assertTrue(slots[2].occupied)
        assertNull(slots[2].thumbnailPath)
        assertTrue(state2.exists() && state0.exists())
    }
}
