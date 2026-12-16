package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A cover from SteamGridDB must belong to the searched game; "verified" alone is not enough. */
class SteamGridCoverTrustTest {
    private val ddr = SteamGridDbClient.GameMatch(1, "Dance Dance Revolution", verified = true)
    private val megaManX = SteamGridDbClient.GameMatch(2, "Mega Man X", verified = true)

    @Test fun unrelatedVerifiedGameIsNotACover() =
        assertNull(SteamGridDbClient.pickTrustedSagaMatch("Dance Dance Revolution", listOf(megaManX)))

    @Test fun exactTitleWinsEvenAfterAnUnrelatedResult() =
        assertEquals(ddr, SteamGridDbClient.pickTrustedSagaMatch("Dance Dance Revolution", listOf(megaManX, ddr)))
}
