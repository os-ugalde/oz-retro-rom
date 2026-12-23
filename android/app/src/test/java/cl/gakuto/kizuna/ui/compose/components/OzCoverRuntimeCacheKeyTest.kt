package cl.gakuto.kizuna.ui.compose.components

import cl.gakuto.kizuna.util.CoverCopy
import cl.gakuto.kizuna.util.LibretroThumbnailHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class OzCoverRuntimeCacheKeyTest {
    private fun urls(fileName: String?) =
        LibretroThumbnailHelper.candidateUrls(null, "ps1", "Tekken 3", copy = CoverCopy.fromFileName(fileName))

    private fun key(candidates: List<String>) =
        OzCoverRuntimeCache.key("ps1", "Tekken 3", OzCoverRuntimeCache.variantOf(candidates))

    @Test
    fun regionsHaveTheirOwnKeyAndTheSameFileSharesIt() {
        assertNotEquals(key(urls("Tekken 3 (USA).chd")), key(urls("Tekken 3 (Germany).chd")))
        assertEquals(key(urls("Tekken 3 (Germany).chd")), key(urls("TEKKEN 3 (GERMANY).cue")))
        // The images the user picked come first and do not change whose cover it is.
        assertEquals(key(urls("Tekken 3 (Germany).chd")), key(listOf("content://mine.jpg") + urls("Tekken 3 (Germany).chd")))
    }

    @Test
    fun withoutLibretroBoxArtTheKeyIsTheOldOne() {
        listOf(emptyList(), listOf("https://cdn.example/hero.png"), urls(null).filter { "/Named_Snaps/" in it }).forEach {
            assertEquals("ps1|tekken 3", key(it))
        }
    }

    @Test
    fun ownImagesThenTheRememberedOneThenTheRestThenSteamGrid() {
        val libretro = urls(null)
        val remembered = libretro[4]
        val grid = "https://cdn.example/grid.png"
        val own = listOf("content://mine.jpg", "https://example.com/mine.jpg")

        assertEquals(
            own + remembered + libretro.filterNot { it == remembered } + grid,
            OzCoverRuntimeCache.ordered(own + libretro, remembered, grid),
        )
        assertEquals(libretro, OzCoverRuntimeCache.ordered(libretro, null, null))
        assertEquals(listOf(grid), OzCoverRuntimeCache.ordered(emptyList(), null, grid))
    }

    @Test
    fun syncedSagaCoverIsFoundByItsCard() {
        val list = LibretroThumbnailHelper.candidateUrls(null, "ps1", "Saga Key Test")
        fun sagaKey() = OzCoverRuntimeCache.key("ps1", "Saga Key Test", OzCoverRuntimeCache.variantOf(list))
        OzCoverRuntimeCache.put(sagaKey(), "https://cdn.example/saga.png")
        assertEquals("https://cdn.example/saga.png", OzCoverRuntimeCache.ordered(list, OzCoverRuntimeCache.get(sagaKey()), null).first())
    }
}
