package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.data.AuthorizedSource
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class SegmentedMultiServerDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun probeCombinesOnlyServersWithExactSameSizeAndRanges() = runBlocking {
        val payloadA = ByteArray(256 * 1024) { (it % 251).toByte() }
        val payloadB = ByteArray(256 * 1024) { (it % 251).toByte() }
        val payloadDifferent = ByteArray(200 * 1024) { 1 }

        val s1 = startRangeHttpServer(payloadA)
        val s2 = startRangeHttpServer(payloadB)
        val sDiff = startRangeHttpServer(payloadDifferent)
        try {
            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64 * 1024L,
                minSegmentedBytes = 128 * 1024L,
            )
            val candidates = listOf(
                DownloadSourceCandidate.from(AuthorizedSource(s1.url, expectedFileName = "rom.bin")),
                DownloadSourceCandidate.from(AuthorizedSource(sDiff.url, expectedFileName = "rom.bin")),
                DownloadSourceCandidate.from(AuthorizedSource(s2.url, expectedFileName = "rom.bin")),
            )

            val plan = downloader.probeCandidates(candidates)
            assertEquals(SegmentedMultiServerDownloader.TransferMode.MULTI_SERVER, plan.mode)
            assertEquals(payloadA.size.toLong(), plan.totalBytes)
            assertEquals(2, plan.servers.size)
            assertFalse(plan.servers.any { it.effectiveUrl == sDiff.url })
        } finally {
            s1.close()
            s2.close()
            sDiff.close()
        }
    }

    @Test
    fun probeDegradesToSingleServerOrSimpleFallbackAppropriately() = runBlocking {
        val payload = ByteArray(256 * 1024) { (it % 199).toByte() }
        val noRange = startRangeHttpServer(payload, advertiseRanges = false)
        val smallThresholdDownloader = SegmentedMultiServerDownloader(
            chunkSizeBytes = 64 * 1024L,
            minSegmentedBytes = 512 * 1024L, // larger than payload
        )
        val rangeServer = startRangeHttpServer(payload, advertiseRanges = true)
        try {
            val noRangePlan = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64 * 1024L,
                minSegmentedBytes = 128 * 1024L,
            ).probeCandidates(listOf(DownloadSourceCandidate.from(AuthorizedSource(noRange.url))))
            assertEquals(SegmentedMultiServerDownloader.TransferMode.FALLBACK_SIMPLE, noRangePlan.mode)

            val belowThresholdPlan = smallThresholdDownloader.probeCandidates(
                listOf(DownloadSourceCandidate.from(AuthorizedSource(rangeServer.url))),
            )
            assertEquals(SegmentedMultiServerDownloader.TransferMode.FALLBACK_SIMPLE, belowThresholdPlan.mode)
        } finally {
            noRange.close()
            rangeServer.close()
        }
    }

    @Test
    fun segmentedMultiServerDownloadWithWorkStealingProducesExactFile() = runBlocking {
        val payload = ByteArray(512 * 1024) { ((it * 31) % 256).toByte() }
        val fastServer = startRangeHttpServer(payload, chunkDelayMs = 0L)
        val slowServer = startRangeHttpServer(payload, chunkDelayMs = 120L)
        try {
            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64 * 1024L,
                minSegmentedBytes = 128 * 1024L,
                maxTotalWorkers = 4,
                workersPerServer = 2,
            )
            val candidates = listOf(
                DownloadSourceCandidate.from(AuthorizedSource(fastServer.url, expectedFileName = "game.bin")),
                DownloadSourceCandidate.from(AuthorizedSource(slowServer.url, expectedFileName = "game.bin")),
            )
            val plan = downloader.probeCandidates(candidates)
            assertEquals(SegmentedMultiServerDownloader.TransferMode.MULTI_SERVER, plan.mode)

            val target = File(tempFolder.root, "game.bin")
            val result = downloader.downloadSegmented(plan, target) {}
            assertTrue(result.isFile)
            assertArrayEquals(payload, result.readBytes())
            assertFalse(File(tempFolder.root, "game.bin.part").exists())
            assertFalse(File(tempFolder.root, "game.bin.part.meta").exists())
        } finally {
            fastServer.close()
            slowServer.close()
        }
    }

    @Test
    fun resumesFromPartAndMetaOnlyRequestingMissingChunks() = runBlocking {
        val chunkSize = 64 * 1024L
        val payload = ByteArray(256 * 1024) { ((it * 17) % 256).toByte() } // 4 chunks
        val server = startRangeHttpServer(payload)
        try {
            val target = File(tempFolder.root, "resume.bin")
            val partFile = File(tempFolder.root, "resume.bin.part")
            val metaFile = File(tempFolder.root, "resume.bin.part.meta")

            // Pre-populate chunks 0 and 2 in .part and .meta
            partFile.writeBytes(ByteArray(payload.size))
            java.io.RandomAccessFile(partFile, "rw").use { raf ->
                raf.seek(0L)
                raf.write(payload, 0, chunkSize.toInt())
                raf.seek(2 * chunkSize)
                raf.write(payload, (2 * chunkSize).toInt(), chunkSize.toInt())
            }
            metaFile.writeText(
                JSONObject().apply {
                    put("totalBytes", payload.size.toLong())
                    put("chunkSize", chunkSize)
                    put("completedChunks", JSONArray(listOf(0, 2)))
                }.toString(),
            )

            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = chunkSize,
                minSegmentedBytes = 128 * 1024L,
            )
            val plan = downloader.probeCandidates(
                listOf(DownloadSourceCandidate.from(AuthorizedSource(server.url, expectedFileName = "resume.bin"))),
            )
            server.getCount.set(0)
            downloader.downloadSegmented(plan, target) {}

            assertArrayEquals(payload, target.readBytes())
            // Only the 2 missing chunks (1 and 3) should have been fetched via GET
            assertEquals(2, server.getCount.get())
        } finally {
            server.close()
        }
    }

    @Test
    fun pausesServerOn429AndReassignsChunksToHealthyServer() = runBlocking {
        val payload = ByteArray(256 * 1024) { ((it * 13) % 256).toByte() }
        val flaky429 = startRangeHttpServer(payload, failGetWithStatus = 429)
        val healthy = startRangeHttpServer(payload)
        try {
            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64 * 1024L,
                minSegmentedBytes = 128 * 1024L,
                maxTotalWorkers = 4,
                workersPerServer = 2,
            )
            val candidates = listOf(
                DownloadSourceCandidate.from(AuthorizedSource(flaky429.url, expectedFileName = "resilient.bin")),
                DownloadSourceCandidate.from(AuthorizedSource(healthy.url, expectedFileName = "resilient.bin")),
            )
            val plan = downloader.probeCandidates(candidates)
            assertEquals(SegmentedMultiServerDownloader.TransferMode.MULTI_SERVER, plan.mode)

            val target = File(tempFolder.root, "resilient.bin")
            downloader.downloadSegmented(plan, target) {}
            assertArrayEquals(payload, target.readBytes())
        } finally {
            flaky429.close()
            healthy.close()
        }
    }

    @Test
    fun combinesHttpAndFtpServersWithExactSameSize() = runBlocking {
        val payload = ByteArray(256 * 1024) { ((it * 7) % 256).toByte() }
        val httpServer = startRangeHttpServer(payload)
        val ftpServer = startMiniFtpServer(payload)
        try {
            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64 * 1024L,
                minSegmentedBytes = 128 * 1024L,
                maxTotalWorkers = 4,
                workersPerServer = 2,
            )
            val candidates = listOf(
                DownloadSourceCandidate.from(AuthorizedSource(httpServer.url, expectedFileName = "hybrid.bin")),
                DownloadSourceCandidate.from(AuthorizedSource("ftp://127.0.0.1:${ftpServer.port}/hybrid.bin", expectedFileName = "hybrid.bin")),
            )
            val plan = downloader.probeCandidates(candidates)
            assertEquals(SegmentedMultiServerDownloader.TransferMode.MULTI_SERVER, plan.mode)
            assertEquals(2, plan.servers.size)

            val target = File(tempFolder.root, "hybrid.bin")
            downloader.downloadSegmented(plan, target) {}
            assertArrayEquals(payload, target.readBytes())
        } finally {
            httpServer.close()
            ftpServer.close()
        }
    }

    private class TestHttpServer(
        private val serverSocket: ServerSocket,
        val url: String,
        val getCount: AtomicInteger,
        private val onClose: () -> Unit,
    ) : AutoCloseable {
        override fun close() {
            onClose()
            runCatching { serverSocket.close() }
        }
    }

    private fun startRangeHttpServer(
        payload: ByteArray,
        advertiseRanges: Boolean = true,
        chunkDelayMs: Long = 0L,
        failGetWithStatus: Int? = null,
        truncateOnceWhenStartPositive: Boolean = false,
    ): TestHttpServer {
        val getCount = AtomicInteger(0)
        val truncatePending = java.util.concurrent.atomic.AtomicBoolean(truncateOnceWhenStartPositive)
        val serverSocket = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        thread(isDaemon = true) {
            while (running.get()) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    client.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.ISO_8859_1))
                        val requestLine = reader.readLine() ?: return@use
                        val method = requestLine.substringBefore(' ').uppercase()
                        val headers = mutableMapOf<String, String>()
                        while (true) {
                            val h = reader.readLine() ?: break
                            if (h.isEmpty()) break
                            val idx = h.indexOf(':')
                            if (idx > 0) {
                                headers[h.substring(0, idx).trim().lowercase()] = h.substring(idx + 1).trim()
                            }
                        }
                        val out = sock.getOutputStream()
                        if (method == "HEAD") {
                            val sb = StringBuilder()
                            sb.append("HTTP/1.1 200 OK\r\n")
                            sb.append("Content-Length: ${payload.size}\r\n")
                            if (advertiseRanges) sb.append("Accept-Ranges: bytes\r\n")
                            sb.append("Content-Type: application/octet-stream\r\n")
                            sb.append("Connection: close\r\n\r\n")
                            out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                            out.flush()
                            return@use
                        }
                        getCount.incrementAndGet()
                        if (failGetWithStatus != null) {
                            val resp = "HTTP/1.1 $failGetWithStatus Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                            out.write(resp.toByteArray(Charsets.ISO_8859_1))
                            out.flush()
                            return@use
                        }
                        if (chunkDelayMs > 0L) Thread.sleep(chunkDelayMs)
                        val rangeHeader = headers["range"]
                        if (advertiseRanges && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                            val spec = rangeHeader.removePrefix("bytes=").split("-")
                            val start = spec[0].toLong().toInt()
                            val end = (spec.getOrNull(1)?.toLongOrNull() ?: (payload.size - 1L)).toInt()
                                .coerceAtMost(payload.size - 1)
                            val len = end - start + 1
                            val sb = StringBuilder()
                            val writeLen = if (start > 0 && truncatePending.compareAndSet(true, false) && len > 16) {
                                len / 2
                            } else {
                                len
                            }
                            sb.append("HTTP/1.1 206 Partial Content\r\n")
                            sb.append("Content-Range: bytes $start-$end/${payload.size}\r\n")
                            sb.append("Accept-Ranges: bytes\r\n")
                            sb.append("Content-Length: $writeLen\r\n")
                            sb.append("Connection: close\r\n\r\n")
                            out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                            out.write(payload, start, writeLen)
                            out.flush()
                        } else {
                            val sb = StringBuilder()
                            sb.append("HTTP/1.1 200 OK\r\n")
                            sb.append("Content-Length: ${payload.size}\r\n")
                            sb.append("Connection: close\r\n\r\n")
                            out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                            out.write(payload)
                            out.flush()
                        }
                    }
                }
            }
        }
        return TestHttpServer(serverSocket, "http://127.0.0.1:${serverSocket.localPort}/rom.bin", getCount) {
            running.set(false)
        }
    }

    private class MiniFtpServer(private val payload: ByteArray) : AutoCloseable {
        private val controlSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val port: Int = controlSocket.localPort
        @Volatile private var running = true

        init {
            thread(isDaemon = true) {
                while (running) {
                    val client = runCatching { controlSocket.accept() }.getOrNull() ?: break
                    thread(isDaemon = true) { handleClient(client) }
                }
            }
        }

        private fun handleClient(client: java.net.Socket) {
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
                fun send(line: String) {
                    writer.write("$line\r\n")
                    writer.flush()
                }
                send("220 MiniFTP ready")
                var pasvServer: ServerSocket? = null
                var restOffset = 0
                while (running) {
                    val line = reader.readLine() ?: break
                    val cmd = line.substringBefore(' ').uppercase()
                    val arg = line.substringAfter(' ', "")
                    when (cmd) {
                        "USER" -> send("331 Password required")
                        "PASS" -> send("230 Logged in")
                        "TYPE" -> send("200 Type set")
                        "SIZE" -> send("213 ${payload.size}")
                        "REST" -> {
                            restOffset = arg.trim().toIntOrNull() ?: 0
                            send("350 Restarting at $restOffset")
                        }
                        "PASV" -> {
                            pasvServer?.close()
                            val ds = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
                            pasvServer = ds
                            val p = ds.localPort
                            send("227 Entering Passive Mode (127,0,0,1,${p / 256},${p % 256})")
                        }
                        "RETR" -> {
                            val ds = pasvServer
                            if (ds == null) {
                                send("425 Use PASV first")
                            } else {
                                send("150 Opening data connection")
                                runCatching {
                                    ds.accept().use { data ->
                                        val start = restOffset.coerceIn(0, payload.size)
                                        data.getOutputStream().write(payload, start, payload.size - start)
                                        data.getOutputStream().flush()
                                    }
                                }
                                ds.close()
                                pasvServer = null
                                restOffset = 0
                                send("226 Transfer complete")
                            }
                        }
                        "QUIT" -> {
                            send("221 Goodbye")
                            break
                        }
                        else -> send("502 Not implemented")
                    }
                }
                pasvServer?.close()
            }
        }

        override fun close() {
            running = false
            runCatching { controlSocket.close() }
        }
    }

    @Test
    fun truncatedChunkStreamIsRetriedWithoutLeaving99PercentHang() = runBlocking {
        val payload = ByteArray(180 * 1024) { ((it * 29 + 11) and 0xFF).toByte() }
        val server = startRangeHttpServer(payload, truncateOnceWhenStartPositive = true)
        try {
            val downloader = SegmentedMultiServerDownloader(
                chunkSizeBytes = 64L * 1024L,
                minSegmentedBytes = 32L * 1024L,
            )
            val candidates = listOf(DownloadSourceCandidate.from(AuthorizedSource(server.url, expectedFileName = "rom.bin")))
            val plan = downloader.probeCandidates(candidates, payload.size.toLong())
            val out = File(tempFolder.root, "rom-trunc.bin")
            downloader.downloadSegmented(plan, out) {}
            assertTrue(out.isFile)
            assertArrayEquals(payload, out.readBytes())
        } finally {
            server.close()
        }
    }

    private fun startMiniFtpServer(payload: ByteArray): MiniFtpServer = MiniFtpServer(payload)
}
