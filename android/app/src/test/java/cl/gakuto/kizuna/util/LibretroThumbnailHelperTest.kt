package cl.gakuto.kizuna.util

import java.io.File
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibretroThumbnailHelperTest {

    @Test
    fun `buildUrl converts spaces in repo to underscores never percent20`() {
        val url = LibretroThumbnailHelper.buildUrl(
            repo = "Nintendo - Super Nintendo Entertainment System",
            folder = "Named_Boxarts",
            name = "Super Mario World (USA)",
        )
        assertTrue(
            "Expected underscore repo segment, got: $url",
            url.contains("/Nintendo_-_Super_Nintendo_Entertainment_System/master/Named_Boxarts/"),
        )
        assertFalse(
            "Repo segment must never contain %20 spaces: $url",
            url.substringBefore("/master/").contains("%20"),
        )
        assertTrue(url.endsWith("/Super%20Mario%20World%20(USA).png"))
    }

    @Test
    fun `candidateUrls expands untagged seed titles with colon and leading article`() {
        val zelda = LibretroThumbnailHelper.candidateUrls(
            repo = null,
            systemId = "snes",
            title = "The Legend of Zelda: A Link to the Past",
        )
        assertTrue(
            "Expected article + colon transform with USA suffix, got $zelda",
            zelda.any { it.endsWith("/Legend%20of%20Zelda,%20The%20-%20A%20Link%20to%20the%20Past%20(USA).png") },
        )

        val actRaiser = LibretroThumbnailHelper.candidateUrls(
            repo = "Nintendo_-_Super_Nintendo_Entertainment_System",
            systemId = "snes",
            title = "ActRaiser",
        )
        assertTrue(
            "Expected ActRaiser (USA).png before bare ActRaiser.png",
            actRaiser.first().endsWith("/ActRaiser%20(USA).png"),
        )
    }

    @Test
    fun `illegal libretro characters are sanitized to underscores`() {
        val url = LibretroThumbnailHelper.buildUrl(
            repo = "Nintendo_-_Super_Nintendo_Entertainment_System",
            folder = "Named_Boxarts",
            name = "Spider-Man & Venom",
        )
        assertTrue(url.endsWith("/Spider-Man%20_%20Venom.png"))
    }

    /** NT-02: every Nintendo console of the registry has the same thumbnail repo here and in libretro_systems.json. */
    @Test
    fun `the eleven Nintendo consoles use the repo of the registry`() {
        val registry = JSONArray(libretroSystemsAsset().readText())
        val repoById = (0 until registry.length()).associate { i ->
            registry.getJSONObject(i).let { it.getString("id") to it.optString("thumbnailRepo") }
        }
        NINTENDO_IDS.forEach { id ->
            val expected = repoById[id]
            assertTrue("$id is missing from libretro_systems.json", !expected.isNullOrBlank())
            assertEquals("repo of $id", expected, LibretroThumbnailHelper.repoForSystem(id))
        }
        assertEquals(LibretroThumbnailHelper.repoForSystem("gamecube"), LibretroThumbnailHelper.repoForSystem("gc"))
        assertEquals("Nintendo_-_Nintendo_DSi", LibretroThumbnailHelper.repoForSystem("dsi"))
    }

    private fun libretroSystemsAsset(): File = listOf(
        File("src/main/assets/libretro_systems.json"),
        File("app/src/main/assets/libretro_systems.json"),
    ).first(File::isFile)

    @Test
    fun `a Game Boy Color copy asks first for its own file name`() {
        val urls = LibretroThumbnailHelper.candidateUrls(
            repo = null,
            systemId = "gbc",
            title = "Pokemon - Crystal Version",
            copy = CoverCopy.fromFileName("Pokemon - Crystal Version (USA, Europe) (Rev 1).gbc"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Game_Boy_Color/master/" +
                "Named_Boxarts/Pokemon%20-%20Crystal%20Version%20(USA,%20Europe)%20(Rev%201).png",
            urls.first(),
        )
        val bare = urls.indexOfFirst { it.endsWith("/Named_Boxarts/Pokemon%20-%20Crystal%20Version.png") }
        assertTrue("the untagged title may stay as a late fallback, never before the copy", bare != 0)
    }

    @Test
    fun `a Wii copy asks for its own region and not for another one`() {
        val urls = LibretroThumbnailHelper.candidateUrls(
            repo = null,
            systemId = "wii",
            title = "Wii Sports",
            copy = CoverCopy.fromFileName("Wii Sports (Japan).rvz"),
        ).map { it.substringAfter("/master/") }
        assertEquals("Named_Boxarts/Wii%20Sports%20(Japan).png", urls.first())
        assertTrue(urls.all { it.startsWith("Named_") })
        val firstOther = urls.indexOfFirst { it == "Named_Boxarts/Wii%20Sports%20(USA).png" }
        assertTrue("(USA) of the generic list can only come after (Japan)", firstOther > 0)
    }

    @Test
    fun `Nintendo lists without a known copy do not move`() {
        NINTENDO_IDS.forEach { id ->
            val generic = LibretroThumbnailHelper.candidateUrls(null, id, "Some Game")
            assertTrue("$id has no candidates", generic.isNotEmpty())
            assertEquals(id, generic, LibretroThumbnailHelper.candidateUrls(null, id, "Some Game", copy = null))
            assertEquals(id, generic, LibretroThumbnailHelper.candidateUrls(null, id, "Some Game", copy = CoverCopy.fromFileName("Some Game.rom")))
        }
    }

    private companion object {
        val NINTENDO_IDS = listOf("nes", "snes", "n64", "gb", "gbc", "gba", "nds", "dsi", "3ds", "gamecube", "wii")
    }
}
