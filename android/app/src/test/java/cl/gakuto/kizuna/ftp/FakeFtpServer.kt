package cl.gakuto.kizuna.ftp

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * A tiny in-memory RFC 959 server for tests: passive mode, one client at a time. [sizeSupported]
 * and [lockedDirs] (where MKD is refused) let tests mimic servers like GoldHEN's.
 */
internal class FakeFtpServer(
    val sizeSupported: Boolean = true,
    val lockedDirs: Set<String> = emptySet(),
    initialDirs: Set<String> = setOf("/"),
) : AutoCloseable {
    val dirs: MutableSet<String> = ConcurrentHashMap.newKeySet<String>().apply { addAll(initialDirs + "/") }
    val files = ConcurrentHashMap<String, ByteArray>()
    private val control = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
    val port: Int get() = control.localPort
    @Volatile private var closed = false

    init {
        thread(isDaemon = true, name = "fake-ftp") {
            while (!closed) {
                val client = runCatching { control.accept() }.getOrNull() ?: break
                runCatching { serve(client) }
                runCatching { client.close() }
            }
        }
    }

    private fun serve(client: Socket) {
        val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
        val writer = OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8)
        fun reply(line: String) { writer.write("$line\r\n"); writer.flush() }
        var cwd = "/"
        var passive: ServerSocket? = null
        fun abs(name: String): String {
            val raw = if (name.startsWith("/")) name else if (cwd == "/") "/$name" else "$cwd/$name"
            return raw.trimEnd('/').ifBlank { "/" }
        }
        fun withData(block: (Socket) -> Unit) {
            val listener = passive ?: run { reply("425 Use PASV first"); return }
            reply("150 Opening data connection")
            listener.accept().use(block)
            listener.close()
            passive = null
            reply("226 Transfer complete")
        }
        reply("220 Fake FTP ready")
        while (true) {
            val line = reader.readLine() ?: return
            val cmd = line.substringBefore(' ').uppercase()
            val arg = line.substringAfter(' ', "")
            when (cmd) {
                "USER" -> reply("331 Password please")
                "PASS" -> reply("230 Logged in")
                "TYPE" -> reply("200 Type set")
                "PWD" -> reply("257 \"$cwd\" is the current directory")
                "CWD" -> {
                    val target = abs(arg)
                    if (target in dirs) { cwd = target; reply("250 OK") } else reply("550 No such directory")
                }
                "MKD" -> {
                    val target = abs(arg)
                    val parent = target.substringBeforeLast('/').ifBlank { "/" }
                    if (parent in lockedDirs || parent !in dirs) reply("550 Permission denied")
                    else { dirs += target; reply("257 \"$target\" created") }
                }
                "PASV" -> {
                    val listener = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
                    passive = listener
                    val p = listener.localPort
                    reply("227 Entering Passive Mode (127,0,0,1,${p shr 8},${p and 0xff})")
                }
                "STOR" -> {
                    val target = abs(arg)
                    withData { files[target] = it.getInputStream().readBytes() }
                }
                "SIZE" -> {
                    val bytes = files[abs(arg)]
                    when {
                        !sizeSupported -> reply("502 Command not implemented")
                        bytes == null -> reply("550 No such file")
                        else -> reply("213 ${bytes.size}")
                    }
                }
                "NLST" -> withData { data ->
                    val names = files.keys.filter { it.substringBeforeLast('/').ifBlank { "/" } == cwd }
                        .map { it.substringAfterLast('/') }
                    data.getOutputStream().write(names.joinToString("") { "$it\r\n" }.toByteArray())
                }
                "LIST" -> withData { data ->
                    val subDirs = dirs.filter { it != cwd && it.substringBeforeLast('/').ifBlank { "/" } == cwd }
                        .map { "drwxr-xr-x 1 root root 0 Jan 01 00:00 ${it.substringAfterLast('/')}" }
                    val plain = files.keys.filter { it.substringBeforeLast('/').ifBlank { "/" } == cwd }
                        .map { "-rw-r--r-- 1 root root ${files.getValue(it).size} Jan 01 00:00 ${it.substringAfterLast('/')}" }
                    data.getOutputStream().write((subDirs + plain).joinToString("") { "$it\r\n" }.toByteArray())
                }
                "DELE" -> if (files.remove(abs(arg)) != null) reply("250 Deleted") else reply("550 No such file")
                "QUIT" -> { reply("221 Bye"); return }
                else -> reply("502 Command not implemented")
            }
        }
    }

    override fun close() {
        closed = true
        runCatching { control.close() }
    }
}
