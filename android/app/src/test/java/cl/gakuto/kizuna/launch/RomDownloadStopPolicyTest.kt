package cl.gakuto.kizuna.launch

import android.app.job.JobParameters
import cl.gakuto.kizuna.data.AuthorizedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomDownloadStopPolicyTest {

    @Test
    fun `user and app cancellations do not auto retry`() {
        assertFalse(romDownloadShouldRetry(JobParameters.STOP_REASON_CANCELLED_BY_APP))
        assertFalse(romDownloadShouldRetry(JobParameters.STOP_REASON_USER))
    }

    @Test
    fun `system interruptions auto retry with readable Spanish labels`() {
        assertTrue(romDownloadShouldRetry(JobParameters.STOP_REASON_TIMEOUT))
        assertTrue(romDownloadShouldRetry(JobParameters.STOP_REASON_BACKGROUND_RESTRICTION))
        assertTrue(romDownloadShouldRetry(JobParameters.STOP_REASON_SYSTEM_PROCESSING))
        val msg = romDownloadStoppedMessage(JobParameters.STOP_REASON_TIMEOUT, willRetry = true)
        assertTrue(msg.contains("límite de tiempo", ignoreCase = true))
        assertTrue(msg.contains("reintentando", ignoreCase = true))
    }

    @Test
    fun `task snapshot encode decode preserves stopReason and label`() {
        val source = AuthorizedSource(value = "https://example.org/game.chd", expectedFileName = "game.chd", expectedSize = 1024L)
        val snap = RomDownloadTaskSnapshot(
            taskId = "t-1",
            gameId = "ps1-game",
            source = source,
            downloadSet = null,
            biosSources = emptyList(),
            resolvedRegion = "USA",
            externalLauncher = false,
            stagingId = "staging-1",
            status = RomDownloadStatus.QUEUED,
            stage = "Detenido",
            downloaded = 512L,
            total = 1024L,
            bytesPerSecond = 0L,
            peers = 0,
            fileName = "game.chd",
            error = null,
            storedUri = null,
            storedDisplayName = null,
            startedAt = 1L,
            updatedAt = 2L,
            stopReason = JobParameters.STOP_REASON_TIMEOUT,
            stopReasonLabel = "límite de tiempo de Android",
        )
        val decoded = RomDownloadTaskStore.decodeForTest(RomDownloadTaskStore.encodeForTest(snap))
        assertEquals(JobParameters.STOP_REASON_TIMEOUT, decoded?.stopReason)
        assertEquals("límite de tiempo de Android", decoded?.stopReasonLabel)
    }
}
