package cl.gakuto.kizuna.ui.compose

import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.assertIsFocused
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryOrigin
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.hub.HubSyncRepository
import cl.gakuto.kizuna.ui.compose.components.OzOnboardingTutorial
import cl.gakuto.kizuna.ui.compose.overlay.OzAchievementToast
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameMenuContent
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameOverlayState
import cl.gakuto.kizuna.ui.compose.screens.CatalogHubScreen
import cl.gakuto.kizuna.ui.compose.screens.GameDetailScreen
import cl.gakuto.kizuna.ui.compose.screens.HylianSettingsScreen
import cl.gakuto.kizuna.ui.compose.screens.OzHomeScreen
import cl.gakuto.kizuna.ui.compose.screens.OzLibraryScreen
import cl.gakuto.kizuna.ui.compose.screens.OzSearchAddScreen
import cl.gakuto.kizuna.ui.compose.screens.SagaDetailScreen
import cl.gakuto.kizuna.ui.compose.screens.SagasGalleryScreen
import cl.gakuto.kizuna.ui.compose.screens.SmartListDetailScreen
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class OzUiCaptureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: OzViewModel

    @Before
    fun setUp() {
        val app: Application = RuntimeEnvironment.getApplication()
        DeterministicCoilImageLoader.install(app)
        val db = OzDatabase.get(app)
        val prefs = AppPreferences(app)
        prefs.appThemeMode = AppThemeMode.DARK
        prefs.appThemePreset = AppThemePreset.CYBER_VAULT
        val syncRepo = HubSyncRepository(db, prefs)

        val now = 1_760_000_000_000L
        val sampleGames = listOf(
            GameEntity(
                id = "snes-chrono-trigger",
                title = "Chrono Trigger (USA)",
                normalizedTitle = "chrono trigger",
                platform = "Super Nintendo",
                systemId = "snes",
                year = 1995,
                genre = "RPG",
                region = "USA",
                thumbnailRepo = "Nintendo_-_Super_Nintendo_Entertainment_System",
                source = "local",
                launchValidated = true,
                coreId = "snes9x",
                virtualExtension = "sfc",
                contentUri = "content://roms/chrono_trigger.sfc",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 60_000L,
            ),
            GameEntity(
                id = "n64-zelda-oot",
                title = "The Legend of Zelda: Ocarina of Time (USA)",
                normalizedTitle = "legend of zelda ocarina of time",
                platform = "Nintendo 64",
                systemId = "n64",
                year = 1998,
                genre = "Action Adventure",
                region = "USA",
                thumbnailRepo = "Nintendo_-_Nintendo_64",
                source = "local",
                launchValidated = true,
                coreId = "mupen64plus_next_gles3",
                virtualExtension = "z64",
                contentUri = "content://roms/oot.z64",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 300_000L,
            ),
            GameEntity(
                id = "gba-metroid-fusion",
                title = "Metroid Fusion (USA)",
                normalizedTitle = "metroid fusion",
                platform = "Game Boy Advance",
                systemId = "gba",
                year = 2002,
                genre = "Action",
                region = "USA",
                thumbnailRepo = "Nintendo_-_Game_Boy_Advance",
                source = "local",
                launchValidated = true,
                coreId = "mgba",
                virtualExtension = "gba",
                contentUri = "content://roms/metroid_fusion.gba",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 900_000L,
            ),
            GameEntity(
                id = "psx-castlevania-sotn",
                title = "Castlevania: Symphony of the Night (USA)",
                normalizedTitle = "castlevania symphony of the night",
                platform = "PlayStation",
                systemId = "psx",
                year = 1997,
                genre = "Action RPG",
                region = "USA",
                thumbnailRepo = "Sony_-_PlayStation",
                source = "local",
                launchValidated = true,
                coreId = "swanstation",
                virtualExtension = "chd",
                contentUri = "content://roms/sotn.chd",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 1_500_000L,
            ),
            GameEntity(
                id = "nds-pokemon-heartgold",
                title = "Pokemon HeartGold Version (USA)",
                normalizedTitle = "pokemon heartgold version",
                platform = "Nintendo DS",
                systemId = "nds",
                year = 2010,
                genre = "RPG",
                region = "USA",
                thumbnailRepo = "Nintendo_-_Nintendo_DS",
                source = "local",
                launchValidated = true,
                coreId = "melondsds",
                virtualExtension = "nds",
                contentUri = "content://roms/heartgold.nds",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 2_400_000L,
            ),
            GameEntity(
                id = "genesis-sonic-3",
                title = "Sonic the Hedgehog 3 (USA)",
                normalizedTitle = "sonic the hedgehog 3",
                platform = "Sega Genesis",
                systemId = "genesis",
                year = 1994,
                genre = "Platformer",
                region = "USA",
                thumbnailRepo = "Sega_-_Mega_Drive_-_Genesis",
                source = "local",
                launchValidated = true,
                coreId = "genesis_plus_gx",
                virtualExtension = "md",
                contentUri = "content://roms/sonic3.md",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = now - 3_600_000L,
            ),
            GameEntity(
                id = "nes-super-mario-bros-3",
                title = "Super Mario Bros. 3 (USA)",
                normalizedTitle = "super mario bros 3",
                platform = "Nintendo Entertainment System",
                systemId = "nes",
                year = 1990,
                genre = "Platformer",
                region = "USA",
                thumbnailRepo = "Nintendo_-_Nintendo_Entertainment_System",
                source = "local",
                launchValidated = true,
                coreId = "fceumm",
                virtualExtension = "nes",
                contentUri = null,
                libraryOrigin = LibraryOrigin.NONE.name,
                lastPlayedAt = null,
            ),
            GameEntity(
                id = "psp-god-of-war-coo",
                title = "God of War: Chains of Olympus (USA)",
                normalizedTitle = "god of war chains of olympus",
                platform = "PlayStation Portable",
                systemId = "psp",
                year = 2008,
                genre = "Action",
                region = "USA",
                thumbnailRepo = "Sony_-_PlayStation_Portable",
                source = "local",
                launchValidated = true,
                coreId = "ppsspp",
                virtualExtension = "iso",
                contentUri = "content://roms/gow_coo.iso",
                libraryOrigin = LibraryOrigin.DOWNLOADED.name,
                lastPlayedAt = null,
            ),
        )

        runBlocking {
            db.gameDao().insertAll(sampleGames)
            syncRepo.recordQuickResume(
                gameId = "snes-chrono-trigger",
                slot = 2,
                statePath = "/states/chrono_trigger.state2",
                coreId = "snes9x",
            )
        }

        viewModel = OzViewModel(app)
    }

    private fun captureFile(name: String): File {
        val dir = File("../../docs/ui-captures")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$name.png")
    }

    private fun renderHome(
        shellLayout: OzShellLayout,
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        openTab: String? = null,
        focusText: String? = null,
    ) {
        var inputModes: androidx.compose.ui.input.InputModeManager? = null
        composeRule.setContent {
            inputModes = androidx.compose.ui.platform.LocalInputModeManager.current
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    OzHomeScreen(
                        viewModel = viewModel,
                        onLaunchGame = {},
                        onOpenGame = {},
                        onStartGameMenu = {},
                        onOpenLibraryPlatform = {},
                        onOpenExplore = {},
                        onOpenSearch = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        if (openTab != null) {
            composeRule.onAllNodesWithText(openTab)[0].performClick()
            composeRule.waitForIdle()
        }
        // A gamepad puts Android in non-touch mode; only then are cards focus targets.
        composeRule.runOnIdle { inputModes?.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        composeRule.waitForIdle()
        if (focusText != null) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasClickAction() and
                    androidx.compose.ui.test.hasText(focusText, substring = true, ignoreCase = true),
            )[0].requestFocus().assertIsFocused()
        }
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_home_focus_card_landscape() {
        renderHome(OzShellLayout.LANDSCAPE_HANDHELD, "home_focus_card_landscape", focusText = "Metroid")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_home_continue_focus_landscape() {
        renderHome(OzShellLayout.LANDSCAPE_HANDHELD, "home_continue_focus_landscape", openTab = "Continuar", focusText = "Castlevania")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_home_your_sagas_landscape() {
        renderHome(OzShellLayout.LANDSCAPE_HANDHELD, "home_your_sagas_landscape", openTab = "Consolas", focusText = null)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_game_detail_saga_link_portrait() {
        renderGameDetail(OzShellLayout.PORTRAIT_PHONE, "game_detail_saga_link_portrait", gameId = "psx-castlevania-sotn", waitText = "Symphony")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_home_hero_focus_light_landscape() {
        renderHome(OzShellLayout.LANDSCAPE_HANDHELD, "home_hero_focus_light_landscape", themeMode = AppThemeMode.LIGHT)
    }

    private fun renderLibrary(shellLayout: OzShellLayout, captureName: String) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    OzLibraryScreen(
                        viewModel = viewModel,
                        onOpenGame = {},
                        onStartGameMenu = {},
                        onOpenSettings = {},
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("CHRONO TRIGGER", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderGameDetail(shellLayout: OzShellLayout, captureName: String, gameId: String = "snes-chrono-trigger", waitText: String = "CHRONO TRIGGER") {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    GameDetailScreen(
                        viewModel = viewModel,
                        gameId = gameId,
                        onBack = {},
                        onOpenSaga = {},
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(waitText, substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderInGameOverlay(
        shellLayout: OzShellLayout,
        captureName: String,
        state: OzInGameOverlayState = OzInGameOverlayState(
            gameId = "snes-chrono-trigger",
            gameTitle = "Chrono Trigger",
            systemId = "snes",
            coreName = "snes9x",
            activeSlot = 2,
            saveSlots = OzInGameOverlayState.defaultSaveSlots().map {
                if (it.slot == 2) it.copy(occupied = true, timestampLabel = "Hoy 21:04") else it
            },
            activeShaderLabel = "CRT Royale",
        ),
        launcherOnly: Boolean = false,
    ) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    // Simulated active RetroArch gameplay viewport behind the floating Oz HUD
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1A3A5F),
                                        Color(0xFF2D1B4E),
                                        Color(0xFF0E2A38),
                                    ),
                                ),
                            ),
                    ) {
                        if (launcherOnly) {
                            cl.gakuto.kizuna.ui.compose.overlay.OzOverlayLauncherButton(
                                onOpen = {},
                                idleAlpha = 0.45f,
                                touchTick = 0L,
                                dragging = false,
                                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd).padding(end = 20.dp),
                            )
                        } else {
                            OzInGameMenuContent(
                                state = state,
                                onResume = {},
                                onOpenPanel = {},
                                onQuickSave = {},
                                onQuickLoad = {},
                                onScreenshot = {},
                                onExitToOz = {},
                                animateEntry = false,
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_home_portrait() {
        renderHome(OzShellLayout.PORTRAIT_PHONE, "home_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_home_landscape() {
        renderHome(OzShellLayout.LANDSCAPE_HANDHELD, "home_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_library_portrait() {
        renderLibrary(OzShellLayout.PORTRAIT_PHONE, "library_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_library_landscape() {
        renderLibrary(OzShellLayout.LANDSCAPE_HANDHELD, "library_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_game_detail_portrait() {
        renderGameDetail(OzShellLayout.PORTRAIT_PHONE, "game_detail_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_game_detail_landscape() {
        renderGameDetail(OzShellLayout.LANDSCAPE_HANDHELD, "game_detail_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_ingame_overlay_portrait() {
        renderInGameOverlay(OzShellLayout.PORTRAIT_PHONE, "ingame_overlay_portrait")
    }

    private fun renderSettings(
        shellLayout: OzShellLayout,
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        openCategory: String? = null,
        themePreset: AppThemePreset = AppThemePreset.CYBER_VAULT,
    ) {
        viewModel.setAppThemeMode(themeMode)
        viewModel.setAppThemePreset(themePreset)
        composeRule.setContent {
            OzTheme(themeMode = themeMode, themePreset = themePreset) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    HylianSettingsScreen(
                        viewModel = viewModel,
                        onOpenFtpConfig = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        if (openCategory != null) {
            runCatching { composeRule.onNodeWithText(openCategory, substring = true).performClick() }
            composeRule.waitForIdle()
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderSession(
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        fill: (cl.gakuto.kizuna.ui.compose.screens.SessionScreenState) -> Unit,
    ) {
        val state = cl.gakuto.kizuna.ui.compose.screens.SessionScreenState().apply {
            sessionTitle.text = "Dance Dance Revolution - Disney Mix"
            platformBadge.text = "PlayStation"
            systemId = "psx"
            fill(this)
        }
        composeRule.setContent {
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                cl.gakuto.kizuna.ui.compose.screens.OzSessionScreen(
                    state = state,
                    actions = cl.gakuto.kizuna.ui.compose.screens.SessionScreenActions(),
                    // Captures show the gamepad path: focus starts on the first action.
                    focusOnOpen = true,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun downloading(state: cl.gakuto.kizuna.ui.compose.screens.SessionScreenState) = with(state) {
        sourceText.text = "Fuente: MiNERVA · Torrent"
        statusText.text = "Descargando juego"
        helperText.text = "Puedes pausar y seguir más tarde; los bytes descargados se conservan."
        progressBar.progress = 42
        progressPercentText.text = "42%"
        elapsedText.text = "Tiempo: 01:12"
        fileInfoText.text = "Dance Dance Revolution - Disney Mix (USA).bin"
        downloadedText.text = "212 MB de 505 MB"
        speedText.text = "3,1 MB/s"
        etaText.text = "1 min 34 s"
        peersText.text = "6 pares"
        pauseDownloadButton.visibility = android.view.View.VISIBLE
        cancelButton.visibility = android.view.View.VISIBLE
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_session_downloading_portrait() {
        renderSession("session_downloading_portrait") { downloading(it) }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_session_downloading_landscape() {
        renderSession("session_downloading_landscape") { downloading(it) }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_session_error_dialog_light_portrait() {
        renderSession("session_error_dialog_light_portrait", AppThemeMode.LIGHT) { s ->
            s.sourceText.text = "Fuente: Biblioteca local"
            s.statusText.text = "No pude preparar el juego"
            s.fileInfoText.text = "No se encontró la pista 1 junto al archivo CUE."
            s.helperText.text = "La sesión se detuvo. Puedes reintentar o usar un archivo propio."
            s.progressPercentText.text = "0%"
            s.retryButton.visibility = android.view.View.VISIBLE
            s.pickRomButton.visibility = android.view.View.VISIBLE
            s.cancelButton.text = "Cerrar"
            s.pauseDownloadButton.visibility = android.view.View.GONE
            s.dialog = cl.gakuto.kizuna.ui.compose.screens.SessionDialogSpec(
                title = "No pude preparar el juego",
                message = "No se encontró la pista 1 junto al archivo CUE.\n\nPuedes reintentar la fuente o elegir un archivo propio.",
                positive = cl.gakuto.kizuna.ui.compose.screens.SessionDialogAction("Cerrar", null),
            )
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_session_source_required_light_landscape() {
        renderSession("session_source_required_light_landscape", AppThemeMode.LIGHT) { s ->
            s.sourceText.text = "Fuente: Biblioteca local"
            s.statusText.text = "No encontré una fuente automática"
            s.helperText.text = "Internet Archive y MiNERVA no encontraron este juego. Puedes usar una ROM propia."
            s.progressPercentText.text = "0%"
            s.fileInfoText.text = ""
            s.downloadedText.text = "Tamaño pendiente"
            s.speedText.text = "No aplica"
            s.peersText.text = "No aplica"
            s.pauseDownloadButton.visibility = android.view.View.GONE
            s.pickRomButton.visibility = android.view.View.VISIBLE
            s.cancelButton.text = "Cerrar"
        }
    }

    private fun renderIaLogin(
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        keys: Boolean = false,
        otherWays: Boolean = false,
        message: cl.gakuto.kizuna.ui.compose.screens.IaLoginMessage? = null,
        email: String = "",
        password: String = "",
        connectedMessage: String? = null,
        fakeStatusBar: Boolean = false,
    ) {
        // A fake status bar + gesture bar, so a capture can prove nothing is drawn under them.
        val insets = if (fakeStatusBar) {
            androidx.compose.foundation.layout.WindowInsets(top = 40.dp, bottom = 24.dp)
        } else {
            androidx.compose.foundation.layout.WindowInsets(0.dp)
        }
        composeRule.setContent {
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                Box(Modifier.fillMaxSize()) {
                    if (keys) {
                        cl.gakuto.kizuna.ui.compose.screens.InternetArchiveKeysForm(
                            accessKey = "", onAccessKeyChange = {}, secretKey = "", onSecretKeyChange = {},
                            busy = false, message = message, onOpenKeysPage = {}, onValidate = {}, onBack = {},
                            connectedMessage = connectedMessage, contentInsets = insets,
                            // Captures show the gamepad path: focus starts on the first field.
                            focusOnOpen = true,
                        )
                    } else {
                        cl.gakuto.kizuna.ui.compose.screens.InternetArchiveLoginForm(
                            email = email, onEmailChange = {}, password = password, onPasswordChange = {},
                            busy = false, message = message, onLogin = {}, onCreateAccount = {},
                            onForgotPassword = {}, onUseKeys = {}, onUseWeb = {}, onClose = {},
                            initiallyShowOtherWays = otherWays,
                            connectedMessage = connectedMessage, contentInsets = insets,
                            // Captures show the gamepad path: focus starts on the first field.
                            focusOnOpen = true,
                        )
                    }
                    if (fakeStatusBar) {
                        Box(
                            Modifier.fillMaxWidth().height(40.dp)
                                .background(Color(0xFFE5484D).copy(alpha = 0.35f)),
                        )
                        Box(
                            Modifier.align(androidx.compose.ui.Alignment.BottomCenter).fillMaxWidth().height(24.dp)
                                .background(Color(0xFFE5484D).copy(alpha = 0.35f)),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_ia_login_portrait() {
        renderIaLogin("ia_login_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_ia_login_error_light_portrait() {
        renderIaLogin(
            "ia_login_error_light_portrait",
            themeMode = AppThemeMode.LIGHT,
            email = "jugador@ejemplo.org",
            password = "secreto",
            otherWays = true,
            message = cl.gakuto.kizuna.ui.compose.screens.IaLoginMessage(
                cl.gakuto.kizuna.auth.InternetArchivePasswordLogin.userMessage(
                    cl.gakuto.kizuna.auth.InternetArchivePasswordLogin.Outcome.Failure(
                        cl.gakuto.kizuna.auth.InternetArchivePasswordLogin.FailureKind.WRONG_PASSWORD,
                    ),
                ),
                error = true,
            ),
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_ia_login_landscape() {
        renderIaLogin("ia_login_landscape", email = "jugador@ejemplo.org")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_ia_login_keys_portrait() {
        renderIaLogin("ia_login_keys_portrait", keys = true)
    }

    /** Red bands = where the phone's clock bar and gesture bar sit; no content may touch them. */
    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h873dp-xxhdpi")
    fun capture_ia_login_status_bar_insets_portrait() {
        renderIaLogin("ia_login_status_bar_insets_portrait", fakeStatusBar = true)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_ia_login_connected_portrait() {
        renderIaLogin(
            "ia_login_connected_portrait",
            email = "jugador@ejemplo.org",
            connectedMessage = "Conectado como jugador_oz",
        )
    }

    private fun renderSearch(shellLayout: OzShellLayout, captureName: String) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    OzSearchAddScreen(
                        viewModel = viewModel,
                        focusCommand = 0,
                        onOpenGame = {},
                        onStartGameMenu = {},
                        onOpenFullCatalog = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderSagasGallery(
        shellLayout: OzShellLayout,
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        focusIndex: Int? = 2,
    ) {
        val sagas = runBlocking { withTimeoutOrNull(5_000L) { viewModel.sagas.first { it.isNotEmpty() } } }.orEmpty()
        var inputModes: androidx.compose.ui.input.InputModeManager? = null
        composeRule.setContent {
            inputModes = androidx.compose.ui.platform.LocalInputModeManager.current
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    SagasGalleryScreen(viewModel = viewModel, onSagaClick = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { inputModes?.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        composeRule.waitForIdle()
        val target = focusIndex?.let { sagas.getOrNull(it)?.name }
        if (target != null) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasClickAction() and
                    androidx.compose.ui.test.hasText(target, substring = true),
            )[0].requestFocus()
        }
        composeRule.mainClock.advanceTimeBy(1_200)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_sagas_gallery_focus_landscape() {
        renderSagasGallery(OzShellLayout.LANDSCAPE_HANDHELD, "sagas_gallery_focus_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_sagas_gallery_focus_portrait() {
        renderSagasGallery(OzShellLayout.PORTRAIT_PHONE, "sagas_gallery_focus_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_sagas_gallery_spotlight_light_landscape() {
        renderSagasGallery(OzShellLayout.LANDSCAPE_HANDHELD, "sagas_gallery_spotlight_light_landscape", themeMode = AppThemeMode.LIGHT, focusIndex = 0)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_sagas_letters_intro_portrait() {
        renderSagasLettersIntro(OzShellLayout.PORTRAIT_PHONE, "sagas_letters_intro_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_sagas_letters_intro_landscape() {
        renderSagasLettersIntro(OzShellLayout.LANDSCAPE_HANDHELD, "sagas_letters_intro_landscape")
    }

    private fun renderSagasLettersIntro(shellLayout: OzShellLayout, captureName: String) {
        val localCovers = runCatching {
            val dir = java.io.File("src/test/resources")
            if (dir.exists()) {
                dir.walkTopDown()
                    .filter { it.isFile && (it.extension.equals("png", true) || it.extension.equals("jpg", true)) }
                    .map { it.toURI().toString() }
                    .toList()
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())
        val sagas = runBlocking { withTimeoutOrNull(5_000L) { viewModel.sagas.first { it.isNotEmpty() } } }.orEmpty()
        val fallbackPool = sagas.flatMap { saga -> saga.entries.mapNotNull { it.coverUrl } }.distinct().take(12)
        val pool = if (localCovers.isNotEmpty()) localCovers else fallbackPool
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    cl.gakuto.kizuna.ui.compose.screens.SagaLettersIntroOverlay(
                        coverPool = pool,
                        accent = androidx.compose.ui.graphics.Color(0xFFFF8A2B),
                        initialRevealedCount = 5,
                        onDone = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderSagaDetail(
        shellLayout: OzShellLayout,
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        focusEntryIndex: Int? = null,
        caseFinish: cl.gakuto.kizuna.ui.compose.components.OzCaseFinish = cl.gakuto.kizuna.ui.compose.components.OzCaseFinish.GLASS,
    ) {
        val firstSaga = runBlocking {
            withTimeoutOrNull(5_000L) {
                viewModel.sagas.first { it.isNotEmpty() }.let { all ->
                    // With a focus target, prefer a saga that has owned games and a full first era.
                    if (focusEntryIndex == null) all.first()
                    else all.firstOrNull { saga ->
                        saga.localOwnedCount > 0 && (saga.entries.groupBy { it.era }.values.firstOrNull()?.size ?: 0) >= 3
                    } ?: all.first()
                }
            }
        }
        val firstSagaId = firstSaga?.id ?: "legend-of-zelda"
        var inputModes: androidx.compose.ui.input.InputModeManager? = null
        composeRule.setContent {
            inputModes = androidx.compose.ui.platform.LocalInputModeManager.current
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(
                    LocalOzShellLayout provides shellLayout,
                    cl.gakuto.kizuna.ui.compose.components.LocalOzCaseFinish provides caseFinish,
                ) {
                    SagaDetailScreen(
                        viewModel = viewModel,
                        sagaId = firstSagaId,
                        onBack = {},
                        onOpenGame = {},
                        onPlayGame = {},
                        onOpenCatalogSearch = {},
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("SAGAS", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val target = focusEntryIndex?.let { idx ->
            firstSaga?.entries?.groupBy { it.era }?.values?.firstOrNull()?.getOrNull(idx)?.title
        }
        if (target != null) {
            composeRule.runOnIdle { inputModes?.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
            composeRule.waitForIdle()
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasClickAction() and
                    androidx.compose.ui.test.hasText(target, substring = true),
            )[0].requestFocus()
            composeRule.mainClock.advanceTimeBy(1_000)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_saga_detail_focus_landscape() {
        renderSagaDetail(OzShellLayout.LANDSCAPE_HANDHELD, "saga_detail_focus_landscape", focusEntryIndex = 1)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_saga_detail_focus_portrait() {
        renderSagaDetail(OzShellLayout.PORTRAIT_PHONE, "saga_detail_focus_portrait", focusEntryIndex = 1)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_saga_detail_focus_plastic_landscape() {
        renderSagaDetail(
            OzShellLayout.LANDSCAPE_HANDHELD,
            "saga_detail_focus_plastic_landscape",
            focusEntryIndex = 1,
            caseFinish = cl.gakuto.kizuna.ui.compose.components.OzCaseFinish.PLASTIC,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_saga_detail_focus_light_landscape() {
        renderSagaDetail(OzShellLayout.LANDSCAPE_HANDHELD, "saga_detail_focus_light_landscape", AppThemeMode.LIGHT, focusEntryIndex = 0)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_home_light_portrait() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.PORTRAIT_PHONE) {
                    OzHomeScreen(
                        viewModel = viewModel,
                        onLaunchGame = {},
                        onOpenGame = {},
                        onStartGameMenu = {},
                        onOpenLibraryPlatform = {},
                        onOpenExplore = {},
                        onOpenSearch = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("home_light_portrait"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_game_detail_light_portrait() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.PORTRAIT_PHONE) {
                    GameDetailScreen(
                        viewModel = viewModel,
                        gameId = "snes-chrono-trigger",
                        onBack = {},
                        onOpenSaga = {},
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("CHRONO TRIGGER", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("game_detail_light_portrait"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_settings_portrait() {
        renderSettings(OzShellLayout.PORTRAIT_PHONE, "settings_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_settings_light_portrait() {
        renderSettings(OzShellLayout.PORTRAIT_PHONE, "settings_light_portrait", themeMode = AppThemeMode.LIGHT)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_settings_apis_portrait() {
        renderSettings(OzShellLayout.PORTRAIT_PHONE, "settings_apis_portrait", openCategory = "Arte y APIs")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1600dp-xxhdpi")
    fun capture_settings_video_portrait() {
        renderSettings(OzShellLayout.PORTRAIT_PHONE, "settings_video_portrait", openCategory = "Emuladores")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_arcade_neon_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_arcade_neon_portrait",
            themeMode = AppThemeMode.DARK,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.ARCADE_NEON,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_crt_phosphor_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_crt_phosphor_portrait",
            themeMode = AppThemeMode.DARK,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.CRT_PHOSPHOR,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_crt_phosphor_light_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_crt_phosphor_light_portrait",
            themeMode = AppThemeMode.LIGHT,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.CRT_PHOSPHOR,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_console_gray_90s_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_console_gray_90s_portrait",
            themeMode = AppThemeMode.DARK,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.CONSOLE_GRAY_90S,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_console_gray_90s_light_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_console_gray_90s_light_portrait",
            themeMode = AppThemeMode.LIGHT,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.CONSOLE_GRAY_90S,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1100dp-xxhdpi")
    fun capture_theme_synthwave_sunset_portrait() {
        renderSettings(
            OzShellLayout.PORTRAIT_PHONE,
            "theme_synthwave_sunset_portrait",
            themeMode = AppThemeMode.DARK,
            openCategory = "Apariencia",
            themePreset = AppThemePreset.SYNTHWAVE_SUNSET,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_settings_landscape() {
        renderSettings(OzShellLayout.LANDSCAPE_HANDHELD, "settings_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_search_portrait() {
        renderSearch(OzShellLayout.PORTRAIT_PHONE, "search_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_search_landscape() {
        renderSearch(OzShellLayout.LANDSCAPE_HANDHELD, "search_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_saga_detail_portrait() {
        renderSagaDetail(OzShellLayout.PORTRAIT_PHONE, "saga_detail_portrait")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_saga_detail_landscape() {
        renderSagaDetail(OzShellLayout.LANDSCAPE_HANDHELD, "saga_detail_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_home_light_landscape() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.LANDSCAPE_HANDHELD) {
                    OzHomeScreen(
                        viewModel = viewModel,
                        onLaunchGame = {},
                        onOpenGame = {},
                        onStartGameMenu = {},
                        onOpenLibraryPlatform = {},
                        onOpenExplore = {},
                        onOpenSearch = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("home_light_landscape"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_ingame_overlay_tuning_landscape() {
        renderInGameOverlay(
            OzShellLayout.LANDSCAPE_HANDHELD,
            "ingame_overlay_tuning_landscape",
            state = OzInGameOverlayState(
                gameId = "snes-chrono-trigger",
                gameTitle = "Chrono Trigger",
                systemId = "snes",
                coreName = "snes9x",
                activeSlot = 2,
                openPanel = cl.gakuto.kizuna.ui.compose.overlay.OzOverlayPanel.SAVE,
                saveSlots = OzInGameOverlayState.defaultSaveSlots().map {
                    if (it.slot == 2) it.copy(occupied = true, timestampLabel = "Hoy 21:04") else it
                },
                feedback = mapOf(
                    cl.gakuto.kizuna.ui.compose.overlay.OzOverlayAction.SAVE to
                        cl.gakuto.kizuna.ui.compose.overlay.OzActionFeedback(cl.gakuto.kizuna.ui.compose.overlay.OzFeedbackKind.SENT, "Enviado 21:04"),
                ),
            ),
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_ingame_overlay_video_landscape() {
        renderInGameOverlay(
            OzShellLayout.LANDSCAPE_HANDHELD,
            "ingame_overlay_video_landscape",
            state = OzInGameOverlayState(
                gameId = "snes-chrono-trigger",
                gameTitle = "Chrono Trigger",
                systemId = "snes",
                coreName = "snes9x",
                activeSlot = 2,
                buttonOnLeft = true,
                openPanel = cl.gakuto.kizuna.ui.compose.overlay.OzOverlayPanel.SHADERS,
                activeShaderLabel = "Preset de RetroArch (núcleo)",
                activeAspectLabel = "Original del núcleo",
                liveShaders = cl.gakuto.kizuna.launch.RetroArchConfigBuilder.liveShaderOptions(
                    dataDir = "/data/user/0/com.retroarch",
                    corePresetPath = "/storage/emulated/0/RetroArch/config/Snes9x/Snes9x.slangp",
                ),
                activeLiveShaderId = "CRT_GEOM",
                feedback = mapOf(
                    cl.gakuto.kizuna.ui.compose.overlay.OzOverlayAction.SHADER to
                        cl.gakuto.kizuna.ui.compose.overlay.OzActionFeedback(cl.gakuto.kizuna.ui.compose.overlay.OzFeedbackKind.DONE, "CRT Geom"),
                ),
            ),
        )
    }

    private fun renderOnboarding(captureName: String, mode: AppThemeMode, step: Int, steamGridKey: String = "") {
        val checks = cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupChecks.evaluate(
            cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupInputs(
                installed = listOf(cl.gakuto.kizuna.ui.compose.screens.InstalledRetroArch("com.retroarch", "RetroArch", "1.22.2")),
                allFilesAccess = false,
                overlayPermission = true,
                notificationsGranted = true,
                commandsLastResult = null,
                commandsLastCheckedAt = 0L,
                cores = null,
            ),
        )
        composeRule.setContent {
            OzTheme(themeMode = mode, themePreset = AppThemePreset.CYBER_VAULT) {
                OzOnboardingTutorial(
                    onFinish = {},
                    initialStep = step,
                    initialSteamGridKey = steamGridKey,
                    isInternetArchiveConnected = { false },
                    retroArchContent = {
                        cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupChecklistContent(checks = checks, onFix = {})
                    },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_onboarding_dark_portrait() {
        renderOnboarding("onboarding_dark_portrait", AppThemeMode.DARK, step = 0)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_onboarding_light_portrait() {
        renderOnboarding("onboarding_light_portrait", AppThemeMode.LIGHT, step = 2)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_onboarding_landscape() {
        renderOnboarding("onboarding_landscape", AppThemeMode.DARK, step = 1)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_onboarding_summary_portrait() {
        renderOnboarding("onboarding_summary_portrait", AppThemeMode.DARK, step = 5, steamGridKey = "demo")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w420dp-h120dp-xxhdpi")
    fun capture_status_cluster() {
        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                    Box(Modifier.fillMaxWidth().background(cl.gakuto.kizuna.ui.compose.theme.OzColors.Surface).padding(16.dp)) {
                        cl.gakuto.kizuna.ui.compose.components.OzSystemStatusCluster(clockOverride = "12:00")
                    }
                }
                OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                    Box(Modifier.fillMaxWidth().background(cl.gakuto.kizuna.ui.compose.theme.OzColors.Surface).padding(16.dp)) {
                        cl.gakuto.kizuna.ui.compose.components.OzSystemStatusCluster(clockOverride = "12:00")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("status_cluster"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_loading_screen_portrait() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF070B14)),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    RetroPreparationPanel(
                        state = RetroPreparationUiState(
                            visible = true,
                            gameTitle = "Chrono Trigger",
                            systemId = "snes",
                            releaseYear = 1995,
                            platformName = "Super Nintendo",
                            steps = listOf(
                                RetroPreparationStep("file", "Archivo", RetroStepStatus.COMPLETE, "Chrono Trigger (USA).sfc"),
                                RetroPreparationStep("core", "Motor", RetroStepStatus.COMPLETE, "snes9x listo"),
                                RetroPreparationStep("compatibility", "Sistema", RetroStepStatus.PROCESSING, "Sincronizando juego, motor y controles…"),
                                RetroPreparationStep("bios", "BIOS", RetroStepStatus.WAITING),
                                RetroPreparationStep("open", "RetroArch", RetroStepStatus.WAITING),
                            ),
                        ),
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("loading_screen_portrait"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_achievement_toast_landscape() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1A3A5F), Color(0xFF0E2A38), Color(0xFF09131C)),
                            ),
                        ),
                ) {
                    OzAchievementToast(
                        title = "Maestro sin daño",
                        points = 25,
                        gameTitle = "Chrono Trigger · SNES",
                        badgeUrl = "https://thumbnails.libretro.com/Nintendo_-_Super_Nintendo_Entertainment_System/Named_Snaps/Chrono%20Trigger%20(USA).png",
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.TopEnd)
                            .padding(20.dp)
                            .fillMaxWidth(0.46f),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("achievement_toast_landscape"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_ingame_overlay_landscape() {
        renderInGameOverlay(OzShellLayout.LANDSCAPE_HANDHELD, "ingame_overlay_landscape")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_ingame_overlay_button_landscape() {
        renderInGameOverlay(OzShellLayout.LANDSCAPE_HANDHELD, "ingame_overlay_button_landscape", launcherOnly = true)
    }

    private fun renderRetroArchSetup(captureName: String, mode: AppThemeMode) {
        val checks = cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupChecks.evaluate(
            cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupInputs(
                installed = listOf(cl.gakuto.kizuna.ui.compose.screens.InstalledRetroArch("com.retroarch", "RetroArch", "1.22.2")),
                allFilesAccess = true,
                overlayPermission = false,
                notificationsGranted = true,
                commandsLastResult = null,
                commandsLastCheckedAt = 0L,
                cores = cl.gakuto.kizuna.ui.compose.screens.CoreCheckInput(
                    answered = true,
                    present = listOf("Sony PlayStation"),
                    missing = listOf("Super Nintendo"),
                ),
            ),
        )
        composeRule.setContent {
            OzTheme(themeMode = mode, themePreset = AppThemePreset.CYBER_VAULT) {
                cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupScreenLayout(onBack = {}) {
                    cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupChecklistContent(checks = checks, onFix = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_setup_retroarch_portrait() {
        renderRetroArchSetup("setup_retroarch_portrait", AppThemeMode.DARK)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_setup_retroarch_landscape_light() {
        renderRetroArchSetup("setup_retroarch_landscape_light", AppThemeMode.LIGHT)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_loader_disc_ps1() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cl.gakuto.kizuna.ui.compose.theme.OzColors.Bg)
                        .padding(20.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    RetroPreparationPanel(
                        state = RetroPreparationUiState(
                            visible = true,
                            gameTitle = "Dragon Ball Z - Ultimate Battle 22",
                            systemId = "ps1",
                            coverUrl = null,
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("loader_disc_ps1"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_loader_cartridge_snes() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cl.gakuto.kizuna.ui.compose.theme.OzColors.Bg)
                        .padding(20.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    RetroPreparationPanel(
                        state = RetroPreparationUiState(
                            visible = true,
                            gameTitle = "Chrono Trigger",
                            systemId = "snes",
                            coverUrl = null,
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("loader_cartridge_snes"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_loading_screen_landscape() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                RetroPreparationPanel(
                    state = RetroPreparationUiState(
                        visible = true,
                        gameTitle = "Chrono Trigger",
                        systemId = "snes",
                        releaseYear = 1995,
                        platformName = "Super Nintendo",
                        cachedSynopsis = "Un grupo de viajeros del tiempo recorre distintas eras para cambiar el destino del planeta.",
                        genre = "RPG",
                        region = "USA",
                        lastPlayedAt = System.currentTimeMillis() - 3 * 86_400_000L - 3_600_000L,
                        steps = listOf(
                            RetroPreparationStep("file", "Archivo", RetroStepStatus.COMPLETE, "Chrono Trigger (USA).sfc"),
                            RetroPreparationStep("core", "Motor", RetroStepStatus.COMPLETE, "snes9x listo"),
                            RetroPreparationStep("compatibility", "Sistema", RetroStepStatus.PROCESSING, "Sincronizando juego, motor y controles…"),
                            RetroPreparationStep("bios", "BIOS", RetroStepStatus.WAITING),
                            RetroPreparationStep("open", "RetroArch", RetroStepStatus.WAITING),
                        ),
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("loading_screen_landscape"))
    }

    private fun renderCatalogHub(
        captureName: String,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        openTab: String? = null,
    ) {
        runBlocking {
            withTimeoutOrNull(4_000L) {
                viewModel.dynamicSmartLists.first { it.isNotEmpty() }
            }
        }
        composeRule.setContent {
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.LANDSCAPE_HANDHELD) {
                    CatalogHubScreen(
                        viewModel = viewModel,
                        onOpenGame = {},
                        onPlayGame = {},
                        onOpenCollection = {},
                        onOpenSmartList = {},
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        if (openTab != null) {
            composeRule.onAllNodesWithText(openTab)[0].performClick()
            composeRule.waitForIdle()
        }
        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_catalog_hub_discover() {
        renderCatalogHub("catalog_hub_discover", themeMode = AppThemeMode.DARK, openTab = null)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_catalog_hub_consoles() {
        renderCatalogHub("catalog_hub_consoles", themeMode = AppThemeMode.DARK, openTab = "Consolas")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_catalog_hub_light() {
        renderCatalogHub("catalog_hub_light", themeMode = AppThemeMode.LIGHT, openTab = "Consolas")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_smart_list_detail() {
        val listId = runBlocking {
            withTimeoutOrNull(4_000L) {
                viewModel.dynamicSmartLists.first { it.isNotEmpty() }
            }?.firstOrNull()?.id.orEmpty()
        }
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.LANDSCAPE_HANDHELD) {
                    SmartListDetailScreen(
                        viewModel = viewModel,
                        listId = listId,
                        onBack = {},
                        onGame = {},
                        onStartGame = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("smart_list_detail"))
    }
}
