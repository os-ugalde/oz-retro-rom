package cl.gakuto.kizuna.ui.compose.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import cl.gakuto.kizuna.ui.compose.theme.ozThemePreviewColors
import android.widget.Toast
import cl.gakuto.kizuna.ui.compose.components.KeyTestResult
import cl.gakuto.kizuna.ui.compose.components.SteamGridKeyCheck
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.catalog.RomgiCatalog
import cl.gakuto.kizuna.data.AppLanguage
import cl.gakuto.kizuna.launch.RetroAchievementsClient
import cl.gakuto.kizuna.data.AppOrientationMode
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.ui.compose.theme.LocalOzStrings
import cl.gakuto.kizuna.data.ArtworkMode
import cl.gakuto.kizuna.data.CatalogPerformanceMode
import cl.gakuto.kizuna.data.EngineMode
import cl.gakuto.kizuna.data.GameTileStyle
import cl.gakuto.kizuna.data.RomRegionPreference
import cl.gakuto.kizuna.launch.RetroAspectPreset
import cl.gakuto.kizuna.launch.RetroShaderPreset
import cl.gakuto.kizuna.ui.InternetArchiveLoginActivity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudSectionHeader
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.components.OzHudToggle
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.components.OzOnboardingTutorial
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameOverlayService
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

private enum class SettingsCategory(val label: String, val icon: ImageVector) {
    APPEARANCE("Apariencia", Icons.Rounded.Palette),
    CONTROLS("Mando y Controles", Icons.Rounded.SportsEsports),
    EMULATORS("Emuladores", Icons.Rounded.Memory),
    MINERVA("MiNERVA", Icons.Rounded.CloudDownload),
    APIS("Arte y APIs", Icons.Rounded.Key),
    STORAGE("Bóveda y LAN", Icons.Rounded.Storage),
}

private val GEMINI_MODELS = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")

/**
 * Categorized Console Settings Screen (matching docs/mockups/ 08 SETTINGS):
 * - 2-column sidebar + detail panel in Landscape / Desktop; clean category pills in Portrait
 * - Recovers ALL backend settings: SteamGridDB API, Gemini AI API, Internet Archive API, MiNERVA/ROMgi, and Oz In-Game Overlay
 * - Zero redundant "HUD" badges, zero oval M3 Switches, zero idle wireframe borders
 */
