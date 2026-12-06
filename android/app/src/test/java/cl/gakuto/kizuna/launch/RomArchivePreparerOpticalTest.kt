package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RomArchivePreparerOpticalTest {
    @Test
    fun ps2GameCubeAndWiiDeclareNativeDiscFormats() {
        assertTrue("iso" in RomArchivePreparer.nativeExtensions("ps2"))
        assertTrue("rvz" in RomArchivePreparer.nativeExtensions("gamecube"))
        assertTrue("rvz" in RomArchivePreparer.nativeExtensions("wii"))
        assertTrue("wbfs" in RomArchivePreparer.nativeExtensions("wii"))
    }

    @Test
    fun dreamcastGdiRemainsUnsupportedWhilePs1CueBinIsSupported() {
        assertFalse(
            RomArchivePreparer.requiresUnsupportedBundlePersistence(
                "ps1",
                setOf("cue", "bin"),
            ),
        )
        assertTrue(
            RomArchivePreparer.requiresUnsupportedBundlePersistence(
                "dreamcast",
                setOf("gdi"),
            ),
        )
    }

    @Test
    fun ps1ZipWithCueAndMultipleBinTracksExtractsCompleteBundleAtomically() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "oz-ps1-cue-test-${System.nanoTime()}").apply { mkdirs() }
        try {
            val zipFile = File(tempDir, "Castlevania.zip")
            val cueContent = """
                FILE "Castlevania (Track 1).bin" BINARY
                  TRACK 01 MODE2/2352
                    INDEX 01 00:00:00
                FILE "Castlevania (Track 2).bin" BINARY
                  TRACK 02 AUDIO
                    INDEX 01 00:00:00
            """.trimIndent()

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("Castlevania.cue"))
                zos.write(cueContent.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("Castlevania (Track 1).bin"))
                zos.write(ByteArray(8192) { 0x5A })
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("Castlevania (Track 2).bin"))
                zos.write(ByteArray(8192) { 0x3C })
                zos.closeEntry()
            }

            val outDir = File(tempDir, "out").apply { mkdirs() }
            val result = RomArchivePreparer.prepareZip(
                systemId = "ps1",
                platform = "PlayStation",
                downloaded = zipFile,
                targetForName = { name -> File(outDir, name) },
            )

            assertEquals("Castlevania.cue", result.file.name)
            assertTrue(result.file.isFile)
            assertEquals(2, result.companionFiles.size)
            assertTrue(File(result.file.parentFile, "Castlevania (Track 1).bin").length() == 8192L)
            assertTrue(File(result.file.parentFile, "Castlevania (Track 2).bin").length() == 8192L)
            RomPreparedPayloadValidator.validate(result.file, "ps1")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun segaCdPcEngineCdPcFxSaturnAndDreamcastExtractTheirCueBinDiscs() {
        listOf("sega-cd", "pc-engine-cd", "pc-fx", "saturn", "dreamcast").forEach { system ->
            assertFalse(system, RomArchivePreparer.requiresUnsupportedBundlePersistence(system, setOf("cue", "bin")))
            val tempDir = File(System.getProperty("java.io.tmpdir"), "oz-cue-$system-${System.nanoTime()}").apply { mkdirs() }
            try {
                val zipFile = File(tempDir, "Game.zip")
                ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                    zos.putNextEntry(ZipEntry("Game (USA).cue"))
                    zos.write(
                        """
                        FILE "Game (USA) (Track 1).bin" BINARY
                          TRACK 01 MODE1/2352
                            INDEX 01 00:00:00
                        FILE "Game (USA) (Track 2).bin" BINARY
                          TRACK 02 AUDIO
                            INDEX 01 00:00:00
                        """.trimIndent().toByteArray(),
                    )
                    zos.closeEntry()
                    listOf("Game (USA) (Track 1).bin", "Game (USA) (Track 2).bin").forEach { track ->
                        zos.putNextEntry(ZipEntry(track))
                        zos.write(ByteArray(2 * 1024 * 1024) { 0x11 })
                        zos.closeEntry()
                    }
                }
                val outDir = File(tempDir, "out").apply { mkdirs() }
                val result = RomArchivePreparer.prepareZip(system, system, zipFile) { File(outDir, it) }
                assertEquals(system, "Game (USA).cue", result.file.name)
                assertEquals(system, 2, result.companionFiles.size)
                RomPreparedPayloadValidator.validate(result.file, system)
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun aLoneBinTrackWithoutItsCueIsNeverTakenAsTheDisc() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "oz-cue-lone-${System.nanoTime()}").apply { mkdirs() }
        try {
            val zipFile = File(tempDir, "Game.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("Game (Track 1).bin"))
                zos.write(ByteArray(2 * 1024 * 1024))
                zos.closeEntry()
            }
            val error = runCatching {
                RomArchivePreparer.prepareZip("sega-cd", "Sega CD", zipFile) { File(tempDir, it) }
            }.exceptionOrNull()
            assertTrue(error?.message.orEmpty(), error?.message.orEmpty().contains("CUE/BIN incompleto"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun selfContainedOpticalImagesRemainEligible() {
        assertFalse(
            RomArchivePreparer.requiresUnsupportedBundlePersistence(
                "ps1",
                setOf("chd"),
            ),
        )
        assertFalse(
            RomArchivePreparer.requiresUnsupportedBundlePersistence(
                "dreamcast",
                setOf("cdi"),
            ),
        )
        assertFalse(
            RomArchivePreparer.requiresUnsupportedBundlePersistence(
                "ps2",
                setOf("iso"),
            ),
        )
    }

    @Test
    fun snesZipUsesExistingNativePreparationAndVerifiedCoreRoute() {
        assertTrue(RomArchivePreparer.needsNativeExtraction("snes", "zip"))
        assertTrue("sfc" in RomArchivePreparer.nativeExtensions("snes"))
        val profile = requireNotNull(EmulatorProfiles.forSystem("snes"))
        assertTrue(profile.retroArchCore == "snes9x_libretro_android.so")
        assertTrue("zip" in profile.acceptedExtensions)
    }
}
