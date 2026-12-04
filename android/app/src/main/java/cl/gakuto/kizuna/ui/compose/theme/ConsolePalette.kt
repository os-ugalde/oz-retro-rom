package cl.gakuto.kizuna.ui.compose.theme

import androidx.compose.ui.graphics.Color
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class ConsoleVisual(
    val shortLabel: String,
    val fullName: String,
    val accent: Color,
    val badgeBg: Color,
    val lightAccent: Color = ConsolePalette.lightInkForAccent(accent),
    val lightBadgeBg: Color = ConsolePalette.lightTintForAccent(accent),
) {
    fun resolvedAccent(isLightTheme: Boolean): Color = if (isLightTheme) lightAccent else accent

    fun resolvedBadgeBg(isLightTheme: Boolean): Color = if (isLightTheme) lightBadgeBg else badgeBg
}

object ConsolePalette {
    private val ps1 = ConsoleVisual(
        shortLabel = "PS1",
        fullName = "PlayStation",
        accent = Color(0xFF5EEAD4),
        badgeBg = Color(0xFF102627),
        lightAccent = Color(0xFF0F766E),
        lightBadgeBg = Color(0xFFCCFBF1),
    )
    private val snes = ConsoleVisual(
        shortLabel = "SNES",
        fullName = "Super Nintendo",
        accent = Color(0xFFC4B5FD),
        badgeBg = Color(0xFF1D1833),
        lightAccent = Color(0xFF5B21B6),
        lightBadgeBg = Color(0xFFEDE9FE),
    )
    private val n64 = ConsoleVisual(
        shortLabel = "N64",
        fullName = "Nintendo 64",
        accent = Color(0xFF6EE7B7),
        badgeBg = Color(0xFF122820),
        lightAccent = Color(0xFF047857),
        lightBadgeBg = Color(0xFFD1FAE5),
    )
    private val gba = ConsoleVisual(
        shortLabel = "GBA",
        fullName = "Game Boy Advance",
        accent = Color(0xFFA5B4FC),
        badgeBg = Color(0xFF181E36),
        lightAccent = Color(0xFF3730A3),
        lightBadgeBg = Color(0xFFE0E7FF),
    )
    private val arcade = ConsoleVisual(
        shortLabel = "Arcade",
        fullName = "Arcade (FBNeo / MAME)",
        accent = Color(0xFFFCD34D),
        badgeBg = Color(0xFF292011),
        lightAccent = Color(0xFF92400E),
        lightBadgeBg = Color(0xFFFEF3C7),
    )
    private val dreamcast = ConsoleVisual(
        shortLabel = "Dreamcast",
        fullName = "Sega Dreamcast",
        accent = Color(0xFFFDBA74),
        badgeBg = Color(0xFF2B1D12),
        lightAccent = Color(0xFF9A3412),
        lightBadgeBg = Color(0xFFFFEDD5),
    )
    private val genesis = ConsoleVisual(
        shortLabel = "Genesis",
        fullName = "Mega Drive / Genesis",
        accent = Color(0xFF7DD3FC),
        badgeBg = Color(0xFF122233),
        lightAccent = Color(0xFF0369A1),
        lightBadgeBg = Color(0xFFE0F2FE),
    )
    private val nes = ConsoleVisual(
        shortLabel = "NES",
        fullName = "Nintendo NES",
        accent = Color(0xFFFCA5A5),
        badgeBg = Color(0xFF2B161B),
        lightAccent = Color(0xFFB91C1C),
        lightBadgeBg = Color(0xFFFEE2E2),
    )
    private val gamecube = ConsoleVisual(
        shortLabel = "GameCube",
        fullName = "Nintendo GameCube",
        accent = Color(0xFF93C5FD),
        badgeBg = Color(0xFF152035),
        lightAccent = Color(0xFF1D4ED8),
        lightBadgeBg = Color(0xFFDBEAFE),
    )
    private val masterSystem = ConsoleVisual(
        shortLabel = "Master Sys",
        fullName = "Sega Master System",
        accent = Color(0xFF60A5FA),
        badgeBg = Color(0xFF131F33),
        lightAccent = Color(0xFF1E40AF),
        lightBadgeBg = Color(0xFFDBEAFE),
    )
    private val gameGear = ConsoleVisual(
        shortLabel = "Game Gear",
        fullName = "Sega Game Gear",
        accent = Color(0xFF818CF8),
        badgeBg = Color(0xFF181D35),
        lightAccent = Color(0xFF4338CA),
        lightBadgeBg = Color(0xFFE0E7FF),
    )
    private val segaCd = ConsoleVisual(
        shortLabel = "Sega CD",
        fullName = "Sega CD / Mega-CD",
        accent = Color(0xFF38BDF8),
        badgeBg = Color(0xFF102130),
        lightAccent = Color(0xFF0369A1),
        lightBadgeBg = Color(0xFFE0F2FE),
    )
    private val sega32x = ConsoleVisual(
        shortLabel = "32X",
        fullName = "Sega 32X",
        accent = Color(0xFFFBBF24),
        badgeBg = Color(0xFF282012),
        lightAccent = Color(0xFFA16207),
        lightBadgeBg = Color(0xFFFEF3C7),
    )
    private val pcEngine = ConsoleVisual(
        shortLabel = "PC Engine",
        fullName = "PC Engine / TurboGrafx",
        accent = Color(0xFFFDBA74),
        badgeBg = Color(0xFF281C14),
        lightAccent = Color(0xFFC2410C),
        lightBadgeBg = Color(0xFFFFEDD5),
    )

