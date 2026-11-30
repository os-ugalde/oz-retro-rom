package cl.gakuto.kizuna.hub

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Verifies X-Oz-Token on Hub API requests and Coil cover requests without leaking to external hosts. */
class HubPairingTokenTest {
    private val expected = "ABCD-EFGH-JKMN"
    private val seenTokens = mutableListOf<String?>()
    private val running = AtomicBoolean(true)
    private lateinit var server: ServerSocket

    @Before
    fun start() {
        server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (running.get()) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                sock.use { s ->
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1))
                    val requestLine = reader.readLine() ?: return@use
                    var token: String? = null
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.substringBefore(':').trim().equals(GameVaultHubClient.PAIRING_HEADER, ignoreCase = true)) {
                            token = line.substringAfter(':').trim()
                        }
                    }
                    synchronized(seenTokens) { seenTokens += token }
                    val ok = token == expected
                    val isCover = requestLine.contains("/api/v1/covers/")
                    val body = when {
                        ok && isCover -> "RIFFWEBP".toByteArray()
                        ok -> "[]".toByteArray()
                        else -> """{"code":"pairing_required"}""".toByteArray()
                    }
                    val contentType = if (ok && isCover) "image/webp" else "application/json"
                    val status = if (ok) "200 OK" else "401 Unauthorized"
                    val head = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\n" +
                        "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    s.getOutputStream().apply {
                        write(head.toByteArray(StandardCharsets.ISO_8859_1))
                        write(body)
                        flush()
                    }
                }
            }
        }
        GameVaultHubClient.pairingToken = ""
        GameVaultHubClient.configuredHubBaseUrl = ""
    }

    @After
    fun stop() {
        GameVaultHubClient.pairingToken = ""
        GameVaultHubClient.configuredHubBaseUrl = ""
        running.set(false)
        server.close()
    }

    private val baseUrl get() = "http://127.0.0.1:${server.localPort}"

    @Test
    fun `missing code gives a clear pairing message`() {
        try {
            runBlocking { GameVaultHubClient.fetchLibrary(baseUrl) }
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty(), e.message.orEmpty().contains("código de emparejamiento"))
        }
        assertEquals(listOf<String?>(null), seenTokens)
    }

    @Test
    fun `saved code is sent as X-Oz-Token and accepted`() {
        GameVaultHubClient.pairingToken = expected
        val items = runBlocking { GameVaultHubClient.fetchLibrary(baseUrl) }
        assertTrue(items.isEmpty())
        assertEquals(listOf<String?>(expected), seenTokens)
    }

    @Test
    fun `wrong code says it does not match`() {
        GameVaultHubClient.pairingToken = "ZZZZ-ZZZZ-ZZZZ"
        try {
            runBlocking { GameVaultHubClient.fetchLibrary(baseUrl) }
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty(), e.message.orEmpty().contains("no coincide"))
        }
    }

    @Test
    fun `coil client attaches X-Oz-Token to Hub cover requests and never to external hosts`() {
        GameVaultHubClient.pairingToken = expected
        GameVaultHubClient.configuredHubBaseUrl = baseUrl

        val coverReq = Request.Builder().url("$baseUrl/api/v1/covers/demo.webp").build()
        GameVaultHubClient.coilImageHttpClient.newCall(coverReq).execute().use { resp ->
            assertEquals(200, resp.code)
        }
        assertEquals(listOf<String?>(expected), seenTokens)

        // External image CDNs must never receive the Hub pairing token.
        assertFalse(GameVaultHubClient.shouldAttachHubToken("https://thumbnails.libretro.com/Nintendo/box.png".toHttpUrl()))
        assertFalse(GameVaultHubClient.shouldAttachHubToken("https://cdn2.steamgriddb.com/hero/123.png".toHttpUrl()))
        // LAN Hub covers still receive it even via RFC-1918 IP.
        assertTrue(GameVaultHubClient.shouldAttachHubToken("http://192.168.100.173:17894/api/v1/covers/demo.webp".toHttpUrl()))
    }
}
