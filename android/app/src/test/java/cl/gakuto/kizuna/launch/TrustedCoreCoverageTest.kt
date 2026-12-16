package cl.gakuto.kizuna.launch

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un APK release solo instala cores presentes en trusted_cores.json. Este test evita que un
 * sistema quede sin core instalable por olvidar regenerar la lista (scripts/update_trusted_cores.py).
 */
class TrustedCoreCoverageTest {
    /** Cores que buildbot.libretro.com no publica; se documentan en vez de ocultarse. */
    private val knownUnavailable = setOf("azahar_libretro_android.so")

    private fun normalize(raw: String): String = when {
        raw.equals("FBNeo", ignoreCase = true) -> "fbneo_libretro_android.so"
        raw.endsWith(".so") -> raw
        else -> "${raw}_libretro_android.so"
    }

    private fun asset(name: String): String =
        File("src/main/assets/$name").takeIf { it.isFile }?.readText()
            ?: error("No se encontró src/main/assets/$name (el test debe correr desde el módulo app).")

    private val pinned: Set<String> by lazy {
        val cores = JSONObject(asset("trusted_cores.json")).getJSONArray("cores")
        (0 until cores.length()).map { cores.getJSONObject(it).getString("coreName") }.toSet()
    }

    @Test
    fun everyCatalogCoreIsPinnedOrKnownUnavailable() {
        val systems = JSONArray(asset("libretro_systems.json"))
        val needed = (0 until systems.length())
            .mapNotNull { systems.getJSONObject(it).optString("coreId").takeIf(String::isNotBlank) }
            .map(::normalize).toSet()
        val missing = needed - pinned - knownUnavailable
        assertTrue("Cores del catálogo sin SHA-256: $missing", missing.isEmpty())
    }

    @Test
    fun everyProfileCoreIsPinnedOrKnownUnavailable() {
        val needed = EmulatorProfiles.all.map { it.retroArchCore }.map(::normalize).toSet()
        val missing = needed - pinned - knownUnavailable
        assertTrue("Cores de perfiles sin SHA-256: $missing", missing.isEmpty())
    }

    @Test
    fun pinnedEntriesHaveBothHashes() {
        val cores = JSONObject(asset("trusted_cores.json")).getJSONArray("cores")
        assertTrue(cores.length() > 0)
        for (i in 0 until cores.length()) {
            val core = cores.getJSONObject(i)
            assertEquals(core.getString("coreName"), 64, core.getString("archiveSha256").length)
            assertEquals(core.getString("coreName"), 64, core.getString("librarySha256").length)
            assertTrue(core.getString("url").startsWith("https://buildbot.libretro.com/"))
        }
    }
}
