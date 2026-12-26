package cl.gakuto.kizuna.ui.compose.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset

/**
 * Oz RetroRom colour presets, each with a dark and a light palette:
 * Cyber Vault (default), Hylian, Arcade neón, CRT fósforo, Consola gris 90s, Atardecer synthwave,
 * and Antigravity Obsidian / Porcelain (AMOLED deep space + cosmic indigo).
 */
@Immutable
private data class OzPalette(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceTonal: Color,
    val border: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val positive: Color,
    val warning: Color,
    val error: Color,
    val scrim: Color,
)

private val CyberVaultDarkPalette = OzPalette(
    bg = Color(0xFF070816),
    surface = Color(0xFF0E1126),
    surfaceElevated = Color(0xFF151936),
    surfaceTonal = Color(0xFF1E2346),
    border = Color(0xFF252A4A),
    accentPrimary = Color(0xFF22D3EE),
    accentSecondary = Color(0xFF7C3AED),
    textPrimary = Color(0xFFF4F6FF),
    textSecondary = Color(0xFF9AA3C7),
    positive = Color(0xFF22D3EE),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFFB7185),
    scrim = Color(0xCC040510),
)

private val CyberVaultLightPalette = OzPalette(
    bg = Color(0xFFFAF8FC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2EEF8),
    surfaceTonal = Color(0xFFE7E0F6),
    border = Color(0xFFDDD6FE),
    accentPrimary = Color(0xFF5B3DF5),
    accentSecondary = Color(0xFF3B1F6E),
    textPrimary = Color(0xFF3B1F6E),
    textSecondary = Color(0xFF5B4A78),
    positive = Color(0xFF0B735B), // AA >= 4.5:1 on surfaceElevated
    warning = Color(0xFF9A4A08), // 5.5:1
    error = Color(0xFFBE123C),
    scrim = Color(0xD9FAF8FC),
)

private val HylianDarkPalette = OzPalette(
    bg = Color(0xFF0A0F0D),
    surface = Color(0xFF141F1A),
    surfaceElevated = Color(0xFF1B2A23),
    surfaceTonal = Color(0xFF22352C),
    border = Color(0xFF23382E),
    accentPrimary = Color(0xFF2EB27B), // 5.5:1 on raised surface
    accentSecondary = Color(0xFFD9B64E),
    textPrimary = Color(0xFFF3F6F4),
    textSecondary = Color(0xFFA7BDB2),
    positive = Color(0xFF2EC48B),
    warning = Color(0xFFD9B64E),
    error = Color(0xFFE05A5A),
    scrim = Color(0xCC060A08),
)

private val HylianLightPalette = OzPalette(
    bg = Color(0xFFF2F7F4),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE5EFEA),
    surfaceTonal = Color(0xFFD7E6DF),
    border = Color(0xFFB8CEC3),
    accentPrimary = Color(0xFF177350),
    accentSecondary = Color(0xFFA67E16),
    textPrimary = Color(0xFF0F1915),
    textSecondary = Color(0xFF43594F),
    positive = Color(0xFF177350),
    warning = Color(0xFF85640F), // 4.7:1 on raised surface
    error = Color(0xFFB3261E),
    scrim = Color(0x990A0F0D),
)

private val ArcadeNeonDarkPalette = OzPalette(
    bg = Color(0xFF0B0613),
    surface = Color(0xFF140A22),
    surfaceElevated = Color(0xFF1E1030),
    surfaceTonal = Color(0xFF2B1745),
    border = Color(0xFF3A1D55),
    accentPrimary = Color(0xFFFF3EA5),
    accentSecondary = Color(0xFF22E5FF),
    textPrimary = Color(0xFFF8F1FF),
    textSecondary = Color(0xFFB9A5CF),
    positive = Color(0xFF22E5A0),
    warning = Color(0xFFFFC23D),
    error = Color(0xFFFF5C7A),
    scrim = Color(0xCC06030C),
)

