package cl.gakuto.kizuna.util

import android.app.Application
import android.net.Uri
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryOrigin
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SteamGridIconCleanupTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    private val megaManX = GameEntity(
        id = "snes-mega-man-x",
        title = "Mega Man X (USA)",
        normalizedTitle = "mega man x",
        platform = "Super Nintendo",
        systemId = "snes",
        year = 1993,
        region = "USA",
        thumbnailRepo = null,
        source = "test",
        launchValidated = true,
        coreId = null,
        virtualExtension = "sfc",
        libraryOrigin = LibraryOrigin.DOWNLOADED.name,
    )

    @Test
    fun `a SteamGridDB square icon never stands in for the cover on a tile`() {
        val prefs = AppPreferences(app)
        prefs.setSyncedGameIconLocalUri(megaManX.id, "file:///data/steamgriddb-icons/snes/x.png")
        val tile = ArtworkResolver.tileCandidates(app, prefs, megaManX)
        assertFalse(tile.any { "steamgriddb-icons" in it })
        assertEquals(ArtworkResolver.candidates(app, prefs, megaManX), tile)
        assertTrue("Libretro box art comes first", tile.first().contains("Named_Boxarts"))
    }

    @Test
    fun `the cleanup forgets the icons once and keeps the art the user picked`() {
        val prefs = AppPreferences(app)
        val iconDir = File(app.filesDir, "${SteamGridIconCleanup.ICON_DIR}/snes").apply { mkdirs() }
        File(iconDir, "snes-mega-man-x.png").writeBytes(byteArrayOf(1, 2, 3))
        prefs.setSyncedGameIconLocalUri(megaManX.id, Uri.fromFile(File(iconDir, "snes-mega-man-x.png")).toString())
        prefs.setSyncedGameIconLocalUri("ps1-ddr", "file:///x/ddr.png")
        prefs.setCustomArtworkUri("ps1-ddr", Uri.parse("content://picked/ddr.jpg"))

        assertEquals(2, SteamGridIconCleanup.runOnce(app, prefs))

        assertNull(prefs.syncedGameIconLocalUri(megaManX.id))
        assertNull(prefs.syncedGameIconLocalUri("ps1-ddr"))
        assertFalse(File(app.filesDir, SteamGridIconCleanup.ICON_DIR).exists())
        assertEquals("content://picked/ddr.jpg", prefs.customArtworkUri("ps1-ddr").toString())
        // Runs only once.
        prefs.setSyncedGameIconLocalUri("later", "file:///x/later.png")
        assertEquals(0, SteamGridIconCleanup.runOnce(app, prefs))
    }

    @Test
    fun `saving the SteamGridDB key does not start a download by itself`() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val sources = listOf(
            "cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt",
        ).map { File(root, it).readText() }
        sources.forEach { assertFalse(it.contains("syncAllArtwork(includePcHub = false)")) }
        assertFalse(File(root, "cl/gakuto/kizuna/launch/SteamGridDbIconSyncManager.kt").exists())
    }
}
