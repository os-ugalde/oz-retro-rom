package cl.gakuto.kizuna.ui.compose

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryOrigin
import cl.gakuto.kizuna.ftp.FakeFtpServer
import cl.gakuto.kizuna.ftp.FtpTargetConfig
import cl.gakuto.kizuna.ui.compose.screens.FtpConfigModal
import cl.gakuto.kizuna.ui.compose.screens.FtpFolderPickerDialog
import cl.gakuto.kizuna.ui.compose.screens.FtpSendDialog
import cl.gakuto.kizuna.ui.compose.screens.HylianSettingsScreen
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures of the "Enviar a consola (FTP)" screens: settings, setup, folder picker, send. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class FtpUiCaptureTest {
    @get:Rule val composeRule = createComposeRule()
    private lateinit var viewModel: OzViewModel

    private val ps4 = FtpTargetConfig.ps4GoldhenPreset("target-1").copy(
        name = "PS4 del living",
        host = "192.0.2.10", // documentation address (RFC 5737), not a real console
        basePath = "/data/roms",
    )

    @Before fun setUp() {
        val app: Application = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(app)
        prefs.appThemeMode = AppThemeMode.DARK
        prefs.appThemePreset = AppThemePreset.CYBER_VAULT
        viewModel = OzViewModel(app)
    }

    private fun file(name: String) = File("../../docs/ui-captures").apply { mkdirs() }.let { File(it, "$name.png") }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            OzTheme(themeMode = AppThemeMode.DARK, themePreset = AppThemePreset.CYBER_VAULT) {
                CompositionLocalProvider(LocalOzShellLayout provides OzShellLayout.PORTRAIT_PHONE) { content() }
            }
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
    }

    @Test fun capture_ftp_setup_empty() {
        viewModel.saveFtpTargets(emptyList())
        show { FtpConfigModal(viewModel = viewModel, onDismiss = {}) }
        captureScreenRoboImage(file("ftp_setup_empty_portrait"))
    }

    @Test fun capture_ftp_setup_ps4() {
        viewModel.saveFtpTargets(listOf(ps4))
        show { FtpConfigModal(viewModel = viewModel, onDismiss = {}) }
        captureScreenRoboImage(file("ftp_setup_ps4_portrait"))
    }

    @Test fun capture_ftp_send_dialog() {
        viewModel.saveFtpTargets(listOf(ps4, FtpTargetConfig.ps4GoldhenPreset("target-2").copy(name = "PS4 pieza")))
        val game = GameEntity(
            id = "snes-chrono-trigger",
            title = "Chrono Trigger",
            normalizedTitle = "chrono trigger",
            platform = "Super Nintendo",
            systemId = "snes",
            year = 1995,
            region = "USA",
            thumbnailRepo = null,
            source = "test",
            launchValidated = true,
            coreId = null,
            virtualExtension = "sfc",
            libraryOrigin = LibraryOrigin.DOWNLOADED.name,
        )
        show { FtpSendDialog(game = game, viewModel = viewModel, usePatched = false, onDismiss = {}) }
        captureScreenRoboImage(file("ftp_send_dialog_portrait"))
    }

    @Test fun capture_ftp_folder_picker() {
        FakeFtpServer(initialDirs = setOf("/data", "/data/roms", "/data/GoldHEN", "/data/pkg")).use { server ->
            val target = ps4.copy(host = "127.0.0.1", port = server.port)
            show {
                FtpFolderPickerDialog(
                    viewModel = viewModel,
                    target = target,
                    startPath = "/data",
                    title = "Carpeta de juegos",
                    onPick = {},
                    onDismiss = {},
                    displayEndpointOverride = "127.0.0.1:2121",
                )
            }
            composeRule.waitUntil(10_000) {
                composeRule.mainClock.advanceTimeBy(100)
                composeRule.onAllNodesWithText("roms").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.mainClock.advanceTimeBy(800)
            composeRule.waitForIdle()
            captureScreenRoboImage(file("ftp_folder_picker_portrait"))
        }
    }

    @Test @Config(sdk = [34], qualifiers = "w411dp-h1400dp-xxhdpi")
    fun capture_settings_storage_with_ftp() {
        viewModel.saveFtpTargets(listOf(ps4, FtpTargetConfig.ps4GoldhenPreset("target-2").copy(name = "PS4 pieza")))
        show { HylianSettingsScreen(viewModel = viewModel, onOpenFtpConfig = {}) }
        runCatching { composeRule.onAllNodesWithText("Bóveda y LAN", substring = true)[0].performClick() }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        captureScreenRoboImage(file("settings_storage_ftp_portrait"))
    }
}
