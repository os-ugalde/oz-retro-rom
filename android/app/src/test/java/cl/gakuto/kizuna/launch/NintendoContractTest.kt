package cl.gakuto.kizuna.launch

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrato catálogo ↔ perfil ↔ cores fijados para los 15 sistemas de Nintendo. */
class NintendoContractTest {
    private val ids = listOf(
        "nes", "fds", "snes", "n64", "n64dd", "gb", "gbc", "gba",
        "nds", "dsi", "3ds", "gamecube", "wii", "pokemon-mini", "virtual-boy",
    )

    private fun asset(name: String): String =
        listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
            .first(File::isFile).readText()

    private val systems: Map<String, JSONObject> by lazy {
        val a = JSONArray(asset("libretro_systems.json"))
        (0 until a.length()).map(a::getJSONObject).associateBy { it.getString("id") }
    }

    private val pinned: Set<String> by lazy {
        val c = JSONObject(asset("trusted_cores.json")).getJSONArray("cores")
        (0 until c.length()).map { c.getJSONObject(it).getString("coreName") }.toSet()
    }

    @Test fun everyNintendoSystemHasCatalogEntryAndProfile() {
        for (id in ids) {
            assertNotNull("Falta $id en libretro_systems.json", systems[id])
            assertNotNull("Falta perfil para $id", EmulatorProfiles.forSystem(id))
        }
    }

    @Test fun profileCoreMatchesCatalogCore() {
        for (id in ids) {
            assertEquals(id, systems.getValue(id).getString("coreId"), EmulatorProfiles.forSystem(id)!!.retroArchCore)
        }
    }

    @Test fun everySystemHasAnInstallablePinnedCore() {
        for (id in ids) {
            val core = EmulatorProfiles.forSystem(id)!!.retroArchCore
            val candidates = RetroArchManager.coreCandidatesOf(core)
            assertTrue("$id: ningún candidato de $core está fijado ($candidates)", candidates.any { it in pinned })
        }
    }

    @Test fun launchValidatedOnlyWhereEvidenceExists() {
        // Evidencia física previa: nes, snes, n64, 3ds. El resto debe seguir sin validar hasta tener prueba en dispositivo.
        val validated = ids.filter { systems.getValue(it).getBoolean("launchValidated") }.toSet()
        assertEquals(setOf("nes", "snes", "n64", "3ds"), validated)
    }
}