    private val map = mapOf(
        "nes" to nes,
        "fds" to nes.copy(shortLabel = "FDS", fullName = "Famicom Disk System"),
        "snes" to snes,
        "gb" to ConsoleVisual("GB", "Game Boy", Color(0xFFBEF264), Color(0xFF1B2413), Color(0xFF3F6212), Color(0xFFECFCCB)),
        "gbc" to ConsoleVisual("GBC", "Game Boy Color", Color(0xFFA3E635), Color(0xFF182413), Color(0xFF3F6212), Color(0xFFECFCCB)),
        "gba" to gba,
        "nds" to ConsoleVisual("NDS", "Nintendo DS", Color(0xFF93C5FD), Color(0xFF142033), Color(0xFF1D4ED8), Color(0xFFDBEAFE)),
        "dsi" to ConsoleVisual("DSi", "Nintendo DSi", Color(0xFF93C5FD), Color(0xFF142033), Color(0xFF1D4ED8), Color(0xFFDBEAFE)),
        "3ds" to ConsoleVisual("3DS", "Nintendo 3DS", Color(0xFFF9A8D4), Color(0xFF2A1624), Color(0xFFBE185D), Color(0xFFFCE7F3)),
        "n64" to n64,
        "n64dd" to n64.copy(shortLabel = "64DD", fullName = "Nintendo 64DD"),
        "gc" to gamecube,
        "gamecube" to gamecube,
        "wii" to ConsoleVisual("Wii", "Nintendo Wii", Color(0xFFBAE6FD), Color(0xFF132433), Color(0xFF0369A1), Color(0xFFE0F2FE)),
        "virtual-boy" to nes.copy(shortLabel = "VB", fullName = "Virtual Boy"),
        "pokemon-mini" to ConsoleVisual("PKM Mini", "Pokémon Mini", Color(0xFFFDE047), Color(0xFF282411), Color(0xFFA16207), Color(0xFFFEF9C3)),
        "genesis" to genesis,
        "md" to genesis,
        "sms" to masterSystem,
        "master-system" to masterSystem,
        "gg" to gameGear,
        "game-gear" to gameGear,
        "segacd" to segaCd,
        "sega-cd" to segaCd,
        "sega32x" to sega32x,
        "sega-32x" to sega32x,
        "saturn" to ConsoleVisual("Saturn", "Sega Saturn", Color(0xFFE9D5FF), Color(0xFF231730), Color(0xFF6B21A8), Color(0xFFF3E8FF)),
        "dc" to dreamcast,
        "dreamcast" to dreamcast,
        "ps1" to ps1,
        "psx" to ps1,
        "ps2" to ConsoleVisual("PS2", "PlayStation 2", Color(0xFF93C5FD), Color(0xFF131D34), Color(0xFF1E40AF), Color(0xFFDBEAFE)),
        "psp" to ConsoleVisual("PSP", "PlayStation Portable", Color(0xFFCBD5E1), Color(0xFF1A202C), Color(0xFF334155), Color(0xFFE2E8F0)),
        "arcade" to arcade,
        "fbneo" to arcade.copy(fullName = "Arcade (FBNeo)"),
        "arcade-fbneo" to arcade.copy(fullName = "Arcade (FBNeo)"),
        "mame" to arcade.copy(shortLabel = "MAME", fullName = "Arcade (MAME)"),
        "pce" to pcEngine,
        "pc-engine" to pcEngine,
        "pc-engine-cd" to pcEngine.copy(shortLabel = "PCE-CD", fullName = "PC Engine CD"),
        "pc-fx" to pcEngine.copy(shortLabel = "PC-FX", fullName = "NEC PC-FX"),
        "msx" to ConsoleVisual("MSX", "MSX / MSX2", Color(0xFFCBD5E1), Color(0xFF191E28), Color(0xFF334155), Color(0xFFE2E8F0)),
        "atari-2600" to ConsoleVisual("2600", "Atari 2600", Color(0xFFFCA5A5), Color(0xFF2B161B), Color(0xFFB91C1C), Color(0xFFFEE2E2)),
        "atari-5200" to ConsoleVisual("5200", "Atari 5200", Color(0xFFFDBA74), Color(0xFF2B1D12), Color(0xFFC2410C), Color(0xFFFFEDD5)),
        "atari-7800" to ConsoleVisual("7800", "Atari 7800", Color(0xFFFCA5A5), Color(0xFF2B161B), Color(0xFFB91C1C), Color(0xFFFEE2E2)),
        "atari-lynx" to ConsoleVisual("Lynx", "Atari Lynx", Color(0xFFFBBF24), Color(0xFF282012), Color(0xFFB45309), Color(0xFFFEF3C7)),
        "atari-jaguar" to ConsoleVisual("Jaguar", "Atari Jaguar", Color(0xFFF87171), Color(0xFF2B1518), Color(0xFFB91C1C), Color(0xFFFEE2E2)),
        "wonderswan" to ConsoleVisual("WS", "WonderSwan", Color(0xFF93C5FD), Color(0xFF142033), Color(0xFF1D4ED8), Color(0xFFDBEAFE)),
        "wonderswan-color" to ConsoleVisual("WSC", "WonderSwan Color", Color(0xFF67E8F9), Color(0xFF11242B), Color(0xFF0E7490), Color(0xFFCFFAFE)),
        "ngp" to ConsoleVisual("NGP", "Neo Geo Pocket", Color(0xFFFCD34D), Color(0xFF292011), Color(0xFFB45309), Color(0xFFFEF3C7)),
        "ngpc" to ConsoleVisual("NGPC", "Neo Geo Pocket Color", Color(0xFFFCD34D), Color(0xFF292011), Color(0xFFB45309), Color(0xFFFEF3C7)),
        "scummvm" to ConsoleVisual("ScummVM", "ScummVM", Color(0xFF6EE7B7), Color(0xFF122820), Color(0xFF047857), Color(0xFFD1FAE5)),
    )

