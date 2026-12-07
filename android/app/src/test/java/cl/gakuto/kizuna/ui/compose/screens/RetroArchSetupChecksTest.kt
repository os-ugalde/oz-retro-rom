package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.data.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroArchSetupChecksTest {
    private val ready = RetroArchSetupInputs(
        installed = listOf(InstalledRetroArch("com.retroarch", "RetroArch", "1.22.2")),
        allFilesAccess = true,
        overlayPermission = true,
        notificationsGranted = true,
        commandsLastResult = AppPreferences.RA_COMMANDS_OK,
        commandsLastCheckedAt = 1_764_000_000_000L,
        cores = CoreCheckInput(answered = true, present = listOf("Sony PlayStation"), missing = emptyList()),
    )

    private fun check(input: RetroArchSetupInputs, id: String) = RetroArchSetupChecks.evaluate(input).first { it.id == id }

    @Test
    fun everythingVerifiedIsReady() {
        val checks = RetroArchSetupChecks.evaluate(ready)
        assertTrue(checks.all { it.state == SetupCheckState.OK })
        assertTrue(RetroArchSetupChecks.readyToPlay(checks))
    }

    @Test
    fun missingRetroArchBlocksAndOffersDownload() {
        val input = ready.copy(installed = emptyList(), cores = null)
        val checks = RetroArchSetupChecks.evaluate(input)
        val ra = checks.first { it.id == "retroarch" }
        assertEquals(SetupCheckState.MISSING, ra.state)
        assertEquals(SetupFix.DOWNLOAD_NIGHTLY, ra.fix)
        assertFalse(RetroArchSetupChecks.readyToPlay(checks))
        assertEquals(SetupCheckState.UNKNOWN, checks.first { it.id == "cores" }.state)
    }

    @Test
    fun commandsWithoutEvidenceStayUnknownNeverOk() {
        val c = check(ready.copy(commandsLastResult = null, commandsLastCheckedAt = 0L), "commands")
        assertEquals(SetupCheckState.UNKNOWN, c.state)
        assertTrue(c.detail.contains("Juega"))
    }

    @Test
    fun commandsNotListeningPointsToNightly() {
        val c = check(ready.copy(commandsLastResult = AppPreferences.RA_COMMANDS_NOT_LISTENING), "commands")
        assertEquals(SetupCheckState.MISSING, c.state)
        assertEquals(SetupFix.DOWNLOAD_NIGHTLY, c.fix)
        assertTrue(c.howTo.isNotEmpty())
    }

    @Test
    fun coreQueryWithoutAnswerIsUnknownNotMissing() {
        val c = check(ready.copy(cores = CoreCheckInput(answered = false, present = emptyList(), missing = emptyList())), "cores")
        assertEquals(SetupCheckState.UNKNOWN, c.state)
    }

    @Test
    fun missingCoresListConsoleNamesButDontBlockPlay() {
        val input = ready.copy(cores = CoreCheckInput(answered = true, present = emptyList(), missing = listOf("Super Nintendo")))
        val checks = RetroArchSetupChecks.evaluate(input)
        val c = checks.first { it.id == "cores" }
        assertEquals(SetupCheckState.MISSING, c.state)
        assertTrue(c.detail.contains("Super Nintendo"))
        assertTrue(RetroArchSetupChecks.readyToPlay(checks))
    }

    @Test
    fun permissionsMissingAreFlaggedWithFixes() {
        val checks = RetroArchSetupChecks.evaluate(ready.copy(allFilesAccess = false, overlayPermission = false, notificationsGranted = false))
        assertEquals(SetupFix.ALL_FILES_ACCESS, checks.first { it.id == "files" }.fix)
        assertEquals(SetupFix.OVERLAY_PERMISSION, checks.first { it.id == "overlay" }.fix)
        assertEquals(SetupFix.NOTIFICATIONS, checks.first { it.id == "notifications" }.fix)
    }

    @Test
    fun oldAndroidNeedsNoNotificationPermission() {
        assertEquals(SetupCheckState.OK, check(ready.copy(notificationsGranted = null), "notifications").state)
    }

    @Test
    fun shaderDiskCheckVerifiesRealSlangpAndGuidesUpdateWhenMissing() {
        val ok = RetroArchSetupChecks.evaluate(
            ready.copy(
                shaderDisk = ShaderDiskCheckInput(
                    presetLabel = "CRT Easymode",
                    expectedPath = "/data/user/0/com.retroarch/shaders/shaders_slang/crt/crt-easymode.slangp",
                    existsOnDisk = true,
                ),
            ),
        ).first { it.id == "shader_disk" }
        assertEquals(SetupCheckState.OK, ok.state)

        val missing = RetroArchSetupChecks.evaluate(
            ready.copy(
                shaderDisk = ShaderDiskCheckInput(
                    presetLabel = "CRT Royale SNES",
                    expectedPath = "/data/user/0/com.retroarch/shaders/shaders_slang/presets/crt-royale-fast/crt-royale-fast-ntsc-composite-aperture-snes.slangp",
                    existsOnDisk = false,
                ),
            ),
        ).first { it.id == "shader_disk" }
        assertEquals(SetupCheckState.MISSING, missing.state)
        assertEquals(SetupFix.OPEN_RETROARCH, missing.fix)
        assertTrue(missing.optional)
    }
}