private val ArcadeNeonLightPalette = OzPalette(
    bg = Color(0xFFFFF5FB),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFBE7F3),
    surfaceTonal = Color(0xFFF7D7EB),
    border = Color(0xFFF2C3DD),
    accentPrimary = Color(0xFFB0126A),
    accentSecondary = Color(0xFF006E80),
    textPrimary = Color(0xFF2A0A22),
    textSecondary = Color(0xFF6B3F5E),
    positive = Color(0xFF0B7A55),
    warning = Color(0xFF8A5A00),
    error = Color(0xFFB3123A),
    scrim = Color(0xD9FFF5FB),
)

private val CrtPhosphorDarkPalette = OzPalette(
    bg = Color(0xFF050A05),
    surface = Color(0xFF0A140B),
    surfaceElevated = Color(0xFF0F1E11),
    surfaceTonal = Color(0xFF172C1A),
    border = Color(0xFF1C3A20),
    accentPrimary = Color(0xFF39FF6A),
    accentSecondary = Color(0xFFFFB000),
    textPrimary = Color(0xFFC8FFD4),
    textSecondary = Color(0xFF7FBF8E),
    positive = Color(0xFF39FF6A),
    warning = Color(0xFFFFB000),
    error = Color(0xFFFF5A4F),
    scrim = Color(0xCC020502),
)

private val CrtPhosphorLightPalette = OzPalette(
    bg = Color(0xFFF6F1E1),
    surface = Color(0xFFFFFBEE),
    surfaceElevated = Color(0xFFEDE5CC),
    surfaceTonal = Color(0xFFE5EDD9),
    border = Color(0xFFCFC29A),
    accentPrimary = Color(0xFF1B6B2E),
    accentSecondary = Color(0xFF8A5A00),
    textPrimary = Color(0xFF13240F),
    textSecondary = Color(0xFF4A5A3E),
    positive = Color(0xFF1B6B2E),
    warning = Color(0xFF7A4E00),
    error = Color(0xFFA5281B),
    scrim = Color(0xD9F6F1E1),
)

private val ConsoleGrayDarkPalette = OzPalette(
    bg = Color(0xFF1A1A1E),
    surface = Color(0xFF25252B),
    surfaceElevated = Color(0xFF2F2F37),
    surfaceTonal = Color(0xFF3A3A44),
    border = Color(0xFF45454F),
    accentPrimary = Color(0xFFB9A6FF),
    accentSecondary = Color(0xFFE0434B),
    textPrimary = Color(0xFFF2F2F4),
    textSecondary = Color(0xFFADADB8),
    positive = Color(0xFF6FD3A0),
    warning = Color(0xFFF2B640),
    error = Color(0xFFFF6B6B),
    scrim = Color(0xCC0E0E10),
)

private val ConsoleGrayLightPalette = OzPalette(
    bg = Color(0xFFE6E6E9),
    surface = Color(0xFFF4F4F6),
    surfaceElevated = Color(0xFFD9D9DE),
    surfaceTonal = Color(0xFFCECED6),
    border = Color(0xFFB8B8C0),
    accentPrimary = Color(0xFF4B3C9E),
    accentSecondary = Color(0xFFB0222B),
    textPrimary = Color(0xFF1E1E24),
    textSecondary = Color(0xFF4C4C57),
    positive = Color(0xFF1E7A4F),
    warning = Color(0xFF7D5800),
    error = Color(0xFFB3222B),
    scrim = Color(0xD9E6E6E9),
)

private val SynthwaveDarkPalette = OzPalette(
    bg = Color(0xFF140A24),
    surface = Color(0xFF1F1036),
    surfaceElevated = Color(0xFF2A1648),
    surfaceTonal = Color(0xFF371D5C),
    border = Color(0xFF452566),
    accentPrimary = Color(0xFFFF8A3D),
    accentSecondary = Color(0xFFC084FC),
    textPrimary = Color(0xFFFFF0F6),
    textSecondary = Color(0xFFC9AEDB),
    positive = Color(0xFF5EEAD4),
    warning = Color(0xFFFFD166),
    error = Color(0xFFFF5C7A),
    scrim = Color(0xCC0A0514),
)

