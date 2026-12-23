package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The five lists of file extensions per console must not drift apart (NT-05, D-10).
 *
 * What Oz can download or unpack for a Nintendo console must be opened by at least one engine of
 * that console. Anything that is not goes in [KNOWN_GAPS] / [EXTERNAL_GAPS], with its reason.
 *
 * Source of what each RetroArch core opens: the official `.info` of the core, field
 * `supported_extensions`, read on 2026-12-11 (copied to [CORE_INFO] below, no guesses):
 * - dolphin_libretro  https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/dolphin_libretro.info
 *   supported_extensions = "gcm|iso|wbfs|ciso|gcz|elf|dol|dff|tgc|wad|rvz|m3u|wia"
 * - snes9x_libretro   https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/snes9x_libretro.info
 *   supported_extensions = "smc|sfc|swc|fig|bs|st"
 * - mesen_libretro    https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/mesen_libretro.info
 *   supported_extensions = "nes|fds|unf|unif"
 * - gambatte_libretro https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/gambatte_libretro.info
 *   supported_extensions = "gb|gbc|dmg"
 * - mgba_libretro     https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/mgba_libretro.info
 *   supported_extensions = "gb|gbc|gba"
 * - mupen64plus_next_libretro https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/mupen64plus_next_libretro.info
 *   supported_extensions = "n64|v64|z64|ndd|bin|u1"
 * - melonds_libretro  https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/melonds_libretro.info
 *   supported_extensions = "nds|ids|dsi"
 * - azahar_libretro   https://raw.githubusercontent.com/libretro/libretro-super/master/dist/info/azahar_libretro.info
 *   supported_extensions = "3ds|3dsx|app|axf|bcci|bcxi|cci|cxi|elf|z3dsx|zcci|zcxi"
 */
class NintendoFormatCrossCheckTest {
    private val ids = listOf("nes", "snes", "gb", "gbc", "gba", "n64", "nds", "dsi", "3ds", "gamecube", "wii")

    private val KNOWN_GAPS: Map<String, Set<String>> = ids.associateWith { emptySet<String>() }

    private val EXTERNAL_GAPS: Map<String, Set<String>> = mapOf("dsi" to setOf("dsi"))

    private val CORE_INFO: Map<String, Set<String>> = mapOf(
        "nes" to setOf("nes", "fds", "unf", "unif"),
        "snes" to setOf("smc", "sfc", "swc", "fig", "bs", "st"),
        "gb" to setOf("gb", "gbc", "dmg"),
        "gbc" to setOf("gb", "gbc", "dmg"),
        "gba" to setOf("gb", "gbc", "gba"),
        "n64" to setOf("n64", "v64", "z64", "ndd", "bin", "u1"),
        "nds" to setOf("nds", "ids", "dsi"),
        "dsi" to setOf("nds", "ids", "dsi"),
        "3ds" to setOf("3ds", "3dsx", "app", "axf", "bcci", "bcxi", "cci", "cxi", "elf", "z3dsx", "zcci", "zcxi"),
        "gamecube" to setOf("gcm", "iso", "wbfs", "ciso", "gcz", "elf", "dol", "dff", "tgc", "wad", "rvz", "m3u", "wia"),
        "wii" to setOf("gcm", "iso", "wbfs", "ciso", "gcz", "elf", "dol", "dff", "tgc", "wad", "rvz", "m3u", "wia"),
    )

    private val M3U_SAVED = setOf("gamecube", "wii")
    private val archives = setOf("zip", "7z")

    private fun downloadable(id: String): Set<String> =
        (RomPayloadPolicy.preferredExtensions(id).toSet() - archives) +
            RomArchivePreparer.nativeExtensions(id) +
            (if (id in M3U_SAVED) setOf("m3u") else emptySet())

    private fun profile(id: String) = checkNotNull(EmulatorProfiles.forSystem(id)) { "no profile for $id" }

    private fun opensWithAnEngine(id: String): Set<String> {
        val p = profile(id)
        val external = p.externalApps.filter { it.launchKind != ExternalLaunchKind.APP_ONLY }
        return p.acceptedExtensions + external.flatMap { it.acceptedExtensions }
    }

    @Test fun everyDownloadableFormatIsOpenedByAnEngineOrIsAKnownGap() {
        val wrong = ids.filter { downloadable(it) - opensWithAnEngine(it) != KNOWN_GAPS.getValue(it) }
            .associateWith { downloadable(it) - opensWithAnEngine(it) }
        assertTrue("unexpected gaps (system -> extensions nobody opens): $wrong", wrong.isEmpty())
    }

    @Test fun externalAppReceivesWhatOzDownloadsExceptTheWrittenGaps() {
        val wrong = ids.mapNotNull { id ->
            val apps = profile(id).externalApps.filter { it.launchKind != ExternalLaunchKind.APP_ONLY }
            if (apps.isEmpty()) return@mapNotNull null
            val missing = downloadable(id) - apps.flatMap { it.acceptedExtensions }.toSet()
            (id to missing).takeIf { missing != EXTERNAL_GAPS[id].orEmpty() }
        }.toMap()
        assertTrue("external app does not receive (system -> extensions): $wrong", wrong.isEmpty())
    }

    @Test fun theProfileNeverPromisesWhatTheCoreInfoDoesNotList() {
        val wrong = ids.associateWith { (profile(it).acceptedExtensions - archives) - CORE_INFO.getValue(it) }
            .filterValues { it.isNotEmpty() }
        assertTrue("profile accepts what its core's .info does not list: $wrong", wrong.isEmpty())
    }

    @Test fun playlistsOfGameCubeAndWiiPassTheRetroArchCheck() {
        listOf("gamecube", "wii").forEach { assertTrue(it, "m3u" in profile(it).acceptedExtensions) }
    }

    @Test fun wiiCompressedCisoPassesTheRetroArchCheck() {
        assertTrue("ciso" in profile("wii").acceptedExtensions)
    }

    @Test fun threeDsNoLongerDownloadsAnInstallablePackage() {
        assertTrue("cia" !in RomPayloadPolicy.preferredExtensions("3ds"))
        assertTrue("cia" !in RomArchivePreparer.nativeExtensions("3ds"))
    }

    @Test fun gameCubeAndWiiKeepTheirOwnDownloadLists() {
        assertEquals(listOf("rvz", "iso", "gcm"), RomPayloadPolicy.preferredExtensions("gamecube"))
        assertEquals(listOf("rvz", "iso", "wbfs"), RomPayloadPolicy.preferredExtensions("wii"))
        assertEquals(RomPayloadPolicy.preferredExtensions("gamecube"), RomPayloadPolicy.preferredExtensions("gc"))
    }

    @Test fun dsAndDsiKeepTheirOwnDownloadLists() {
        assertEquals(listOf("nds", "zip"), RomPayloadPolicy.preferredExtensions("nds"))
        assertEquals(listOf("nds", "dsi", "zip"), RomPayloadPolicy.preferredExtensions("dsi"))
    }

    @Test fun gameCubeAndWiiGoToRetroArchBecauseDolphinTakesNoGame() {
        listOf("gamecube", "wii").forEach { id ->
            val p = profile(id)
            assertEquals(id, "dolphin_libretro_android.so", p.retroArchCore)
            assertTrue(id, p.externalApps.isNotEmpty() && p.externalApps.all { it.launchKind == ExternalLaunchKind.APP_ONLY })
        }
    }
}
