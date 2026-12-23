package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.launch.RetroBiosValidator.Ps1Bios
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiosNoticeTest {
    private fun marker(): (String) -> Boolean { val seen = mutableSetOf<String>(); return { seen.add(it) } }

    @Test fun ps1TextsFollowWhatWasChecked() {
        assertNull(BiosNotice.text("ps1", "DuckStation", Ps1Bios.FOUND))
        assertEquals(BiosNotice.PS1_MISSING, BiosNotice.text("ps1", "DuckStation", Ps1Bios.MISSING))
        assertEquals(BiosNotice.PS1_UNKNOWN, BiosNotice.text("ps1", "RetroArch", Ps1Bios.UNVERIFIABLE))
    }

    @Test fun ps2EmulatorsAlwaysSayTheyNeedTheirOwnBios() {
        assertEquals(
            "ARMSX2 necesita su propia BIOS de PS2. Si el juego no abre, revísala en ARMSX2.",
            BiosNotice.text("ps2", "ARMSX2", Ps1Bios.FOUND),
        )
        assertTrue(BiosNotice.text("ps2", "NetherSX2", Ps1Bios.MISSING)!!.startsWith("NetherSX2 necesita"))
        assertNull(BiosNotice.text("ps2", "Play!", Ps1Bios.UNVERIFIABLE))
        assertNull(BiosNotice.text("psp", "PPSSPP", Ps1Bios.UNVERIFIABLE))
    }

    @Test fun secondOpeningShowsNothingButAnotherEmulatorShowsOne() {
        val mark = marker()
        assertEquals(BiosNotice.PS1_UNKNOWN, BiosNotice.decide("ps1", "DuckStation", Ps1Bios.UNVERIFIABLE, mark))
        assertNull(BiosNotice.decide("ps1", "DuckStation", Ps1Bios.UNVERIFIABLE, mark))
        assertEquals(BiosNotice.PS1_UNKNOWN, BiosNotice.decide("ps1", "RetroArch", Ps1Bios.UNVERIFIABLE, mark))
    }

    @Test fun nothingToSayDoesNotUseUpTheNotice() {
        val mark = marker()
        assertNull(BiosNotice.decide("ps1", "RetroArch", Ps1Bios.FOUND, mark))
        assertEquals(BiosNotice.PS1_MISSING, BiosNotice.decide("ps1", "RetroArch", Ps1Bios.MISSING, mark))
    }

    @Test fun keysAreStablePerConsoleAndEmulatorAndHoldNoPaths() {
        assertEquals("oz_bios_notice_v1_ps2_nethersx2", BiosNotice.key("ps2", "NetherSX2"))
        assertEquals("oz_bios_notice_v1_ps1_retroarch", BiosNotice.key("ps1", "RetroArch"))
    }

    @Test fun azaharAndMelonDsSayWhatTheyNeedWithoutClaimingAnythingIsMissing() {
        val azahar = BiosNotice.text("3ds", "Azahar", Ps1Bios.UNVERIFIABLE)!!
        assertEquals(
            "Azahar solo abre juegos de 3DS descifrados, y algunos pueden necesitar archivos de sistema de una 3DS. Si el juego no abre, revísalo en Azahar.",
            azahar,
        )
        val melon = BiosNotice.text("dsi", "melonDS", Ps1Bios.UNVERIFIABLE)!!
        assertEquals(
            "melonDS necesita BIOS, firmware y NAND de DSi para abrir juegos de DSi. Si el juego no abre, revísalo en melonDS.",
            melon,
        )
        listOf(azahar, melon).forEach { assertTrue(!it.contains("No encontré") && !it.contains("falta")) }
    }

    @Test fun plainDsHasNoNotice() {
        assertNull(BiosNotice.text("nds", "melonDS", Ps1Bios.UNVERIFIABLE))
        assertNull(BiosNotice.text("nds", "melonDS", Ps1Bios.MISSING))
    }

    @Test fun azaharNoticeShowsOnceAndAnotherConsoleShowsItsOwn() {
        val mark = marker()
        assertEquals(BiosNotice.AZAHAR_NEEDS, BiosNotice.decide("3ds", "Azahar", Ps1Bios.UNVERIFIABLE, mark))
        assertNull(BiosNotice.decide("3ds", "Azahar", Ps1Bios.UNVERIFIABLE, mark))
        assertEquals(BiosNotice.MELONDS_DSI_NEEDS, BiosNotice.decide("dsi", "melonDS", Ps1Bios.UNVERIFIABLE, mark))
    }

    @Test fun gameCubeAndWiiInRetroArchFollowWhatWasChecked() {
        listOf("gamecube", "wii").forEach { id ->
            assertNull(BiosNotice.text(id, "RetroArch", Ps1Bios.FOUND))
            assertEquals(
                "No encontré la carpeta Sys de Dolphin en tu carpeta System. GameCube y Wii pueden no abrir.",
                BiosNotice.text(id, "RetroArch", Ps1Bios.MISSING),
            )
            assertEquals(
                "Dolphin en RetroArch necesita su carpeta Sys dentro de System/dolphin-emu.",
                BiosNotice.text(id, "RetroArch", Ps1Bios.UNVERIFIABLE),
            )
        }
        assertNull(BiosNotice.text("gamecube", "Dolphin", Ps1Bios.MISSING))
    }

    @Test fun dsiInRetroArchFollowsWhatWasChecked() {
        assertNull(BiosNotice.text("dsi", "RetroArch", Ps1Bios.FOUND))
        assertEquals(
            "No encontré la BIOS, el firmware o la NAND de DSi en tu carpeta System. Los juegos de DSi pueden no abrir.",
            BiosNotice.text("dsi", "RetroArch", Ps1Bios.MISSING),
        )
        assertEquals(
            "RetroArch necesita BIOS, firmware y NAND de DSi en su carpeta System para abrir juegos de DSi.",
            BiosNotice.text("dsi", "RetroArch", Ps1Bios.UNVERIFIABLE),
        )
    }

    @Test fun noticesNeverSayWhereToGetFiles() {
        val all = listOf(
            BiosNotice.DOLPHIN_SYS_MISSING, BiosNotice.DOLPHIN_SYS_UNKNOWN, BiosNotice.DSI_RETROARCH_MISSING,
            BiosNotice.DSI_RETROARCH_UNKNOWN, BiosNotice.AZAHAR_NEEDS, BiosNotice.MELONDS_DSI_NEEDS,
        )
        all.forEach { text -> assertTrue(text, !text.contains("http") && !text.contains("descarg", ignoreCase = true)) }
    }
}
