package cl.gakuto.kizuna.ui.compose.overlay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Official RetroArch UDP network command helpers and clean `GET_STATUS` parser.
 * Uses only verified RetroArch UDP commands (`GET_STATUS`, `PAUSE_TOGGLE`,
 * `SAVE_STATE_SLOT <n>`, `LOAD_STATE_SLOT <n>`, `SET_SHADER [path]`,
 * `FAST_FORWARD`, `MUTE`, `SCREENSHOT`, `QUIT`).
 */
object RetroArchNetworkCommands {
    const val DEFAULT_HOST = "127.0.0.1"
    const val DEFAULT_PORT = 55355

    const val GET_STATUS = "GET_STATUS"
    const val PAUSE_TOGGLE = "PAUSE_TOGGLE"
    const val FAST_FORWARD = "FAST_FORWARD"
    const val MUTE = "MUTE"
    const val SCREENSHOT = "SCREENSHOT"
    const val QUIT = "QUIT"

    /**
     * `SET_SHADER <path>`: loads a shader preset by absolute path (official RetroArch network
     * control interface). Needs a driver that supports the preset type (Vulkan/glcore for .slangp).
     */
    fun setShader(absolutePath: String): String {
        val trimmed = absolutePath.trim()
        return if (trimmed.any { it.isWhitespace() } && !(trimmed.startsWith('"') && trimmed.endsWith('"'))) {
            "SET_SHADER \"$trimmed\""
        } else {
            "SET_SHADER $trimmed"
        }
    }

    /** Bare `SET_SHADER` turns shaders off (verified on the nightly, 2026-12-04). */
    const val CLEAR_SHADER = "SET_SHADER"

    /** RetroArch only answers SET_SHADER when it fails: `SET_SHADER ERROR <reason>`. */
    fun shaderErrorFrom(reply: String?): String? {
        val text = reply?.trim().orEmpty()
        if (!text.startsWith("SET_SHADER", ignoreCase = true)) return null
        val idx = text.indexOf("ERROR", ignoreCase = true)
        return if (idx < 0) null else text.substring(idx + "ERROR".length).trim().ifBlank { "error" }
    }

    /**
     * Builds the RetroArch UDP command for saving to [slot].
     * Note: `SAVE_STATE_SLOT <n>` / `LOAD_STATE_SLOT <n>` require RetroArch >= 1.15;
     * for slot 0 on older builds, RetroArch also accepts `SAVE_STATE` / `LOAD_STATE`.
     */
    fun saveStateSlot(slot: Int): String {
        val safeSlot = slot.coerceAtLeast(0)
        return if (safeSlot == 0) "SAVE_STATE" else "SAVE_STATE_SLOT $safeSlot"
    }

    fun loadStateSlot(slot: Int): String {
        val safeSlot = slot.coerceAtLeast(0)
        return if (safeSlot == 0) "LOAD_STATE" else "LOAD_STATE_SLOT $safeSlot"
    }

    private val crcSuffixRegex = Regex(""",?\s*crc32=([0-9A-Fa-f]{1,16})\s*$""", RegexOption.IGNORE_CASE)

    enum class PlaybackState {
        PLAYING,
        PAUSED,
        CONTENTLESS,
        UNKNOWN,
    }

    data class RetroArchStatus(
        val state: PlaybackState,
        val core: String? = null,
        val content: String? = null,
        val crc32: String? = null,
        val raw: String = "",
    )

    /**
     * Parses a RetroArch `GET_STATUS` UDP reply such as:
     * `GET_STATUS PLAYING snes9x,Chrono Trigger (USA),crc32=ABCDEF12`
     * stripping the `,crc32=XXXXXXXX` suffix so it never sticks to [RetroArchStatus.content].
     */
    fun parseStatusResponse(raw: String): RetroArchStatus {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("GET_STATUS", ignoreCase = true)) {
            return RetroArchStatus(state = PlaybackState.UNKNOWN, raw = trimmed)
        }
        val afterPrefix = trimmed.substring("GET_STATUS".length).trimStart()
        if (afterPrefix.isEmpty()) {
            return RetroArchStatus(state = PlaybackState.UNKNOWN, raw = trimmed)
        }

