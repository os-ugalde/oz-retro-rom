package cl.gakuto.kizuna.sagas

import cl.gakuto.kizuna.launch.SteamGridDbClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SagasArtworkMatchingTest {

    @Test
    fun pickTrustedSagaMatchSelectsExactAndRejectsFangamesAndUnrelated() {
        val ddrMatches = listOf(
            SteamGridDbClient.GameMatch(10, "Dance Dance Revolution Fangame Mod", verified = false),
            SteamGridDbClient.GameMatch(11, "Completely Unrelated Rhythm Game", verified = true),
            SteamGridDbClient.GameMatch(12, "Dance Dance Revolution", verified = true),
            SteamGridDbClient.GameMatch(13, "Dance Dance Revolution Soundtrack OST", verified = true),
        )
        val picked = SteamGridDbClient.pickTrustedSagaMatch("Dance Dance Revolution", ddrMatches)
        assertNotNull(picked)
        assertEquals(12, picked!!.id)
    }

    @Test
    fun pickTrustedSagaMatchReturnsNullWhenOnlyNoiseOrUnrelatedExist() {
        val badMatches = listOf(
            SteamGridDbClient.GameMatch(1, "Random Anime Fighter HD", verified = true),
            SteamGridDbClient.GameMatch(2, "Chrono Trigger Randomizer Mod", verified = false),
            SteamGridDbClient.GameMatch(3, "Chrono Trigger Official Soundtrack", verified = true),
            SteamGridDbClient.GameMatch(4, "Super Mario Kart", verified = true),
        )
        assertNull(SteamGridDbClient.pickTrustedSagaMatch("Chrono Trigger", badMatches))
        assertNull(SteamGridDbClient.pickTrustedSagaMatch("Super Mario", badMatches))
    }

    @Test
    fun buildSagasProvidesRichBoxartSnapAndTitleCandidatesForDdrAndAllSagas() {
        val sagas = SagasRepository.buildSagas(emptyList())
        val ddr = sagas.firstOrNull { it.id == "dance-dance-revolution" }
        assertNotNull("Expected DDR saga in catalog", ddr)
        assertTrue("DDR heroBannerCandidates should include Boxarts and Snaps", ddr!!.heroBannerCandidates.size >= 4)
        assertTrue(ddr.heroBannerCandidates.any { "/Named_Boxarts/" in it })
        assertTrue(ddr.heroBannerCandidates.any { "/Named_Snaps/" in it })

        for (entry in ddr.entries) {
            assertTrue(
                "DDR entry '${entry.title}' should have >= 3 fallback candidates",
                entry.coverCandidates.size >= 3,
            )
            assertTrue(
                "DDR entry '${entry.title}' should include Named_Boxarts",
                entry.coverCandidates.any { "/Named_Boxarts/" in it },
            )
            assertTrue(
                "DDR entry '${entry.title}' should include Named_Snaps",
                entry.coverCandidates.any { "/Named_Snaps/" in it },
            )
        }
    }
}
