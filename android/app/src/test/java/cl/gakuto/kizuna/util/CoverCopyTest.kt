package cl.gakuto.kizuna.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverCopyTest {
    @Test
    fun fileNameGivesTheExactNameAndItsRegions() {
        assertEquals(CoverCopy("Tekken 3 (Germany)", listOf("Germany")), CoverCopy.fromFileName("Tekken 3 (Germany).chd"))
        assertEquals("Dr. Mario (USA)", CoverCopy.fromFileName("Dr. Mario (USA)")?.stem)
        assertEquals("Juego (USA)", CoverCopy.fromFileName("Juego (USA) (Oz 2).cue")?.stem)
        assertTrue(CoverCopy.fromFileName("Juego (USA).m3u")!!.isPlaylist)
    }

    @Test
    fun aNameWithoutTagsIsNotACopy() {
        listOf(null, "", "Juego.iso", "Juego (Oz 2).iso", "Juego ().iso").forEach { assertNull(it, CoverCopy.fromFileName(it)) }
    }

    @Test
    fun catalogRegionFillsInOnlyWhenTheNameStatesNone() {
        assertEquals(listOf("Europe"), CoverCopy.of("Game (Rev 1).iso", "Europe")?.regions)
        assertEquals(listOf("Germany"), CoverCopy.of("Game (Germany).iso", "Europe")?.regions)
        assertEquals(CoverCopy(null, listOf("Korea")), CoverCopy.of("Game.iso", "Korea"))
    }

    @Test
    fun worldAndUnknownRegionsSayNothing() {
        listOf(null, "", "World", "Unknown", "MiNERVA Online").forEach { assertNull(it, CoverCopy.of("Game.iso", it)) }
        assertEquals(emptyList<String>(), CoverCopy.fromFileName("Game (World).iso")?.regions)
    }

    @Test
    fun contentUriIsReadWithoutTouchingTheFile() {
        val tree = "content://com.android.externalstorage.documents/tree/primary%3ARoms/document/primary%3ARoms%2FPS1%2F"
        assertEquals("Tekken 3 (Germany)", CoverCopy.fromContentUri(tree + "Tekken%203%20(Germany).chd")?.stem)
        assertEquals("A + B (USA)", CoverCopy.fromContentUri(tree + "A%20+%20B%20(USA).chd")?.stem)
        assertEquals("Juego (USA)", CoverCopy.fromContentUri("content://x/document/primary%3AJuego%20(USA).chd")?.stem)
        listOf(null, "", "content://downloads/document/msf%3A123", "content://x/%E0%ZZ").forEach {
            assertNull(it, CoverCopy.fromContentUri(it))
        }
    }
}
