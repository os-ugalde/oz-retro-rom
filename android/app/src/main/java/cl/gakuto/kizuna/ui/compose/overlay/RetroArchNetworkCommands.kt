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
 * `SAVE_STATE_SLOT <n>`, `LOAD_STATE_SLOT <n>`, `SHADER_NEXT`, `SHADER_PREV`,
 * `FAST_FORWARD`, `MUTE`, `SCREENSHOT`, `QUIT`).
 */
object RetroArchNetworkCommands {
    const val DEFAULT_HOST = "127.0.0.1"
    const val DEFAULT_PORT = 55355

    const val GET_STATUS = "GET_STATUS"
    const val PAUSE_TOGGLE = "PAUSE_TOGGLE"
    const val SHADER_NEXT = "SHADER_NEXT"
    const val SHADER_PREV = "SHADER_PREV"
    const val FAST_FORWARD = "FAST_FORWARD"
    const val MUTE = "MUTE"
    const val SCREENSHOT = "SCREENSHOT"
    const val QUIT = "QUIT"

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
}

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

    suspend fun onMenuOpened(autoPause: Boolean): RetroArchNetworkCommands.RetroArchStatus? {
        menuIsOpen = true
        return mutex.withLock {
            if (!menuIsOpen) return@withLock null
            val status = udpClient.queryStatus()
            if (menuIsOpen && autoPause && !pausedByOverlay && status?.state != RetroArchNetworkCommands.PlaybackState.PAUSED) {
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
            if (!pausedByOverlay) return@withLock true
            val sent = udpClient.sendCommand(RetroArchNetworkCommands.PAUSE_TOGGLE)
            if (sent) {
                pausedByOverlay = false
            }
            sent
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
            }
        }
        loaded
    }

    suspend fun sendAction(command: String): Boolean = mutex.withLock {
        udpClient.sendCommand(command)
    }
}
