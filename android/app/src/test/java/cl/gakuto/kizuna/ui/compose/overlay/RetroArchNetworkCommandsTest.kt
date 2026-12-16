package cl.gakuto.kizuna.ui.compose.overlay

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroArchNetworkCommandsTest {

    private class FakeUdpClient(
        private var statusToReturn: RetroArchNetworkCommands.RetroArchStatus? = null,
        private val queryDelayMs: Long = 0L,
        private val commandDelayMs: Long = 0L,
    ) : RetroArchUdpClient {
        val sentCommands = mutableListOf<String>()

        override suspend fun sendCommand(command: String): Boolean {
            if (commandDelayMs > 0L) delay(commandDelayMs)
            sentCommands += command
            return true
        }

        override suspend fun queryStatus(timeoutMs: Int): RetroArchNetworkCommands.RetroArchStatus? {
            if (queryDelayMs > 0L) delay(queryDelayMs)
            sentCommands += RetroArchNetworkCommands.GET_STATUS
            return statusToReturn
        }

        var replyToReturn: String? = null

        override suspend fun sendAndListen(command: String, timeoutMs: Int): UdpExchange {
            sentCommands += command
            return UdpExchange(sent = true, reply = replyToReturn)
        }
    }

    private val playing = RetroArchNetworkCommands.RetroArchStatus(RetroArchNetworkCommands.PlaybackState.PLAYING)

    @Test
    fun `applyShader sends SET_SHADER and treats silence as loaded`() = runBlocking {
        val client = FakeUdpClient(statusToReturn = playing)
        val result = OverlayCommandCoordinator(client).applyShader("/data/user/0/com.retroarch/shaders/shaders_slang/crt/crt-geom.slangp")
        assertEquals(LiveShaderResult.Loaded, result)
        assertEquals("SET_SHADER /data/user/0/com.retroarch/shaders/shaders_slang/crt/crt-geom.slangp", client.sentCommands.last())
    }

    @Test
    fun `applyShader with null path sends bare SET_SHADER`() = runBlocking {
        val client = FakeUdpClient(statusToReturn = playing)
        OverlayCommandCoordinator(client).applyShader(null)
        assertEquals("SET_SHADER", client.sentCommands.last())
    }

    @Test
    fun `applyShader reports RetroArch error reply`() = runBlocking {
        val client = FakeUdpClient(statusToReturn = playing).apply {
            replyToReturn = "SET_SHADER ERROR no shader preset at /x.slangp"
        }
        val result = OverlayCommandCoordinator(client).applyShader("/x.slangp")
        assertEquals(LiveShaderResult.Rejected("no shader preset at /x.slangp"), result)
    }

    @Test
    fun `applyShader does nothing when RetroArch is not listening`() = runBlocking {
        val client = FakeUdpClient(statusToReturn = null)
        assertEquals(LiveShaderResult.NotListening, OverlayCommandCoordinator(client).applyShader("/x.slangp"))
        assertFalse(client.sentCommands.any { it.startsWith("SET_SHADER") })
    }

    @Test
    fun `parseStatusResponse strips crc32 suffix from content`() {
        val parsed = RetroArchNetworkCommands.parseStatusResponse(
            "GET_STATUS PLAYING snes9x,Chrono Trigger (USA),crc32=ABCDEF12",
        )
        assertEquals(RetroArchNetworkCommands.PlaybackState.PLAYING, parsed.state)
        assertEquals("snes9x", parsed.core)
        assertEquals("Chrono Trigger (USA)", parsed.content)
        assertEquals("ABCDEF12", parsed.crc32)
    }

    @Test
    fun `parseStatusResponse preserves commas in title while stripping crc32`() {
        val parsed = RetroArchNetworkCommands.parseStatusResponse(
            "GET_STATUS PAUSED pcsx_rearmed,Final Fantasy VII, Disc 1,crc32=1a2b3c4d",
        )
        assertEquals(RetroArchNetworkCommands.PlaybackState.PAUSED, parsed.state)
        assertEquals("pcsx_rearmed", parsed.core)
        assertEquals("Final Fantasy VII, Disc 1", parsed.content)
        assertEquals("1A2B3C4D", parsed.crc32)
    }

    @Test
    fun `parseStatusResponse handles CONTENTLESS and missing crc32`() {
        val contentless = RetroArchNetworkCommands.parseStatusResponse("GET_STATUS CONTENTLESS")
        assertEquals(RetroArchNetworkCommands.PlaybackState.CONTENTLESS, contentless.state)
        assertNull(contentless.content)

        val noCrc = RetroArchNetworkCommands.parseStatusResponse("GET_STATUS PLAYING mgba,Metroid Fusion")
        assertEquals("Metroid Fusion", noCrc.content)
        assertNull(noCrc.crc32)
    }

    @Test
    fun `official slot command builders never emit legacy STATE_SLOT`() {
        assertEquals("SAVE_STATE_SLOT 2", RetroArchNetworkCommands.saveStateSlot(2))
        assertEquals("LOAD_STATE_SLOT 3", RetroArchNetworkCommands.loadStateSlot(3))
    }

    @Test
    fun `onMenuOpened queries GET_STATUS before PAUSE_TOGGLE and skips pause if already PAUSED`() = runBlocking {
        val playingClient = FakeUdpClient(
            statusToReturn = RetroArchNetworkCommands.RetroArchStatus(
                state = RetroArchNetworkCommands.PlaybackState.PLAYING,
                core = "snes9x",
                content = "Chrono Trigger",
            ),
        )
        val playingCoord = OverlayCommandCoordinator(playingClient)
        playingCoord.onMenuOpened(autoPause = true)
        assertEquals(listOf("GET_STATUS", "PAUSE_TOGGLE"), playingClient.sentCommands)
        assertTrue(playingCoord.pausedByOverlay)

        val alreadyPausedClient = FakeUdpClient(
            statusToReturn = RetroArchNetworkCommands.RetroArchStatus(
                state = RetroArchNetworkCommands.PlaybackState.PAUSED,
                core = "snes9x",
                content = "Chrono Trigger",
            ),
        )
        val pausedCoord = OverlayCommandCoordinator(alreadyPausedClient)
        pausedCoord.onMenuOpened(autoPause = true)
        assertEquals(listOf("GET_STATUS"), alreadyPausedClient.sentCommands)
        assertFalse(pausedCoord.pausedByOverlay)
    }

    @Test
    fun `rapid open and close serializes GET_STATUS and PAUSE_TOGGLE without leaving game paused`() = runBlocking {
        val client = FakeUdpClient(
            statusToReturn = RetroArchNetworkCommands.RetroArchStatus(
                state = RetroArchNetworkCommands.PlaybackState.PLAYING,
            ),
            queryDelayMs = 40L,
            commandDelayMs = 20L,
        )
        val coordinator = OverlayCommandCoordinator(client)

        val openJob = async { coordinator.onMenuOpened(autoPause = true) }
        delay(10L)
        val closeJob = async { coordinator.onMenuClosed() }

        openJob.await()
        closeJob.await()

        // Closing while GET_STATUS is still in-flight cancels the pending auto-pause
        // so RetroArch never receives a redundant double PAUSE_TOGGLE.
        assertEquals(listOf("GET_STATUS"), client.sentCommands)
        assertFalse(coordinator.pausedByOverlay)
    }

    @Test
    fun `quickLoadAndResume sends LOAD_STATE_SLOT strictly before PAUSE_TOGGLE`() = runBlocking {
        val client = FakeUdpClient(
            statusToReturn = RetroArchNetworkCommands.RetroArchStatus(
                state = RetroArchNetworkCommands.PlaybackState.PLAYING,
            ),
        )
        val coordinator = OverlayCommandCoordinator(client)
        coordinator.onMenuOpened(autoPause = true)
        assertTrue(coordinator.pausedByOverlay)

        val loaded = coordinator.quickLoadAndResume(slot = 2)
        assertTrue(loaded)
        assertEquals(
            listOf("GET_STATUS", "PAUSE_TOGGLE", "LOAD_STATE_SLOT 2", "PAUSE_TOGGLE"),
            client.sentCommands,
        )
        assertFalse(coordinator.pausedByOverlay)
    }
}
