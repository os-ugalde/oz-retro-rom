package cl.gakuto.kizuna.util

import android.app.Application
import android.net.Uri
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.data.GameEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class ArtworkResolverCopyTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val prefs = AppPreferences(app)

    @Test
    fun savedFileWinsOverThePickedDownloadTheTitleAndTheRegion() {
        val id = "copy-order"
        prefs.setAuthorizedSource(id, AuthorizedSource("https://example.com/x", "Game (Japan).chd"))
        val saved = game(id, "Game (USA)", "Europe", "content://x/document/primary%3AGame%20(Germany).chd")

        assertEquals("Game (Germany)", ArtworkResolver.copyOf(prefs, saved)?.stem)
        assertEquals("Game (Japan)", ArtworkResolver.copyOf(prefs, saved.copy(contentUri = null))?.stem)
        prefs.setAuthorizedSource(id, null)
        assertEquals("Game (USA)", ArtworkResolver.copyOf(prefs, saved.copy(contentUri = null))?.stem)
        assertEquals(CoverCopy(null, listOf("Europe")), ArtworkResolver.copyOf(prefs, saved.copy(contentUri = null, title = "Game")))
        assertNull(ArtworkResolver.copyOf(prefs, saved.copy(contentUri = null, title = "Game", region = "World")))
        assertNull(ArtworkResolver.copyOf(prefs, saved.copy(systemId = "arcade-fbneo")))
    }

    @Test
    fun pickedImageThenExactThenSyncedThenTheRest() {
        val id = "row-order"
        val synced = "file:///data/artwork-sync/ps1/x.png"
        prefs.setCustomArtworkUri(id, Uri.parse("content://picked/a.jpg"))
        prefs.setSyncedArtworkLocalUri(id, synced)
        val unknown = game(id, "Tekken 3", "", null)
        val german = unknown.copy(contentUri = "content://x/document/primary%3ATekken%203%20(Germany).chd")

        val generic = ArtworkResolver.candidates(app, prefs, unknown)
        assertEquals(listOf("content://picked/a.jpg", synced), generic.take(2))

        val row = ArtworkResolver.candidates(app, prefs, german)
        assertEquals("content://picked/a.jpg", row[0])
        assertTrue(row[1], row[1].endsWith("/Named_Boxarts/Tekken%203%20(Germany).png"))
        assertTrue(row[2], row[2].endsWith("/Named_Boxarts/Tekken%203%20(Europe).png"))
        assertEquals(synced, row[3])
        assertTrue(row.containsAll(generic))
        // A place that shows one image only keeps the stored one.
        prefs.setCustomArtworkUri(id, null)
        assertEquals(synced, ArtworkResolver.singleCandidate(app, prefs, german))
    }

    private fun game(id: String, title: String, region: String, contentUri: String?) = GameEntity(
        id = id,
        title = title,
        normalizedTitle = title.lowercase(),
        platform = "PlayStation",
        systemId = "ps1",
        year = null,
        region = region,
        thumbnailRepo = null,
        source = "test",
        launchValidated = true,
        coreId = null,
        virtualExtension = "chd",
        contentUri = contentUri,
    )
}
