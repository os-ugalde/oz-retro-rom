package cl.gakuto.kizuna.ui.compose

import cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AntigravitySessionAndPlaytimeTest {

    @Test
    fun `formatPlaytimeShort formats zero, minutes and hours cleanly`() {
        assertNull(formatPlaytimeShort(0L, 0))
        assertEquals("45m · 2 sesiones", formatPlaytimeShort(45L * 60L, 2))
        assertEquals("2h 15m · 1 sesión", formatPlaytimeShort((2L * 3600L) + (15L * 60L), 1))
        assertEquals("3h 0m", formatPlaytimeShort(3L * 3600L, 0))
    }

    @Test
    fun `RetroLoadingContextResolver emits personal session card with shader`() {
        val returningState = RetroPreparationUiState(
            visible = true,
            gameTitle = "Chrono Trigger",
            systemId = "snes",
            sessionCount = 3,
            playtimeSeconds = 2L * 3600L + 15L * 60L,
            activeShaderLabel = "CRT Royale Fast SNES",
        )
        val returningCard = RetroLoadingContextResolver.cards(returningState, nowMillis = 1_000_000L)
            .firstOrNull { it.heading == "Tu sesión" }
        assertTrue(returningCard != null)
        assertTrue(returningCard!!.body.contains("Sesión #4"))
        assertTrue(returningCard.body.contains("2h 15m"))
        assertTrue(returningCard.body.contains("Shader: CRT Royale Fast SNES"))

        val firstTimeState = RetroPreparationUiState(
            visible = true,
            gameTitle = "Super Metroid",
            systemId = "snes",
            sessionCount = 0,
            playtimeSeconds = 0L,
        )
        val firstCard = RetroLoadingContextResolver.cards(firstTimeState, nowMillis = 1_000_000L)
            .firstOrNull { it.heading == "Tu sesión" }
        assertEquals("Primera partida en OZ", firstCard?.body)
    }
}