@Composable
fun HylianSettingsScreen(
    viewModel: OzViewModel,
    onOpenFtpConfig: () -> Unit,
    onOpenRetroArchSetup: () -> Unit = {},
) {
    val context = LocalContext.current
    val shellLayout = LocalOzShellLayout.current
    val isWide = shellLayout != OzShellLayout.PORTRAIT_PHONE

    var activeCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    var prefsRev by remember { mutableStateOf(0) }
    var showTutorialReplay by remember { mutableStateOf(false) }
    var showControllerTest by remember { mutableStateOf(false) }

    if (showControllerTest) {
        OzControllerTestDialog(
            onDismiss = { showControllerTest = false },
        )
    }

    if (showTutorialReplay) {
        Dialog(
            onDismissRequest = {
                viewModel.preferences.onboardingCompleted = true
                showTutorialReplay = false
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            OzOnboardingTutorial(
                onFinish = {
                    viewModel.preferences.onboardingCompleted = true
                    showTutorialReplay = false
                },
                initialSteamGridKey = viewModel.preferences.steamGridDbApiKey,
                onSaveSteamGridKey = { key ->
                    viewModel.preferences.steamGridDbApiKey = key
                },
                onOpenInternetArchiveLogin = {
                    viewModel.preferences.onboardingCompleted = true
                    showTutorialReplay = false
                    activeCategory = SettingsCategory.APIS
                },
            )
        }
    }

    val discoveredHubs by viewModel.discoveredLanHubs.collectAsStateWithLifecycle()
    val isScanningHubs by viewModel.isScanningLanHubs.collectAsStateWithLifecycle()
    val pcHubUrl by viewModel.pcHubUrl.collectAsStateWithLifecycle()
    val pcHubStatus by viewModel.pcHubStatus.collectAsStateWithLifecycle()
    val sseConnected by viewModel.pcHubSseConnected.collectAsStateWithLifecycle()
    val autoLaunch by viewModel.autoLaunchAfterDownload.collectAsStateWithLifecycle()
    val autoCores by viewModel.retroAutoInstallCores.collectAsStateWithLifecycle()
    val themeMode by viewModel.appThemeMode.collectAsStateWithLifecycle()
    val themePreset by viewModel.appThemePreset.collectAsStateWithLifecycle()
    val orientationMode by viewModel.appOrientationMode.collectAsStateWithLifecycle()
    val artworkSyncUi by viewModel.artworkSyncUi.collectAsStateWithLifecycle()
    val ftpTargets by viewModel.ftpTargets.collectAsStateWithLifecycle()
    val iaState by viewModel.internetArchiveState.collectAsStateWithLifecycle()
    val isValidatingIA by viewModel.isValidatingIA.collectAsStateWithLifecycle()
    val geminiKeyFlow by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val geminiModelFlow by viewModel.geminiModel.collectAsStateWithLifecycle()

    var manualUrl by remember(pcHubUrl) { mutableStateOf(pcHubUrl) }
    val savedHubToken by viewModel.pcHubToken.collectAsStateWithLifecycle()
    var hubTokenInput by remember(savedHubToken) { mutableStateOf(savedHubToken) }
    var steamGridDraft by remember { mutableStateOf(viewModel.preferences.steamGridDbApiKey) }
    var sgdbStatus by remember { mutableStateOf<SettingsStatus?>(null) }
    var sgdbTesting by remember { mutableStateOf(false) }
    var raUserDraft by remember { mutableStateOf(viewModel.preferences.retroAchievementsUser) }
    var raKeyDraft by remember { mutableStateOf(viewModel.preferences.retroAchievementsApiKey) }
    var raStatus by remember { mutableStateOf<SettingsStatus?>(null) }
    var raTesting by remember { mutableStateOf(false) }
    val settingsScope = rememberCoroutineScope()
    var geminiDraft by remember(geminiKeyFlow) { mutableStateOf(geminiKeyFlow) }
    var overlayEnabled = remember { mutableStateOf(viewModel.preferences.inGameOverlayEnabled) }
    var overlayPermissionRev by remember { mutableStateOf(0) }
    val settingsLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(settingsLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) overlayPermissionRev += 1
        }
        settingsLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { settingsLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val hasOverlayPermission = remember(prefsRev, overlayPermissionRev) {
        runCatching { OzInGameOverlayService.canDrawOverlays(context) }.getOrDefault(false)
    }
    val currentEngine = remember(prefsRev) { viewModel.preferences.engineMode("snes") }
    val selectedRegion = remember(prefsRev) { viewModel.preferences.preferredRegion }
    val selectedTileStyle = remember(prefsRev) { viewModel.preferences.gameTileStyle }
    val selectedArtworkMode = remember(prefsRev) { viewModel.preferences.artworkMode }
    val romgiAuto = remember(prefsRev) { viewModel.preferences.romgiAutoEnabled }
    val romgiWifiOnly = remember(prefsRev) { viewModel.preferences.romgiWifiOnly }
    val romgiTorrents = remember(prefsRev) { viewModel.preferences.romgiTorrentsEnabled }
    val catalogPerf = remember(prefsRev) { viewModel.preferences.catalogPerformanceMode }
    val romFolderName = remember(prefsRev) {
        viewModel.preferences.globalRomTreeUri?.lastPathSegment ?: "Carpeta local predeterminada"
    }
    val artworkFolderName = remember(prefsRev) {
        viewModel.preferences.localArtworkTreeUri?.lastPathSegment ?: "Sin carpeta local de artwork"
    }

    DisposableEffect(Unit) {
        viewModel.startLanHubDiscovery()
        onDispose { viewModel.stopLanHubDiscovery() }
    }

    val romPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.preferences.globalRomTreeUri = uri
            prefsRev += 1
        }
    }

    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.preferences.localArtworkTreeUri = uri
            prefsRev += 1
        }
    }

    val iaLoginLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refreshInternetArchiveState(validate = true)
    }

    val categoryContent: @Composable () -> Unit = {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (isWide) 18.dp else 14.dp,
                vertical = if (isWide) 12.dp else 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (activeCategory) {
                SettingsCategory.APPEARANCE -> {
                    item {
                        SettingsSectionBlock(
                            title = "Apariencia y Tema",
                            subtitle = "${themePreset.label} · ${themeMode.label}",
                        ) {
                            SettingsFieldLabel("Tema")
                            val previewLight = OzColors.isLightTheme
                            AppThemePreset.entries.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { preset ->
                                        ThemeSwatchCard(
                                            label = preset.label,
                                            colors = ozThemePreviewColors(preset, previewLight),
                                            selected = themePreset == preset,
                                            onClick = { viewModel.setAppThemePreset(preset) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            SettingsFieldLabel("MODO DE LUMINOSIDAD")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppThemeMode.entries.forEach { mode ->
                                    OzHudChip(
                                        label = mode.label,
                                        selected = themeMode == mode,
                                        onClick = { viewModel.setAppThemeMode(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            SettingsFieldLabel("ORIENTACIÓN")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppOrientationMode.entries.forEach { mode ->
                                    OzHudChip(
                                        label = mode.label,
                                        selected = orientationMode == mode,
                                        onClick = { viewModel.setAppOrientationMode(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            SettingsFieldLabel("ESTILO DE TARJETAS")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GameTileStyle.entries.forEach { style ->
                                    OzHudChip(
                                        label = style.label,
                                        selected = selectedTileStyle == style,
                                        onClick = {
                                            viewModel.preferences.gameTileStyle = style
                                            prefsRev += 1
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            val activeLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
                            val strings = LocalOzStrings.current
                            SettingsFieldLabel(strings.languageFieldLabel)
                            androidx.compose.foundation.layout.FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    OzHudChip(
                                        label = lang.nativeName,
                                        selected = activeLanguage == lang,
                                        compact = true,
                                        onClick = { viewModel.setAppLanguage(lang) },
                                    )
                                }
                            }
                            var customLoadingGif by remember(prefsRev) { mutableStateOf(viewModel.preferences.customLoadingGifUri) }
                            val gifPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                                if (uri != null) {
                                    runCatching {
                                        context.contentResolver.takePersistableUriPermission(
                                            uri,
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                        )
                                    }
                                    viewModel.preferences.customLoadingGifUri = uri.toString()
                                    customLoadingGif = uri.toString()
                                    prefsRev += 1
                                }
                            }
                            SettingsFieldLabel("ANIMACIÓN / GIF AL CARGAR JUEGO")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OzHudButton(
                                    text = if (customLoadingGif != null) "Cambiar GIF de carga" else "Elegir GIF de carga",
                                    primary = false,
                                    compact = true,
                                    onClick = { gifPicker.launch(arrayOf("image/gif", "image/webp", "image/*")) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (customLoadingGif != null) {
                                    OzHudButton(
                                        text = "Restaurar",
                                        primary = false,
                                        compact = true,
                                        onClick = {
                                            viewModel.preferences.customLoadingGifUri = null
                                            customLoadingGif = null
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }
                            OzHudButton(
                                text = "Ver tutorial de bienvenida OZ",
                                primary = false,
                                compact = isWide,
                                onClick = { showTutorialReplay = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                SettingsCategory.CONTROLS -> {
                    item {
                        val connectedGamepads = rememberConnectedGamepads()
                        val primaryPad = connectedGamepads.firstOrNull()
                        SettingsSectionBlock(
                            title = "Mando y Controles",
                            subtitle = if (primaryPad != null) "$primaryPad · Conectado" else "GameSir X5 Lite · Conecta por USB-C o Bluetooth",
                            statusBadge = if (primaryPad != null) "CONECTADO" to OzColors.Positive else "SIN MANDO" to OzColors.TextSecondary,
                        ) {
                            Text(
                                text = "Comprueba en tiempo real cada keyCode, nombre de botón y eje analógico de tu mando conectado por USB-C o Bluetooth.",
                                style = OzTypography.body,
                                color = OzColors.TextSecondary,
                            )
                            OzHudButton(
                                text = "Probar mi mando",
                                primary = true,
                                compact = false,
                                onClick = { showControllerTest = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        SettingsSectionBlock(
                            title = "Atajos de Navegación y Overlay",
                            subtitle = "Controles verificados en Biblioteca y menú in-game",
                        ) {
                            Text(
                                text = "• D-Pad / Stick izquierdo: navegar entre juegos en Grid y Lista\n" +
                                    "• L1 / R1: cambiar sección global · L2 / R2: pestañas internas\n" +
                                    "• A / Enter: abrir ficha · START: opciones · SELECT: lanzador rápido · Y: Buscar\n" +
                                    "• 1er B cierra teclado, 2do B vuelve atrás\n" +
                                    "• Overlay In-Game: toca la píldora o notificación; D-Pad navega, L1/R1 cambian panel y B reanuda",
                                style = OzTypography.body,
                                color = OzColors.TextSecondary,
                            )
                        }
                    }
                }
                SettingsCategory.EMULATORS -> {
                    item {
                        SettingsSectionBlock(
                            title = "Preparar RetroArch",
                            subtitle = "Revisa paso a paso que todo esté listo para jugar",
                        ) {
                            Text(
                                text = "Comprueba RetroArch, los permisos, si RetroArch responde a OZ, el shader .slangp en disco y los núcleos de tus consolas.",
                                style = OzTypography.body.copy(fontSize = 12.sp),
                                color = OzColors.TextSecondary,
                            )
                            OzHudButton(
                                text = "Abrir asistente",
                                leadingVector = Icons.Rounded.DisplaySettings,
                                primary = true,
                                compact = isWide,
                                onClick = onOpenRetroArchSetup,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        var globalShader by remember(prefsRev) {
                            mutableStateOf(viewModel.preferences.retroShaderPreset.takeIf { viewModel.preferences.hasGlobalShaderChoice })
                        }
                        var globalAspect by remember(prefsRev) { mutableStateOf(viewModel.preferences.retroAspectPreset) }
                        var selectedConsoleForVideo by remember { mutableStateOf("ps1") }
                        val lifecycleOwner = LocalLifecycleOwner.current
                        var hasAllFilesAccess by remember {
                            mutableStateOf(
                                Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching { Environment.isExternalStorageManager() }.getOrDefault(false),
                            )
                        }
                        DisposableEffect(lifecycleOwner) {
                            val observer = LifecycleEventObserver { _, event ->
                                if (event == Lifecycle.Event.ON_RESUME) {
                                    hasAllFilesAccess =
                                        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                        }
                        val platformShader = remember(selectedConsoleForVideo, prefsRev) {
                            viewModel.preferences.platformShaderPreset(selectedConsoleForVideo)
                        }
                        val platformAspect = remember(selectedConsoleForVideo, prefsRev) {
                            viewModel.preferences.platformAspectPreset(selectedConsoleForVideo)
                        }
                        val videoConsoles = remember {
                            listOf(
                                "ps1" to "PS1",
                                "snes" to "SNES",
                                "n64" to "N64",
                                "gba" to "GBA",
                                "arcade" to "Arcade",
                                "genesis" to "Genesis",
                                "dc" to "Dreamcast",
                            )
                        }

                        SettingsSectionBlock(
                            title = "Video, Shaders y Aspecto (RetroArch Vulkan)",
                            subtitle = "Se aplica automáticamente al lanzar RetroArch (.slangp + aspecto + UDP)",
                            statusBadge = (globalShader?.shortLabel ?: cl.gakuto.kizuna.launch.ResolvedRetroVideoProfile.RETROARCH_SHADER_SHORT_LABEL) to OzColors.AccentPrimary,
                        ) {
                            SettingsFieldLabel("ACCESO A RETROARCH/CONFIG")
                            if (hasAllFilesAccess) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(OzColors.Positive.copy(alpha = 0.12f))
                                        .border(1.dp, OzColors.Positive.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OzHudTag(
                                        text = "Shaders activos · Acceso a RetroArch/config concedido",
                                        accent = OzColors.Positive,
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(OzColors.Warning.copy(alpha = 0.10f))
                                        .border(1.dp, OzColors.Warning.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Necesario para escribir overrides de shaders y aspecto en RetroArch/config sin tocar tu configuración base.",
                                        style = OzTypography.body.copy(fontSize = 11.5.sp),
                                        color = OzColors.TextSecondary,
                                    )
                                    OzHudButton(
                                        text = "Activar acceso a archivos",
                                        leadingVector = Icons.Rounded.FolderOpen,
                                        primary = true,
                                        compact = isWide,
                                        onClick = {
                                            val appIntent = Intent(
                                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                Uri.parse("package:${context.packageName}"),
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            val launched = runCatching { context.startActivity(appIntent) }.isSuccess
                                            if (!launched) {
                                                val fallbackIntent = Intent(
                                                    Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION,
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                runCatching { context.startActivity(fallbackIntent) }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            SettingsFieldLabel("SHADER / FILTRO GLOBAL")
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item(key = "retroarch-core-preset") {
                                    OzHudChip(
                                        label = cl.gakuto.kizuna.launch.ResolvedRetroVideoProfile.RETROARCH_SHADER_LABEL,
                                        selected = globalShader == null,
                                        compact = true,
                                        onClick = {
                                            globalShader = null
                                            viewModel.preferences.clearGlobalShaderChoice()
                                            prefsRev += 1
                                        },
                                    )
                                }
                                items(RetroShaderPreset.entries, key = { it.id }) { preset ->
                                    OzHudChip(
                                        label = preset.label,
                                        selected = globalShader == preset,
                                        compact = true,
                                        onClick = {
                                            globalShader = preset
                                            viewModel.preferences.retroShaderPreset = preset
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }

                            SettingsFieldLabel("ASPECTO Y ESCALA GLOBAL")
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(RetroAspectPreset.entries, key = { it.id }) { preset ->
                                    OzHudChip(
                                        label = preset.label,
                                        selected = globalAspect == preset,
                                        compact = true,
                                        onClick = {
                                            globalAspect = preset
                                            viewModel.preferences.retroAspectPreset = preset
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }

                            var showConsoleOverrideDialog by remember { mutableStateOf(false) }
                            val customOverrideCount = remember(prefsRev, videoConsoles) {
                                videoConsoles.count { (sysId, _) ->
                                    viewModel.preferences.platformShaderPreset(sysId) != null ||
                                        viewModel.preferences.platformAspectPreset(sysId) != null
                                }
                            }
                            SettingsFieldLabel("OVERRIDE OPCIONAL POR CONSOLA")
                            OzHudButton(
                                text = if (customOverrideCount > 0) "Configurar por consola ($customOverrideCount activos)" else "Configurar por consola",
                                primary = false,
                                compact = true,
                                onClick = { showConsoleOverrideDialog = true },
                            )
                            if (showConsoleOverrideDialog) {
                                Dialog(
                                    onDismissRequest = { showConsoleOverrideDialog = false },
                                    properties = DialogProperties(usePlatformDefaultWidth = false),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth(0.90f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(OzColors.SurfaceElevated)
                                            .border(1.dp, OzColors.Outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text("Override de video por consola", style = OzTypography.section, color = OzColors.TextPrimary)
                                        LazyRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            items(videoConsoles, key = { it.first }) { (sysId, sysLabel) ->
                                                val hasCustom = viewModel.preferences.platformShaderPreset(sysId) != null ||
                                                    viewModel.preferences.platformAspectPreset(sysId) != null
                                                OzHudChip(
                                                    label = if (hasCustom) "$sysLabel •" else sysLabel,
                                                    selected = selectedConsoleForVideo == sysId,
                                                    compact = true,
                                                    onClick = { selectedConsoleForVideo = sysId },
                                                )
                                            }
                                        }
                                        SettingsFieldLabel("SHADER")
                                        LazyRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            item(key = "plat-shader-default") {
                                                OzHudChip(
                                                    label = "Usar global",
                                                    selected = platformShader == null,
                                                    compact = true,
                                                    onClick = {
                                                        viewModel.preferences.setPlatformShaderPreset(selectedConsoleForVideo, null)
                                                        prefsRev += 1
                                                    },
                                                )
                                            }
                                            items(RetroShaderPreset.entries, key = { "plat-shader-${it.id}" }) { preset ->
                                                OzHudChip(
                                                    label = preset.shortLabel,
                                                    selected = platformShader == preset,
                                                    compact = true,
                                                    onClick = {
                                                        viewModel.preferences.setPlatformShaderPreset(selectedConsoleForVideo, preset)
                                                        prefsRev += 1
                                                    },
                                                )
                                            }
                                        }
                                        SettingsFieldLabel("ASPECTO")
                                        LazyRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            item(key = "plat-aspect-default") {
                                                OzHudChip(
                                                    label = "Usar global",
                                                    selected = platformAspect == null,
                                                    compact = true,
                                                    onClick = {
                                                        viewModel.preferences.setPlatformAspectPreset(selectedConsoleForVideo, null)
                                                        prefsRev += 1
                                                    },
                                                )
                                            }
                                            items(RetroAspectPreset.entries, key = { "plat-aspect-${it.id}" }) { preset ->
                                                OzHudChip(
                                                    label = preset.shortLabel,
                                                    selected = platformAspect == preset,
                                                    compact = true,
                                                    onClick = {
                                                        viewModel.preferences.setPlatformAspectPreset(selectedConsoleForVideo, preset)
                                                        prefsRev += 1
                                                    },
                                                )
                                            }
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            OzHudButton(
                                                text = "Listo",
                                                primary = true,
                                                compact = true,
                                                onClick = { showConsoleOverrideDialog = false },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        var buttonIdleAlpha by remember(prefsRev) { mutableStateOf(viewModel.preferences.overlayButtonIdleAlpha) }
                        SettingsSectionBlock(
                            title = "Oz In-Game Overlay",
                            subtitle = "Menú flotante interactivo sobre RetroArch sin estorbar al jugar",
                            statusBadge = if (hasOverlayPermission) "ACTIVO" to OzColors.Positive else "PERMISO PENDIENTE" to OzColors.Warning,
                        ) {
                            SettingsToggleRow(
                                title = "Activar capa visual Oz al jugar en RetroArch",
                                checked = overlayEnabled.value,
                                onCheckedChange = { enabled ->
                                    overlayEnabled.value = enabled
                                    viewModel.preferences.inGameOverlayEnabled = enabled
                                },
                            )
                            SettingsFieldLabel("Botón OZ al jugar: arrástralo donde quieras; tócalo para abrir el menú")
                            Text(
                                text = "Cuando no lo tocas se vuelve transparente:",
                                style = OzTypography.meta.copy(fontSize = 11.sp),
                                color = OzColors.TextSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    0.30f to "Muy suave",
                                    0.45f to "Suave",
                                    0.75f to "Visible",
                                ).forEach { (alpha, label) ->
                                    OzHudChip(
                                        label = label,
                                        selected = kotlin.math.abs(buttonIdleAlpha - alpha) < 0.01f,
                                        compact = true,
                                        onClick = {
                                            buttonIdleAlpha = alpha
                                            viewModel.preferences.overlayButtonIdleAlpha = alpha
                                            prefsRev += 1
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            OzHudButton(
                                text = if (hasOverlayPermission) "Gestionar permiso Overlay" else "Conceder permiso Overlay",
                                leadingVector = Icons.Rounded.Layers,
                                primary = !hasOverlayPermission,
                                compact = isWide,
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                    prefsRev += 1
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        SettingsSectionBlock(
                            title = "RetroArch y Emuladores",
                            subtitle = "Motor unificado y descarga automática de cores",
                        ) {
                            SettingsToggleRow(
                                title = "Lanzar juego al terminar descarga",
                                checked = autoLaunch,
                                onCheckedChange = viewModel::setAutoLaunchAfterDownload,
                            )
                            SettingsToggleRow(
                                title = "Auto-instalar cores de RetroArch",
                                checked = autoCores,
                                onCheckedChange = viewModel::setRetroAutoInstallCores,
                            )
                            SettingsFieldLabel("MODO DE MOTOR GLOBAL")
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(EngineMode.entries) { mode ->
                                    val label = when (mode) {
                                        EngineMode.AUTO -> "Auto"
                                        EngineMode.RETROARCH -> "RetroArch"
                                        EngineMode.EXTERNAL -> "Externo"
                                        EngineMode.ASK -> "Preguntar"
                                    }
                                    OzHudChip(
                                        label = label,
                                        selected = currentEngine == mode,
                                        onClick = {
                                            viewModel.systems.forEach { sys -> viewModel.preferences.setEngineMode(sys.id, mode) }
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsCategory.MINERVA -> {
                    item {
                        SettingsSectionBlock(
                            title = "MiNERVA e Internet Archive",
                            subtitle = "Resolución automática de ROMs, transporte y región",
                        ) {
                            SettingsToggleRow(
                                title = "Resolver y descargar automáticamente con MiNERVA e Internet Archive",
                                checked = romgiAuto,
                                onCheckedChange = {
                                    viewModel.preferences.romgiAutoEnabled = it
                                    prefsRev += 1
                                },
                            )
                            SettingsToggleRow(
                                title = "Descargas automáticas solo por WiFi",
                                checked = romgiWifiOnly,
                                onCheckedChange = {
                                    viewModel.preferences.romgiWifiOnly = it
                                    prefsRev += 1
                                },
                            )
                            SettingsToggleRow(
                                title = "Permitir transporte Torrent (P2P)",
                                checked = romgiTorrents,
                                onCheckedChange = {
                                    viewModel.preferences.romgiTorrentsEnabled = it
                                    prefsRev += 1
                                },
                            )
                            SettingsFieldLabel("REGIÓN PREFERIDA")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    RomRegionPreference.USA to "USA",
                                    RomRegionPreference.WORLD to "World",
                                    RomRegionPreference.EUROPE to "EU",
                                    RomRegionPreference.JAPAN to "JP",
                                ).forEach { (reg, lbl) ->
                                    OzHudChip(
                                        label = lbl,
                                        selected = selectedRegion == reg.key,
                                        onClick = {
                                            viewModel.preferences.preferredRegion = reg.key
                                            prefsRev += 1
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            SettingsFieldLabel("RENDIMIENTO DEL CATÁLOGO")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CatalogPerformanceMode.entries) { mode ->
                                    OzHudChip(
                                        label = mode.label,
                                        selected = catalogPerf == mode,
                                        onClick = {
                                            viewModel.preferences.catalogPerformanceMode = mode
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val catalogTask by remember(context) {
                                    cl.gakuto.kizuna.catalog.background.CatalogPreparationTaskStore.observe(context)
                                }.collectAsStateWithLifecycle()
                                OzHudButton(
                                    text = cl.gakuto.kizuna.catalog.background.catalogPreparationButtonLabel(catalogTask),
                                    primary = true,
                                    compact = isWide,
                                    onClick = { viewModel.prepareCompleteCatalog() },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = "Limpiar caché",
                                    leadingVector = Icons.Rounded.DeleteOutline,
                                    primary = false,
                                    compact = isWide,
                                    onClick = {
                                        val ok = runCatching { RomgiCatalog(context).clearCache() }.getOrDefault(false)
                                        Toast.makeText(
                                            context,
                                            if (ok) "Caché de catálogo MiNERVA limpiada" else "No había caché pendiente",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                SettingsCategory.APIS -> {
                    // 1. SteamGridDB API
                    item {
                        val savedSgdbKey = remember(prefsRev) { viewModel.preferences.steamGridDbApiKey }
                        val hasSgdb = savedSgdbKey.isNotBlank()
                        SettingsSectionBlock(
                            title = "SteamGridDB API",
                            subtitle = "Logos oficiales, fanarts panorámicos e íconos 3DS",
                            statusBadge = if (hasSgdb) "Activa" to OzColors.Positive else "Sin API key" to OzColors.Warning,
                        ) {
                            OzHudSearchField(
                                value = steamGridDraft,
                                onValueChange = {
                                    steamGridDraft = it
                                    sgdbStatus = null
                                },
                                placeholder = "Pega tu API Key de SteamGridDB…",
                                onClear = if (steamGridDraft.isNotBlank()) ({ steamGridDraft = ""; sgdbStatus = null }) else null,
                                leadingIcon = Icons.Rounded.Key,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = if (sgdbTesting) "Probando…" else "Guardar Key",
                                    primary = true,
                                    compact = true,
                                    enabled = !sgdbTesting && steamGridDraft.isNotBlank(),
                                    onClick = {
                                        val key = steamGridDraft.trim()
                                        steamGridDraft = key
                                        viewModel.preferences.steamGridDbApiKey = key
                                        prefsRev += 1
                                        if (viewModel.preferences.steamGridDbApiKey != key) {
                                            sgdbStatus = SettingsStatus("No se pudo guardar la clave en este equipo. Inténtalo de nuevo.", false)
                                        } else {
                                            sgdbTesting = true
                                            sgdbStatus = SettingsStatus("Guardada. Probándola con SteamGridDB…", null)
                                            settingsScope.launch {
                                                val result = SteamGridKeyCheck.test(key)
                                                sgdbTesting = false
                                                sgdbStatus = when (result) {
                                                    KeyTestResult.Ok -> SettingsStatus("Guardada y funciona ✓ Se usará para logos, fondos y carátulas que Libretro no tenga.", true)
                                                    is KeyTestResult.Invalid -> SettingsStatus("Guardada, pero ${result.reason}", false)
                                                    is KeyTestResult.Unverified -> SettingsStatus("Guardada. ${result.reason} Se probará al buscar carátulas.", null)
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = "Limpiar",
                                    primary = false,
                                    compact = true,
                                    enabled = !sgdbTesting,
                                    onClick = {
                                        steamGridDraft = ""
                                        viewModel.preferences.steamGridDbApiKey = ""
                                        prefsRev += 1
                                        sgdbStatus = SettingsStatus("Clave borrada.", null)
                                    },
                                )
                            }
                            sgdbStatus?.let { status ->
                                Text(
                                    text = status.text,
                                    style = OzTypography.meta,
                                    color = when (status.ok) {
                                        true -> OzColors.Positive
                                        false -> OzColors.Warning
                                        null -> OzColors.TextSecondary
                                    },
                                )
                            }
                            SettingsFieldLabel("MODO DE CARÁTULAS")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ArtworkMode.entries) { mode ->
                                    OzHudChip(
                                        label = mode.label,
                                        selected = selectedArtworkMode == mode,
                                        onClick = {
                                            viewModel.preferences.artworkMode = mode
                                            prefsRev += 1
                                        },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = "Carpeta artwork",
                                    leadingVector = Icons.Rounded.FolderOpen,
                                    primary = false,
                                    compact = true,
                                    onClick = { artworkPicker.launch(viewModel.preferences.localArtworkTreeUri) },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = if (artworkSyncUi.running) "${artworkSyncUi.completed}/${artworkSyncUi.total}" else "Sincronizar arte",
                                    leadingVector = Icons.Rounded.Sync,
                                    primary = true,
                                    compact = true,
                                    enabled = !artworkSyncUi.running,
                                    onClick = { viewModel.syncAllArtwork() },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(artworkFolderName, style = OzTypography.body.copy(fontSize = 11.5.sp), color = OzColors.TextSecondary)
                        }
                    }

                    // 2. API de IA (Gemini)
                    item {
                        val hasGemini = geminiKeyFlow.isNotBlank()
                        SettingsSectionBlock(
                            title = "API de IA (Gemini)",
                            subtitle = "Auditoría cronológica de sagas y recomendaciones inteligentes",
                            statusBadge = if (hasGemini) "CONECTADA" to OzColors.Positive else "MODO LOCAL" to OzColors.TextSecondary,
                        ) {
                            OzHudSearchField(
                                value = geminiDraft,
                                onValueChange = { geminiDraft = it },
                                placeholder = "Pega tu Gemini API Key (AIza…)",
                                onClear = if (geminiDraft.isNotBlank()) ({ geminiDraft = "" }) else null,
                                leadingIcon = Icons.Rounded.Key,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = "Guardar IA Key",
                                    leadingVector = Icons.Rounded.Tune,
                                    primary = true,
                                    compact = true,
                                    onClick = { viewModel.setGeminiApiKey(geminiDraft) },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = "Limpiar",
                                    primary = false,
                                    compact = true,
                                    onClick = {
                                        geminiDraft = ""
                                        viewModel.setGeminiApiKey("")
                                    },
                                )
                            }
                            SettingsFieldLabel("MODELO GEMINI")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(GEMINI_MODELS) { model ->
                                    OzHudChip(
                                        label = model,
                                        selected = geminiModelFlow.ifBlank { "gemini-2.5-flash" } == model,
                                        onClick = { viewModel.setGeminiModel(model) },
                                    )
                                }
                            }
                        }
                    }

                    // 3. Internet Archive API
                    item {
                        val iaSignedIn = iaState == cl.gakuto.kizuna.auth.InternetArchiveAuthManager.State.CONNECTED
                        SettingsSectionBlock(
                            title = "Internet Archive API",
                            subtitle = if (iaSignedIn) "Sesión activa · Descargas autenticadas S3/IA" else "Inicia sesión para colecciones restringidas de Archive.org",
                            statusBadge = if (iaSignedIn) "CONECTADO" to OzColors.Positive else "SIN SESIÓN" to OzColors.Warning,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = if (iaSignedIn) "Reautenticar IA" else "Iniciar sesión IA",
                                    primary = !iaSignedIn,
                                    compact = true,
                                    onClick = {
                                        iaLoginLauncher.launch(Intent(context, InternetArchiveLoginActivity::class.java))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = if (isValidatingIA) "Validando…" else "Validar",
                                    primary = false,
                                    compact = true,
                                    enabled = !isValidatingIA,
                                    onClick = { viewModel.refreshInternetArchiveState(validate = true) },
                                )
                                if (iaSignedIn) {
                                    OzHudButton(
                                        text = "Salir",
                                        primary = false,
                                        compact = true,
                                        onClick = { viewModel.disconnectInternetArchive() },
                                    )
                                }
                            }
                        }
                    }

                    // 4. RetroAchievements
                    item {
                        val savedRaUser = remember(prefsRev) { viewModel.preferences.retroAchievementsUser }
                        val savedRaKey = remember(prefsRev) { viewModel.preferences.retroAchievementsApiKey }
                        val raConnected = savedRaUser.isNotBlank() && savedRaKey.isNotBlank()
                        SettingsSectionBlock(
                            title = "RetroAchievements",
                            subtitle = "Insignias reales y progreso desbloqueado por juego (retroachievements.org/controlpanel.php)",
                            statusBadge = if (raConnected) "@$savedRaUser" to OzColors.Positive else "Sin conectar" to OzColors.TextSecondary,
                        ) {
                            OzHudSearchField(
                                value = raUserDraft,
                                onValueChange = {
                                    raUserDraft = it
                                    raStatus = null
                                },
                                placeholder = "Usuario de RetroAchievements…",
                                onClear = if (raUserDraft.isNotBlank()) ({ raUserDraft = ""; raStatus = null }) else null,
                                leadingIcon = Icons.Rounded.Person,
                            )
                            OzHudSearchField(
                                value = raKeyDraft,
                                onValueChange = {
                                    raKeyDraft = it
                                    raStatus = null
                                },
                                placeholder = "Web API Key de RetroAchievements…",
                                onClear = if (raKeyDraft.isNotBlank()) ({ raKeyDraft = ""; raStatus = null }) else null,
                                leadingIcon = Icons.Rounded.Key,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = if (raTesting) "Validando…" else "Conectar",
                                    primary = true,
                                    compact = true,
                                    enabled = !raTesting && raUserDraft.isNotBlank() && raKeyDraft.isNotBlank(),
                                    onClick = {
                                        val user = raUserDraft.trim()
                                        val key = raKeyDraft.trim()
                                        raUserDraft = user
                                        raKeyDraft = key
                                        raTesting = true
                                        raStatus = SettingsStatus("Conectando con RetroAchievements…", null)
                                        settingsScope.launch {
                                            val result = RetroAchievementsClient.verifyCredentials(user, key)
                                            raTesting = false
                                            result.onSuccess { summary ->
                                                viewModel.preferences.retroAchievementsUser = summary.username
                                                viewModel.preferences.retroAchievementsApiKey = key
                                                prefsRev += 1
                                                raStatus = SettingsStatus(
                                                    "Conectado como ${summary.username} · ${summary.totalPoints} pts hardcore ✓",
                                                    true,
                                                )
                                            }.onFailure { err ->
                                                raStatus = SettingsStatus(
                                                    err.message ?: "No se pudo validar con RetroAchievements.",
                                                    false,
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (raConnected || raUserDraft.isNotBlank() || raKeyDraft.isNotBlank()) {
                                    OzHudButton(
                                        text = "Salir",
                                        primary = false,
                                        compact = true,
                                        enabled = !raTesting,
                                        onClick = {
                                            raUserDraft = ""
                                            raKeyDraft = ""
                                            viewModel.preferences.retroAchievementsUser = ""
                                            viewModel.preferences.retroAchievementsApiKey = ""
                                            prefsRev += 1
                                            raStatus = SettingsStatus("Cuenta desconectada.", null)
                                        },
                                    )
                                }
                            }
                            raStatus?.let { status ->
                                Text(
                                    text = status.text,
                                    style = OzTypography.meta,
                                    color = when (status.ok) {
                                        true -> OzColors.Positive
                                        false -> OzColors.Warning
                                        null -> OzColors.TextSecondary
                                    },
                                )
                            }
                        }
                    }
                }

                SettingsCategory.STORAGE -> {
                    item {
                        SettingsSectionBlock(
                            title = "Bóveda local de ROMs",
                            subtitle = romFolderName,
                        ) {
                            OzHudButton(
                                text = "Elegir carpeta ROMs",
                                leadingVector = Icons.Rounded.FolderOpen,
                                primary = true,
                                compact = isWide,
                                onClick = { romPicker.launch(viewModel.preferences.globalRomTreeUri) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        var ftpTestResults by remember { mutableStateOf<Map<String, SettingsStatus>>(emptyMap()) }
                        var ftpTestingId by remember { mutableStateOf<String?>(null) }
                        SettingsSectionBlock(
                            title = "Enviar a consola (FTP)",
                            subtitle = when (ftpTargets.size) {
                                0 -> "Sin consolas. Agrega una."
                                1 -> "1 consola"
                                else -> "${ftpTargets.size} consolas"
                            },
                        ) {
                            ftpTargets.forEach { target ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(target.name).append(" · ")
                                                append(target.host.ifBlank { "falta la IP" })
                                                append(" · ")
                                                append(target.basePath.ifBlank { "falta la carpeta" })
                                            },
                                            style = OzTypography.meta.copy(fontSize = 11.5.sp),
                                            color = if (target.isReady) OzColors.TextSecondary else OzColors.Warning,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (target.host.isNotBlank()) {
                                            OzHudButton(
                                                text = if (ftpTestingId == target.id) "Probando…" else "Probar consola",
                                                primary = false,
                                                compact = true,
                                                enabled = ftpTestingId == null,
                                                onClick = {
                                                    ftpTestingId = target.id
                                                    settingsScope.launch {
                                                        val (ok, msg) = cl.gakuto.kizuna.ftp.FtpBackgroundManager.testTarget(target)
                                                        ftpTestingId = null
                                                        ftpTestResults = ftpTestResults + (target.id to SettingsStatus(msg, ok))
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    ftpTestResults[target.id]?.let { status ->
                                        Text(
                                            text = status.text,
                                            style = OzTypography.meta.copy(fontSize = 11.sp),
                                            color = when (status.ok) {
                                                true -> OzColors.Positive
                                                false -> OzColors.Warning
                                                null -> OzColors.TextSecondary
                                            },
                                        )
                                    }
                                }
                            }
                            OzHudButton(
                                text = if (ftpTargets.isEmpty()) "Agregar consola" else "Configurar",
                                primary = true,
                                compact = isWide,
                                onClick = onOpenFtpConfig,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        SettingsSectionBlock(
                            title = "PC Hub LAN (mDNS)",
                            subtitle = if (sseConnected) "Conectado en vivo (SSE)" else pcHubStatus.ifBlank { "Empareja tu PC en un toque" },
                            statusBadge = if (sseConnected) "EN VIVO" to OzColors.Positive else null,
                        ) {
                            if (discoveredHubs.isNotEmpty()) {
                                discoveredHubs.forEach { hub ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(hub.serviceName, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
                                            Text(hub.baseUrl, style = OzTypography.meta, color = OzColors.AccentPrimary)
                                        }
                                        OzHudButton(
                                            text = "Emparejar",
                                            primary = true,
                                            compact = true,
                                            onClick = {
                                                viewModel.savePcHubToken(hubTokenInput)
                                                viewModel.pairDiscoveredHub(hub)
                                            },
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    if (isScanningHubs) "Buscando PC Hub vía _ozvault._tcp.local.…" else "Sin servidores mDNS detectados aún.",
                                    style = OzTypography.body.copy(fontSize = 12.5.sp),
                                    color = OzColors.TextSecondary,
                                )
                            }
                            OzHudSearchField(
                                value = manualUrl,
                                onValueChange = { manualUrl = it },
                                placeholder = "http://192.168.1.x:17894",
                                onClear = if (manualUrl.isNotBlank()) ({ manualUrl = "" }) else null,
                            )
                            OzHudSearchField(
                                value = hubTokenInput,
                                onValueChange = { hubTokenInput = it },
                                placeholder = "Código del Hub (web del Hub › Ajustes)",
                                onClear = if (hubTokenInput.isNotBlank()) ({ hubTokenInput = "" }) else null,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OzHudButton(
                                    text = "Conectar",
                                    primary = true,
                                    compact = isWide,
                                    onClick = {
                                        viewModel.savePcHubToken(hubTokenInput)
                                        viewModel.testAndSyncPcHub(manualUrl)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                OzHudButton(
                                    text = "Buscar LAN",
                                    primary = false,
                                    compact = isWide,
                                    onClick = { viewModel.startLanHubDiscovery() },
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (isWide) {
        // 2-column Console Settings layout (sidebar + right panel) with L2/R2 category cycling
        val categories = SettingsCategory.entries
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(OzColors.Bg)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val step = when (event.key) {
                        Key.ButtonL2 -> -1
                        Key.ButtonR2 -> 1
                        else -> return@onPreviewKeyEvent false
                    }
                    val idx = categories.indexOf(activeCategory).coerceAtLeast(0)
                    activeCategory = categories[(idx + step + categories.size) % categories.size]
                    true
                },
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight()
                    .background(OzColors.Surface.copy(alpha = if (OzColors.isLightTheme) 0.92f else 0.72f)),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 40.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                item {
                    Text(
                        text = "AJUSTES",
                        style = OzTypography.section.copy(fontSize = 12.5.sp),
                        color = OzColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                items(SettingsCategory.entries, key = { it.name }) { cat ->
                    val selected = cat == activeCategory
                    val shape = remember { RoundedCornerShape(10.dp) }
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
                            .clip(shape)
                            .background(
                                when {
                                    selected && OzColors.isLightTheme -> OzColors.LightLilacWash
                                    selected -> OzColors.AccentPrimary.copy(alpha = 0.18f)
                                    focused -> OzColors.SurfaceElevated.copy(alpha = 0.72f)
                                    else -> Color.Transparent
                                },
                            )
                            .then(
                                if (focused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), shape) else Modifier,
                            )
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { activeCategory = cat }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = null,
                            tint = if (selected) OzColors.AccentPrimary else OzColors.TextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = cat.label,
                            style = OzTypography.cardTitle.copy(
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) OzColors.TextPrimary else OzColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(0.72f).fillMaxHeight()) {
                categoryContent()
            }
        }
    } else {
        // Portrait layout: Header + scrollable category tabs + clean content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OzColors.Bg)
                .padding(top = 10.dp),
        ) {
            OzHudSectionHeader(
                title = "AJUSTES",
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SettingsCategory.entries) { cat ->
                    OzHudChip(
                        label = cat.label,
                        selected = activeCategory == cat,
                        compact = true,
                        onClick = { activeCategory = cat },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                categoryContent()
            }
        }
    }
}

@Composable
private fun SettingsFieldLabel(text: String) {
    Text(
        text = text,
        style = OzTypography.meta.copy(fontSize = 10.5.sp),
        color = OzColors.TextSecondary,
    )
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    subtitle: String,
    statusBadge: Pair<String, Color>? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OzColors.Surface.copy(alpha = if (OzColors.isLightTheme) 0.96f else 0.85f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title.uppercase(),
                    style = OzTypography.section.copy(fontSize = 14.sp),
                    color = OzColors.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = OzTypography.body.copy(fontSize = 12.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (statusBadge != null) {
                Spacer(Modifier.size(8.dp))
                OzHudTag(text = statusBadge.first, accent = statusBadge.second)
            }
        }
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = remember { RoundedCornerShape(8.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused }
            .then(if (focused) Modifier.border(1.2.dp, OzColors.AccentPrimary, shape) else Modifier)
            .focusable()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = OzTypography.body.copy(fontSize = 13.5.sp),
            color = if (focused) OzColors.AccentPrimary else OzColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        OzHudToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            focusable = false,
        )
    }
}

/** One-line result under a settings action. [ok]: true = success, false = problem, null = neutral. */
private data class SettingsStatus(val text: String, val ok: Boolean?)

@Composable
private fun ThemeSwatchCard(
    label: String,
    colors: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = remember { RoundedCornerShape(12.dp) }
    val (bg, surface, accent, accent2) = colors
    Column(
        modifier = modifier
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.6f))
            .then(
                if (selected || focused) {
                    Modifier.border(
                        width = 2.dp,
                        color = if (focused) OzColors.TextPrimary else OzColors.AccentPrimary,
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.7f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(surface)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.fillMaxWidth(0.8f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                Box(Modifier.fillMaxWidth(0.5f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(accent2))
            }
        }
        Text(
            text = label,
            style = OzTypography.cardTitle.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = OzColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