        val firstSpace = afterPrefix.indexOf(' ')
        val stateToken = (if (firstSpace >= 0) afterPrefix.substring(0, firstSpace) else afterPrefix)
            .uppercase()
        val state = when (stateToken) {
            "PLAYING" -> PlaybackState.PLAYING
            "PAUSED" -> PlaybackState.PAUSED
            "CONTENTLESS" -> PlaybackState.CONTENTLESS
            else -> PlaybackState.UNKNOWN
        }

        if (firstSpace < 0) {
            return RetroArchStatus(state = state, raw = trimmed)
        }

        val payload = afterPrefix.substring(firstSpace + 1).trim()
        if (payload.isEmpty()) {
            return RetroArchStatus(state = state, raw = trimmed)
        }

        val firstComma = payload.indexOf(',')
        if (firstComma < 0) {
            return RetroArchStatus(
                state = state,
                core = payload.ifBlank { null },
                raw = trimmed,
            )
        }

        val core = payload.substring(0, firstComma).trim().ifBlank { null }
        val rawContentAndCrc = payload.substring(firstComma + 1).trim()
        val crcMatch = crcSuffixRegex.find(rawContentAndCrc)
        val crc32 = crcMatch?.groupValues?.getOrNull(1)?.uppercase()
        val cleanContent = if (crcMatch != null) {
            rawContentAndCrc.removeRange(crcMatch.range).trim().trimEnd(',')
        } else {
            rawContentAndCrc
        }.ifBlank { null }

        return RetroArchStatus(
            state = state,
            core = core,
            content = cleanContent,
            crc32 = crc32,
            raw = trimmed,
        )
    }
}

interface RetroArchUdpClient {
    suspend fun sendCommand(command: String): Boolean
    suspend fun queryStatus(timeoutMs: Int = 250): RetroArchNetworkCommands.RetroArchStatus?

    /** Sends [command] and waits up to [timeoutMs] for a reply. Null = sent, no reply (or send failed: see [sent]). */
    suspend fun sendAndListen(command: String, timeoutMs: Int = 700): UdpExchange =
        UdpExchange(sent = sendCommand(command), reply = null)
}

data class UdpExchange(val sent: Boolean, val reply: String?)

class DefaultRetroArchUdpClient(
    private val host: String = RetroArchNetworkCommands.DEFAULT_HOST,
    private val port: Int = RetroArchNetworkCommands.DEFAULT_PORT,
) : RetroArchUdpClient {

    override suspend fun sendCommand(command: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            DatagramSocket().use { socket ->
                val payload = "$command\n".toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(payload, payload.size, InetAddress.getByName(host), port)
                socket.send(packet)
            }
            true
        }.getOrDefault(false)
    }

    override suspend fun sendAndListen(command: String, timeoutMs: Int): UdpExchange = withContext(Dispatchers.IO) {
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs.coerceAtLeast(50)
                val payload = "$command\n".toByteArray(Charsets.UTF_8)
                socket.send(DatagramPacket(payload, payload.size, InetAddress.getByName(host), port))
                val reply = runCatching {
                    val buffer = ByteArray(1024)
                    val response = DatagramPacket(buffer, buffer.size)
                    socket.receive(response)
                    String(response.data, 0, response.length, Charsets.UTF_8)
                }.getOrNull()
                UdpExchange(sent = true, reply = reply)
            }
        }.getOrDefault(UdpExchange(sent = false, reply = null))
    }

    override suspend fun queryStatus(timeoutMs: Int): RetroArchNetworkCommands.RetroArchStatus? =
        withContext(Dispatchers.IO) {
            runCatching {
                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs.coerceAtLeast(50)
                    val payload = "${RetroArchNetworkCommands.GET_STATUS}\n".toByteArray(Charsets.UTF_8)
                    val address = InetAddress.getByName(host)
                    socket.send(DatagramPacket(payload, payload.size, address, port))

                    val buffer = ByteArray(1024)
                    val response = DatagramPacket(buffer, buffer.size)
                    socket.receive(response)
                    val raw = String(response.data, 0, response.length, Charsets.UTF_8)
                    RetroArchNetworkCommands.parseStatusResponse(raw)
                }
            }.getOrNull()
        }
}

