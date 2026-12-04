package cl.gakuto.kizuna

import cl.gakuto.kizuna.ftp.FtpTargetConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Sprint9HandheldPolishFtpTest {

    @Test
    fun `FTP custom PS1 DuckStation and Dreamcast Resonance paths persist across JSON roundtrip`() {
        val base = FtpTargetConfig.emuelecPreset(host = "192.168.1.50")
            .withConsoleOverride("ps1", FtpTargetConfig.DUCKSTATION_PS1_PATH)
            .withConsoleOverride("dreamcast", FtpTargetConfig.RESONANCE_DREAMCAST_PATH)

        val serialized = FtpTargetConfig.listToJson(listOf(base))
        val restored = FtpTargetConfig.listFromJson(serialized)
        assertEquals(1, restored.size)

        val target = restored.first()
        assertEquals("data/duckstation/games", target.resolveRemoteDir("ps1"))
        assertEquals("data/duckstation/games", target.resolveRemoteDir("psx"))
        assertEquals("data/resonance/games", target.resolveRemoteDir("dreamcast"))
        assertEquals("data/resonance/games", target.resolveRemoteDir("dc"))
        // Classic systems keep EmuELEC base path
        assertEquals("/storage/roms/snes", target.resolveRemoteDir("snes"))
        assertEquals("/storage/roms/nes", target.resolveRemoteDir("nes"))
    }

    @Test
    fun `Settings exposes FTP per-console section and OzApp uses icon-only OzHandheldTopBar`() {
        val settingsFile = File("src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt")
            .takeIf { it.exists() }
            ?: File("android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt")
        val settingsText = settingsFile.readText()
        assertTrue(settingsText.contains("Servidor FTP y Rutas por Consola"))
        assertTrue(settingsText.contains("DUCKSTATION_PS1_PATH"))
        assertTrue(settingsText.contains("RESONANCE_DREAMCAST_PATH"))

        val appFile = File("src/main/java/cl/gakuto/kizuna/ui/compose/OzApp.kt")
            .takeIf { it.exists() }
            ?: File("android/app/src/main/java/cl/gakuto/kizuna/ui/compose/OzApp.kt")
        val appText = appFile.readText()
        assertTrue(appText.contains("private fun OzHandheldTopBar"))
        assertTrue(appText.contains("handheldSearchExpanded"))
    }
}
