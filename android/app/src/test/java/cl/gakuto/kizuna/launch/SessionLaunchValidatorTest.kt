package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLaunchValidatorTest {
    @Test
    fun acceptsOnlyLaunchesWithoutAction() {
        assertTrue(SessionLaunchValidator.isInternalAction(null))
        assertFalse(SessionLaunchValidator.isInternalAction("cl.gakuto.kizuna.action.PLAY"))
        assertFalse(SessionLaunchValidator.isInternalAction("android.intent.action.VIEW"))
        assertFalse(SessionLaunchValidator.isInternalAction("android.intent.action.MAIN"))
    }

    @Test
    fun acceptsWellFormedGameIds() {
        assertEquals("snes-super-metroid", SessionLaunchValidator.validatedGameId(" snes-super-metroid "))
        assertEquals("a.b_c-1", SessionLaunchValidator.validatedGameId("a.b_c-1"))
    }

    @Test
    fun treatsMissingIdsAsAbsent() {
        assertNull(SessionLaunchValidator.validatedGameId(null))
        assertNull(SessionLaunchValidator.validatedGameId("   "))
    }

    @Test
    fun rejectsIdsThatCouldBePathsOrUrls() {
        listOf("../etc/passwd", "a/b", "a b", "http://x", "x".repeat(121), "juego;rm").forEach { bad ->
            assertThrows(bad, IllegalArgumentException::class.java) { SessionLaunchValidator.validatedGameId(bad) }
        }
    }
}