/**
 * Serializes RetroArch UDP overlay operations with a [Mutex] so rapid open/close
 * (< 450 ms) or quick-load sequences never race `LOAD_STATE_SLOT` against `PAUSE_TOGGLE`
 * or leave the emulator paused while the menu is closed.
 */
class OverlayCommandCoordinator(
    private val udpClient: RetroArchUdpClient,
) {
    private val mutex = Mutex()

    @Volatile
    var pausedByOverlay: Boolean = false
        private set

    @Volatile
    private var menuIsOpen: Boolean = false

    @Volatile
    private var wasPausedBeforeOpen: Boolean = false

    suspend fun onMenuOpened(autoPause: Boolean): RetroArchNetworkCommands.RetroArchStatus? {
        menuIsOpen = true
        return mutex.withLock {
            if (!menuIsOpen) return@withLock null
            val status = udpClient.queryStatus(timeoutMs = 250)
            wasPausedBeforeOpen = status?.state == RetroArchNetworkCommands.PlaybackState.PAUSED
            if (menuIsOpen && autoPause && !pausedByOverlay && status?.state == RetroArchNetworkCommands.PlaybackState.PLAYING) {
                if (udpClient.sendCommand(RetroArchNetworkCommands.PAUSE_TOGGLE)) {
                    pausedByOverlay = true
                }
            }
            status
        }
    }

    suspend fun onMenuClosed(): Boolean {
        menuIsOpen = false
        return mutex.withLock {
            val statusBefore = udpClient.queryStatus(timeoutMs = 250)
            val shouldResume = pausedByOverlay ||
                (statusBefore?.state == RetroArchNetworkCommands.PlaybackState.PAUSED && !wasPausedBeforeOpen)
            if (!shouldResume) {
                wasPausedBeforeOpen = false
                return@withLock true
            }
            if (statusBefore?.state == RetroArchNetworkCommands.PlaybackState.PLAYING) {
                pausedByOverlay = false
                wasPausedBeforeOpen = false
                return@withLock true
            }
            val sent = udpClient.sendCommand(RetroArchNetworkCommands.PAUSE_TOGGLE)
            if (!sent) return@withLock false
            val statusAfter = udpClient.queryStatus(timeoutMs = 300)
            if (statusAfter?.state == RetroArchNetworkCommands.PlaybackState.PAUSED) {
                // Retry once in case the first PAUSE_TOGGLE was dropped while RetroArch regained focus.
                udpClient.sendCommand(RetroArchNetworkCommands.PAUSE_TOGGLE)
                val statusRetry = udpClient.queryStatus(timeoutMs = 300)
                val resumed = statusRetry?.state != RetroArchNetworkCommands.PlaybackState.PAUSED
                if (resumed) {
                    pausedByOverlay = false
                    wasPausedBeforeOpen = false
                }
                return@withLock resumed
            }
            pausedByOverlay = false
            wasPausedBeforeOpen = false
            true
        }
    }

    suspend fun quickSave(slot: Int): Boolean = mutex.withLock {
        udpClient.sendCommand(RetroArchNetworkCommands.saveStateSlot(slot))
    }

    suspend fun quickLoadAndResume(slot: Int): Boolean = mutex.withLock {
        val loaded = udpClient.sendCommand(RetroArchNetworkCommands.loadStateSlot(slot))
        if (pausedByOverlay) {
            if (udpClient.sendCommand(RetroArchNetworkCommands.PAUSE_TOGGLE)) {
                pausedByOverlay = false
                wasPausedBeforeOpen = false
            }
        }
        loaded
    }

    suspend fun sendAction(command: String): Boolean = mutex.withLock {
        udpClient.sendCommand(command)
    }

    /**
     * Switches the shader live. [path] null turns shaders off.
     * RetroArch only sends a reply on error (`SET_SHADER ERROR ...`), so silence after a
     * successful send is reported honestly as [LiveShaderResult.SentUnconfirmed] instead of
     * claiming it was definitely compiled and loaded.
     */
    suspend fun applyShader(path: String?): LiveShaderResult = mutex.withLock {
        val status = udpClient.queryStatus(timeoutMs = 400)
        val running = status?.state == RetroArchNetworkCommands.PlaybackState.PLAYING ||
            status?.state == RetroArchNetworkCommands.PlaybackState.PAUSED
        if (!running) return@withLock LiveShaderResult.NotListening
        val command = path?.let { RetroArchNetworkCommands.setShader(it) } ?: RetroArchNetworkCommands.CLEAR_SHADER
        val exchange = udpClient.sendAndListen(command, timeoutMs = 1_800)
        if (!exchange.sent) return@withLock LiveShaderResult.SendFailed
        RetroArchNetworkCommands.shaderErrorFrom(exchange.reply)?.let { return@withLock LiveShaderResult.Rejected(it) }
        if (exchange.reply != null) LiveShaderResult.Loaded else LiveShaderResult.SentUnconfirmed
    }
}

