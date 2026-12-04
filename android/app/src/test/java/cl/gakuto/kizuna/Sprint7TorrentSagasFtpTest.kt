package cl.gakuto.kizuna

import cl.gakuto.kizuna.catalog.GameDescriptions
import cl.gakuto.kizuna.ftp.FtpTargetConfig
import cl.gakuto.kizuna.ftp.orderMultiDiscUploadNames
import cl.gakuto.kizuna.launch.TorrentFallbackPolicy
import cl.gakuto.kizuna.sagas.SagasRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Sprint7TorrentSagasFtpTest {

    @Test
    fun `TorrentFallbackPolicy triggers automatic direct fallback when stuck at metadata or 0 percent`() {
        assertTrue(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = true,
                elapsedMs = TorrentFallbackPolicy.METADATA_STALL_FALLBACK_MS,
                downloadedBytes = 0L,
                bytesPerSecond = 0L,
                stage = "Obteniendo metadatos del torrent…",
            ),
        )
        assertTrue(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = true,
                elapsedMs = TorrentFallbackPolicy.ZERO_PROGRESS_FALLBACK_MS,
                downloadedBytes = 0L,
                bytesPerSecond = 0L,
                stage = "Descargando archivo seleccionado…",
            ),
        )
        // Active global rate gets 90s grace window for large PS1 first piece, then falls back
        assertFalse(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = true,
                elapsedMs = TorrentFallbackPolicy.ZERO_PROGRESS_FALLBACK_MS,
                downloadedBytes = 0L,
                bytesPerSecond = 909_000L,
                stage = "Descargando archivo seleccionado…",
            ),
        )
        assertTrue(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = true,
                elapsedMs = TorrentFallbackPolicy.ACTIVE_RATE_ZERO_PROGRESS_FALLBACK_MS,
                downloadedBytes = 0L,
                bytesPerSecond = 909_000L,
                stage = "Descargando archivo seleccionado…",
            ),
        )
        // Must NOT fallback once bytes are flowing or without direct alternative
        assertFalse(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = true,
                elapsedMs = 60_000L,
                downloadedBytes = 256_000L,
                bytesPerSecond = 120_000L,
                stage = "Descargando archivo seleccionado…",
            ),
        )
        assertFalse(
            TorrentFallbackPolicy.shouldFallbackToDirect(
                isTorrent = true,
                hasDirectFallback = false,
                elapsedMs = 60_000L,
                downloadedBytes = 0L,
                bytesPerSecond = 0L,
                stage = "Obteniendo metadatos del torrent…",
            ),
        )
    }

    @Test
    fun `DDR saga is featured first with multiplatform entries and Dragon Ball includes PS1`() {
        val sagas = SagasRepository.buildSagas(emptyList())
        assertTrue(sagas.isNotEmpty())
        val first = sagas.first()
        assertEquals("dance-dance-revolution", first.id)
        assertTrue(first.featured)
        val ddrConsoles = first.entries.map { it.consoleKey }.toSet()
        assertTrue(ddrConsoles.containsAll(setOf("arcade", "ps1", "n64", "ps2")))

        val dragonBall = sagas.first { it.id == "dragon-ball" }
        val dbPs1Count = dragonBall.entries.count { it.consoleKey == "ps1" }
        assertTrue("Expected PS1 entries in Dragon Ball saga", dbPs1Count >= 3)
    }

    @Test
    fun `GameDescriptions rejects cross-console metadata such as GBC description for PS1`() {
        val gbcText = "Dragon Ball Z: Legendary Super Warriors es un juego de cartas por turnos para Game Boy Color."
        assertFalse(GameDescriptions.isDescriptionCompatibleWithSystem(gbcText, "ps1"))
        assertTrue(GameDescriptions.isDescriptionCompatibleWithSystem(gbcText, "gbc"))

        val ps1Text = "Juego de lucha 2D lanzado en PlayStation con 22 personajes jugables."
        assertTrue(GameDescriptions.isDescriptionCompatibleWithSystem(ps1Text, "ps1"))

        val neutralText = "Clásico de acción y aventura con combates intensos y múltiples finales."
        assertTrue(GameDescriptions.isDescriptionCompatibleWithSystem(neutralText, "ps1"))
    }

    @Test
    fun `FtpTargetConfig supports EmuELEC defaults and DuckStation PS1 or Resonance Dreamcast overrides`() {
        val emuelec = FtpTargetConfig.emuelecPreset()
        assertEquals("/storage/roms/snes", emuelec.resolveRemoteDir("snes"))
        assertEquals("/storage/roms/psx", emuelec.resolveRemoteDir("ps1"))

        val custom = emuelec
            .withConsoleOverride("ps1", FtpTargetConfig.DUCKSTATION_PS1_PATH)
            .withConsoleOverride("dreamcast", FtpTargetConfig.RESONANCE_DREAMCAST_PATH)

        assertEquals("data/duckstation/games", custom.resolveRemoteDir("ps1"))
        assertEquals("data/duckstation/games", custom.resolveRemoteDir("psx"))
        assertEquals("data/resonance/games", custom.resolveRemoteDir("dreamcast"))
        assertEquals("data/resonance/games", custom.resolveRemoteDir("dc"))
    }

    @Test
    fun `orderMultiDiscUploadNames places all discs before m3u playlist`() {
        val ordered = orderMultiDiscUploadNames(
            listOf(
                "Final Fantasy VII.m3u",
                "Final Fantasy VII (Disc 1).chd",
                "Final Fantasy VII (Disc 2).chd",
                "Final Fantasy VII (Disc 3).chd",
            ),
        )
        assertEquals(
            listOf(
                "Final Fantasy VII (Disc 1).chd",
                "Final Fantasy VII (Disc 2).chd",
                "Final Fantasy VII (Disc 3).chd",
                "Final Fantasy VII.m3u",
            ),
            ordered,
        )
    }
}
