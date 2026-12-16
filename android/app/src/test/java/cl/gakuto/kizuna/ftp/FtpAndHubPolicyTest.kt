package cl.gakuto.kizuna.ftp

import cl.gakuto.kizuna.hub.GameVaultHubClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FtpAndHubPolicyTest {

    @Test
    fun `no console is invented and the visible games folder decides where a game lands`() {
        assertTrue(FtpTargetConfig.defaultTargets().isEmpty())
        assertTrue(FtpTargetConfig.listFromJson(null).isEmpty())

        val ps4 = FtpTargetConfig.ps4GoldhenPreset("t1").copy(host = "10.0.0.9", basePath = "/data/roms")
        assertEquals(2121, ps4.port)
        assertTrue(ps4.isReady)
        assertEquals("/data/roms/snes", ps4.resolveRemoteDir("snes"))
        assertEquals("/data/roms/genesis", ps4.resolveRemoteDir("megadrive"))
        assertEquals("/data/roms", ps4.copy(splitByConsole = false).resolveRemoteDir("snes"))
        assertEquals("/data/ps1", ps4.withConsoleOverride("psx", "/data/ps1").resolveRemoteDir("ps1"))
        assertFalse(FtpTargetConfig.ps4GoldhenPreset("t2").isReady)

        val restored = FtpTargetConfig.listFromJson(FtpTargetConfig.listToJson(listOf(ps4)))
        assertEquals(listOf(ps4), restored)
    }

    @Test
    fun `old hidden EmuSuNi folders are dropped but the address and the user's own paths stay`() {
        val legacy = """
            [
              {"id":"ps4-emusuni","name":"PS4 (EmuSuNi / GoldHEN)","console":"PS4","host":"192.168.100.141","port":2121,
               "username":"anonymous","password":"anonymous@oz.local","basePath":"/data/EmuSuNi/Roms",
               "pathOverrides":{"snes":"/data/EmuSuNi/Roms/snes","genesis":"/data/EmuSuNi/Roms/md","ps1":"/data/duck"}},
              {"id":"ps3-webman","name":"PS3 (webMAN MOD)","console":"PS3","host":"192.168.100.142","port":21,
               "username":"anonymous","password":"anonymous@oz.local","basePath":"/dev_hdd0/ROMS",
               "pathOverrides":{"ps1":"/dev_hdd0/PSXISO","ps2":"/dev_hdd0/PS2ISO","ps3":"/dev_hdd0/PS3ISO","psp":"/dev_hdd0/PSPISO"}},
              {"id":"switch-ftp","name":"Nintendo Switch (ftpd / DBI)","console":"Switch","host":"192.168.100.143","port":5000,
               "username":"anonymous","password":"","basePath":"/roms","pathOverrides":{"switch":"/mi/carpeta"}}
            ]
        """.trimIndent()
        val targets = FtpTargetConfig.listFromJson(legacy)

        // The untouched PS3 sample is dropped; the edited Switch stays as it was.
        assertEquals(listOf("ps4-emusuni", "switch-ftp"), targets.map { it.id })
        val ps4 = targets[0]
        // A sample address can be the real console's (it was the Director's PS4): never cleared.
        assertEquals("192.168.100.141", ps4.host)
        assertEquals(mapOf("ps1" to "/data/duck"), ps4.pathOverrides)
        assertEquals("/data/duck", ps4.resolveRemoteDir("ps1"))
        assertEquals("192.168.100.143", targets[1].host)
        assertEquals(mapOf("switch" to "/mi/carpeta"), targets[1].pathOverrides)
    }

    @Test
    fun `an existing console folder on the device is reused instead of creating a new one`() {
        // Folder names read from a real PS4 running EmuSuNi (/data/EmuSuNi/Roms).
        val emusuni = listOf("3ds", "arcade", "atari2600", "atari7800", "atarijaguar", "dc", "gamecube", "gb", "gba",
            "gbc", "gg", "md", "n64", "nds", "nes", "pce", "ps1", "psp", "saturn", "sg1000", "sms", "snes")
        val ps4 = FtpTargetConfig.ps4GoldhenPreset("t").copy(host = "10.0.0.9", basePath = "/data/EmuSuNi/Roms")
        assertEquals("/data/EmuSuNi/Roms/md", ps4.resolveRemoteDir("genesis", emusuni))
        assertEquals("/data/EmuSuNi/Roms/dc", ps4.resolveRemoteDir("dreamcast", emusuni))
        assertEquals("/data/EmuSuNi/Roms/gamecube", ps4.resolveRemoteDir("gamecube", emusuni))
        assertEquals("/data/EmuSuNi/Roms/gg", ps4.resolveRemoteDir("game-gear", emusuni))
        assertEquals("/data/EmuSuNi/Roms/sms", ps4.resolveRemoteDir("master-system", emusuni))
        assertEquals("/data/EmuSuNi/Roms/pce", ps4.resolveRemoteDir("pc-engine", emusuni))
        assertEquals("/data/EmuSuNi/Roms/atari2600", ps4.resolveRemoteDir("atari-2600", emusuni))
        assertEquals("/data/EmuSuNi/Roms/arcade", ps4.resolveRemoteDir("arcade-fbneo", emusuni))
        assertEquals("/data/EmuSuNi/Roms/snes", ps4.resolveRemoteDir("snes", emusuni))
        // Nothing to reuse: the console's own name is created.
        assertEquals("/data/EmuSuNi/Roms/wonderswan", ps4.resolveRemoteDir("wonderswan", emusuni))
        // A visible exception still wins.
        assertEquals("/data/x", ps4.withConsoleOverride("genesis", "/data/x").resolveRemoteDir("genesis", emusuni))
    }

    @Test
    fun `hub client restricts plain http to RFC1918 private LAN addresses`() {
        assertTrue(GameVaultHubClient.isAllowedLanHost("192.168.100.173"))
        assertTrue(GameVaultHubClient.isAllowedLanHost("10.0.0.15"))
        assertTrue(GameVaultHubClient.isAllowedLanHost("172.16.4.2"))
        assertTrue(GameVaultHubClient.isAllowedLanHost("172.31.255.1"))
        assertTrue(GameVaultHubClient.isAllowedLanHost("localhost"))

        assertFalse(GameVaultHubClient.isAllowedLanHost("172.32.0.1"))
        assertFalse(GameVaultHubClient.isAllowedLanHost("192.169.1.1"))
        assertFalse(GameVaultHubClient.isAllowedLanHost("8.8.8.8"))
        assertFalse(GameVaultHubClient.isAllowedLanHost("example.com"))
    }
}
