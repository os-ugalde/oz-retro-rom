package cl.gakuto.kizuna.launch

import java.io.File
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 7z archives go through the same preparation rules as ZIP; every archive is built here. */
class RomArchivePreparerSevenZTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun aGenesisCartridgeInsideA7zIsExtractedByteForByte() {
        val rom = ByteArray(262_144) { (it % 251).toByte() }
        val archive = sevenZ("sonic.7z", "Sonic (USA, Europe).md" to rom, "readme.txt" to "hola".toByteArray())
        val out = temporary.newFolder("out")

        val prepared = RomArchivePreparer.prepareArchive("genesis", "Mega Drive / Genesis", archive) { File(out, it) }

        assertEquals("Sonic (USA, Europe).md", prepared.entryName)
        assertArrayEquals(rom, prepared.file.readBytes())
    }

    @Test fun aGameCube7zPrefersTheRvzImage() {
        val archive = sevenZ(
            "game.7z",
            "Game (USA).iso" to ByteArray(32_768) { 1 },
            "Game (USA).rvz" to ByteArray(16_384) { 2 },
        )
        val out = temporary.newFolder("gc")

        val prepared = RomArchivePreparer.prepareArchive("gamecube", "GameCube", archive) { File(out, it) }

        assertEquals("rvz", prepared.file.extension)
        assertEquals(16_384L, prepared.file.length())
    }

    @Test fun a7zWithoutAPlayableRomFailsWithAControlledMessage() {
        val archive = sevenZ("notes.7z", "notes.txt" to ByteArray(8_192) { 3 })
        val failure = runCatching {
            RomArchivePreparer.prepareArchive("genesis", "Mega Drive / Genesis", archive) { File(temporary.root, it) }
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("7z"))
    }

    @Test fun aTraversalEntryInsideA7zIsRejected() {
        val archive = sevenZ("evil.7z", "../escape.md" to ByteArray(8_192) { 4 })
        val target = temporary.newFolder("target")
        val failure = runCatching {
            RomArchivePreparer.prepareArchive("genesis", "Mega Drive / Genesis", archive) { File(target, it) }
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertFalse(File(temporary.root, "escape.md").exists())
    }

    @Test fun aSegaCdCueBinDiscInsideA7zIsExtractedWhole() {
        val cue = """
            FILE "Disc (Track 1).bin" BINARY
              TRACK 01 MODE1/2352
                INDEX 01 00:00:00
            FILE "Disc (Track 2).bin" BINARY
              TRACK 02 AUDIO
                INDEX 01 00:00:00
        """.trimIndent().toByteArray()
        val archive = sevenZ(
            "disc.7z",
            "Disc.cue" to cue,
            "Disc (Track 1).bin" to ByteArray(65_536) { 5 },
            "Disc (Track 2).bin" to ByteArray(65_536) { 6 },
        )
        val out = temporary.newFolder("scd")

        val prepared = RomArchivePreparer.prepareArchive("sega-cd", "Sega CD", archive) { File(out, it) }

        assertEquals("cue", prepared.file.extension)
        assertEquals(
            setOf("Disc (Track 1).bin", "Disc (Track 2).bin"),
            prepared.companionFiles.map { it.name }.toSet(),
        )
        assertTrue(prepared.companionFiles.all { it.parentFile == prepared.file.parentFile && it.length() == 65_536L })
    }

    @Test fun cartridgeConsolesNeedExtractionFor7zButArcadeKeepsItsRomset() {
        assertTrue(RomArchivePreparer.needsNativeExtraction("genesis", "7z"))
        assertTrue(RomArchivePreparer.needsNativeExtraction("gamecube", "7Z"))
        assertFalse(RomArchivePreparer.needsNativeExtraction("arcade-fbneo", "7z"))
    }

    private fun sevenZ(name: String, vararg files: Pair<String, ByteArray>): File {
        val archive = File(temporary.root, name)
        SevenZOutputFile(archive).use { out ->
            files.forEach { (entryName, bytes) ->
                out.putArchiveEntry(SevenZArchiveEntry().apply { this.name = entryName })
                out.write(bytes)
                out.closeArchiveEntry()
            }
        }
        return archive
    }
}
