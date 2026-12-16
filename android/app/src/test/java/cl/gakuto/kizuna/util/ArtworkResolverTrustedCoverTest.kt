package cl.gakuto.kizuna.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkResolverTrustedCoverTest {
    private val cover = "https://raw.githubusercontent.com/libretro-thumbnails/x/master/a.png"

    @Test
    fun acceptsOnlyTheCoverOzAlreadyLoadedForThatGame() {
        ArtworkResolver.recordLoadedUrl("game-trusted-1", cover)
        assertEquals(cover, ArtworkResolver.trustedLaunchCoverUrl(cover, "game-trusted-1"))
        assertEquals(cover, ArtworkResolver.trustedLaunchCoverUrl("  $cover  ", "game-trusted-1"))
    }

    @Test
    fun ignoresUrlsSuppliedByOtherApps() {
        ArtworkResolver.recordLoadedUrl("game-trusted-2", cover)
        assertNull(ArtworkResolver.trustedLaunchCoverUrl("http://192.168.1.10:17894/track.png", "game-trusted-2"))
        assertNull(ArtworkResolver.trustedLaunchCoverUrl(cover, "game-never-loaded"))
    }

    @Test
    fun ignoresMissingValues() {
        assertNull(ArtworkResolver.trustedLaunchCoverUrl(null, "g"))
        assertNull(ArtworkResolver.trustedLaunchCoverUrl("   ", "g"))
        assertNull(ArtworkResolver.trustedLaunchCoverUrl(cover, null))
    }
}
