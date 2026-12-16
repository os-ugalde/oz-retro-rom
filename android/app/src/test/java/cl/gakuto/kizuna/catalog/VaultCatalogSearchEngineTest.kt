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
}