private val SynthwaveLightPalette = OzPalette(
    bg = Color(0xFFFFF4EC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFBE6DA),
    surfaceTonal = Color(0xFFF6D9C9),
    border = Color(0xFFF0C6AE),
    accentPrimary = Color(0xFFA3410B),
    accentSecondary = Color(0xFF6B2FA8),
    textPrimary = Color(0xFF2A1036),
    textSecondary = Color(0xFF6A4A70),
    positive = Color(0xFF0E7A6A),
    warning = Color(0xFF8A5A00),
    error = Color(0xFFB3123A),
    scrim = Color(0xD9FFF4EC),
)

/** Antigravity Signature Theme: pure AMOLED obsidian + cosmic indigo + crisp cyan. */
private val AntigravityObsidianDarkPalette = OzPalette(
    bg = Color(0xFF050508),
    surface = Color(0xFF0C0E18),
    surfaceElevated = Color(0xFF141728),
    surfaceTonal = Color(0xFF1E233C),
    border = Color(0xFF262B47),
    accentPrimary = Color(0xFF818CF8),
    accentSecondary = Color(0xFF22D3EE),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    positive = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    error = Color(0xFFFB7185),
    scrim = Color(0xD9030407),
)

private val AntigravityPorcelainLightPalette = OzPalette(
    bg = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF2FF),
    surfaceTonal = Color(0xFFE0E7FF),
    border = Color(0xFFC7D2FE),
    accentPrimary = Color(0xFF4338CA),
    accentSecondary = Color(0xFF0E7490),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    positive = Color(0xFF047857),
    warning = Color(0xFF92400E),
    error = Color(0xFFBE123C),
    scrim = Color(0xD9F8FAFC),
)

private fun paletteFor(preset: AppThemePreset, light: Boolean): OzPalette = when (preset) {
    AppThemePreset.CYBER_VAULT -> if (light) CyberVaultLightPalette else CyberVaultDarkPalette
    AppThemePreset.HYLIAN -> if (light) HylianLightPalette else HylianDarkPalette
    AppThemePreset.ARCADE_NEON -> if (light) ArcadeNeonLightPalette else ArcadeNeonDarkPalette
    AppThemePreset.CRT_PHOSPHOR -> if (light) CrtPhosphorLightPalette else CrtPhosphorDarkPalette
    AppThemePreset.CONSOLE_GRAY_90S -> if (light) ConsoleGrayLightPalette else ConsoleGrayDarkPalette
    AppThemePreset.SYNTHWAVE_SUNSET -> if (light) SynthwaveLightPalette else SynthwaveDarkPalette
    AppThemePreset.ANTIGRAVITY_OBSIDIAN -> if (light) AntigravityPorcelainLightPalette else AntigravityObsidianDarkPalette
}

/** Swatch colours for the theme picker: background, surface, main accent, second accent. */
fun ozThemePreviewColors(preset: AppThemePreset, light: Boolean): List<Color> =
    paletteFor(preset, light).let { listOf(it.bg, it.surface, it.accentPrimary, it.accentSecondary) }

object OzColors {
    /**
     * Snapshot-backed Compose state: every composable reading a token (Bg, AccentPrimary, ...)
     * is invalidated and recomposed instantly when the preset or luminosity (Dark / Light)
     * changes — no screen restart required.
     */
    private var palette by mutableStateOf(CyberVaultDarkPalette)
    private var activeIsLight by mutableStateOf(false)
    private var activePreset by mutableStateOf(AppThemePreset.CYBER_VAULT)

