package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Catalog sizes rounded from a label ("117.8M") are hints; exact sizes stay exact. */
class ExpectedSizeTest {
    // Real case (Dance Dance Revolution - Disney Mix, chd_psx): ROMgi says 117.8M = 123522252,
    // archive.org serves 123557337 bytes.
    private val romgiRounded = 123_522_252L
    private val archiveReal = 123_557_337L

    @Test fun `a rounded catalog size accepts the real length within half a step`() {
        assertEquals(1_048_576L / 20 + 1, ExpectedSize.roundingTolerance(romgiRounded))
        assertTrue(ExpectedSize.matches(romgiRounded, archiveReal))
        assertFalse(ExpectedSize.matches(romgiRounded, romgiRounded + 60_000L))
    }

    @Test fun `an exact size that does not look rounded must match exactly`() {
        val exact = 142_873_468L // MiNERVA's exact byte count for the same game (zip)
        assertEquals(0L, ExpectedSize.roundingTolerance(exact))
        assertFalse(ExpectedSize.matches(exact, exact + 1L))
        assertTrue(ExpectedSize.matches(exact, exact))
    }

    @Test fun `unknown sizes never block`() {
        assertTrue(ExpectedSize.matches(0L, archiveReal))
        assertTrue(ExpectedSize.matches(romgiRounded, -1L))
    }

    @Test fun `a fresh 200 within the rounding uses the server length`() {
        val decision = HttpResumePolicy.decide(
            requestedOffset = 0L,
            localLength = 0L,
            expectedLength = romgiRounded,
            persisted = null,
            response = HttpResponseEvidence(200, null, archiveReal, "\"v1\"", null, null, "https://ia.invalid/game.chd"),
        )
        assertEquals(archiveReal, (decision as HttpResumeDecision.Replace).representation.totalLength)
    }

    @Test fun `a real size mismatch moves on to the next source instead of retrying`() {
        val decision = HttpResumePolicy.decide(
            requestedOffset = 0L,
            localLength = 0L,
            expectedLength = 142_873_468L,
            persisted = null,
            response = HttpResponseEvidence(200, null, archiveReal, null, null, null, "https://ia.invalid/game.chd"),
        )
        val failure = (decision as HttpResumeDecision.Reject).failure
        assertEquals(TransferFailure.SizeMismatch(142_873_468L, archiveReal), failure)
        assertEquals(RetryDisposition.NEXT_CANDIDATE, failure.retryDisposition)
    }

    @Test fun `a resume against a rounded size appends at the real total`() {
        val decision = HttpResumePolicy.decide(
            requestedOffset = 1_000_000L,
            localLength = 1_000_000L,
            expectedLength = romgiRounded,
            persisted = HttpRepresentationState(strongETag = "\"v1\"", totalLength = archiveReal),
            response = HttpResponseEvidence(
                206,
                "bytes 1000000-${archiveReal - 1}/$archiveReal",
                archiveReal - 1_000_000L,
                "\"v1\"",
                null,
                null,
                "https://ia.invalid/game.chd",
            ),
        )
        assertEquals(HttpResumeDecision.Append(archiveReal), decision)
    }
}

/** The torrent card follows received data while pieces verify, but never claims completion early. */
class TorrentProgressTest {
    private val size = 142_873_468L

    @Test fun `received data shows before the first piece verifies`() {
        assertEquals(6_000_000L, TorrentProgress.shown(verified = 0L, received = 6_000_000L, size = size))
    }

    @Test fun `received data never reaches the total until verified`() {
        assertEquals(size - 1L, TorrentProgress.shown(verified = 0L, received = size + 5_000_000L, size = size))
        assertEquals(size, TorrentProgress.shown(verified = size, received = size + 5_000_000L, size = size))
    }

    @Test fun `verified bytes win when they are ahead`() {
        assertEquals(50_000_000L, TorrentProgress.shown(verified = 50_000_000L, received = 10L, size = size))
    }
}
