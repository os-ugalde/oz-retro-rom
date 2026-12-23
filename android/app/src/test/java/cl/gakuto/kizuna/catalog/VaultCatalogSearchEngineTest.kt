package cl.gakuto.kizuna.catalog

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultCatalogSearchEngineTest {

    @After
    fun tearDown() {
        VaultCatalogSearchEngine.resetForTest()
    }

    @Test
    fun `searchLocal matches hyphenated titles like Spider-Man when searching Spiderman`() {
        VaultCatalogSearchEngine.seedEntriesForTest(
            listOf(
                CatalogSearchItem(
                    id = "ps1-spiderman-1",
                    title = "Spider-Man",
                    edition = "(USA)",
                    platform = "ps1",
                    filename = "Spider-Man (USA).chd",
                    size = 450_000_000L,
                    provider = "MiNERVA",
                    searchText = "spider-man (usa) spider-man (usa).chd",
                ),
                CatalogSearchItem(
                    id = "ps1-spiderman-2",
                    title = "Spider-Man 2: Enter: Electro",
                    edition = "(USA)",
                    platform = "ps1",
                    filename = "Spider-Man 2 - Enter Electro (USA).chd",
                    size = 480_000_000L,
                    provider = "MiNERVA",
                    searchText = "spider-man 2: enter: electro (usa)",
                ),
            ),
        )

        val hits = VaultCatalogSearchEngine.searchLocal("Spiderman", platform = "ps1")
        assertEquals(2, hits.size)
        assertEquals("Spider-Man", hits.first().title)
    }

    @Test
    fun `parseInternetArchiveJson filters out UMD video, PC mods, Nintendo 14KB stubs and PS2 titles when searching PS1`() {
        val sampleIaJson = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "spiderman-3-umd-video-iso",
                    "title": "Spiderman 3 UMD Video ISO",
                    "item_size": 1614300000,
                    "subject": ["psp", "umd"]
                  },
                  {
                    "identifier": "yn-sections-mods-spiderman-2000",
                    "title": "YN Section's Mods (Spiderman 2000)",
                    "item_size": 60600000,
                    "subject": ["mods"]
                  },
                  {
                    "identifier": "the-amazing-spiderman-nintendo",
                    "title": "The Amazing Spiderman Nintendo",
                    "item_size": 14336,
                    "subject": ["nes"]
                  },
                  {
                    "identifier": "spiderman-2-ps2-iso",
                    "title": "Spiderman 2 The Game (PS2)",
                    "item_size": 539100000,
                    "subject": ["playstation 2"]
                  },
                  {
                    "identifier": "spider-man-ps1-usa-redump",
                    "title": "Spider-Man (USA) (Sony PlayStation)",
                    "item_size": 452000000,
                    "subject": ["ps1", "redump"]
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = VaultCatalogSearchEngine.parseInternetArchiveJson(
            jsonText = sampleIaJson,
            platform = "ps1",
            inferPlatform = false,
            query = "Spiderman",
        )

        assertEquals(1, parsed.size)
        assertEquals("Spider-Man (USA) (Sony PlayStation)", parsed.first().title)
        assertFalse(parsed.any { "UMD" in it.title || "Mods" in it.title || "Nintendo" in it.title })
    }

    @Test
    fun `parseMyrientDirectoryLinks and matchMyrientEntries find clean Redump matches`() {
        val sampleHtml = """
            <table>
              <tr><td><a href="../">Parent Directory/</a></td></tr>
              <tr><td><a href="Spider-Man%20(USA).zip">Spider-Man (USA).zip</a></td></tr>
              <tr><td><a href="Spider-Man%20(Demo).zip">Spider-Man (Demo).zip</a></td></tr>
              <tr><td><a href="Spider-Man%202%20-%20Enter%20Electro%20(USA).zip">Spider-Man 2 - Enter Electro (USA).zip</a></td></tr>
            </table>
        """.trimIndent()

        val links = VaultCatalogSearchEngine.parseMyrientDirectoryLinks(sampleHtml)
        val matches = VaultCatalogSearchEngine.matchMyrientEntries(
            entries = links,
            baseUrl = "https://myrient.erista.me/files/Redump/Sony%20-%20PlayStation/",
            query = "Spiderman",
            platform = "ps1",
        )

        assertEquals(2, matches.size)
        assertTrue(matches.all { it.provider == "Myrient" })
        assertTrue(matches.none { "Demo" in it.filename })
    }

    @Test
    fun `deduplicateAndPrioritizeDirect collapses duplicate MiNERVA regions and ranks HTTP Myrient first`() {
        val raw = listOf(
            CatalogSearchItem(
                id = "m-eu",
                title = "Spider-Man",
                edition = "(Europe)",
                platform = "ps1",
                filename = "Spider-Man (Europe).chd",
                size = 415_000_000L,
                infoHash = "abc123",
                provider = "MiNERVA Online",
            ),
            CatalogSearchItem(
                id = "m-usa",
                title = "Spider-Man",
                edition = "(USA)",
                platform = "ps1",
                filename = "Spider-Man (USA).chd",
                size = 415_000_000L,
                infoHash = "def456",
                provider = "MiNERVA Online",
            ),
            CatalogSearchItem(
                id = "myrient-usa",
                title = "Spider-Man",
                edition = "(USA)",
                platform = "ps1",
                filename = "Spider-Man (USA).zip",
                size = 415_000_000L,
                provider = "Myrient",
                archiveUrl = "https://myrient.erista.me/files/Redump/Sony%20-%20PlayStation/Spider-Man%20(USA).zip",
            ),
        )

        val ranked = VaultCatalogSearchEngine.deduplicateAndPrioritizeDirect(raw)
        assertEquals(2, ranked.size)
        assertEquals("Myrient", ranked.first().provider)
        assertEquals("(USA)", ranked.last().edition)
    }

    @Test
    fun `GameDescriptions rejects PS4 2018 Spider-Man description for PS1 and accepts PS1 2000`() {
        val ps4Text = "Marvel's Spider-Man is a 2018 action-adventure game developed by Insomniac Games for PlayStation 4."
        val ps1Text = "Spider-Man is a 2000 action-adventure video game developed by Neversoft for PlayStation."

        assertFalse(GameDescriptions.isDescriptionCompatibleWithSystem(ps4Text, "ps1"))
        assertTrue(GameDescriptions.isDescriptionCompatibleWithSystem(ps1Text, "ps1"))
    }

    @Test
    fun `Game Boy family asks MiNERVA for the console names it really has`() {
        // Measured 2026-12-11: "Game Boy" returns 0 rows, "Nintendo Game Boy" returns No-Intro rows.
        assertEquals("Nintendo Game Boy", VaultCatalogSearchEngine.REMOTE_CONSOLE_NAMES["gb"])
        assertEquals("Nintendo Game Boy Color", VaultCatalogSearchEngine.REMOTE_CONSOLE_NAMES["gbc"])
        assertEquals("Nintendo Game Boy Advance", VaultCatalogSearchEngine.REMOTE_CONSOLE_NAMES["gba"])
    }

    @Test
    fun `MiNERVA search URL carries the console and the No-Intro group only for cartridge consoles`() {
        fun params(url: String): Map<String, String> =
            url.substringAfter('?').split('&').associate {
                val (k, v) = it.split('=', limit = 2)
                k to java.net.URLDecoder.decode(v, "UTF-8")
            }

        val gb = VaultCatalogSearchEngine.minervaSearchUrl("tetris", "gb")!!
        assertTrue(gb.startsWith("https://minerva-archive.org/v1/api/rom/search?"))
        val gbParams = params(gb)
        assertEquals("tetris", gbParams["query"])
        assertEquals("Nintendo Game Boy", gbParams["console"])
        assertEquals("No-Intro", gbParams["group"])
        assertEquals("40", gbParams["limit"])

        for (cartridge in listOf("gbc", "gba", "nes", "snes", "n64", "nds")) {
            assertEquals("No-Intro", params(VaultCatalogSearchEngine.minervaSearchUrl("mario", cartridge)!!)["group"])
        }
        // Disc consoles live in Redump: a No-Intro filter would empty them.
        for (disc in listOf("ps1", "ps2", "psp", "gc", "gamecube", "wii")) {
            val url = VaultCatalogSearchEngine.minervaSearchUrl("mario", disc)!!
            assertFalse("$disc must not carry a group", "group=" in url)
        }
        assertEquals(null, VaultCatalogSearchEngine.minervaSearchUrl("tetris", ""))
        assertEquals(null, VaultCatalogSearchEngine.minervaSearchUrl("tetris", "3ds"))
    }

    @Test
    fun `Game Boy and Nintendo consoles search Internet Archive with their own terms`() {
        val mixedIaTerms =
            "(\"Nintendo DS\" OR NDS OR PSP OR \"PlayStation Portable\" OR Dreamcast OR GameCube OR \"Nintendo Wii\" OR internetarcade)"
        for (plat in listOf("gb", "gbc", "gba", "nes", "snes", "n64")) {
            val expr = VaultCatalogSearchEngine.iaSearchExpression("zelda", plat)
            assertTrue("$plat must not mix other consoles", mixedIaTerms !in expr)
            assertTrue("title:(zelda)" in expr)
        }
        assertTrue("\"Game Boy\"" in VaultCatalogSearchEngine.iaSearchExpression("zelda", "gb"))
        assertTrue(VaultCatalogSearchEngine.iaSearchExpression("x", "").contains(mixedIaTerms))
    }

    @Test
    fun `a MiNERVA Game Boy row is saved as a Game Boy game with its art and core`() {
        val magnet = "magnet:?xt=urn:btih:a23ee47c4235d9109ce93c0742d41dbd5f5117d5&dn=Minerva_Myrient"
        val gbJson = """[{"id":11,"console":"Nintendo Game Boy","group":"No-Intro","full_path":"./No-Intro/Nintendo - Game Boy/Tetris (World) (Rev 1).zip","magnet":"$magnet","so_id":0}]"""
        val gbItems = VaultCatalogSearchEngine.parseMinervaRemoteJson(gbJson, "gb")
        assertEquals(1, gbItems.size)
        assertEquals("gb", gbItems.single().platform)
        val gb = VaultCatalogSearchEngine.toGameEntity(gbItems.single())
        assertEquals("gb", gb.systemId)
        assertEquals("Nintendo_-_Game_Boy", gb.thumbnailRepo)
        assertEquals("gambatte_libretro_android.so", gb.coreId)
        assertTrue(gb.virtualExtension.isNotBlank())
        assertEquals("Tetris", gb.title)

        val gbcJson = """[{"id":12,"console":"Nintendo Game Boy Color","group":"No-Intro","full_path":"./No-Intro/Nintendo - Game Boy Color/Pokemon - Crystal Version (USA, Europe) (Rev 1).zip","magnet":"$magnet","so_id":3}]"""
        val gbc = VaultCatalogSearchEngine.toGameEntity(VaultCatalogSearchEngine.parseMinervaRemoteJson(gbcJson, "gbc").single())
        assertEquals("gbc", gbc.systemId)
        assertEquals("Nintendo_-_Game_Boy_Color", gbc.thumbnailRepo)
        assertEquals("gambatte_libretro_android.so", gbc.coreId)
        assertTrue(gbc.virtualExtension.isNotBlank())
    }
}