    val HylianBg: Color = Color(0xFF0A0F0D)
    val HylianSurface: Color = Color(0xFF141F1A)
    val HylianSurfaceRaised: Color = Color(0xFF1B2A23)
    val HylianBorder: Color = Color(0xFF23382E)
    val HylianEmerald: Color = Color(0xFF2EB27B)
    val HylianGold: Color = Color(0xFFD9B64E)

    val CyberBgDark: Color = Color(0xFF070816)
    val CyberSurfaceDark: Color = Color(0xFF0E1126)
    val CyberBorderDark: Color = Color(0xFF252A4A)
    val CyberCyan: Color = Color(0xFF22D3EE)
    val CyberViolet: Color = Color(0xFF7C3AED)
    private val cyberLight get() = activePreset == AppThemePreset.CYBER_VAULT
    val LightOrchid: Color get() = if (cyberLight) Color(0xFF8B5CF6) else palette.accentSecondary
    val LightLilacSoft: Color get() = if (cyberLight) Color(0xFFA88BFA) else palette.accentPrimary.copy(alpha = 0.6f)
    val LightLilacWash: Color get() = palette.surfaceTonal
    val SurfaceTonal: Color get() = palette.surfaceTonal

    internal fun use(mode: AppThemeMode, preset: AppThemePreset = AppThemePreset.CYBER_VAULT) {
        activeIsLight = mode == AppThemeMode.LIGHT
        activePreset = preset
        palette = paletteFor(preset, activeIsLight)
    }

    val isLightTheme: Boolean get() = activeIsLight

    val Bg: Color get() = palette.bg
    val Surface: Color get() = palette.surface
    val SurfaceElevated: Color get() = palette.surfaceElevated
    val Border: Color get() = palette.border
    val AccentPrimary: Color get() = palette.accentPrimary
    val AccentSecondary: Color get() = palette.accentSecondary
    val TextPrimary: Color get() = palette.textPrimary
    val TextSecondary: Color get() = palette.textSecondary

    // Semantic aliases preserved for existing Compose components
    val DeepSpace: Color get() = palette.bg
    val Panel: Color get() = palette.surface
    val PanelRaised: Color get() = palette.surfaceElevated
    val PurpleDeep: Color get() = palette.surfaceElevated
    val ArcadeViolet: Color get() = palette.accentSecondary
    val ElectricBlue: Color get() = palette.accentPrimary
    val Cyan: Color get() = palette.accentPrimary
    val Gold: Color get() = palette.accentSecondary
    val Magenta: Color get() = palette.error
    val WarmIvory: Color get() = palette.textPrimary
    val Positive: Color get() = palette.positive
    val Warning: Color get() = palette.warning
    val Error: Color get() = palette.error
    val Outline: Color get() = palette.border
    val Scrim: Color get() = palette.scrim
}

@Immutable
data class OzSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
)

@Immutable
data class OzMotion(
    val fast: Int = 110,
    val normal: Int = 180,
    val slow: Int = 280,
    val focusScale: Float = 1.05f,
)

val LocalOzSpacing = staticCompositionLocalOf { OzSpacing() }
val LocalOzMotion = staticCompositionLocalOf { OzMotion() }

/**
 * Responsive shell modes resolved by `OzApp` via `BoxWithConstraints`:
 * - LANDSCAPE_HANDHELD: maxWidth > maxHeight && maxHeight < 540.dp → 64dp left rail, no header/dock.
 * - DESKTOP_WIDE: maxWidth >= 960.dp && maxHeight >= 540.dp → 52dp console top bar, no dock.
 * - PORTRAIT_PHONE: everything else → 48dp header + 58dp bottom dock.
 */
enum class OzShellLayout { PORTRAIT_PHONE, LANDSCAPE_HANDHELD, DESKTOP_WIDE }

val LocalOzShellLayout = staticCompositionLocalOf { OzShellLayout.PORTRAIT_PHONE }

val OxaniumFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.oxanium_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.oxanium_bold, weight = FontWeight.Bold),
)

val SpaceGroteskFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.space_grotesk_regular, weight = FontWeight.Normal),
    Font(resId = R.font.space_grotesk_medium, weight = FontWeight.Medium),
    Font(resId = R.font.space_grotesk_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.space_grotesk_bold, weight = FontWeight.Bold),
)

/**
 * Offline embedded typography strictly enforcing Oxanium (HUD Display/Buttons/Tags)
 * and Space Grotesk (UI Body/Metadata) — zero generic system fonts.
 */
object OzTypography {
    val marquee: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = 1.4.sp,
    )
    val hero: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 0.8.sp,
    )
    val section: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 1.2.sp,
    )
    val tileTitle: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        letterSpacing = 0.2.sp,
    )
    val cardTitle: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp,
    )
    val hudButton: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.5.sp,
        letterSpacing = 0.4.sp,
    )
    val hudTag: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 0.4.sp,
    )
    val body: TextStyle = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    )
    val meta: TextStyle = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.2.sp,
    )
}

/** 45° Chamfered HUD geometry across all controls — zero pills/ovals. */
object OzShapes {
    val tiny = CutCornerShape(4.dp)
    val small = CutCornerShape(6.dp)
    val medium = CutCornerShape(10.dp)
    val large = CutCornerShape(12.dp)
    val hero = CutCornerShape(16.dp)
    val pill = CutCornerShape(6.dp)
}

private fun schemeFor(palette: OzPalette, light: Boolean) = if (light) {
    lightColorScheme(
        primary = palette.accentPrimary,
        onPrimary = Color.White,
        secondary = palette.accentSecondary,
        onSecondary = Color.White,
        tertiary = palette.positive,
        onTertiary = Color.White,
        background = palette.bg,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.error,
    )
} else {
    val onAccentPrimary = if (palette.accentPrimary.luminance() > 0.179f) palette.bg else Color.White
    val onAccentSecondary = if (palette.accentSecondary.luminance() > 0.179f) palette.bg else Color.White
    val onPositive = if (palette.positive.luminance() > 0.179f) palette.bg else Color.White
    darkColorScheme(
        primary = palette.accentPrimary,
        onPrimary = onAccentPrimary,
        secondary = palette.accentSecondary,
        onSecondary = onAccentSecondary,
        tertiary = palette.positive,
        onTertiary = onPositive,
        background = palette.bg,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.error,
    )
}

@Composable
fun OzTheme(
    themeMode: AppThemeMode? = null,
    themePreset: AppThemePreset? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }
    val requestedMode = themeMode ?: remember(prefs) { prefs.appThemeMode }
    val resolvedPreset = themePreset ?: remember(prefs) { prefs.appThemePreset }
    val resolvedMode = when (requestedMode) {
        AppThemeMode.SYSTEM -> if (isSystemInDarkTheme()) AppThemeMode.DARK else AppThemeMode.LIGHT
        else -> requestedMode
    }
    val isLight = resolvedMode == AppThemeMode.LIGHT
    OzColors.use(resolvedMode, resolvedPreset)

    val activePalette = paletteFor(resolvedPreset, isLight)

    CompositionLocalProvider(
        LocalOzSpacing provides OzSpacing(),
        LocalOzMotion provides OzMotion(),
    ) {
        MaterialTheme(
            colorScheme = schemeFor(activePalette, isLight),
            typography = androidx.compose.material3.Typography(
                bodyLarge = OzTypography.body,
                bodyMedium = OzTypography.bodyMedium,
                titleLarge = OzTypography.hero,
                titleMedium = OzTypography.section,
                titleSmall = OzTypography.cardTitle,
                labelLarge = OzTypography.hudButton,
                labelMedium = OzTypography.meta,
                labelSmall = OzTypography.hudTag,
            ),
            content = content,
        )
    }
}
