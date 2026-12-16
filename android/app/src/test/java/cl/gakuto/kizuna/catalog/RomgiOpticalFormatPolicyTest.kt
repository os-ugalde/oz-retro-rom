package cl.gakuto.kizuna.catalog

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomgiOpticalFormatPolicyTest {
    @Test
    fun multiFileDiscFormatsAreNotAdvertisedAsPersistablePlans() {
        assertTrue("cue" in RomgiCatalog.UNSUPPORTED_MULTI_FILE_DISC_FORMATS)
        assertTrue("bin" in RomgiCatalog.UNSUPPORTED_MULTI_FILE_DISC_FORMATS)
        assertTrue("bin/cue" in RomgiCatalog.UNSUPPORTED_MULTI_FILE_DISC_FORMATS)
        assertTrue("gdi" in RomgiCatalog.UNSUPPORTED_MULTI_FILE_DISC_FORMATS)
    }

    @Test
    fun selfContainedDiscFormatsAreNotInTheBlockedSet() {
        listOf("chd", "iso", "rvz", "cdi", "pbp").forEach { format ->
            assertFalse(format in RomgiCatalog.UNSUPPORTED_MULTI_FILE_DISC_FORMATS)
        }
    }

    @Test
    fun singleDiscCueBinIsAcceptedOnlyWhereOzPersistsTheWholeDisc() {
        listOf("ps1", "scd", "tgcd", "pcfx", "sat", "dc").forEach { platform ->
            assertFalse(platform, RomgiCatalog.rejectsDiscFormat(platform, "bin/cue", multiDisc = false))
            // Multi-disc CUE/BIN editions still can't become one playable set.
            assertTrue(platform, RomgiCatalog.rejectsDiscFormat(platform, "bin/cue", multiDisc = true))
            assertTrue(platform, RomgiCatalog.rejectsDiscFormat(platform, "gdi", multiDisc = false))
            assertTrue(platform, RomgiCatalog.rejectsDiscFormat(platform, "bin", multiDisc = false))
        }
        assertTrue(RomgiCatalog.rejectsDiscFormat("ps2", "bin/cue", multiDisc = false))
        assertFalse(RomgiCatalog.rejectsDiscFormat("scd", "chd", multiDisc = true))
    }
}
