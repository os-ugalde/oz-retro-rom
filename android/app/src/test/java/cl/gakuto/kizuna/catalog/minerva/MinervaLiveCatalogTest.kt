package cl.gakuto.kizuna.catalog.minerva

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MinervaLiveCatalogTest {
    @Test fun exactNoIntroNameResolvesToItsTorrentCoordinates() {
        val catalog = catalog(
            search = rows(row(10, "No-Intro/Nintendo - Game Boy/$TETRIS.zip")),
            details = mapOf(10L to detail(10, "No-Intro/Nintendo - Game Boy/$TETRIS.zip", soId = 4, region = "World")),
        )
        val match = catalog.resolve("gb", TETRIS)!!
        assertEquals("$TETRIS.zip", match.fileName)
        assertEquals("No-Intro/Nintendo - Game Boy", match.collection)
        assertEquals(4, match.torrentFileIndex)
        assertEquals("Minerva_Myrient/No-Intro/Nintendo - Game Boy/$TETRIS.zip", match.torrentFilePath)
        assertEquals(INFOHASH, match.infoHash)
        assertEquals("World", match.region)
        val plan = match.toSourcePlan("libretro-gb-tetris")
        assertTrue(plan.selectedSource.isMagnet)
        assertEquals(4, plan.selectedSource.torrentFileIndex)
        assertEquals("MiNERVA", plan.selectedSource.sourceLabel)
    }

    @Test fun anotherRevisionRegionOrConsoleIsNeverSubstituted() {
        val catalog = catalog(
            search = rows(
                row(1, "No-Intro/Nintendo - Game Boy/Tetris (World).zip"),
                row(2, "No-Intro/Nintendo - Game Boy/Tetris (Japan) (Rev 1).zip"),
                row(3, "No-Intro/Nintendo - Game Boy Color/$TETRIS.zip"),
                row(4, "No-Intro/Nintendo - Game Boy (Private)/$TETRIS.zip"),
            ),
            details = emptyMap(),
        )
        assertNull(catalog.resolve("gb", TETRIS))
    }

    @Test fun theDatRomNameIsAcceptedWhenItDiffersFromTheTitle() {
        val path = "No-Intro/Sega - Mega Drive - Genesis/Sonic The Hedgehog (USA, Europe).zip"
        val catalog = catalog(rows(row(7, path)), mapOf(7L to detail(7, path)))
        assertEquals(7L, catalog.resolve("genesis", "Sonic the Hedgehog", romName = "Sonic The Hedgehog (USA, Europe)")?.recordId)
    }

    @Test fun consolesRomgiDoesNotKnowMatchByConsoleNameAndExactFile() {
        val ws = "No-Intro/Bandai - WonderSwan/Gunpey (Japan).zip"
        val wsc = "No-Intro/Bandai - WonderSwan Color/Gunpey EX (Japan).zip"
        val catalog = catalog(rows(row(20, ws), row(21, wsc)), mapOf(20L to detail(20, ws), 21L to detail(21, wsc)))
        assertEquals(20L, catalog.resolve("wonderswan", "Gunpey (Japan)")?.recordId)
        assertEquals(21L, catalog.resolve("wonderswan-color", "Gunpey EX (Japan)")?.recordId)
        // A WonderSwan Color file is never taken for the original WonderSwan.
        assertNull(catalog.resolve("wonderswan", "Gunpey EX (Japan)"))
    }

    @Test fun twoEquallyGoodFoldersAreAmbiguousSoNothingIsPicked() {
        val a = "No-Intro/Commodore - Commodore 64/Paradroid (Europe).zip"
        val b = "No-Intro/Commodore - Commodore 64 (PP)/Paradroid (Europe).zip"
        val catalog = catalog(rows(row(30, a), row(31, b)), mapOf(30L to detail(30, a), 31L to detail(31, b)))
        assertNull(catalog.resolve("commodore-64", "Paradroid (Europe)"))
    }

    @Test fun twoExactFoldersOfTheSameConsoleStayAmbiguous() {
        val main = "No-Intro/Atari - Atari 7800 (A78)/Asteroids (USA).zip"
        val bin = "No-Intro/Atari - Atari 7800 (BIN)/Asteroids (USA).zip"
        val catalog = catalog(rows(row(40, bin), row(41, main)), mapOf(40L to detail(40, bin), 41L to detail(41, main)))
        // Both are exact folders for the 7800: an equal-rank tie stays ambiguous.
        assertNull(catalog.resolve("atari-7800", "Asteroids (USA)"))
    }

    @Test fun recordThatDisagreesWithTheSearchRowIsRejected() {
        val path = "No-Intro/Nintendo - Game Boy/$TETRIS.zip"
        val catalog = catalog(rows(row(10, path)), mapOf(10L to detail(10, "No-Intro/Nintendo - Game Boy/Other (World).zip")))
        assertNull(catalog.resolve("gb", TETRIS))
    }

    @Test fun discGamesAndUnknownConsolesAreLeftToOtherSources() {
        val catalog = MinervaLiveCatalog(http = { error("must not be called") })
        assertFalse(catalog.supports("ps1", "Final Fantasy VII (USA) (Disc 1)"))
        assertFalse(catalog.supports("gb", "Odd Game (Japan) (Disc 1)"))
        assertFalse(catalog.supports("scummvm", "Beneath a Steel Sky"))
        assertTrue(catalog.supports("msx", "Knightmare (Japan)"))
        assertNull(catalog.resolve("ps1", "Final Fantasy VII (USA) (Disc 1)"))
    }

    @Test fun searchQueryDropsPunctuationThatOnlyNarrowsTokens() {
        assertEquals("Sonic The Hedgehog USA Europe", MinervaLiveCatalog.searchQuery("Sonic The Hedgehog (USA, Europe)"))
    }

    @Test fun everyMappedConsoleUsesNoIntroAndRuleConsolesKeepFamiliesApart() {
        MinervaLiveCatalog.SYSTEMS.values.forEach { assertEquals("No-Intro", it.group) }
        val systems = MinervaLiveCatalog.SYSTEMS
        assertTrue(systems.getValue("msx").accepts("Microsoft - MSX"))
        assertFalse(systems.getValue("msx").accepts("Microsoft - MSX2"))
        assertTrue(systems.getValue("msx2").accepts("Microsoft - MSX2"))
        assertTrue(systems.getValue("ngpc").accepts("SNK - NeoGeo Pocket Color".replace("NeoGeo", "Neo Geo")))
        assertFalse(systems.getValue("ngp").accepts("SNK - Neo Geo Pocket Color"))
        assertFalse(systems.getValue("amiga").accepts("Commodore - Amiga CD32"))
    }

    private fun catalog(search: String, details: Map<Long, String>) = MinervaLiveCatalog(
        http = { url ->
            if (url.contains("/v1/api/rom/search")) {
                if (url.contains("offset=0")) search else "[]"
            } else {
                details[url.substringAfter("id=").toLong()] ?: error("unexpected $url")
            }
        },
    )

    private fun rows(vararg rows: String) = rows.joinToString(",", "[", "]")
    private fun row(id: Long, path: String) = """{"id":$id,"full_path":"./$path","so_id":0}"""
    private fun detail(id: Long, path: String, soId: Int = 0, region: String = "USA") = """
        <script>window.rom = {"id":$id,"full_path":"./$path","file_name":"${path.substringAfterLast('/')}","size":65536,"sha1":"ca2f3eb6b0fc21e7d71528cfaf64eff62d7496c6","crc32":"fb442ac9","so_id":$soId,"region":"$region","group":"No-Intro"};</script>
        <a id="magnet" href="magnet:?xt=urn:btih:$INFOHASH&amp;dn=Minerva_Myrient"></a>
    """.trimIndent()

    companion object {
        const val TETRIS = "Tetris (World) (Rev 1)"
        const val INFOHASH = "811e19de482dc7769e1efdee9f04e3eef5f51ad5"
    }
}
