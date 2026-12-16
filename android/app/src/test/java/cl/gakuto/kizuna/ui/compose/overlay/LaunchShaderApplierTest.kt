package cl.gakuto.kizuna.ui.compose.overlay

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchShaderApplierTest {

    private class FakeClient(private val statuses: List<RetroArchNetworkCommands.RetroArchStatus?>) : RetroArchUdpClient {
        val sent = mutableListOf<String>()
        private var i = 0
        override suspend fun sendCommand(command: String): Boolean { sent += command; return true }
        override suspend fun queryStatus(timeoutMs: Int) = statuses.getOrNull(i++) ?: statuses.lastOrNull()
    }

    private val playing = RetroArchNetworkCommands.RetroArchStatus(RetroArchNetworkCommands.PlaybackState.PLAYING)
    private val contentless = RetroArchNetworkCommands.RetroArchStatus(RetroArchNetworkCommands.PlaybackState.CONTENTLESS)

    @Test
    fun waitsUntilGameRunsThenSendsSetShader() = runBlocking {
        val client = FakeClient(listOf(null, contentless, playing))
        val result = LaunchShaderApplier.applyWhenReady(client, "/data/x/shaders/crt.slangp", attempts = 5, sleep = {})
        assertEquals(ShaderApplyResult.SENT, result)
        assertEquals(listOf("SET_SHADER /data/x/shaders/crt.slangp"), client.sent)
    }

    @Test
    fun reportsNotListeningWhenRetroArchNeverAnswers() = runBlocking {
        val client = FakeClient(listOf(null))
        val result = LaunchShaderApplier.applyWhenReady(client, "/x.slangp", attempts = 3, sleep = {})
        assertEquals(ShaderApplyResult.NOT_LISTENING, result)
        assertEquals(emptyList<String>(), client.sent)
    }

    @Test
    fun presetsWithoutShaderFileSendNothing() = runBlocking {
        val client = FakeClient(listOf(playing))
        assertEquals(ShaderApplyResult.NOTHING_TO_SEND, LaunchShaderApplier.applyWhenReady(client, null, sleep = {}))
        assertEquals(emptyList<String>(), client.sent)
    }
}
