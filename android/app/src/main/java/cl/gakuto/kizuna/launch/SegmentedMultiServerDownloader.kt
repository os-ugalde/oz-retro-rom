package cl.gakuto.kizuna.launch

import android.util.Log
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.util.DiagnosticLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.HttpsURLConnection
import java.net.HttpURLConnection

/**
 * Segmented multi-server HTTP/FTP downloader with:
 * 1. Pre-flight probe (HEAD / GET Range 0-0 for HTTP; SIZE + REST for FTP)
 * 2. Dynamic shared chunk queue (~4 MB) with work-stealing
 * 3. Direct offset FileChannel writes to a single `.part` + `.meta` resume state
 * 4. Per-server resilience (pause & chunk reassignment on 429/503 or repeated timeouts)
 * 5. Structured `adb logcat` (`OzSegmentedDl`) + DiagnosticLogger audit logs
 */
internal class SegmentedMultiServerDownloader(
    private val networkController: DownloadNetworkController? = null,
    private val authManager: InternetArchiveAuthManager? = null,
    private val diagnostics: DiagnosticLogger.Session? = null,
    private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE_BYTES,
    private val minSegmentedBytes: Long = DEFAULT_MIN_SEGMENTED_BYTES,
    private val maxTotalWorkers: Int = DEFAULT_MAX_TOTAL_WORKERS,
    private val workersPerServer: Int = DEFAULT_WORKERS_PER_SERVER,
    private val iaWorkersPerServer: Int = DEFAULT_IA_WORKERS_PER_SERVER,
    private val connectTimeoutMs: Int = 20_000,
    private val readTimeoutMs: Int = 45_000,
) {

    private val activeConnections = ConcurrentHashMap.newKeySet<HttpURLConnection>()
    private val activeSockets = ConcurrentHashMap.newKeySet<Closeable>()

    fun disconnectActive() {
        activeConnections.toList().forEach { conn ->
            runCatching { conn.disconnect() }
            activeConnections.remove(conn)
        }
        activeSockets.toList().forEach { sock ->
            runCatching { sock.close() }
            activeSockets.remove(sock)
        }
    }

    enum class TransferMode {
        MULTI_SERVER,
        SINGLE_SERVER_MULTI_CONN,
        FALLBACK_SIMPLE,
    }

    data class ProbeResult(
        val candidate: DownloadSourceCandidate,
        val protocol: String,
        val effectiveUrl: String,
        val sizeBytes: Long,
        val supportsRanges: Boolean,
        val latencyMs: Long,
        val offeredFileName: String?,
        val etag: String?,
        val lastModified: String?,
        val contentType: String?,
        val error: String? = null,
    ) {
        val isValid: Boolean get() = error == null && sizeBytes > 0L
        val host: String get() = runCatching { URI(effectiveUrl).host ?: candidate.source.value }.getOrDefault(candidate.source.value)
    }

    data class ProbePlan(
        val mode: TransferMode,
        val totalBytes: Long,
        val servers: List<ProbeResult>,
        val fallbackCandidate: ProbeResult?,
        val reason: String,
    )

    private data class ChunkSpec(
        val index: Int,
        val startOffset: Long,
        val endOffsetInclusive: Long,
    ) {
        val length: Long get() = endOffsetInclusive - startOffset + 1L
    }

    private class ChunkState(
        val spec: ChunkSpec,
        val ownerServerId: String,
        val startedAtMs: Long = System.currentTimeMillis(),
    ) {
        val completed = AtomicBoolean(false)
        val stolenBy = AtomicReference<String?>(null)
        val writeLock = Any()
        val activeBytes = AtomicLong(0L)
        val stealActiveBytes = AtomicLong(0L)
    }

    private class ServerState(
        val probe: ProbeResult,
        val maxWorkers: Int,
    ) {
        val id: String = probe.candidate.identity
        val host: String = probe.host
        val consecutiveTimeouts = AtomicInteger(0)
        val paused = AtomicBoolean(false)
        val pauseReason = AtomicReference<String?>(null)
        val chunksCompleted = AtomicInteger(0)
        val bytesTransferred = AtomicLong(0L)

        fun pause(reason: String) {
            if (paused.compareAndSet(false, true)) {
                pauseReason.set(reason)
            }
        }
    }

    private class ServerRateLimitException(val statusCode: Int, message: String) : IOException(message)

    /**
     * Probes all HTTP/FTP candidates in parallel and decides whether to run
     * multi-server segmented, single-server multi-connection, or simple fallback.
     */
    suspend fun probeCandidates(
        candidates: List<DownloadSourceCandidate>,
        expectedSizeHint: Long = -1L,
    ): ProbePlan = withContext(Dispatchers.IO) {
        val directCandidates = candidates.filter { it.source.isHttp || it.source.isFtp }
        if (directCandidates.isEmpty()) {
            return@withContext ProbePlan(
                mode = TransferMode.FALLBACK_SIMPLE,
                totalBytes = expectedSizeHint,
                servers = emptyList(),
                fallbackCandidate = null,
                reason = "no_direct_candidates",
            )
        }

        val probes = coroutineScope {
            directCandidates.map { candidate ->
                async(Dispatchers.IO) { probeSingle(candidate) }
            }.awaitAll()
        }

        probes.forEach { p ->
            logInfo(
                "PROBE_RESULT",
                "host=${p.host} proto=${p.protocol} size=${p.sizeBytes} ranges=${p.supportsRanges} " +
                    "latency_ms=${p.latencyMs} valid=${p.isValid} err=${p.error ?: "none"}",
            )
        }

        val validProbes = probes.filter { it.isValid }
        if (validProbes.isEmpty()) {
            return@withContext ProbePlan(
                mode = TransferMode.FALLBACK_SIMPLE,
                totalBytes = expectedSizeHint,
                servers = emptyList(),
                fallbackCandidate = null,
                reason = "all_probes_failed",
            )
        }

        val primaryValid = validProbes.firstOrNull { it.candidate.identity == directCandidates.first().identity }
        val referenceSize = when {
            primaryValid != null -> primaryValid.sizeBytes
            expectedSizeHint > 0L -> expectedSizeHint
            else -> validProbes.minByOrNull { it.latencyMs }!!.sizeBytes
        }

        val fastestValid = validProbes.minByOrNull { it.latencyMs }!!
        val matchingRangeServers = validProbes
            .filter { it.sizeBytes == referenceSize && it.supportsRanges }
            .sortedBy { it.latencyMs }

        val mismatchedCount = validProbes.count { it.sizeBytes != referenceSize }
        if (mismatchedCount > 0) {
            logInfo(
                "PROBE_SIZE_MISMATCH",
                "ref_size=$referenceSize mismatched=$mismatchedCount matching_range=${matchingRangeServers.size}",
            )
        }

        if (referenceSize < minSegmentedBytes) {
            logInfo("PLAN_DECISION", "mode=FALLBACK_SIMPLE reason=below_threshold size=$referenceSize min=$minSegmentedBytes")
            return@withContext ProbePlan(
                mode = TransferMode.FALLBACK_SIMPLE,
                totalBytes = referenceSize,
                servers = emptyList(),
                fallbackCandidate = fastestValid,
                reason = "below_threshold_$referenceSize",
            )
        }

        if (matchingRangeServers.size >= 2) {
            logInfo(
                "PLAN_DECISION",
                "mode=MULTI_SERVER servers=${matchingRangeServers.size} size=$referenceSize hosts=${matchingRangeServers.joinToString(",") { it.host }}",
            )
            return@withContext ProbePlan(
                mode = TransferMode.MULTI_SERVER,
                totalBytes = referenceSize,
                servers = matchingRangeServers,
                fallbackCandidate = matchingRangeServers.first(),
                reason = "exact_size_and_ranges_match",
            )
        }

        if (matchingRangeServers.size == 1) {
            val single = matchingRangeServers.first()
            logInfo(
                "PLAN_DECISION",
                "mode=SINGLE_SERVER_MULTI_CONN host=${single.host} size=$referenceSize reason=${if (mismatchedCount > 0) "size_mismatch_others" else "single_range_server"}",
            )
            return@withContext ProbePlan(
                mode = TransferMode.SINGLE_SERVER_MULTI_CONN,
                totalBytes = referenceSize,
                servers = listOf(single),
                fallbackCandidate = single,
                reason = if (mismatchedCount > 0) "degraded_size_mismatch" else "single_range_server",
            )
        }

        logInfo("PLAN_DECISION", "mode=FALLBACK_SIMPLE host=${fastestValid.host} size=$referenceSize reason=no_range_support")
        ProbePlan(
            mode = TransferMode.FALLBACK_SIMPLE,
            totalBytes = referenceSize,
            servers = emptyList(),
            fallbackCandidate = fastestValid,
            reason = "no_range_support",
        )
    }

    /**
     * Executes segmented download into `targetFile` using `.part` + `.meta` for direct offset writes and resume.
     * Caller should only invoke when `plan.mode != TransferMode.FALLBACK_SIMPLE` and `plan.servers.isNotEmpty()`.
     */
    suspend fun downloadSegmented(
        plan: ProbePlan,
        targetFile: File,
        onProgress: suspend (AuthorizedSourceDownloader.Progress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        require(plan.mode != TransferMode.FALLBACK_SIMPLE && plan.servers.isNotEmpty()) {
            "El plan no es elegible para descarga segmentada."
        }
        val totalBytes = plan.totalBytes
        require(totalBytes > 0L) { "Tamaño total inválido para descarga segmentada: $totalBytes" }

        targetFile.parentFile?.mkdirs()
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val metaFile = File(targetFile.parentFile, "${targetFile.name}.part.meta")

        val allChunks = buildChunks(totalBytes, chunkSizeBytes)
        val completedSet = ConcurrentHashMap.newKeySet<Int>()
        loadOrResetMeta(partFile, metaFile, totalBytes, chunkSizeBytes, allChunks.size, completedSet)

        val resumedBytes = completedSet.sumOf { idx -> allChunks[idx].length }
        val pendingQueue = ConcurrentLinkedDeque<ChunkSpec>()
        allChunks.forEach { spec ->
            if (!completedSet.contains(spec.index)) {
                pendingQueue.addLast(spec)
            }
        }

        val serverStates = buildServerStates(plan.servers)
        val totalWorkers = serverStates.sumOf { it.maxWorkers }
        logInfo(
            "SEGMENTED_START",
            "mode=${plan.mode} file=${targetFile.name} total=$totalBytes chunks=${allChunks.size} " +
                "resumed_chunks=${completedSet.size} pending=${pendingQueue.size} workers=$totalWorkers servers=${serverStates.size}",
        )

        if (pendingQueue.isEmpty()) {
            finalizePartFile(partFile, metaFile, targetFile, totalBytes)
            return@withContext targetFile
        }

        val inFlight = ConcurrentHashMap<Int, ChunkState>()
        val downloadedBytes = AtomicLong(resumedBytes)
        val startedAtMs = System.currentTimeMillis()
        val lastProgressAtMs = AtomicLong(0L)
        val metaLock = Any()

        RandomAccessFile(partFile, "rw").use { raf ->
            val channel = raf.channel
            val workerSpecs = assignWorkers(serverStates)

            coroutineScope {
                val jobs = workerSpecs.mapIndexed { workerIdx, serverState ->
                    launch(Dispatchers.IO) {
                        val workerId = "w$workerIdx-${serverState.host}"
                        runWorker(
                            workerId = workerId,
                            serverState = serverState,
                            allServers = serverStates,
                            pendingQueue = pendingQueue,
                            inFlight = inFlight,
                            completedSet = completedSet,
                            channel = channel,
                            downloadedBytes = downloadedBytes,
                            totalBytes = totalBytes,
                            startedAtMs = startedAtMs,
                            lastProgressAtMs = lastProgressAtMs,
                            metaLock = metaLock,
                            metaFile = metaFile,
                            targetFileName = targetFile.name,
                            onProgress = onProgress,
                        )
                    }
                }
                jobs.forEach { it.join() }
            }
            channel.force(true)
        }

        if (completedSet.size < allChunks.size) {
            val missing = allChunks.size - completedSet.size
            val reasons = serverStates.joinToString("; ") { "${it.host}:${it.pauseReason.get() ?: "stopped"}" }
            logInfo("SEGMENTED_INCOMPLETE", "file=${targetFile.name} missing_chunks=$missing reasons=[$reasons]")
            throw TransferFailureException(
                TransferFailure.HttpStatus(503),
                "Descarga segmentada interrumpida ($missing bloques pendientes). Reintentando desde progreso guardado.",
            )
        }

        finalizePartFile(partFile, metaFile, targetFile, totalBytes)
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
        val sessionBytes = (totalBytes - resumedBytes).coerceAtLeast(0L)
        val speedMbps = (sessionBytes / 1_048_576.0) / (elapsedMs / 1000.0)
        val serverSummary = serverStates.joinToString(", ") {
            "${it.host}:${it.chunksCompleted.get()}chunks/${it.bytesTransferred.get() / 1024}KB"
        }
        logInfo(
            "SEGMENTED_COMPLETE",
            "file=${targetFile.name} total=$totalBytes elapsed_ms=$elapsedMs speed_mbps=${"%.2f".format(speedMbps)} servers=[$serverSummary]",
        )
        onProgress(
            AuthorizedSourceDownloader.Progress(
                stage = "Verificando archivo descargado…",
                downloaded = (totalBytes - 1L).coerceAtLeast(0L),
                total = totalBytes,
                fileName = targetFile.name,
                phase = AuthorizedSourceDownloader.Phase.VERIFYING,
                bytesPerSecond = (sessionBytes * 1000L / elapsedMs),
                etaSeconds = null,
            ),
        )
        targetFile
    }

    /**
     * Simple single-connection FTP download fallback when FTP server does not support REST or file is below threshold.
     */
    suspend fun downloadFtpSimple(
        candidate: DownloadSourceCandidate,
        targetFile: File,
        expectedSize: Long,
        onProgress: suspend (AuthorizedSourceDownloader.Progress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val uri = parseFtpUri(candidate.source.value)
        targetFile.parentFile?.mkdirs()
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        logInfo("FTP_SIMPLE_START", "host=${uri.host} path=${uri.remotePath} expected=$expectedSize")
        val startedAt = System.currentTimeMillis()
        var downloaded = 0L
        var total = expectedSize
        FtpRangeClient(uri.host, uri.port, connectTimeoutMs, readTimeoutMs).use { ftp ->
            ftp.connectAndLogin(uri.username, uri.password)
            total = ftp.size(uri.remotePath).takeIf { it > 0L } ?: expectedSize
            partFile.outputStream().buffered(STREAM_BUFFER_SIZE).use { out ->
                ftp.retrRange(uri.remotePath, 0L, null) { buf, len ->
                    out.write(buf, 0, len)
                    downloaded += len
                    val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    val safeDownloaded = if (total > 0L) downloaded.coerceAtMost((total - 1L).coerceAtLeast(0L)) else downloaded
                    onProgress(
                        AuthorizedSourceDownloader.Progress(
                            stage = "Descargando FTP desde ${uri.host}",
                            downloaded = safeDownloaded,
                            total = total,
                            fileName = targetFile.name,
                            phase = AuthorizedSourceDownloader.Phase.DOWNLOADING,
                            bytesPerSecond = downloaded * 1000L / elapsed,
                        ),
                    )
                    true
                }
                out.flush()
            }
        }
        moveFileSafely(partFile, targetFile, total)
        logInfo("FTP_SIMPLE_COMPLETE", "host=${uri.host} bytes=${targetFile.length()}")
        targetFile
    }

    private suspend fun runWorker(
        workerId: String,
        serverState: ServerState,
        allServers: List<ServerState>,
        pendingQueue: ConcurrentLinkedDeque<ChunkSpec>,
        inFlight: ConcurrentHashMap<Int, ChunkState>,
        completedSet: MutableSet<Int>,
        channel: FileChannel,
        downloadedBytes: AtomicLong,
        totalBytes: Long,
        startedAtMs: Long,
        lastProgressAtMs: AtomicLong,
        metaLock: Any,
        metaFile: File,
        targetFileName: String,
        onProgress: suspend (AuthorizedSourceDownloader.Progress) -> Unit,
    ) {
        val emitLiveProgress: suspend () -> Unit = {
            val inFlightBytes = inFlight.values.sumOf { state ->
                maxOf(state.activeBytes.get(), state.stealActiveBytes.get()).coerceAtMost(state.spec.length)
            }
            emitProgressThrottled(
                downloaded = (downloadedBytes.get() + inFlightBytes).coerceAtMost(totalBytes),
                total = totalBytes,
                startedAtMs = startedAtMs,
                lastProgressAtMs = lastProgressAtMs,
                activeServers = allServers.count { !it.paused.get() },
                fileName = targetFileName,
                onProgress = onProgress,
            )
        }

        while (!serverState.paused.get()) {
            val normalSpec = pendingQueue.pollFirst()
            var isSteal = false
            val chunkState = if (normalSpec != null) {
                ChunkState(normalSpec, serverState.id).also { inFlight[normalSpec.index] = it }
            } else {
                // Work-stealing: pick an uncompleted, unstolen in-flight chunk from another/paused server
                // immediately, or from the same server if that chunk has been running longer than 4s.
                val now = System.currentTimeMillis()
                val candidate = inFlight.values.firstOrNull { state ->
                    val ownerPaused = allServers.firstOrNull { it.id == state.ownerServerId }?.paused?.get() == true
                    val eligibleServer = state.ownerServerId != serverState.id ||
                        ownerPaused ||
                        (now - state.startedAtMs) >= SAME_SERVER_STEAL_AFTER_MS
                    !state.completed.get() && eligibleServer && state.stolenBy.compareAndSet(null, workerId)
                }
                if (candidate == null) {
                    val hasRecoverableInFlight = inFlight.values.any { !it.completed.get() && it.stolenBy.get() == null }
                    if (hasRecoverableInFlight) {
                        delay(400L)
                        continue
                    }
                    break
                }
                isSteal = true
                logInfo(
                    "WORK_STEAL_START",
                    "worker=$workerId chunk=${candidate.spec.index} orig_server=${candidate.ownerServerId}",
                )
                candidate
            }

            val spec = chunkState.spec
            try {
                if (isSteal) {
                    val stolenBytes = fetchChunkToMemory(serverState.probe, spec, chunkState, emitLiveProgress)
                    if (stolenBytes != null && chunkState.completed.compareAndSet(false, true)) {
                        synchronized(chunkState.writeLock) {
                            writeFullBuffer(channel, spec.startOffset, stolenBytes)
                        }
                        inFlight.remove(spec.index)
                        completedSet.add(spec.index)
                        serverState.chunksCompleted.incrementAndGet()
                        serverState.bytesTransferred.addAndGet(spec.length)
                        val newTotal = downloadedBytes.addAndGet(spec.length)
                        persistMeta(metaLock, metaFile, totalBytes, chunkSizeBytes, completedSet)
                        logInfo("WORK_STEAL_WON", "worker=$workerId chunk=${spec.index} host=${serverState.host}")
                        emitProgressThrottled(
                            downloaded = newTotal,
                            total = totalBytes,
                            startedAtMs = startedAtMs,
                            lastProgressAtMs = lastProgressAtMs,
                            activeServers = allServers.count { !it.paused.get() },
                            fileName = targetFileName,
                            onProgress = onProgress,
                        )
                    } else if (!chunkState.completed.get()) {
                        chunkState.stealActiveBytes.set(0L)
                        chunkState.stolenBy.compareAndSet(workerId, null)
                    }
                } else {
                    val wroteDirectly = fetchChunkDirect(serverState.probe, spec, chunkState, channel, emitLiveProgress)
                    if (wroteDirectly && chunkState.completed.compareAndSet(false, true)) {
                        inFlight.remove(spec.index)
                        completedSet.add(spec.index)
                        serverState.chunksCompleted.incrementAndGet()
                        serverState.bytesTransferred.addAndGet(spec.length)
                        serverState.consecutiveTimeouts.set(0)
                        val newTotal = downloadedBytes.addAndGet(spec.length)
                        persistMeta(metaLock, metaFile, totalBytes, chunkSizeBytes, completedSet)
                        emitProgressThrottled(
                            downloaded = newTotal,
                            total = totalBytes,
                            startedAtMs = startedAtMs,
                            lastProgressAtMs = lastProgressAtMs,
                            activeServers = allServers.count { !it.paused.get() },
                            fileName = targetFileName,
                            onProgress = onProgress,
                        )
                    } else if (chunkState.completed.get()) {
                        inFlight.remove(spec.index)
                    } else {
                        inFlight.remove(spec.index)
                        pendingQueue.addFirst(spec)
                        logInfo("CHUNK_INCOMPLETE_REQUEUED", "worker=$workerId host=${serverState.host} chunk=${spec.index}")
                    }
                }
            } catch (rateLimit: ServerRateLimitException) {
                if (!isSteal && !chunkState.completed.get()) {
                    inFlight.remove(spec.index)
                    pendingQueue.addFirst(spec)
                } else if (isSteal) {
                    chunkState.stealActiveBytes.set(0L)
                    chunkState.stolenBy.compareAndSet(workerId, null)
                }
                serverState.pause("http_${rateLimit.statusCode}")
                logInfo(
                    "SERVER_PAUSED",
                    "host=${serverState.host} reason=http_${rateLimit.statusCode} reassigned_chunk=${spec.index} " +
                        "active_remaining=${allServers.count { !it.paused.get() }}",
                )
                break
            } catch (io: IOException) {
                if (!isSteal && !chunkState.completed.get()) {
                    inFlight.remove(spec.index)
                    pendingQueue.addFirst(spec)
                } else if (isSteal) {
                    chunkState.stealActiveBytes.set(0L)
                    chunkState.stolenBy.compareAndSet(workerId, null)
                }
                val timeouts = serverState.consecutiveTimeouts.incrementAndGet()
                val isTimeout = io is SocketTimeoutException || io.message?.contains("timed out", true) == true
                if (timeouts >= 2) {
                    val reason = if (isTimeout) "repeated_timeouts_$timeouts" else "repeated_io_errors_$timeouts"
                    serverState.pause(reason)
                    logInfo(
                        "SERVER_PAUSED",
                        "host=${serverState.host} reason=$reason reassigned_chunk=${spec.index} err=${io.message}",
                    )
                    break
                } else {
                    logInfo(
                        "CHUNK_RETRY",
                        "worker=$workerId host=${serverState.host} chunk=${spec.index} attempt_fail=$timeouts err=${io.message}",
                    )
                    delay(400L)
                }
            }
        }
    }

    private suspend fun fetchChunkDirect(
        probe: ProbeResult,
        spec: ChunkSpec,
        chunkState: ChunkState,
        channel: FileChannel,
        onChunkProgress: suspend () -> Unit,
    ): Boolean {
        var offset = spec.startOffset
        var remaining = spec.length
        streamChunk(probe, spec) { buf, len ->
            if (chunkState.completed.get()) return@streamChunk false
            val toWrite = minOf(len.toLong(), remaining).toInt()
            if (toWrite <= 0) return@streamChunk false
            synchronized(chunkState.writeLock) {
                if (chunkState.completed.get()) return@streamChunk false
                writeFullBuffer(channel, offset, buf, toWrite)
            }
            offset += toWrite
            remaining -= toWrite
            chunkState.activeBytes.addAndGet(toWrite.toLong())
            onChunkProgress()
            remaining > 0L && !chunkState.completed.get()
        }
        return remaining == 0L
    }

    private suspend fun fetchChunkToMemory(
        probe: ProbeResult,
        spec: ChunkSpec,
        chunkState: ChunkState,
        onChunkProgress: suspend () -> Unit,
    ): ByteArray? {
        val out = ByteArrayOutputStream(spec.length.toInt())
        var remaining = spec.length
        streamChunk(probe, spec) { buf, len ->
            if (chunkState.completed.get()) return@streamChunk false
            val toWrite = minOf(len.toLong(), remaining).toInt()
            if (toWrite <= 0) return@streamChunk false
            out.write(buf, 0, toWrite)
            remaining -= toWrite
            chunkState.stealActiveBytes.addAndGet(toWrite.toLong())
            onChunkProgress()
            remaining > 0L && !chunkState.completed.get()
        }
        return if (remaining == 0L && !chunkState.completed.get()) out.toByteArray() else null
    }

    private suspend fun streamChunk(
        probe: ProbeResult,
        spec: ChunkSpec,
        onBytes: suspend (ByteArray, Int) -> Boolean,
    ) {
        if (probe.protocol == "ftp") {
            val uri = parseFtpUri(probe.effectiveUrl)
            FtpRangeClient(uri.host, uri.port, connectTimeoutMs, readTimeoutMs).use { ftp ->
                activeSockets.add(ftp)
                try {
                    ftp.connectAndLogin(uri.username, uri.password)
                    ftp.retrRange(uri.remotePath, spec.startOffset, spec.length, onBytes)
                } finally {
                    activeSockets.remove(ftp)
                }
            }
            return
        }

        val url = URL(probe.effectiveUrl)
        val conn = openHttpConnection(url, "GET").apply {
            setRequestProperty("Range", "bytes=${spec.startOffset}-${spec.endOffsetInclusive}")
        }
        activeConnections.add(conn)
        try {
            conn.connect()
            val code = conn.responseCode
            if (code == 429 || code == 503) {
                throw ServerRateLimitException(code, "HTTP $code en ${probe.host}")
            }
            if (code != HttpURLConnection.HTTP_PARTIAL && !(code == HttpURLConnection.HTTP_OK && spec.startOffset == 0L)) {
                throw IOException("Respuesta inesperada HTTP $code para rango ${spec.startOffset}-${spec.endOffsetInclusive}")
            }
            if (code == HttpURLConnection.HTTP_PARTIAL) {
                val parsed = ParsedContentRange.parse(conn.getHeaderField("Content-Range"))
                if (parsed != null && parsed.first != null && parsed.first != spec.startOffset) {
                    throw IOException("Content-Range desalineado: esperado ${spec.startOffset}, recibido ${parsed.first}")
                }
            }
            BufferedInputStream(conn.inputStream, STREAM_BUFFER_SIZE).use { input ->
                val buf = ByteArray(STREAM_BUFFER_SIZE)
                var received = 0L
                var stoppedByCaller = false
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    received += n
                    if (!onBytes(buf, n)) {
                        stoppedByCaller = true
                        break
                    }
                }
                if (!stoppedByCaller && received < spec.length) {
                    throw IOException("Stream HTTP truncado en ${probe.host}: $received de ${spec.length} bytes")
                }
            }
        } finally {
            activeConnections.remove(conn)
            conn.disconnect()
        }
    }

    private fun probeSingle(candidate: DownloadSourceCandidate): ProbeResult {
        val started = System.currentTimeMillis()
        if (candidate.source.isFtp) {
            return runCatching {
                val uri = parseFtpUri(candidate.source.value)
                FtpRangeClient(uri.host, uri.port, connectTimeoutMs, readTimeoutMs).use { ftp ->
                    ftp.connectAndLogin(uri.username, uri.password)
                    val size = ftp.size(uri.remotePath)
                    val ranges = ftp.supportsRest()
                    val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                    ProbeResult(
                        candidate = candidate,
                        protocol = "ftp",
                        effectiveUrl = candidate.source.value,
                        sizeBytes = size,
                        supportsRanges = ranges,
                        latencyMs = latency,
                        offeredFileName = uri.remotePath.substringAfterLast('/').takeIf { it.isNotBlank() },
                        etag = null,
                        lastModified = null,
                        contentType = "application/octet-stream",
                    )
                }
            }.getOrElse { err ->
                ProbeResult(
                    candidate = candidate,
                    protocol = "ftp",
                    effectiveUrl = candidate.source.value,
                    sizeBytes = -1L,
                    supportsRanges = false,
                    latencyMs = Long.MAX_VALUE,
                    offeredFileName = null,
                    etag = null,
                    lastModified = null,
                    contentType = null,
                    error = err.message ?: err.javaClass.simpleName,
                )
            }
        }

        return runCatching {
            var currentUrl = URL(candidate.source.value)
            var redirects = 0
            var headConn: HttpURLConnection? = null
            var responseCode: Int
            var contentType: String?
            var contentLength: Long
            var acceptRanges: String?
            var contentRange: String?
            var etag: String?
            var lastModified: String?
            var contentDisposition: String?

            try {
                while (true) {
                    headConn?.disconnect()
                    headConn = openHttpConnection(currentUrl, "HEAD")
                    headConn.connect()
                    val code = headConn.responseCode
                    if (code in 300..399) {
                        val loc = headConn.getHeaderField("Location") ?: error("Redirect sin Location")
                        currentUrl = URL(currentUrl, loc)
                        redirects++
                        require(redirects <= MAX_REDIRECTS) { "Demasiadas redirecciones" }
                        continue
                    }
                    responseCode = code
                    contentType = headConn.contentType
                    contentLength = headConn.contentLengthLong
                    acceptRanges = headConn.getHeaderField("Accept-Ranges")
                    contentRange = headConn.getHeaderField("Content-Range")
                    etag = headConn.getHeaderField("ETag")
                    lastModified = headConn.getHeaderField("Last-Modified")
                    contentDisposition = headConn.getHeaderField("Content-Disposition")
                    break
                }
            } finally {
                headConn?.disconnect()
            }

            // Fallback to GET Range: bytes=0-0 if HEAD is rejected (405/501) or omits Content-Length/Accept-Ranges.
            if (responseCode == 405 || responseCode == 501 || contentLength <= 0L) {
                var rangeConn: HttpURLConnection? = null
                try {
                    rangeConn = openHttpConnection(currentUrl, "GET").apply {
                        setRequestProperty("Range", "bytes=0-0")
                    }
                    rangeConn.connect()
                    val rCode = rangeConn.responseCode
                    if (rCode == HttpURLConnection.HTTP_PARTIAL || rCode == HttpURLConnection.HTTP_OK) {
                        responseCode = rCode
                        contentType = rangeConn.contentType ?: contentType
                        acceptRanges = rangeConn.getHeaderField("Accept-Ranges") ?: acceptRanges
                        contentRange = rangeConn.getHeaderField("Content-Range") ?: contentRange
                        etag = rangeConn.getHeaderField("ETag") ?: etag
                        lastModified = rangeConn.getHeaderField("Last-Modified") ?: lastModified
                        contentDisposition = rangeConn.getHeaderField("Content-Disposition") ?: contentDisposition
                        val parsedTotal = ParsedContentRange.parse(contentRange)?.completeLength
                        contentLength = when {
                            parsedTotal != null && parsedTotal > 0L -> parsedTotal
                            rCode == HttpURLConnection.HTTP_OK && rangeConn.contentLengthLong > 0L -> rangeConn.contentLengthLong
                            else -> contentLength
                        }
                    }
                } finally {
                    rangeConn?.disconnect()
                }
            }

            if (RomPayloadPolicy.isHtmlContentType(contentType)) {
                error("HTML recibido en probe ($contentType)")
            }
            if (responseCode !in 200..299) {
                error("HTTP $responseCode en probe")
            }

            val supportsRanges = acceptRanges?.equals("bytes", ignoreCase = true) == true ||
                responseCode == HttpURLConnection.HTTP_PARTIAL
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            val offeredName = candidate.source.expectedFileName
                ?: contentDisposition?.substringAfter("filename=", "")?.trim()?.trim('"')?.takeIf { it.isNotBlank() }
                ?: currentUrl.path.substringAfterLast('/').takeIf { it.isNotBlank() }

            ProbeResult(
                candidate = candidate,
                protocol = currentUrl.protocol.lowercase(),
                effectiveUrl = currentUrl.toString(),
                sizeBytes = contentLength,
                supportsRanges = supportsRanges,
                latencyMs = latency,
                offeredFileName = offeredName,
                etag = etag,
                lastModified = lastModified,
                contentType = contentType,
            )
        }.getOrElse { err ->
            ProbeResult(
                candidate = candidate,
                protocol = "http",
                effectiveUrl = candidate.source.value,
                sizeBytes = -1L,
                supportsRanges = false,
                latencyMs = Long.MAX_VALUE,
                offeredFileName = null,
                etag = null,
                lastModified = null,
                contentType = null,
                error = err.message ?: err.javaClass.simpleName,
            )
        }
    }

    private fun openHttpConnection(url: URL, method: String): HttpURLConnection {
        val conn = (networkController?.current()?.openConnection(url) ?: url.openConnection()) as HttpURLConnection
        return conn.apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", HTTP_USER_AGENT)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Connection", "keep-alive")
            authManager?.takeIf { it.isLoggedIn() }?.headersFor(url.toString(), preferLow = false)
                ?.forEach(::setRequestProperty)
        }
    }

    private fun buildServerStates(servers: List<ProbeResult>): List<ServerState> {
        var remainingCap = maxTotalWorkers
        return servers.mapIndexed { idx, probe ->
            val isIa = authManager?.isTrustedArchiveUrl(probe.effectiveUrl) == true ||
                probe.host.contains("archive.org", ignoreCase = true)
            val desired = if (isIa) iaWorkersPerServer else workersPerServer
            val serversLeft = (servers.size - idx - 1).coerceAtLeast(0)
            val maxForThis = (remainingCap - serversLeft).coerceAtLeast(1).coerceAtMost(desired)
            remainingCap = (remainingCap - maxForThis).coerceAtLeast(0)
            ServerState(probe, maxForThis)
        }
    }

    private fun assignWorkers(states: List<ServerState>): List<ServerState> {
        val result = mutableListOf<ServerState>()
        val maxRound = states.maxOfOrNull { it.maxWorkers } ?: 0
        for (round in 0 until maxRound) {
            for (state in states) {
                if (round < state.maxWorkers && result.size < maxTotalWorkers) {
                    result.add(state)
                }
            }
        }
        return result
    }

    private fun buildChunks(totalBytes: Long, chunkSize: Long): List<ChunkSpec> {
        val list = ArrayList<ChunkSpec>(((totalBytes + chunkSize - 1L) / chunkSize).toInt())
        var offset = 0L
        var index = 0
        while (offset < totalBytes) {
            val end = (offset + chunkSize - 1L).coerceAtMost(totalBytes - 1L)
            list.add(ChunkSpec(index++, offset, end))
            offset = end + 1L
        }
        return list
    }

    private fun loadOrResetMeta(
        partFile: File,
        metaFile: File,
        totalBytes: Long,
        chunkSize: Long,
        totalChunks: Int,
        completedOut: MutableSet<Int>,
    ) {
        if (partFile.isFile && metaFile.isFile && partFile.length() <= totalBytes) {
            val loaded = runCatching {
                val json = JSONObject(metaFile.readText())
                if (json.optLong("totalBytes", -1L) == totalBytes &&
                    json.optLong("chunkSize", -1L) == chunkSize
                ) {
                    val arr = json.optJSONArray("completedChunks") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val idx = arr.optInt(i, -1)
                        if (idx in 0 until totalChunks) {
                            completedOut.add(idx)
                        }
                    }
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (loaded) {
                logInfo("META_RESUMED", "file=${partFile.name} completed=${completedOut.size}/$totalChunks")
                return
            }
        }
        runCatching { partFile.delete() }
        runCatching { metaFile.delete() }
        completedOut.clear()
    }

    private fun persistMeta(
        lock: Any,
        metaFile: File,
        totalBytes: Long,
        chunkSize: Long,
        completedSet: Set<Int>,
    ) {
        synchronized(lock) {
            val tmp = File(metaFile.parentFile, "${metaFile.name}.tmp")
            val json = JSONObject().apply {
                put("totalBytes", totalBytes)
                put("chunkSize", chunkSize)
                put("completedChunks", JSONArray(completedSet.sorted()))
            }
            tmp.writeText(json.toString())
            if (metaFile.exists()) metaFile.delete()
            tmp.renameTo(metaFile)
        }
    }

    private fun finalizePartFile(partFile: File, metaFile: File, targetFile: File, expectedBytes: Long) {
        moveFileSafely(partFile, targetFile, expectedBytes)
        runCatching { metaFile.delete() }
    }

    private fun moveFileSafely(source: File, target: File, expectedBytes: Long) {
        if (!source.isFile) {
            throw IOException("El archivo temporal ${source.name} no existe al finalizar la descarga.")
        }
        val sourceLen = source.length()
        if (expectedBytes > 0L && sourceLen != expectedBytes) {
            throw IOException("El archivo temporal ${source.name} está incompleto ($sourceLen de $expectedBytes bytes).")
        }
        if (target.exists() && !target.delete()) {
            throw IOException("No se pudo reemplazar el archivo destino existente ${target.name}.")
        }
        val renamed = runCatching { source.renameTo(target) }.getOrElse { error ->
            logInfo("MOVE_RENAME_ERROR", "src=${source.name} dst=${target.name} err=${error.message}")
            false
        }
        if (renamed && target.isFile && target.length() == sourceLen) {
            return
        }
        logInfo("MOVE_COPY_FALLBACK", "src=${source.name} dst=${target.name} bytes=$sourceLen")
        try {
            FileInputStream(source).use { input ->
                FileOutputStream(target, false).use { output ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            val finalLen = if (target.isFile) target.length() else -1L
            if (finalLen != sourceLen || (expectedBytes > 0L && finalLen != expectedBytes)) {
                runCatching { target.delete() }
                throw IOException("Verificación fallida al copiar ${target.name}: $finalLen de $sourceLen bytes.")
            }
            if (!source.delete()) {
                logInfo("MOVE_SOURCE_DELETE_FAILED", "src=${source.absolutePath}")
            }
        } catch (error: Throwable) {
            runCatching { target.delete() }
            logInfo("MOVE_FAILED", "src=${source.name} dst=${target.name} err=${error.message}")
            if (error is IOException) throw error
            throw IOException("Error moviendo ${source.name} a ${target.name}: ${error.message}", error)
        }
    }

    private fun writeFullBuffer(channel: FileChannel, position: Long, data: ByteArray, length: Int = data.size) {
        val bb = ByteBuffer.wrap(data, 0, length)
        var pos = position
        while (bb.hasRemaining()) {
            val written = channel.write(bb, pos)
            pos += written
        }
    }

    private suspend fun emitProgressThrottled(
        downloaded: Long,
        total: Long,
        startedAtMs: Long,
        lastProgressAtMs: AtomicLong,
        activeServers: Int,
        fileName: String,
        onProgress: suspend (AuthorizedSourceDownloader.Progress) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        val prev = lastProgressAtMs.get()
        if (downloaded < total && now - prev < PROGRESS_THROTTLE_MS) return
        if (!lastProgressAtMs.compareAndSet(prev, now) && downloaded < total) return
        val elapsed = (now - startedAtMs).coerceAtLeast(1L)
        val bps = downloaded * 1000L / elapsed
        val safeDownloaded = if (total > 0L) downloaded.coerceAtMost((total - 1L).coerceAtLeast(0L)) else downloaded
        val eta = if (bps > 0L && total > safeDownloaded) (total - safeDownloaded) / bps else null
        onProgress(
            AuthorizedSourceDownloader.Progress(
                stage = "Descargando ($activeServers ${if (activeServers == 1) "servidor" else "servidores"})",
                downloaded = safeDownloaded,
                total = total,
                fileName = fileName,
                phase = AuthorizedSourceDownloader.Phase.DOWNLOADING,
                bytesPerSecond = bps,
                etaSeconds = eta,
            ),
        )
    }

    private fun logInfo(event: String, detail: String) {
        diagnostics?.info(event, detail)
        runCatching { Log.i(LOG_TAG, "$event: $detail") }
    }

    private data class ParsedFtpUri(
        val host: String,
        val port: Int,
        val username: String,
        val password: String,
        val remotePath: String,
    )

    private fun parseFtpUri(raw: String): ParsedFtpUri {
        val uri = URI(raw)
        val host = uri.host ?: error("URL FTP sin host: $raw")
        val port = if (uri.port > 0) uri.port else 21
        val userInfo = uri.rawUserInfo
        val (user, pass) = if (!userInfo.isNullOrBlank()) {
            val parts = userInfo.split(":", limit = 2)
            URLDecoder.decode(parts[0], "UTF-8") to URLDecoder.decode(parts.getOrElse(1) { "" }, "UTF-8")
        } else {
            "anonymous" to "oz@retrorom.local"
        }
        val path = uri.path?.takeIf { it.isNotBlank() } ?: error("URL FTP sin ruta: $raw")
        return ParsedFtpUri(host, port, user, pass, path)
    }

    /** Minimal RFC 959 FTP client supporting SIZE, REST, PASV and ranged RETR. */
    private class FtpRangeClient(
        private val host: String,
        private val port: Int,
        private val connectTimeoutMs: Int,
        private val readTimeoutMs: Int,
    ) : Closeable {
        private var socket: Socket? = null
        private var reader: BufferedReader? = null
        private var writer: BufferedWriter? = null

        fun connectAndLogin(username: String, password: String) {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), connectTimeoutMs)
            s.soTimeout = readTimeoutMs
            socket = s
            reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
            val greet = readReply()
            if (greet.first >= 400) throw IOException("FTP rechazó conexión (${greet.second})")
            val uReply = sendCommand("USER $username")
            if (uReply.first == 331) {
                val pReply = sendCommand("PASS $password")
                if (pReply.first >= 400) throw IOException("FTP credenciales rechazadas (${pReply.second})")
            } else if (uReply.first >= 400) {
                throw IOException("FTP USER rechazado (${uReply.second})")
            }
            val typeReply = sendCommand("TYPE I")
            if (typeReply.first >= 400) throw IOException("FTP TYPE I falló (${typeReply.second})")
        }

        fun size(remotePath: String): Long {
            val res = sendCommand("SIZE $remotePath")
            if (res.first != 213) return -1L
            return res.second.substringAfter(' ').trim().toLongOrNull() ?: -1L
        }

        fun supportsRest(): Boolean {
            val res = sendCommand("REST 0")
            return res.first == 350
        }

        suspend fun retrRange(
            remotePath: String,
            offset: Long,
            maxBytes: Long?,
            onBytes: suspend (ByteArray, Int) -> Boolean,
        ) {
            val (dataHost, dataPort) = enterPassive()
            if (offset > 0L) {
                val rest = sendCommand("REST $offset")
                if (rest.first >= 400) throw IOException("FTP REST $offset rechazado (${rest.second})")
            }
            Socket().use { data ->
                data.connect(InetSocketAddress(dataHost, dataPort), connectTimeoutMs)
                data.soTimeout = readTimeoutMs
                val cmd = sendCommand("RETR $remotePath")
                if (cmd.first >= 400) throw IOException("FTP RETR rechazado (${cmd.second})")
                BufferedInputStream(data.getInputStream(), STREAM_BUFFER_SIZE).use { input ->
                    val buf = ByteArray(STREAM_BUFFER_SIZE)
                    var remaining = maxBytes ?: Long.MAX_VALUE
                    while (remaining > 0L) {
                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                        val n = input.read(buf, 0, toRead)
                        if (n <= 0) break
                        remaining -= n
                        if (!onBytes(buf, n)) break
                    }
                }
            }
            // If we stopped early after reading an exact chunk, server may send 226 or 426; ignore 426 on partial close.
            runCatching { readReply() }
        }

        private fun enterPassive(): Pair<String, Int> {
            val res = sendCommand("PASV")
            if (res.first == 227) {
                val inside = res.second.substringAfter('(', "").substringBefore(')', "")
                val parts = inside.split(',').mapNotNull { it.trim().toIntOrNull() }
                if (parts.size == 6) {
                    val ip = "${parts[0]}.${parts[1]}.${parts[2]}.${parts[3]}"
                    val p = parts[4] * 256 + parts[5]
                    return ip to p
                }
            }
            throw IOException("FTP PASV falló (${res.second})")
        }

        private fun sendCommand(cmd: String): Pair<Int, String> {
            val w = writer ?: throw IOException("FTP no conectado")
            w.write(cmd)
            w.write("\r\n")
            w.flush()
            return readReply()
        }

        private fun readReply(): Pair<Int, String> {
            val r = reader ?: throw IOException("FTP cerrado")
            val first = r.readLine() ?: throw IOException("Conexión FTP cerrada inesperadamente")
            val code = first.take(3).toIntOrNull() ?: throw IOException("Respuesta FTP inválida: $first")
            if (first.length >= 4 && first[3] == '-') {
                val endPrefix = "$code "
                val lines = StringBuilder(first)
                while (true) {
                    val next = r.readLine() ?: break
                    lines.append('\n').append(next)
                    if (next.startsWith(endPrefix)) break
                }
                return code to lines.toString()
            }
            return code to first
        }

        override fun close() {
            runCatching { writer?.write("QUIT\r\n"); writer?.flush() }
            runCatching { socket?.close() }
            socket = null
            reader = null
            writer = null
        }
    }

    companion object {
        private const val LOG_TAG = "OzSegmentedDl"
        const val DEFAULT_CHUNK_SIZE_BYTES = 4L * 1024L * 1024L
        const val DEFAULT_MIN_SEGMENTED_BYTES = 8L * 1024L * 1024L
        const val DEFAULT_MAX_TOTAL_WORKERS = 6
        const val DEFAULT_WORKERS_PER_SERVER = 3
        const val DEFAULT_IA_WORKERS_PER_SERVER = 2
        private const val STREAM_BUFFER_SIZE = 128 * 1024
        private const val PROGRESS_THROTTLE_MS = 250L
        private const val SAME_SERVER_STEAL_AFTER_MS = 4_000L
        private const val MAX_REDIRECTS = 6
        private const val HTTP_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36 OzRetroRom/0.6.0-beta.4"
    }
}
