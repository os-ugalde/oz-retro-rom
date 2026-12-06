package cl.gakuto.kizuna.catalog

import cl.gakuto.kizuna.catalog.minerva.MinervaLiveCatalog
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.GameSourceChain
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceAvailabilityPolicyTest {
    @Test
    fun localRomAlwaysReportsLocalReady() {
        val result = SourceAvailabilityPolicy.evaluate(
            systemId = "xbox",
            hasLocalRom = true,
            torrentsEnabled = false,
            autoDownloadEnabled = false,
        )
        assertEquals(SourceAvailabilityTier.LOCAL_READY, result.tier)
        assertEquals("En biblioteca", result.badgeLabel)
    }

    @Test
    fun localOnlyConsolesAreHonestAboutRequiringOwnRom() {
        listOf("xbox", "ps3", "switch", "3do", "scummvm", "dos", "pico8").forEach { system ->
            val result = SourceAvailabilityPolicy.evaluate(
                systemId = system,
                hasLocalRom = false,
                torrentsEnabled = true,
                autoDownloadEnabled = true,
            )
            assertEquals(system, SourceAvailabilityTier.LOCAL_ROM_ONLY, result.tier)
            assertEquals("Solo ROM propia", result.badgeLabel)
        }
    }

    @Test
    fun minervaOnlyConsoleFlagsWhenTorrentsAreOff() {
        val off = SourceAvailabilityPolicy.evaluate(
            systemId = "wonderswan",
            hasLocalRom = false,
            torrentsEnabled = false,
            autoDownloadEnabled = true,
        )
        assertEquals(SourceAvailabilityTier.TORRENT_REQUIRED_OFF, off.tier)
        assertEquals("Requiere torrents", off.badgeLabel)

        val on = SourceAvailabilityPolicy.evaluate(
            systemId = "wonderswan",
            hasLocalRom = false,
            torrentsEnabled = true,
            autoDownloadEnabled = true,
        )
        assertEquals(SourceAvailabilityTier.TORRENT_ONLY, on.tier)
        assertEquals("Vía MiNERVA", on.badgeLabel)
    }

    @Test
    fun directAndMinervaConsoleReflectsBothSourcesWhenTorrentsEnabled() {
        val both = SourceAvailabilityPolicy.evaluate(
            systemId = "snes",
            hasLocalRom = false,
            torrentsEnabled = true,
            autoDownloadEnabled = true,
        )
        assertEquals(SourceAvailabilityTier.DIRECT_AND_TORRENT, both.tier)

        val directOnly = SourceAvailabilityPolicy.evaluate(
            systemId = "snes",
            hasLocalRom = false,
            torrentsEnabled = false,
            autoDownloadEnabled = true,
        )
        assertEquals(SourceAvailabilityTier.DIRECT_HTTPS, directOnly.tier)
    }

    @Test
    fun gameSourceChainTimesOutSlowStepAndContinuesToNextProvider() = runBlocking {
        val dummyGame = GameEntity(
            id = "snes-test",
            title = "Chrono Trigger (USA)",
            normalizedTitle = "chrono trigger",
            platform = "SNES",
            systemId = "snes",
            year = 1995,
            region = "USA",
            thumbnailRepo = null,
            source = "libretro",
            launchValidated = false,
            coreId = null,
            virtualExtension = "sfc",
            romSet = "Chrono Trigger (USA)",
        )
        val slowStep = GameSourceChain.step("SlowProvider") {
            delay(500L)
            null
        }
        val fastStep = GameSourceChain.step("FastProvider") { null }
        val chain = GameSourceChain(listOf(slowStep, fastStep), stepTimeoutMs = 40L)
        val result = chain.resolve(dummyGame, torrentsEnabled = true)
        assertNull(result.first)
        assertEquals(listOf("SlowProvider"), result.timedOutProviders)
    }

    @Test
    fun minervaLiveCatalogCachesLookupsWithinTtl() {
        var calls = 0
        var clock = 1_000L
        val catalog = MinervaLiveCatalog(
            http = { _ ->
                calls++
                "[]"
            },
            cacheTtlMs = 60_000L,
            nowMillis = { clock },
        )
        assertNull(catalog.resolve("snes", "Unknown Game (USA)"))
        assertEquals(1, calls)
        // Second call within TTL hits the cache without touching HTTP.
        assertNull(catalog.resolve("snes", "Unknown Game (USA)"))
        assertEquals(1, calls)
        // Advancing past TTL triggers a fresh lookup.
        clock += 61_000L
        assertNull(catalog.resolve("snes", "Unknown Game (USA)"))
        assertEquals(2, calls)
        assertTrue(catalog.supports("wonderswan", "Gunpey (Japan)"))
    }
}