sealed interface LiveShaderResult {
    data object Loaded : LiveShaderResult
    data object SentUnconfirmed : LiveShaderResult
    data class Rejected(val reason: String) : LiveShaderResult
    data object NotListening : LiveShaderResult
    data object SendFailed : LiveShaderResult
}

/** What OZ can honestly say about the launch shader. "Sent" is not "applied": RetroArch does not ack SET_SHADER. */
enum class ShaderApplyResult {
    /** RetroArch answered GET_STATUS with a running game and SET_SHADER was sent. */
    SENT,
    /** RetroArch never answered GET_STATUS: network commands are off or RetroArch is not running. */
    NOT_LISTENING,
    /** RetroArch answered but the UDP send failed. */
    SEND_FAILED,
    /** The chosen preset has no shader file (Pixel nítido / Bilinear): nothing to send. */
    NOTHING_TO_SEND,
}

/**
 * Applies the launch shader once RetroArch is really running a game: polls `GET_STATUS`
 * (RetroArch needs a few seconds to boot the core) and only then sends `SET_SHADER`.
 */
object LaunchShaderApplier {
    suspend fun applyWhenReady(
        client: RetroArchUdpClient,
        shaderPath: String?,
        attempts: Int = 30,
        delayMs: Long = 1_000L,
        sleep: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
    ): ShaderApplyResult {
        if (shaderPath.isNullOrBlank()) return ShaderApplyResult.NOTHING_TO_SEND
        repeat(attempts.coerceAtLeast(1)) { index ->
            val status = client.queryStatus(timeoutMs = 400)
            val running = status?.state == RetroArchNetworkCommands.PlaybackState.PLAYING ||
                status?.state == RetroArchNetworkCommands.PlaybackState.PAUSED
            if (running) {
                return if (client.sendCommand(RetroArchNetworkCommands.setShader(shaderPath))) {
                    ShaderApplyResult.SENT
                } else {
                    ShaderApplyResult.SEND_FAILED
                }
            }
            if (index < attempts - 1) sleep(delayMs)
        }
        return ShaderApplyResult.NOT_LISTENING
    }

    fun userMessage(result: ShaderApplyResult): String = when (result) {
        ShaderApplyResult.SENT -> "Shader enviado a RetroArch"
        ShaderApplyResult.NOT_LISTENING ->
            "RetroArch no responde a OZ. La versión estable 1.22.2 no trae comandos; instala la nightly (OZ › Ajustes › Emuladores › Preparar RetroArch)"
        ShaderApplyResult.SEND_FAILED -> "No se pudo enviar el shader a RetroArch"
        ShaderApplyResult.NOTHING_TO_SEND -> ""
    }
}
