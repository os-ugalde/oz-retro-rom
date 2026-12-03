package cl.gakuto.kizuna.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroPreparationPanelTest {

    @Test
    fun discSpinDurationIsOneSecond() {
        assertEquals(1000, OZ_DISC_SPIN_DURATION_MS)
    }

    @Test
    fun resolvePrioritizesLocalCachedSynopsisOverTrivia() {
        val state = RetroPreparationUiState(
            visible = true,
            gameTitle = "Chrono Trigger",
            systemId = "snes",
            releaseYear = 1995,
            platformName = "Super Nintendo",
            cachedSynopsis = "Un grupo de viajeros del tiempo recorre eras clave para evitar el apocalipsis. Incluye múltiples finales desbloqueables.",
        )

        val footnote = RetroLoadingContextResolver.resolve(state)

        assertEquals("Sobre este juego", footnote.heading)
        assertTrue(footnote.body.startsWith("Super Nintendo (1995) · "))
        assertTrue(footnote.body.contains("Un grupo de viajeros del tiempo"))
        assertTrue(!footnote.body.contains("múltiples finales"))
    }

    @Test
    fun resolveFallsBackToCuratedConsoleTriviaWhenNoCachedSynopsis() {
        val consoles = listOf("ps1", "snes", "n64", "dreamcast", "gba", "arcade", "genesis")
        for (systemId in consoles) {
            val footnote = RetroLoadingContextResolver.resolve(
                RetroPreparationUiState(visible = true, systemId = systemId, cachedSynopsis = null)
            )
            assertEquals("¿Sabías que...?", footnote.heading)
            assertTrue("Expected trivia for $systemId", footnote.body.length >= 40)
            assertTrue("Should not fall back to generic OZ tip for $systemId", !footnote.body.startsWith("Atajo OZ:"))
        }
    }

    @Test
    fun resolveFallsBackToOzShortcutTipForUnknownSystem() {
        val footnote = RetroLoadingContextResolver.resolve(
            RetroPreparationUiState(visible = true, systemId = "unknown_console", cachedSynopsis = "   ")
        )

        assertEquals("¿Sabías que...?", footnote.heading)
        assertTrue(footnote.body.startsWith("Atajo OZ:"))
    }
}
