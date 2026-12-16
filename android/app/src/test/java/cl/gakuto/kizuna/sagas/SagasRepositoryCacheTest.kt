package cl.gakuto.kizuna.sagas

import cl.gakuto.kizuna.data.GameEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SagasRepositoryCacheTest {

    @Test
    fun `preload and cachedSagasOrPreload return non-empty curated sagas immediately`() {
        val preloaded = SagasRepository.preload()
        assertTrue("Expected curated sagas to be preloaded", preloaded.isNotEmpty())
        assertEquals(preloaded.size, SagasRepository.cachedSagasOrPreload().size)
    }

    @Test
    fun `buildSagas updates cachedSagasOrPreload with owned counts`() {
        val sampleGame = GameEntity(
            id = "snes-chrono-trigger",
            title = "Chrono Trigger (USA)",
            normalizedTitle = "chrono trigger",
            platform = "Super Nintendo",
            systemId = "snes",
            year = 1995,
            region = "USA",
            thumbnailRepo = null,
            source = "CATALOG",
            launchValidated = true,
            coreId = "snes9x",
            virtualExtension = "sfc",
            contentUri = "content://roms/chrono.sfc",
        )
        val built = SagasRepository.buildSagas(listOf(sampleGame))
        assertTrue(built.isNotEmpty())
        val cached = SagasRepository.cachedSagasOrPreload()
        assertEquals(built.size, cached.size)
        assertEquals(built.sumOf { it.localOwnedCount }, cached.sumOf { it.localOwnedCount })
    }
}
