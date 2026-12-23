package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.launch.RetroBiosValidator.Ps1Bios
import org.junit.Assert.assertEquals
import org.junit.Test

class RetroBiosValidatorProbeTest {
    private val twoFiles = listOf(
        RetroBiosValidator.Requirement("A", setOf("a.bin")),
        RetroBiosValidator.Requirement("B", setOf("b.bin", "b2.bin")),
    )

    @Test fun classifyRequiredCoversTheThreeResults() {
        assertEquals(Ps1Bios.UNVERIFIABLE, RetroBiosValidator.classifyRequired(null, twoFiles))
        assertEquals(Ps1Bios.UNVERIFIABLE, RetroBiosValidator.classifyRequired(emptyList(), twoFiles))
        assertEquals(Ps1Bios.UNVERIFIABLE, RetroBiosValidator.classifyRequired(listOf("a.bin"), emptyList()))
        assertEquals(Ps1Bios.FOUND, RetroBiosValidator.classifyRequired(listOf("X.txt", "A.BIN", "b2.bin"), twoFiles))
        assertEquals(Ps1Bios.MISSING, RetroBiosValidator.classifyRequired(listOf("a.bin", "other.bin"), twoFiles))
    }

    @Test fun classifyDolphinSysLooksForCodehandler() {
        assertEquals(Ps1Bios.FOUND, RetroBiosValidator.classifyDolphinSys(listOf("gc.rom", "CodeHandler.bin")))
        assertEquals(Ps1Bios.MISSING, RetroBiosValidator.classifyDolphinSys(listOf("scph5500.bin", "dc_boot.bin")))
        assertEquals(Ps1Bios.UNVERIFIABLE, RetroBiosValidator.classifyDolphinSys(null))
        assertEquals(Ps1Bios.UNVERIFIABLE, RetroBiosValidator.classifyDolphinSys(emptyList()))
    }

    @Test fun onlyDsiIsNoticeOnlyAndOtherBlockingConsolesAreUnchanged() {
        assertEquals(true, RetroBiosValidator.isNoticeOnly("dsi"))
        listOf("nes", "sega-cd", "saturn", "pc-engine-cd", "ps1", "gamecube", "wii", "nds").forEach {
            assertEquals(it, false, RetroBiosValidator.isNoticeOnly(it))
        }
    }
}
