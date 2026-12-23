package cl.gakuto.kizuna.ui.compose.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsolePaletteTest {

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun relativeLuminance(c: Color): Double =
        0.2126 * linearize(c.red) + 0.7152 * linearize(c.green) + 0.0722 * linearize(c.blue)

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `major platforms have distinct accents and high contrast in dark and light themes`() {
        val systems = listOf("ps1", "snes", "n64", "gba", "arcade-fbneo", "dreamcast", "genesis")
        val darkVisuals = systems.map { ConsolePalette.forSystem(it, isLightTheme = false) }
        val lightVisuals = systems.map { ConsolePalette.forSystem(it, isLightTheme = true) }

        assertEquals(systems.size, darkVisuals.map { it.accent }.distinct().size)
        assertEquals(systems.size, lightVisuals.map { it.accent }.distinct().size)

        darkVisuals.forEach { v ->
            val ratio = contrastRatio(v.accent, v.badgeBg)
            assertTrue("Dark contrast too low for ${v.shortLabel}: $ratio", ratio >= 4.5)
        }
        lightVisuals.forEach { v ->
            val ratio = contrastRatio(v.accent, v.badgeBg)
            assertTrue("Light contrast too low for ${v.shortLabel}: $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun `canonical aliases resolve consistently and lightInkForAccent darkens pastels`() {
        assertEquals(
            ConsolePalette.forSystem("ps1", isLightTheme = true).accent,
            ConsolePalette.forSystem("psx", isLightTheme = true).accent,
        )
        assertEquals(
            ConsolePalette.forSystem("arcade", isLightTheme = false).accent,
            ConsolePalette.forSystem("arcade-fbneo", isLightTheme = false).accent,
        )
        assertEquals(
            ConsolePalette.forSystem("genesis", isLightTheme = true).accent,
            ConsolePalette.forSystem("md", isLightTheme = true).accent,
        )
        val pastel = Color(0xFFC4B5FD)
        val ink = ConsolePalette.lightInkForAccent(pastel)
        assertNotEquals(pastel, ink)
        assertTrue(relativeLuminance(ink) < 0.36)
    }

    /** Without art the card wears the console palette; an unknown id would fall to the generic "Sistema Retro" look. */
    @Test
    fun `every Nintendo console has its own palette for the no-cover fallback`() {
        val generic = ConsolePalette.forSystem("no-such-console")
        listOf("nes", "snes", "n64", "gb", "gbc", "gba", "nds", "dsi", "3ds", "gamecube", "wii").forEach { id ->
            val visual = ConsolePalette.forSystem(id)
            assertNotEquals("$id fell to the generic palette", generic.fullName, visual.fullName)
            assertTrue("$id has no label", visual.shortLabel.isNotBlank())
        }
    }
}