    fun forSystem(systemId: String?): ConsoleVisual = forSystem(systemId, isLightTheme = false)

    fun forSystem(systemId: String?, isLightTheme: Boolean): ConsoleVisual {
        val key = systemId.orEmpty().trim().lowercase(Locale.ROOT)
        val base = map[key] ?: ConsoleVisual(
            shortLabel = key.ifBlank { "ROM" }.uppercase(Locale.ROOT).take(10),
            fullName = key.ifBlank { "Sistema Retro" }.uppercase(Locale.ROOT),
            accent = Color(0xFF7DD3FC),
            badgeBg = Color(0xFF181E29),
            lightAccent = Color(0xFF3B1F6E),
            lightBadgeBg = Color(0xFFEDE9FE),
        )
        return if (isLightTheme) {
            base.copy(accent = base.lightAccent, badgeBg = base.lightBadgeBg)
        } else {
            base
        }
    }

    /**
     * Derives a high-contrast ink color suitable for light purple/lilac surfaces
     * while preserving the platform hue.
     */
    fun lightInkForAccent(accent: Color): Color {
        val r = accent.red
        val g = accent.green
        val b = accent.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
        if (luminance <= 0.30f) return accent
        val scale = if (maxC > 0f) 0.38f / maxC else 0.38f
        val nr = (r * scale).coerceIn(0.05f, 0.72f)
        val ng = (g * scale).coerceIn(0.05f, 0.72f)
        val nb = (b * scale).coerceIn(0.05f, 0.72f)
        // Boost channel separation slightly when pastel
        val boost = if (maxC - minC < 0.08f) 0.90f else 1.0f
        return Color(
            red = (nr * boost).coerceIn(0f, 1f),
            green = (ng * boost).coerceIn(0f, 1f),
            blue = (nb * boost).coerceIn(0f, 1f),
            alpha = accent.alpha,
        )
    }

    fun lightTintForAccent(accent: Color): Color = Color(
        red = (accent.red * 0.22f + 0.78f).coerceIn(0f, 1f),
        green = (accent.green * 0.22f + 0.78f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.22f + 0.78f).coerceIn(0f, 1f),
        alpha = 1f,
    )

    fun parseHexColor(hex: String?, fallback: Color = Color(0xFFFFB000)): Color = runCatching {
        val clean = hex?.trim()?.removePrefix("#").orEmpty()
        if (clean.length == 6) Color(0xFF000000L or clean.toLong(16)) else fallback
    }.getOrDefault(fallback)
}
