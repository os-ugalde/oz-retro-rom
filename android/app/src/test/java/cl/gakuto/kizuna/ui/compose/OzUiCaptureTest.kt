package cl.gakuto.kizuna.ui.compose

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryOrigin
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.hub.HubSyncRepository
import cl.gakuto.kizuna.ui.compose.components.OzOnboardingTutorial
import cl.gakuto.kizuna.ui.compose.overlay.OzAchievementToast
import cl.gakuto.kizuna.ui.compose.overlay.OzAspectRatioPreset
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameMenuContent
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameOverlayState
import cl.gakuto.kizuna.ui.compose.overlay.OzOverlayTab
import cl.gakuto.kizuna.ui.compose.overlay.OzShaderPreset
import cl.gakuto.kizuna.ui.compose.overlay.OzVideoSignalPreset
import cl.gakuto.kizuna.ui.compose.screens.GameDetailScreen
import cl.gakuto.kizuna.ui.compose.screens.HylianSettingsScreen
import cl.gakuto.kizuna.ui.compose.screens.OzHomeScreen
import cl.gakuto.kizuna.ui.compose.screens.OzLibraryScreen
import cl.gakuto.kizuna.ui.compose.screens.OzSearchAddScreen
import cl.gakuto.kizuna.ui.compose.screens.SagaDetailScreen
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

    private fun renderHome(shellLayout: OzShellLayout, captureName: String) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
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
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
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

    private fun renderGameDetail(shellLayout: OzShellLayout, captureName: String) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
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
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
    }

    private fun renderInGameOverlay(shellLayout: OzShellLayout, captureName: String) {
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
                        OzInGameMenuContent(
                            state = OzInGameOverlayState(
                                gameId = "snes-chrono-trigger",
                                gameTitle = "Chrono Trigger",
                                systemId = "snes",
                                coreName = "snes9x",
                                activeSlot = 2,
                                statusBanner = "Quick Resume sincronizado · Slot 2",
                            ),
                            onResume = {},
                            onSelectSlot = {},
                            onQuickSave = {},
                            onQuickLoad = {},
                            onScreenshot = {},
                            onSelectTab = {},
                            onExitToOz = {},
                        )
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

    private fun renderSettings(shellLayout: OzShellLayout, captureName: String, themeMode: AppThemeMode = AppThemeMode.DARK) {
        composeRule.setContent {
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
                    HylianSettingsScreen(
                        viewModel = viewModel,
                        onOpenFtpConfig = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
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

    private fun renderSagaDetail(shellLayout: OzShellLayout, captureName: String) {
        val firstSagaId = runBlocking {
            withTimeoutOrNull(5_000L) {
                viewModel.sagas.first { it.isNotEmpty() }.first().id
            }
        } ?: "legend-of-zelda"
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides shellLayout) {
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
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile(captureName))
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
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.LANDSCAPE_HANDHELD) {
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
                        OzInGameMenuContent(
                            state = OzInGameOverlayState(
                                gameId = "snes-chrono-trigger",
                                gameTitle = "Chrono Trigger",
                                systemId = "snes",
                                coreName = "snes9x",
                                activeSlot = 2,
                                activeTab = OzOverlayTab.SESSION_TUNING,
                                backdropOpacity = 0.80f,
                                autoPauseOnMenu = true,
                                fastForwardEnabled = false,
                                audioMuted = false,
                                touchPillVisible = true,
                                statusBanner = "Opacidad HUD: 80% · Sesión activa",
                            ),
                            onResume = {},
                            onSelectSlot = {},
                            onQuickSave = {},
                            onQuickLoad = {},
                            onScreenshot = {},
                            onSelectTab = {},
                            onExitToOz = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("ingame_overlay_tuning_landscape"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_ingame_overlay_video_landscape() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.LANDSCAPE_HANDHELD) {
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
                        OzInGameMenuContent(
                            state = OzInGameOverlayState(
                                gameId = "snes-chrono-trigger",
                                gameTitle = "Chrono Trigger",
                                systemId = "snes",
                                coreName = "snes9x",
                                activeSlot = 2,
                                activeTab = OzOverlayTab.VIDEO_DISPLAY,
                                videoSignalPreset = OzVideoSignalPreset.S_VIDEO,
                                shaderPreset = OzShaderPreset.CRT_GEOM,
                                aspectRatioPreset = OzAspectRatioPreset.RATIO_4_3,
                                statusBanner = "Señal: S-Video · Shader: CRT-Geom · 4:3",
                            ),
                            onResume = {},
                            onSelectSlot = {},
                            onQuickSave = {},
                            onQuickLoad = {},
                            onScreenshot = {},
                            onSelectTab = {},
                            onExitToOz = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("ingame_overlay_video_landscape"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_onboarding_dark_portrait() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                OzOnboardingTutorial(onFinish = {}, initialStep = 0)
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("onboarding_dark_portrait"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
    fun capture_onboarding_light_portrait() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.LIGHT, themePreset = AppThemePreset.CYBER_VAULT) {
                OzOnboardingTutorial(onFinish = {}, initialStep = 1)
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("onboarding_light_portrait"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w915dp-h411dp-xxhdpi")
    fun capture_onboarding_landscape() {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                OzOnboardingTutorial(onFinish = {}, initialStep = 2)
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(captureFile("onboarding_landscape"))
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
}
