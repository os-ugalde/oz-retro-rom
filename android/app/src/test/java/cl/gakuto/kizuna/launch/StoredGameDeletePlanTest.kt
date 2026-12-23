package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StoredGameDeletePlanTest {
    @Test
    fun savesAreAlwaysProtected() {
        listOf("a.srm", "a.sav", "a.state", "a.state2", "a.mcd", "a.mcr", "a.mc2", "a.ps2", "a.dsv")
            .forEach { assertTrue(it, StoredGameDeletePlan.isProtectedName(it)) }
        assertFalse(StoredGameDeletePlan.isProtectedName("Game (Track 1).bin"))
    }

    @Test
    fun nintendoSavesAreProtectedAndTheGameIsNot() {
        listOf("eep", "mpk", "sra", "fla", "rtc", "gci", "raw").forEach { ext ->
            assertTrue(ext, StoredGameDeletePlan.isProtectedName("Game.$ext"))
            assertTrue(ext, StoredGameDeletePlan.isProtectedName("GAME.${ext.uppercase()}"))
            assertFalse(ext, StoredGameDeletePlan.isSafeTrackName("Game.$ext"))
            assertEquals(ext, emptyList<String>(), StoredGameDeletePlan.tracksToDelete(listOf("Game.$ext"), emptySet()))
        }
        listOf("Game.z64", "Game.n64", "Game.rvz", "Game.iso", "Game.gba", "Game.m3u").forEach { name ->
            assertFalse(name, StoredGameDeletePlan.isProtectedName(name))
            assertTrue(name, StoredGameDeletePlan.isSafeTrackName(name))
        }
    }

    @Test
    fun cueCannotReachOutsideItsFolder() {
        assertEquals(emptyList<String>(), StoredGameDeletePlan.tracksToDelete(listOf("../otro/partida.srm", "..", "a/b.bin"), emptySet()))
    }

    @Test
    fun sharedTracksStay() {
        assertEquals(listOf("a.bin"), StoredGameDeletePlan.tracksToDelete(listOf("a.bin", "b.bin"), setOf("B.BIN")))
    }

    @Test
    fun proofNeedsOwnMarkOrHashedDiscs() {
        val own = PersistentRomLibrary.LocalReleaseOwnership.OZ_OWNED
        val legacy = PersistentRomLibrary.LocalReleaseOwnership.LEGACY_UNKNOWN
        val hashed = PersistentRomLibrary.StoredRomMember(1, "Disco 1", "a", android.net.Uri.EMPTY, 1, "abc")
        val bare = hashed.copy(sha256 = "")
        assertTrue(StoredGameDeletePlan.hasOwnershipProof(own, emptyList()))
        assertTrue(StoredGameDeletePlan.hasOwnershipProof(legacy, listOf(hashed)))
        assertFalse(StoredGameDeletePlan.hasOwnershipProof(legacy, listOf(hashed, bare)))
        assertFalse(StoredGameDeletePlan.hasOwnershipProof(legacy, emptyList()))
    }

    @Test
    fun witnessNeedsExactlyTheLastFile() {
        assertTrue(StoredGameDeletePlan.witnessesLastFile(listOf("Game.cue"), "game.cue"))
        assertFalse(StoredGameDeletePlan.witnessesLastFile(emptyList(), "Game.cue"))
        assertFalse(StoredGameDeletePlan.witnessesLastFile(listOf("Game.cue", "x.srm"), "Game.cue"))
    }
}
