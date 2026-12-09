package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlowSourcePolicyTest {

    @Test
    fun `does not switch before observation window unless user asked`() {
        assertFalse(
            SlowSourcePolicy.shouldTryAlternative(
                elapsedMs = SlowSourcePolicy.OBSERVE_MS - 1L,
                remainingBytes = 500L * 1024L * 1024L,
                bytesPerSecond = 20_000L,
                hasAlternative = true,
                alreadyTried = false,
                userAsked = false,
            ),
        )
        assertTrue(
            SlowSourcePolicy.shouldTryAlternative(
                elapsedMs = 1_000L,
                remainingBytes = 500L * 1024L * 1024L,
                bytesPerSecond = 20_000L,
                hasAlternative = true,
                alreadyTried = false,
                userAsked = true,
            ),
        )
    }

    @Test
    fun `switches when remaining time exceeds 8 minutes and alternative exists`() {
        assertTrue(
            SlowSourcePolicy.shouldTryAlternative(
                elapsedMs = SlowSourcePolicy.OBSERVE_MS,
                remainingBytes = 60L * 1024L * 1024L,
                bytesPerSecond = 100_000L, // ~629s > 480s
                hasAlternative = true,
                alreadyTried = false,
            ),
        )
        assertFalse(
            SlowSourcePolicy.shouldTryAlternative(
                elapsedMs = SlowSourcePolicy.OBSERVE_MS,
                remainingBytes = 60L * 1024L * 1024L,
                bytesPerSecond = 500_000L, // ~125s <= 480s
                hasAlternative = true,
                alreadyTried = false,
            ),
        )
        assertFalse(
            SlowSourcePolicy.shouldTryAlternative(
                elapsedMs = SlowSourcePolicy.OBSERVE_MS,
                remainingBytes = 60L * 1024L * 1024L,
                bytesPerSecond = 100_000L,
                hasAlternative = true,
                alreadyTried = true,
            ),
        )
    }

    @Test
    fun `trial wins only when receiving bytes at least twice as fast`() {
        assertTrue(SlowSourcePolicy.trialWins(100_000L, 200_000L, 1_024L))
        assertFalse(SlowSourcePolicy.trialWins(100_000L, 199_999L, 1_024L))
        assertFalse(SlowSourcePolicy.trialWins(100_000L, 500_000L, 0L))
    }

    @Test
    fun `remainingLabel formats seconds, minutes and hours`() {
        assertNull(SlowSourcePolicy.remainingLabel(1000L, 0L))
        assertEquals("faltan ~40 s", SlowSourcePolicy.remainingLabel(40_000L, 1_000L))
        assertEquals("faltan ~10 min", SlowSourcePolicy.remainingLabel(600_000L, 1_000L))
        assertEquals("faltan ~1 h 1 min", SlowSourcePolicy.remainingLabel(3_660_000L, 1_000L))
    }
}
