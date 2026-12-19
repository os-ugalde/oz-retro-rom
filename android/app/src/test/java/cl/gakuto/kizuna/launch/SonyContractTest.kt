package cl.gakuto.kizuna.launch

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrato catálogo ↔ perfil ↔ cores fijados para los 3 sistemas de Sony. */
class SonyContractTest {
    private val ids = listOf("ps1", "ps2", "psp")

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

    @Test fun everySonySystemHasCatalogEntryAndProfile() {
        for (id in ids) {
            assertNotNull("Falta $id en libretro_systems.json", systems[id])
            assertNotNull("Falta perfil para $id", EmulatorProfiles.forSystem(id))
        }
    }

    @Test fun profileCoreMatchesCatalogCore() {
        for (id in ids - "ps1") {
            assertEquals(id, systems.getValue(id).getString("coreId"), EmulatorProfiles.forSystem(id)!!.retroArchCore)
        }
    }

    /**
     * PS1: el catálogo usa pcsx_rearmed y el perfil swanstation. Ambos están fijados y son alias mutuos en
     * RetroArchManager, así que cualquiera de los dos cores instalados sirve. Si se unifica, actualizar este test.
     */
    @Test fun ps1CatalogAndProfileCoresAreMutualAliases() {
        val catalog = systems.getValue("ps1").getString("coreId")
        val profile = EmulatorProfiles.forSystem("ps1")!!.retroArchCore
        assertEquals("pcsx_rearmed_libretro_android.so", catalog)
        assertEquals("swanstation_libretro_android.so", profile)
        assertTrue(profile in RetroArchManager.coreCandidatesOf(catalog))
        assertTrue(catalog in RetroArchManager.coreCandidatesOf(profile))
        assertTrue(catalog in pinned && profile in pinned)
    }

    @Test fun everySystemHasAnInstallablePinnedCore() {
        for (id in ids) {
            val core = EmulatorProfiles.forSystem(id)!!.retroArchCore
            val candidates = RetroArchManager.coreCandidatesOf(core)
            assertTrue("$id: ningún candidato de $core está fijado ($candidates)", candidates.any { it in pinned })
        }
    }

    @Test fun launchValidatedOnlyWhereEvidenceExists() {
        // Evidencia física previa: ps1 y ps2. PSP sigue sin validar.
        val validated = ids.filter { systems.getValue(it).getBoolean("launchValidated") }.toSet()
        assertEquals(setOf("ps1", "ps2"), validated)
    }
}
