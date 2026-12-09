package cl.gakuto.kizuna.ftp

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The FTP client against an in-memory server: games land exactly in the configured folder. */
class FtpClientSessionTest {

    private fun session(server: FakeFtpServer) =
        FtpBackgroundManager.FtpClientSession("127.0.0.1", server.port, timeoutMs = 5_000)

    @Test fun aGameLandsInTheExactConfiguredFolderCreatingWhatIsMissing() {
        FakeFtpServer(initialDirs = setOf("/data")).use { server ->
            val rom = ByteArray(40_000) { (it % 251).toByte() }
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                val dir = ftp.ensureRemoteDir("/data/roms/snes")
                assertEquals("/data/roms/snes", dir)
                ftp.stor("$dir/Game (USA).sfc", rom.inputStream()) {}
                assertTrue(ftp.confirmUpload("Game (USA).sfc", rom.size.toLong()))
            }
            assertArrayEquals(rom, server.files["/data/roms/snes/Game (USA).sfc"])
            assertEquals(1, server.files.size)
        }
    }

    @Test fun aFolderThatCannotBeCreatedFailsInsteadOfUsingAnotherFolder() {
        FakeFtpServer(lockedDirs = setOf("/"), initialDirs = setOf("/data/EmuSuNi")).use { server ->
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                val failure = runCatching { ftp.ensureRemoteDir("roms/snes") }.exceptionOrNull()
                assertTrue(failure is IOException)
                assertTrue(failure!!.message!!, failure.message!!.contains("roms/snes"))
            }
            // The old build silently retried under /data/EmuSuNi; nothing may be created there now.
            assertEquals(setOf("/", "/data/EmuSuNi"), server.dirs.toSet())
        }
    }

    @Test fun withoutSizeSupportTheUploadIsConfirmedByListingTheFolder() {
        FakeFtpServer(sizeSupported = false, initialDirs = setOf("/data")).use { server ->
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                val dir = ftp.ensureRemoteDir("/data")
                ftp.stor("$dir/Game.md", ByteArray(1_024) { 7 }.inputStream()) {}
                assertTrue(ftp.confirmUpload("Game.md", 1_024))
                assertFalse(ftp.confirmUpload("Missing.md", 1_024))
            }
        }
    }

    @Test fun aDifferentRemoteSizeIsAnError() {
        FakeFtpServer(initialDirs = setOf("/data")).use { server ->
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                ftp.ensureRemoteDir("/data")
                ftp.stor("/data/Game.md", ByteArray(100).inputStream()) {}
                val failure = runCatching { ftp.confirmUpload("Game.md", 200) }.exceptionOrNull()
                assertTrue(failure is IOException)
            }
        }
    }

    @Test fun aCueBinDiscSendsEveryTrackBeforeTheCue() {
        FakeFtpServer(initialDirs = setOf("/data", "/data/roms")).use { server ->
            val order = orderMultiDiscUploadNames(listOf("Disc (Track 1).bin", "Disc (Track 2).bin")) + "Disc.cue"
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                val dir = ftp.ensureRemoteDir("/data/roms/ps1")
                order.forEach { name ->
                    ftp.stor("$dir/$name", ByteArray(2_048) { 1 }.inputStream()) {}
                    assertTrue(ftp.confirmUpload(name, 2_048))
                }
            }
            assertEquals(
                setOf("/data/roms/ps1/Disc (Track 1).bin", "/data/roms/ps1/Disc (Track 2).bin", "/data/roms/ps1/Disc.cue"),
                server.files.keys.toSet(),
            )
        }
    }

    @Test fun theFolderPickerListsOnlyFolders() {
        FakeFtpServer(initialDirs = setOf("/data", "/data/roms", "/data/saves")).use { server ->
            server.files["/data/readme.txt"] = ByteArray(3)
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                assertEquals(listOf("roms", "saves"), ftp.listDirs("/data"))
                assertEquals(listOf("data"), ftp.listDirs("/"))
            }
        }
    }

    @Test fun deleteRemovesTheTestFile() {
        FakeFtpServer(initialDirs = setOf("/data")).use { server ->
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                ftp.ensureRemoteDir("/data")
                ftp.stor("/data/oz-prueba.txt", "hola".toByteArray().inputStream()) {}
                assertTrue(ftp.delete("oz-prueba.txt"))
            }
            assertTrue(server.files.isEmpty())
        }
    }

    @Test fun unixListParsingKeepsNamesWithSpaces() {
        val lines = listOf(
            "drwxr-xr-x 1 root root 0 Jan 01 00:00 Super Nintendo",
            "-rw-r--r-- 1 root root 10 Jan 01 00:00 game.sfc",
            "drwxr-xr-x 1 root root 0 Jan 01 00:00 .",
            "drwxr-xr-x 1 root root 0 Jan 01 00:00 ..",
        )
        assertEquals(listOf("Super Nintendo"), parseUnixListDirs(lines))
    }

    @Test fun storThrottlesProgressCallbacksAndDeliversLargePayloadIntact() {
        FakeFtpServer(initialDirs = setOf("/data")).use { server ->
            val payloadSize = 2 * 1024 * 1024 + 123
            val rom = ByteArray(payloadSize) { (it % 251).toByte() }
            val progressUpdates = mutableListOf<Long>()
            // Feed small 16 KB reads so an unthrottled loop would fire >128 times.
            val chunkedStream = object : java.io.InputStream() {
                private var offset = 0
                override fun read(): Int = if (offset < rom.size) rom[offset++].toInt() and 0xFF else -1
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (offset >= rom.size) return -1
                    val n = minOf(len, 16 * 1024, rom.size - offset)
                    System.arraycopy(rom, offset, b, off, n)
                    offset += n
                    return n
                }
            }
            session(server).use { ftp ->
                ftp.connectAndLogin("anonymous", "")
                ftp.ensureRemoteDir("/data")
                ftp.stor("/data/LargeGame.iso", chunkedStream) { sent ->
                    progressUpdates += sent
                }
                assertTrue(ftp.confirmUpload("LargeGame.iso", payloadSize.toLong()))
            }
            assertArrayEquals(rom, server.files["/data/LargeGame.iso"])
            assertTrue("Expected throttled progress updates, got ${progressUpdates.size}", progressUpdates.size in 4..16)
            assertEquals(payloadSize.toLong(), progressUpdates.last())
            assertEquals(progressUpdates.sorted(), progressUpdates)
        }
    }
}
