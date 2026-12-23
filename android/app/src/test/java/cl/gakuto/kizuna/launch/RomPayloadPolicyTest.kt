package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.catalog.sourceindex.InternetArchiveDirectResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RomPayloadPolicyTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun `atari 2600 2 KB and 4 KB and tiny scummvm launchers are accepted`() {
        assertTrue(RomPayloadPolicy.isPlausibleSize("atari-2600", 2_048L))
        assertTrue(RomPayloadPolicy.isPlausibleSize("atari-2600", 4_096L))
        assertFalse(RomPayloadPolicy.isPlausibleSize("atari-2600", 1_024L))
        assertFalse(RomPayloadPolicy.isPlausibleSize("atari-2600", 0L))

        assertTrue(RomPayloadPolicy.isPlausibleSize("scummvm", 6L, "scummvm"))
        assertFalse(RomPayloadPolicy.isPlausibleSize("scummvm", 0L, "scummvm"))
    }

    @Test
    fun `truncated 5 KB snes and ps1 payloads are rejected while inclusive minimums pass`() {
        assertFalse(RomPayloadPolicy.isPlausibleSize("snes", 5_120L))
        assertFalse(RomPayloadPolicy.isPlausibleSize("ps1", 5_120L))
        assertTrue(RomPayloadPolicy.isPlausibleSize("snes", 8_192L))
        assertTrue(RomPayloadPolicy.isPlausibleSize("ps1", 8_192L))
        assertTrue(RomPayloadPolicy.isPlausibleSize(null, 4_096L))
        assertFalse(RomPayloadPolicy.isPlausibleSize(null, 4_095L))

        // Hardware catalog floors reject small junk on Archive.org for disc & 16-bit systems.
        assertFalse(RomPayloadPolicy.isPlausibleCatalogSize("snes", 100_000L))
        assertTrue(RomPayloadPolicy.isPlausibleCatalogSize("snes", 262_144L))
        assertFalse(RomPayloadPolicy.isPlausibleCatalogSize("ps1", 500_000L))
        assertTrue(RomPayloadPolicy.isPlausibleCatalogSize("ps1", 1_048_576L))
        assertTrue(RomPayloadPolicy.isPlausibleCatalogSize("atari-2600", 2_048L))
    }

    @Test
    fun `html responses and saved web pages are rejected as non-same-source TransferFailure`() {
        assertTrue(RomPayloadPolicy.isHtmlContentType("text/html; charset=utf-8"))
        assertTrue(RomPayloadPolicy.isHtmlContentType("application/xhtml+xml"))
        assertFalse(RomPayloadPolicy.isHtmlContentType("application/octet-stream"))
        assertFalse(RomPayloadPolicy.isHtmlContentType(null))

        assertTrue(RomPayloadPolicy.looksLikeHtml("<!DOCTYPE html><html><body>Login</body>".toByteArray()))
        assertTrue(RomPayloadPolicy.looksLikeHtml("\uFEFF  \n<html lang=\"en\">".toByteArray(Charsets.UTF_8)))
        assertFalse(RomPayloadPolicy.looksLikeHtml(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))

        val page = temp.newFile("game.sfc").apply { writeText("<html><head><title>403</title></head></html>") }
        val error = assertThrows(TransferFailureException::class.java) { RomPayloadPolicy.requireNotHtml(page, "archive.org") }
        assertTrue(error.failure is TransferFailure.UnexpectedHtml)
        assertEquals(RetryDisposition.NEXT_CANDIDATE, error.failure.retryDisposition)
    }

    @Test
    fun `zip central directory uncompressed size drives extraction space requirement`() {
        val zipFile = temp.newFile("compressible.zip")
        val uncompressed = ByteArray(1_048_576) { 0x41 } // 1 MB of 'A' compresses to ~1 KB
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("Chrono.sfc"))
            zos.write(uncompressed)
            zos.closeEntry()
        }
        assertTrue(zipFile.length() < 10_000L)
        assertEquals(1_048_576L, RomPayloadPolicy.zipUncompressedBytes(zipFile))

        val required = RomPayloadPolicy.requiredExtractionBytes(1_048_576L)
        assertNotNull(required)
        assertTrue(required!! >= 1_048_576L + 32L * 1024L * 1024L)
        assertNull(RomPayloadPolicy.requiredStagingBytes(-1L, 0L, "x.zip"))
    }

    @Test
    fun `sha1 and crc32 hash verification passes on match and throws HashMismatch on corruption`() {
        val data = "OZ Retro ROM integrity check payload".toByteArray()
        val file = temp.newFile("rom.gba").apply { writeBytes(data) }
        val sha1 = MessageDigest.getInstance("SHA-1").digest(data).joinToString("") { "%02x".format(it) }
        val crc32 = "%08x".format(CRC32().apply { update(data) }.value)

        // Exact match succeeds.
        RomPayloadPolicy.verifyExpectedHash(file, expectedSha1 = sha1, expectedCrc32 = crc32)

        // Mismatched SHA-1 throws HashMismatch (NEXT_CANDIDATE, not retried on same source).
        val shaErr = assertThrows(TransferFailureException::class.java) {
            RomPayloadPolicy.verifyExpectedHash(file, expectedSha1 = "0".repeat(40))
        }
        assertTrue(shaErr.failure is TransferFailure.HashMismatch)
        assertEquals(RetryDisposition.NEXT_CANDIDATE, shaErr.failure.retryDisposition)

        // Mismatched CRC32 throws HashMismatch.
        val crcErr = assertThrows(TransferFailureException::class.java) {
            RomPayloadPolicy.verifyExpectedHash(file, expectedCrc32 = "deadbeef")
        }
        assertTrue(crcErr.failure is TransferFailure.HashMismatch)
    }

    @Test
    fun `platform terms and preferred extensions cover canonical libretro system ids`() {
        for (id in listOf("gamecube", "master-system", "game-gear", "sega-32x", "atari-2600", "pc-engine", "scummvm")) {
            assertTrue("Missing PLATFORM_TERMS entry for $id", InternetArchiveDirectResolver.PLATFORM_TERMS.containsKey(id))
            assertTrue("Missing preferredExtensions for $id", RomPayloadPolicy.preferredExtensions(id).isNotEmpty())
        }
        assertTrue("rvz" in RomPayloadPolicy.preferredExtensions("gamecube"))
        assertTrue("sms" in RomPayloadPolicy.preferredExtensions("master-system"))
        assertTrue("gg" in RomPayloadPolicy.preferredExtensions("game-gear"))
        assertTrue("32x" in RomPayloadPolicy.preferredExtensions("sega-32x"))
    }

    @Test
    fun `spacePreflight returns Unknown, NotEnough, MayRunShort, and Enough accurately`() {
        val mb = 1024L * 1024L
        assertEquals(
            RomPayloadPolicy.SpaceCheck.Unknown,
            RomPayloadPolicy.spacePreflight(expectedBytes = 0L, alreadyDownloaded = 0L, fileName = "g.rvz", viaTorrent = false, freeBytes = 100L * mb),
        )
        assertEquals(
            RomPayloadPolicy.SpaceCheck.Unknown,
            RomPayloadPolicy.spacePreflight(expectedBytes = 500L * mb, alreadyDownloaded = 0L, fileName = "g.rvz", viaTorrent = false, freeBytes = null),
        )
        val notEnough = RomPayloadPolicy.spacePreflight(
            expectedBytes = 500L * mb,
            alreadyDownloaded = 0L,
            fileName = "g.rvz",
            viaTorrent = false,
            freeBytes = 100L * mb,
        )
        assertTrue(notEnough is RomPayloadPolicy.SpaceCheck.NotEnough)

        // Staging = 500 + 50 = 550 MB; full (direct) = 550 + 500 = 1050 MB.
        val mayShort = RomPayloadPolicy.spacePreflight(
            expectedBytes = 500L * mb,
            alreadyDownloaded = 0L,
            fileName = "g.rvz",
            viaTorrent = false,
            freeBytes = 700L * mb,
        )
        assertTrue(mayShort is RomPayloadPolicy.SpaceCheck.MayRunShort)

        val enough = RomPayloadPolicy.spacePreflight(
            expectedBytes = 500L * mb,
            alreadyDownloaded = 0L,
            fileName = "g.rvz",
            viaTorrent = false,
            freeBytes = 2000L * mb,
        )
        assertEquals(RomPayloadPolicy.SpaceCheck.Enough, enough)
    }
}
