package cl.gakuto.kizuna.launch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import cl.gakuto.kizuna.catalog.CatalogSearchItem
import cl.gakuto.kizuna.catalog.VaultCatalogSearchEngine
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.util.DiagnosticLogger
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ConsoleDownloadAndFormatAuditTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `every supported console resolves a valid GameEntity core and AuthorizedSource`() {
        val sampleConsoles = listOf(
            "snes" to "Super Mario World (USA).zip",
            "nes" to "Super Mario Bros. (World).zip",
            "genesis" to "Sonic the Hedgehog (USA).zip",
            "gba" to "Metroid Fusion (USA).zip",
            "n64" to "Super Mario 64 (USA).zip",
            "ps1" to "Spider-Man (USA).zip",
            "arcade" to "mslug3.zip",
            "mame" to "pacman.zip",
            "nds" to "Mario Kart DS (USA).zip",
            "psp" to "God of War - Chains of Olympus (USA).zip",
            "dc" to "Sonic Adventure (USA).zip",
            "gc" to "Super Smash Bros. Melee (USA).zip",
            "wii" to "Super Mario Galaxy (USA).zip",
            "ps2" to "Shadow of the Colossus (USA).zip",
            "gb" to "Tetris (World).zip",
            "gbc" to "Pokemon - Crystal Version (USA).zip",
            "3ds" to "Super Mario 3D Land (USA).zip",
            "saturn" to "Nights into Dreams... (USA).zip",
            "segacd" to "Sonic CD (USA).zip",
            "sms" to "Alex Kidd in Miracle World (USA).zip",
            "gg" to "Sonic the Hedgehog (World).zip",
            "32x" to "Knuckles' Chaotix (USA).zip",
            "pce" to "Bonk's Adventure (USA).zip",
            "fds" to "Super Mario Bros. 2 (Japan).zip",
        )

        sampleConsoles.forEach { (plat, filename) ->
            val item = CatalogSearchItem(
                id = "audit-$plat",
                title = filename.substringBeforeLast('.'),
                edition = "(USA)",
                platform = plat,
                filename = filename,
                size = 8_000_000L,
                provider = if (plat == "arcade" || plat == "mame") "MiNERVA · FBNeo" else "Myrient",
                archiveUrl = "https://myrient.erista.me/files/test/$filename",
            )
            val entity = VaultCatalogSearchEngine.toGameEntity(item)
            val source = VaultCatalogSearchEngine.toAuthorizedSource(item)
            assertFalse("Missing coreId for $plat", entity.coreId.isNullOrBlank())
            assertNotNull("Missing AuthorizedSource for $plat", source)
            assertTrue("Expected HTTPS source for $plat", source!!.value.startsWith("https://"))
        }
    }

    @Test
    fun `all download formats pass RomArchivePreparer and RomPreparedFileValidator across consoles`() {
        runBlocking {
        val store = SessionFileStore(context, "audit-formats")
        val diagnostics = DiagnosticLogger.startSession(context, "audit-formats")

        val zipSingleCases = listOf(
            Triple("snes", "Super Mario World.sfc", 262_144),
            Triple("nes", "Super Mario Bros.nes", 32_768),
            Triple("genesis", "Sonic.md", 524_288),
            Triple("gba", "Metroid Fusion.gba", 131_072),
            Triple("n64", "Mario 64.z64", 4_194_304),
            Triple("nds", "Mario Kart DS.nds", 262_144),
            Triple("psp", "Daxter.iso", 1_048_576),
            Triple("gamecube", "Melee.rvz", 1_048_576),
            Triple("wii", "Galaxy.rvz", 1_048_576),
            Triple("3ds", "Mario 3D Land.3ds", 1_048_576),
            Triple("gb", "Tetris.gb", 32_768),
            Triple("gbc", "Pokemon Crystal.gbc", 65_536),
            Triple("master-system", "Alex Kidd.sms", 32_768),
            Triple("game-gear", "Sonic GG.gg", 32_768),
            Triple("sega-32x", "Chaotix.32x", 1_048_576),
            Triple("pc-engine", "Bonk.pce", 131_072),
            Triple("fds", "SMB2.fds", 65_536),
        )

        zipSingleCases.forEach { (sys, innerName, sizeBytes) ->
            val zipFile = tempFolder.newFile("test-$sys-${innerName.substringBeforeLast('.')}.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry(innerName))
                zos.write(ByteArray(sizeBytes) { 0x42 })
                zos.closeEntry()
            }
            val game = dummyGame(sys)
            val prepared = RomArchivePreparer.prepare(game, zipFile, store, diagnostics)
            assertEquals("Expected extracted extension for $sys", innerName.substringAfterLast('.'), prepared.extension)
            RomPreparedFileValidator.validate(game, prepared, diagnostics)
            prepared.delete()
        }

        // Optical CUE + BIN bundle inside ZIP (PS1, Saturn, Sega CD, Dreamcast)
        listOf("ps1", "saturn", "sega-cd", "dreamcast").forEach { sys ->
            val cueZip = tempFolder.newFile("disc-$sys.zip")
            ZipOutputStream(FileOutputStream(cueZip)).use { zos ->
                zos.putNextEntry(ZipEntry("Game (Track 1).bin"))
                zos.write(ByteArray(1_048_576) { 0x11 })
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("Game.cue"))
                zos.write("FILE \"Game (Track 1).bin\" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n".toByteArray())
                zos.closeEntry()
            }
            val game = dummyGame(sys)
            val prepared = RomArchivePreparer.prepare(game, cueZip, store, diagnostics)
            assertEquals("cue", prepared.extension)
            RomPreparedFileValidator.validate(game, prepared, diagnostics)
            prepared.parentFile?.deleteRecursively()
        }

        // Direct native optical formats (.chd, .cso, .rvz, .wbfs)
        listOf(
            "ps1" to "Spider-Man.chd",
            "psp" to "ChainsOfOlympus.cso",
            "gamecube" to "WindWaker.rvz",
            "wii" to "MarioGalaxy.wbfs",
            "ps2" to "ShadowOfTheColossus.chd",
        ).forEach { (sys, fname) ->
            val direct = tempFolder.newFile("direct-$sys-$fname")
            FileOutputStream(direct).use { it.write(ByteArray(1_048_576) { 0x22 }) }
            val game = dummyGame(sys)
            val prepared = RomArchivePreparer.prepare(game, direct, store, diagnostics)
            assertEquals(fname.substringAfterLast('.'), prepared.extension)
            RomPreparedFileValidator.validate(game, prepared, diagnostics)
        }

        // Arcade FBNeo keeps ZIP intact (random incompressible bytes >= 4KB)
        val fbneoZip = tempFolder.newFile("mslug3.zip")
        val rng = java.util.Random(42)
        ZipOutputStream(FileOutputStream(fbneoZip)).use { zos ->
            zos.putNextEntry(ZipEntry("256-p1.p1"))
            zos.write(ByteArray(16_384).also { rng.nextBytes(it) })
            zos.closeEntry()
        }
        val arcadeGame = dummyGame("arcade-fbneo").copy(romSet = "mslug3")
        val preparedArcade = RomArchivePreparer.prepare(arcadeGame, fbneoZip, store, diagnostics)
        assertEquals("zip", preparedArcade.extension)
        RomPreparedFileValidator.validate(arcadeGame, preparedArcade, diagnostics)

        store.deleteAll()
        }
    }

    private fun dummyGame(systemId: String): GameEntity = GameEntity(
        id = "audit-$systemId",
        title = "Audit $systemId",
        normalizedTitle = "audit $systemId",
        platform = systemId.uppercase(),
        systemId = systemId,
        year = 1998,
        region = "USA",
        thumbnailRepo = null,
        source = "audit",
        coreId = "test_libretro_android.so",
        virtualExtension = "bin",
        launchValidated = true,
    )
}
