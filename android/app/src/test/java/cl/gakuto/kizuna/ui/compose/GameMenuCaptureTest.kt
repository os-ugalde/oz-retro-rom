package cl.gakuto.kizuna.ui.compose

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryOrigin
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.hub.HubSyncRepository
import cl.gakuto.kizuna.ui.compose.components.OzGameMenu
import cl.gakuto.kizuna.ui.compose.components.ozGameMenuActions
import cl.gakuto.kizuna.ui.compose.screens.OzHomeScreen
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The game menu (START / "⋮" / long press): what it offers, how it opens and closes, how it looks. */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class GameMenuCaptureTest {
    @get:Rule val composeRule = createComposeRule()
    private lateinit var viewModel: OzViewModel

    private val now = 1_760_000_000_000L
    private val chrono = GameEntity(
        id = "snes-chrono-trigger",
        title = "Chrono Trigger (USA)",
        normalizedTitle = "chrono trigger",
        platform = "Super Nintendo",
        systemId = "snes",
        year = 1995,
        region = "USA",
        thumbnailRepo = "Nintendo_-_Super_Nintendo_Entertainment_System",
        source = "local",
        launchValidated = true,
        coreId = "snes9x",
        virtualExtension = "sfc",
        contentUri = "content://roms/chrono_trigger.sfc",
        libraryOrigin = LibraryOrigin.DOWNLOADED.name,
        lastPlayedAt = now - 60_000L,
    )
    private val megaManX = chrono.copy(
        id = "snes-mega-man-x",
        title = "Mega Man X (USA)",
        normalizedTitle = "mega man x",
        year = 1993,
        contentUri = null,
        lastPlayedAt = null,
        libraryOrigin = LibraryOrigin.NONE.name,
    )

    @Before fun setUp() {
        val app: Application = RuntimeEnvironment.getApplication()
        DeterministicCoilImageLoader.install(app)
        val db = OzDatabase.get(app)
        val prefs = AppPreferences(app)
        prefs.appThemeMode = AppThemeMode.DARK
        prefs.appThemePreset = AppThemePreset.CYBER_VAULT
        runBlocking {
            db.gameDao().insertAll(listOf(chrono, megaManX))
            HubSyncRepository(db, prefs).recordQuickResume(
                gameId = chrono.id,
                slot = 1,
                statePath = "/states/chrono_trigger.state1",
                coreId = "snes9x",
            )
        }
        viewModel = OzViewModel(app)
    }

    private fun file(name: String) = File("../../docs/ui-captures").apply { mkdirs() }.let { File(it, "$name.png") }

    private fun actionsFor(game: GameEntity) = ozGameMenuActions(
        game = game,
        isFavorite = false,
        onPlay = {}, onOpenDetails = {}, onToggleFavorite = {}, onCollection = {}, onArtwork = {}, onSendFtp = {},
    )

    @Test fun `the menu only offers what applies to the game`() {
        assertEquals(
            listOf("Continuar", "Ver ficha", "Añadir a favoritos", "Agregar a colección", "Cambiar carátula", "Enviar a consola"),
            actionsFor(chrono).map { it.title },
        )
        // Not on the phone: no play, no FTP; the game page handles the download.
        assertEquals(
            listOf("Descargar y jugar", "Ver ficha", "Añadir a favoritos", "Agregar a colección", "Cambiar carátula"),
            actionsFor(megaManX).map { it.title },
        )
        assertEquals("Jugar", actionsFor(chrono.copy(lastPlayedAt = null)).first().title)
        assertEquals(
            "Quitar de favoritos",
            ozGameMenuActions(chrono, true, {}, {}, {}, {}, {}, {})[2].title,
        )
    }

    /** Home with the real wiring: START or "⋮" sets the menu game, B closes the menu. */
    private fun renderHomeWithMenu(
        layout: OzShellLayout,
        themeMode: AppThemeMode = AppThemeMode.DARK,
        initial: GameEntity? = null,
        onMenu: (GameEntity?) -> Unit = {},
    ) {
        var inputModes: androidx.compose.ui.input.InputModeManager? = null
        composeRule.setContent {
            inputModes = androidx.compose.ui.platform.LocalInputModeManager.current
            var menuGame by remember { mutableStateOf(initial) }
            onMenu(menuGame)
            OzTheme(themeMode = themeMode, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides layout) {
                    Box(Modifier.fillMaxSize()) {
                        OzHomeScreen(
                            viewModel = viewModel,
                            onLaunchGame = {},
                            onOpenGame = {},
                            onStartGameMenu = { menuGame = it },
                            onOpenLibraryPlatform = {},
                            onOpenExplore = {},
                            onOpenSearch = {},
                        )
                        menuGame?.let { game ->
                            OzGameMenu(
                                game = game,
                                preferences = viewModel.preferences,
                                actions = actionsFor(game),
                                onDismiss = { menuGame = null },
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { inputModes?.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        composeRule.waitForIdle()
    }

    @Test fun `START on the Destacado hero opens the menu and Back closes it`() {
        var shown: GameEntity? = null
        renderHomeWithMenu(OzShellLayout.PORTRAIT_PHONE) { shown = it }
        val continueButton = composeRule.onAllNodes(hasClickAction() and hasText("Continuar"))[0]
        continueButton.requestFocus()
        continueButton.performKeyInput { pressKey(Key.ButtonStart) }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        assertEquals(chrono.id, shown?.id)
        // The menu runs in its own window. Robolectric opens that window in touch mode, where
        // Compose never focuses a button, so the first-action focus is checked on the device.
        composeRule.onAllNodes(hasClickAction() and hasText("Abrir en RetroArch", substring = true)).assertCountEquals(1)
        // Back (B on the gamepad) closes the menu's window.
        androidx.test.espresso.Espresso.pressBack()
        composeRule.waitForIdle()
        assertNull(shown)
    }

    private fun capture(name: String) {
        composeRule.mainClock.advanceTimeBy(900)
        composeRule.waitForIdle()
        captureScreenRoboImage(file(name))
    }

    @Test fun capture_game_menu_portrait() {
        renderHomeWithMenu(OzShellLayout.PORTRAIT_PHONE, initial = chrono)
        capture("game_menu_portrait")
    }

    @Test fun capture_game_menu_not_downloaded_light_portrait() {
        renderHomeWithMenu(OzShellLayout.PORTRAIT_PHONE, themeMode = AppThemeMode.LIGHT, initial = megaManX)
        capture("game_menu_not_downloaded_light_portrait")
    }

    @Test @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_game_menu_landscape() {
        renderHomeWithMenu(OzShellLayout.LANDSCAPE_HANDHELD, initial = chrono)
        capture("game_menu_landscape")
    }

    @Test @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun capture_game_menu_light_landscape() {
        renderHomeWithMenu(OzShellLayout.LANDSCAPE_HANDHELD, themeMode = AppThemeMode.LIGHT, initial = megaManX)
        capture("game_menu_light_landscape")
    }
}
