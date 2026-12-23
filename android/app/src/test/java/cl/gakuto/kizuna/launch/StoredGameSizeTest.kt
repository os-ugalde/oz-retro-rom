package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.data.AuthorizedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoredGameSizeTest {
    private fun label(name: String, bytes: Long) =
        StoredGameSize.label(StoredGameSize.Info(name, bytes), StoredGameSize::formatBytesCompact)

    private fun before(ext: String, source: AuthorizedSource?) =
        StoredGameSize.beforeDownload(ext, source, StoredGameSize::formatBytesCompact)

    @Test fun aDotInTheTitleIsNotAFormat() {
        assertNull(label("Super Mario Bros. 3", -1L))
    }

    @Test fun aMagnetWithItsSizeShowsSizeAndFormat() {
        val magnet = AuthorizedSource("magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567", "Game.rvz", expectedSize = 1_051_071_559L)
        assertEquals("1002.4 MB · RVZ", before("rvz", magnet))
    }

    @Test fun aDirectFileLinkWithItsSizeShowsSizeAndFormat() {
        val direct = AuthorizedSource("https://archive.org/download/some-item/Game.nes", "Game.nes", expectedSize = 262_160L)
        assertEquals("256 KB · NES", before("nes", direct))
    }

    @Test fun anUnresolvedInternetArchiveItemNeverShowsTheSizeOfTheWholeItem() {
        val item = AuthorizedSource("https://archive.org/details/some-item", null, expectedSize = 9_000_000_000L)
        assertEquals("ISO", before("iso", item))
        assertEquals("ISO", before("iso", AuthorizedSource("https://archive.org/download/x/y.iso", "y.iso", expectedSize = 0L)))
        assertEquals("ISO", before("iso", AuthorizedSource("https://archive.org/download/x/y.iso", "y.iso", expectedSize = -1L)))
        assertEquals("ISO", before("iso", null))
    }

    @Test fun withoutAFormatTheLabelSaysThereIsNoData() {
        assertEquals("Tamaño sin datos", before("", null))
        assertEquals("Tamaño sin datos", before(" ", AuthorizedSource("https://archive.org/details/x", null, expectedSize = 5L)))
        assertEquals("Tamaño sin datos", before("", AuthorizedSource("content://tree/x", null, expectedSize = 5L)))
    }

    @Test fun aSavedGameKeepsTheLabelOfItsRealFile() {
        assertEquals("669.3 MB · CUE", label("Street Fighter EX3 (USA).cue", 701_813_370L))
    }
}
