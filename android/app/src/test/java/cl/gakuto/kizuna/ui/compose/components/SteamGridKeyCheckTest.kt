package cl.gakuto.kizuna.ui.compose.components

import cl.gakuto.kizuna.launch.SteamGridDbClient
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SteamGridKeyCheckTest {
    @Test
    fun resultsMeanTheKeyWorks() {
        val r = SteamGridKeyCheck.interpret(Result.success(listOf(SteamGridDbClient.GameMatch(1, "Chrono Trigger", true))))
        assertEquals(KeyTestResult.Ok, r)
    }

    @Test
    fun rejectedKeyIsInvalid() {
        val r = SteamGridKeyCheck.interpret(Result.failure(IOException("API Key de SteamGridDB inválida.")))
        assertTrue(r is KeyTestResult.Invalid)
    }

    @Test
    fun networkProblemsAreUnverifiedNotOk() {
        assertTrue(SteamGridKeyCheck.interpret(Result.failure(IOException("timeout"))) is KeyTestResult.Unverified)
        assertTrue(SteamGridKeyCheck.interpret(Result.success(emptyList())) is KeyTestResult.Unverified)
    }
}
