package cl.gakuto.kizuna.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroPreparationPanelTest {

    @Test
    fun discSpinDurationMatchesAmbientCalmSpeed() {
        assertEquals(3200, OZ_DISC_SPIN_DURATION_MS)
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

        val cards = RetroLoadingContextResolver.cards(state)
        val first = cards.first()

        assertEquals("Sobre este juego", first.heading)
        assertTrue(first.body.contains("Un grupo de viajeros del tiempo"))
    }

    @Test
    fun resolveFallsBackToCuratedConsoleTriviaWhenNoCachedSynopsis() {
        val consoles = listOf("ps1", "snes", "n64", "dreamcast", "gba", "arcade", "genesis")
        for (systemId in consoles) {
            val cards = RetroLoadingContextResolver.cards(
                RetroPreparationUiState(visible = true, systemId = systemId, cachedSynopsis = null),
            )
            assertTrue("Expected cards for $systemId", cards.isNotEmpty())
            assertTrue("Expected trivia body for $systemId", cards.any { it.body.length >= 20 })
        }
    }

    @Test
    fun resolveFallsBackToOzShortcutTipForUnknownSystem() {
        val cards = RetroLoadingContextResolver.cards(
            RetroPreparationUiState(visible = true, systemId = "unknown_console", cachedSynopsis = "   "),
        )

        assertTrue(cards.isNotEmpty())
        assertTrue(cards.any { it.kind == LoadingCardKind.OZ_TIP || it.kind == LoadingCardKind.HISTORY })
    }
}
