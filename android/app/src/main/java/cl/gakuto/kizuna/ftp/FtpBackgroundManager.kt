package cl.gakuto.kizuna.ftp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.launch.PersistentRomLibrary
import cl.gakuto.kizuna.launch.RomPayloadPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class FtpUploadFileSpec(
    val fileName: String,
    val sizeBytes: Long,
    val openStream: () -> InputStream,
)

/**
 * Pure-Kotlin helper that orders multi-disc upload sets with all disc images first
 * and `.m3u` playlists last so target emulators see a complete set once `.m3u` lands.
 */
fun orderMultiDiscUploadNames(names: List<String>): List<String> {
    val distinct = names.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val discs = distinct.filterNot { it.endsWith(".m3u", ignoreCase = true) }
    val playlists = distinct.filter { it.endsWith(".m3u", ignoreCase = true) }
    return discs + playlists
}

/**
 * Pure-Kotlin RFC 959 FTP background transfer manager.
 *
 * Designed to stay out of the main game-launch path: sends local, multi-disc (+ `.m3u`),
 * or patched ROMs to EmuELEC/PS4/PS3/Switch asynchronously with cancel & `SIZE` verification.
 */
object FtpBackgroundManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val transferMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeSessions = ConcurrentHashMap<String, FtpClientSession>()
    private val cancelledJobIds = ConcurrentHashMap.newKeySet<String>()
    private val _jobs = MutableStateFlow<List<FtpTransferJob>>(emptyList())
    val jobs: StateFlow<List<FtpTransferJob>> = _jobs

    private const val CHANNEL_ID = "gamevault_ftp"

    /** Removes finished jobs (completed, unconfirmed, failed or cancelled) from the list. */
    fun clearFinished() {
        _jobs.update { list ->
            list.filter { it.state == FtpTransferState.QUEUED || it.state == FtpTransferState.UPLOADING }
        }
    }

    fun cancelTransfer(jobId: String) {
        cancelledJobIds.add(jobId)
        activeSessions.remove(jobId)?.abortSockets()
        activeJobs.remove(jobId)?.cancel(CancellationException("Transferencia FTP cancelada por el usuario"))
        updateJob(jobId) {
            if (it.state == FtpTransferState.QUEUED || it.state == FtpTransferState.UPLOADING) {
                it.copy(state = FtpTransferState.CANCELLED, message = "Cancelado por el usuario")
            } else {
                it
            }
        }
    }

    internal fun isCancelled(jobId: String): Boolean = cancelledJobIds.contains(jobId)

    /** Connects and opens (or creates) the games folder. Uploads nothing. */
    suspend fun testTarget(target: FtpTargetConfig): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (target.host.isBlank()) return@withContext false to "Falta la IP de la consola."
        runCatching {
            FtpClientSession(target.host.trim(), target.port).use { ftp ->
                ftp.connectAndLogin(target.username.ifBlank { "anonymous" }, target.password)
                if (target.basePath.isBlank()) {
                    true to "Conexión OK. Falta elegir la carpeta de juegos."
                } else {
                    val dir = ftp.ensureRemoteDir(target.basePath)
                    true to "Carpeta lista: $dir"
                }
            }
        }.getOrElse { err ->
            false to (err.message ?: "No se pudo conectar a ${target.host}:${target.port}")
        }
    }

    /** Folders inside [path] on the console, for the folder picker. */
    suspend fun listFolders(target: FtpTargetConfig, path: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            require(target.host.isNotBlank()) { "Falta la IP de la consola." }
            FtpClientSession(target.host.trim(), target.port).use { ftp ->
                ftp.connectAndLogin(target.username.ifBlank { "anonymous" }, target.password)
                ftp.listDirs(path.ifBlank { "/" })
            }
        }
    }

    fun enqueueGameTransfer(
        context: Context,
        preferences: AppPreferences,
        game: GameEntity,
        target: FtpTargetConfig,
        patchedLocalFile: File? = null,
    ): FtpTransferJob {
        require(target.host.isNotBlank()) { "${target.name}: falta la IP. Configúrala en Ajustes › Enviar a consola." }
        require(target.basePath.isNotBlank() || target.overrideFor(game.systemId).isNotBlank()) {
            "${target.name}: falta elegir la carpeta de juegos en Ajustes › Enviar a consola."
        }
        val appContext = context.applicationContext
        val jobId = "ftp-${UUID.randomUUID().toString().take(8)}"
        val remoteDir = target.resolveRemoteDir(game.systemId)
        val initialName = patchedLocalFile?.name ?: "${game.title}.${game.virtualExtension.ifBlank { "zip" }}"
        val initialJob = FtpTransferJob(
            jobId = jobId,
            gameId = game.id,
            title = game.title,
            targetName = target.name,
            remotePath = "$remoteDir/$initialName",
            totalBytes = patchedLocalFile?.length() ?: -1L,
            state = FtpTransferState.QUEUED,
            message = "En cola para ${target.name}",
        )
        _jobs.update { (listOf(initialJob) + it).take(25) }

        val job = scope.launch {
            try {
                transferMutex.withLock {
                    if (isCancelled(jobId)) return@withLock
                    runTransfer(appContext, preferences, game, target, jobId, patchedLocalFile)
                }
            } finally {
                activeJobs.remove(jobId)
            }
        }
        activeJobs[jobId] = job
        return initialJob
    }

    private suspend fun resolveUploadUnits(
        context: Context,
        preferences: AppPreferences,
        game: GameEntity,
        patchedLocalFile: File?,
    ): List<FtpUploadFileSpec> {
        if (patchedLocalFile != null && patchedLocalFile.isFile) {
            return listOf(
                FtpUploadFileSpec(
                    fileName = patchedLocalFile.name,
                    sizeBytes = patchedLocalFile.length(),
                    openStream = { patchedLocalFile.inputStream() },
                ),
            )
        }

        val library = PersistentRomLibrary(context, preferences, OzDatabase.get(context))
        val stored = library.resolve(game)
        if (stored != null && stored.members.isEmpty() && stored.displayName.endsWith(".cue", ignoreCase = true)) {
            val tracks = library.cueTracks(game, stored)
            if (tracks.isEmpty()) {
                throw IOException("No encontré las pistas .bin de ${stored.displayName} junto al .cue. Vuelve a descargar el juego.")
            }
            val units = tracks.map { track ->
                FtpUploadFileSpec(
                    fileName = track.displayName,
                    sizeBytes = track.bytes,
                    openStream = {
                        context.contentResolver.openInputStream(track.uri)
                            ?: throw IOException("No se pudo abrir ${track.displayName}.")
                    },
                )
            }
            // Tracks first, the .cue last: the console only sees a complete disc once the cue lands.
            return units + FtpUploadFileSpec(
                fileName = stored.displayName,
                sizeBytes = stored.bytes,
                openStream = {
                    context.contentResolver.openInputStream(stored.uri)
                        ?: throw IOException("No se pudo abrir ${stored.displayName}.")
                },
            )
        }
        if (stored != null && stored.members.isNotEmpty()) {
            val units = mutableListOf<FtpUploadFileSpec>()
            val seenUris = hashSetOf<String>()
            stored.members.sortedBy { it.discIndex }.forEach { member ->
                val uriStr = member.uri.toString()
                if (seenUris.add(uriStr)) {
                    val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, member.uri)
                    val name = member.displayName.ifBlank { doc?.name.orEmpty() }
                        .ifBlank { "${game.title}_d${member.discIndex}.${game.virtualExtension.ifBlank { "chd" }}" }
                    val size = member.bytes.takeIf { it > 0L } ?: doc?.length()?.takeIf { it > 0L } ?: -1L
                    units += FtpUploadFileSpec(
                        fileName = name,
                        sizeBytes = size,
                        openStream = {
                            context.contentResolver.openInputStream(member.uri)
                                ?: throw IOException("No se pudo abrir $name.")
                        },
                    )
                }
            }
            // Include .m3u playlist last when multi-disc
            val primaryUriStr = stored.uri.toString()
            if (seenUris.add(primaryUriStr)) {
                val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, stored.uri)
                val name = stored.displayName.ifBlank { doc?.name.orEmpty() }
                if (name.isNotBlank()) {
                    val size = stored.bytes.takeIf { it > 0L } ?: doc?.length()?.takeIf { it > 0L } ?: -1L
                    units += FtpUploadFileSpec(
                        fileName = name,
                        sizeBytes = size,
                        openStream = {
                            context.contentResolver.openInputStream(stored.uri)
                                ?: throw IOException("No se pudo abrir $name.")
                        },
                    )
                }
            }
            val orderedNames = orderMultiDiscUploadNames(units.map { it.fileName })
            val byName = units.associateBy { it.fileName }
            return orderedNames.mapNotNull { byName[it] }
        }

        val uriStr = game.contentUri?.takeIf { it.isNotBlank() }
            ?: error("Esta ROM no está descargada localmente en Android.")
        val uri = Uri.parse(uriStr)
        val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)
        val filename = doc?.name?.takeIf { it.isNotBlank() }
            ?: "${game.title}.${game.virtualExtension.ifBlank { "zip" }}"
        val size = doc?.length()?.takeIf { it > 0L } ?: -1L
        return listOf(
            FtpUploadFileSpec(
                fileName = filename,
                sizeBytes = size,
                openStream = {
                    context.contentResolver.openInputStream(uri)
                        ?: throw IOException("No se pudo abrir la ROM local.")
                },
            ),
        )
    }

    private suspend fun runTransfer(
        context: Context,
        preferences: AppPreferences,
        game: GameEntity,
        target: FtpTargetConfig,
        jobId: String,
        patchedLocalFile: File?,
    ) {
        val remoteDir = target.resolveRemoteDir(game.systemId)
        try {
            val units = resolveUploadUnits(context, preferences, game, patchedLocalFile)
            val invalidUnit = units.firstOrNull { unit ->
                val ext = unit.fileName.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
                val isDescriptor = ext == "m3u" || ext == "cue"
                !isDescriptor && unit.sizeBytes >= 0L && !RomPayloadPolicy.isPlausibleSize(game.systemId, unit.sizeBytes, ext)
            }
            if (invalidUnit != null) {
                throw IOException(
                    "La ROM local (${formatFtpBytes(invalidUnit.sizeBytes)}) está incompleta o dañada para ${game.platform}. Vuelve a descargarla antes de enviarla por FTP.",
                )
            }
            val aggregateTotal = if (units.all { it.sizeBytes > 0L }) units.sumOf { it.sizeBytes } else -1L
            val primaryName = units.last().fileName
            updateJob(jobId) {
                it.copy(
                    remotePath = "$remoteDir/$primaryName",
                    totalBytes = aggregateTotal,
                    state = FtpTransferState.UPLOADING,
                    message = "Conectando a ${target.host}:${target.port} (${units.size} archivo(s))…",
                )
            }
            notifyProgress(context, jobId, "Enviando ${game.title}", "Conectando con ${target.name}…", 5, ongoing = true)

            val powerManager = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wakeLock = runCatching {
                powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OzRetroRom:FtpTransfer")?.apply {
                    setReferenceCounted(false)
                    acquire(60L * 60L * 1000L)
                }
            }.getOrNull()
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val wifiLock = runCatching {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiManager?.createWifiLock(mode, "OzRetroRom:FtpTransfer")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            var session = FtpClientSession(target.host.trim(), target.port)
            activeSessions[jobId] = session
            try {
                val user = target.username.ifBlank { "anonymous" }
                session.connectAndLogin(user, target.password)
                // Reuse the console's folder if the games folder already has one (md, dc, pce…).
                val existing = if (target.usesExistingFolders && target.overrideFor(game.systemId).isBlank() &&
                    target.basePath.isNotBlank()
                ) runCatching { session.listDirs(target.basePath.trim()) }.getOrNull() else null
                val baseResolvedDir = session.ensureRemoteDir(target.resolveRemoteDir(game.systemId, existing))
                val resolvedDir = if (units.size > 1) {
                    val safeGameFolder = game.title
                        .replace(Regex("""[<>:"/\\|?*]"""), "_")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .ifBlank { game.id }
                    session.ensureRemoteDir("${baseResolvedDir.trimEnd('/')}/$safeGameFolder")
                } else {
                    baseResolvedDir
                }
                var completedBeforeCurrent = 0L
                var verifiedCount = 0
                var lastNotifyAt = 0L
                var lastRemotePath = "${resolvedDir.trimEnd('/')}/$primaryName"

                units.forEachIndexed { index, unit ->
                    if (isCancelled(jobId)) throw CancellationException("Transferencia FTP cancelada")
                    val finalRemote = "${resolvedDir.trimEnd('/')}/${unit.fileName}"
                    lastRemotePath = finalRemote
                    val fileLabel = if (units.size > 1) {
                        "Subiendo ${index + 1}/${units.size}: ${unit.fileName}"
                    } else {
                        "Subiendo a ${target.name}…"
                    }

                    var sentForUnit = 0L
                    var resumeOffset = 0L
                    var lastErr: IOException? = null
                    val maxAttempts = 3
                    for (attempt in 1..maxAttempts) {
                        if (isCancelled(jobId)) throw CancellationException("Transferencia FTP cancelada")
                        try {
                            sentForUnit = resumeOffset
                            unit.openStream().buffered(FTP_IO_BUFFER_BYTES).use { rawInput ->
                                if (resumeOffset > 0L) {
                                    skipFully(rawInput, resumeOffset)
                                }
                                session.stor(
                                    remotePath = finalRemote,
                                    input = rawInput,
                                    offset = resumeOffset,
                                    isCancelled = { isCancelled(jobId) },
                                ) { sentDelta ->
                                    sentForUnit = resumeOffset + sentDelta
                                    val combined = completedBeforeCurrent + sentForUnit
                                    updateJob(jobId) {
                                        it.copy(
                                            remotePath = finalRemote,
                                            transferredBytes = combined,
                                            message = fileLabel,
                                        )
                                    }
                                    val now = System.currentTimeMillis()
                                    if (now - lastNotifyAt > 900L) {
                                        lastNotifyAt = now
                                        val pct = if (aggregateTotal > 0L) ((combined * 100L) / aggregateTotal).toInt().coerceIn(0, 99) else 0
                                        notifyProgress(context, jobId, "Enviando ${game.title}", "${target.name} · $pct%", pct, ongoing = true)
                                    }
                                }
                            }
                            lastErr = null
                            break
                        } catch (io: IOException) {
                            if (isCancelled(jobId)) throw CancellationException("Transferencia FTP cancelada")
                            lastErr = io
                            Log.w("FtpBackgroundManager", "FTP STOR error attempt=$attempt/$maxAttempts file=${unit.fileName}: ${io.message}")
                            if (attempt >= maxAttempts) throw io

                            updateJob(jobId) {
                                it.copy(message = "Reconectando FTP (intento ${attempt + 1}/$maxAttempts)…")
                            }
                            notifyProgress(
                                context,
                                jobId,
                                "Enviando ${game.title}",
                                "Reconectando FTP (${attempt + 1}/$maxAttempts)…",
                                if (aggregateTotal > 0L) (((completedBeforeCurrent + sentForUnit) * 100L) / aggregateTotal).toInt().coerceIn(0, 99) else 0,
                                ongoing = true,
                            )
                            delay(1_200L * attempt)
                            runCatching { session.close() }
                            session = FtpClientSession(target.host.trim(), target.port)
                            activeSessions[jobId] = session
                            session.connectAndLogin(user, target.password)
                            session.ensureRemoteDir(resolvedDir)
                            val remoteBytes = runCatching { session.remoteSize(unit.fileName) }.getOrNull()
                            resumeOffset = if (
                                remoteBytes != null &&
                                unit.sizeBytes > 0L &&
                                remoteBytes in 1L until unit.sizeBytes
                            ) {
                                remoteBytes
                            } else {
                                0L
                            }
                        }
                    }
                    if (lastErr != null) throw lastErr

                    val expectedBytes = if (unit.sizeBytes > 0L) unit.sizeBytes else sentForUnit
                    if (unit.sizeBytes > 0L && sentForUnit != unit.sizeBytes) {
                        throw IOException("Se enviaron $sentForUnit de ${unit.sizeBytes} bytes de ${unit.fileName}.")
                    }
                    if (session.confirmUpload(unit.fileName, expectedBytes)) verifiedCount += 1
                    completedBeforeCurrent += expectedBytes
                }

                val confirmed = verifiedCount == units.size
                val shownDir = resolvedDir.trimEnd('/').ifBlank { "/" }
                val finalBytes = if (aggregateTotal > 0L) aggregateTotal else completedBeforeCurrent
                val summaryMsg = buildString {
                    append(if (confirmed) "Completado" else "Enviado sin confirmar")
                    if (finalBytes > 0L) append(" · ").append(formatFtpBytes(finalBytes))
                    if (units.size > 1) append(" (${units.size} archivos)")
                    append(" · ").append(shownDir)
                }
                updateJob(jobId) {
                    it.copy(
                        remotePath = lastRemotePath,
                        totalBytes = if (aggregateTotal > 0L) aggregateTotal else completedBeforeCurrent,
                        transferredBytes = if (aggregateTotal > 0L) aggregateTotal else completedBeforeCurrent,
                        state = if (confirmed) FtpTransferState.COMPLETE else FtpTransferState.UNVERIFIED,
                        message = summaryMsg,
                    )
                }
                notifyProgress(context, jobId, "${game.title} enviado", summaryMsg, 100, ongoing = false)
            } finally {
                activeSessions.remove(jobId)
                runCatching { session.close() }
                runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
            }
        } catch (_: CancellationException) {
            updateJob(jobId) { it.copy(state = FtpTransferState.CANCELLED, message = "Cancelado por el usuario") }
            notifyProgress(context, jobId, "FTP cancelado · ${game.title}", "Cancelado por el usuario", 0, ongoing = false)
        } catch (err: Throwable) {
            val msg = err.message ?: "Error en transferencia FTP"
            updateJob(jobId) { it.copy(state = FtpTransferState.ERROR, message = msg) }
            notifyProgress(context, jobId, "Fallo FTP · ${game.title}", msg, 0, ongoing = false)
        } finally {
            cancelledJobIds.remove(jobId)
        }
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val skipBuf = ByteArray(16 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = input.read(skipBuf, 0, minOf(skipBuf.size.toLong(), remaining).toInt())
                if (read < 0) throw IOException("No se pudo avanzar hasta offset $bytesToSkip")
                remaining -= read
            }
        }
    }

    private fun updateJob(jobId: String, transform: (FtpTransferJob) -> FtpTransferJob) {
        _jobs.update { list -> list.map { if (it.jobId == jobId) transform(it) else it } }
    }

    private fun notifyProgress(
        context: Context,
        jobId: String,
        title: String,
        text: String,
        pct: Int,
        ongoing: Boolean,
    ) {
        runCatching {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val existing = mgr.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    mgr.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "Transferencias FTP (Consolas)", NotificationManager.IMPORTANCE_LOW),
                    )
                }
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(title)
                .setContentText(text)
                .setOnlyAlertOnce(true)
                .setOngoing(ongoing)
                .setProgress(100, pct, ongoing && pct == 0)
                .build()
            mgr.notify(jobId.hashCode(), notif)
        }
    }

    /** Minimal pure-Kotlin RFC 959 FTP client (passive mode only). */
    internal class FtpClientSession(
        private val host: String,
        private val port: Int,
        private val timeoutMs: Int = 12_000,
    ) : AutoCloseable {
        private var socket: Socket? = null
        private var reader: BufferedReader? = null
        private var writer: BufferedWriter? = null

        fun connectAndLogin(username: String, password: String) {
            val sock = Socket()
            sock.connect(InetSocketAddress(host, port), timeoutMs)
            sock.soTimeout = 90_000
            sock.keepAlive = true
            sock.tcpNoDelay = true
            socket = sock
            reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
            val greet = readReply()
            if (greet.first >= 400) throw IOException("FTP rechazó conexión (${greet.second})")

            val uReply = sendCommand("USER $username")
            if (uReply.first == 331) {
                val pReply = sendCommand("PASS $password")
                if (pReply.first >= 400) throw IOException("FTP credenciales rechazadas (${pReply.second})")
            } else if (uReply.first >= 400) {
                throw IOException("FTP USER rechazado (${uReply.second})")
            }
            sendCommand("TYPE I")
            // Enable UTF-8 filenames on servers that support RFC 2640 (e.g. GoldHEN / vsftpd / FileZilla)
            runCatching { sendCommand("OPTS UTF8 ON") }
        }

        fun pwd(): String {
            val r = sendCommand("PWD")
            val m = Regex("\"([^\"]+)\"").find(r.second)
            return m?.groupValues?.getOrNull(1) ?: "/"
        }

        /**
         * Enters [rawDir], creating missing folders, and returns the folder the server reports.
         * Only the configured folder is ever used: if it fails, the send fails.
         */
        fun ensureRemoteDir(rawDir: String): String {
            val cleaned = rawDir.trim().replace('\\', '/')
            if (cleaned.isBlank() || cleaned == "/") {
                val root = sendCommand("CWD /")
                if (root.first >= 400) throw IOException("No pude abrir / en $host (${root.second})")
                return "/"
            }
            val result = tryWalkOrCreate(cleaned)
            if (result.isFailure) {
                val why = result.exceptionOrNull()?.message.orEmpty()
                throw IOException("No pude abrir ni crear $cleaned en $host. $why".trim())
            }
            return pwd().takeIf { it.startsWith("/") } ?: cleaned
        }

        private fun tryWalkOrCreate(dir: String): Result<Unit> = runCatching {
            val fullCwd = sendCommand("CWD $dir")
            if (fullCwd.first in 200..299) return@runCatching
            val isAbs = dir.startsWith("/")
            if (isAbs) sendCommand("CWD /")
            val parts = dir.trim('/').split('/').filter { it.isNotBlank() }
            var current = if (isAbs) "" else ""
            for (part in parts) {
                current = if (current.isEmpty() && !isAbs) part else "$current/$part"
                val step = sendCommand("CWD $part")
                if (step.first in 200..299) continue
                val mkd = sendCommand("MKD $part")
                if (mkd.first >= 500) {
                    val retry = sendCommand("CWD $part")
                    if (retry.first >= 400) error("FTP ${mkd.second} en '$part'")
                } else {
                    val enter = sendCommand("CWD $part")
                    if (enter.first >= 400) error("FTP ${enter.second} en '$part'")
                }
            }
        }

        fun stor(
            remotePath: String,
            input: InputStream,
            offset: Long = 0L,
            isCancelled: () -> Boolean = { false },
            onProgress: (Long) -> Unit,
        ) {
            val (dataHost, dataPort) = enterPasv()
            val dataSock = Socket()
            activeDataSocket = dataSock
            dataSock.connect(InetSocketAddress(dataHost, dataPort), timeoutMs)
            dataSock.soTimeout = 90_000
            dataSock.keepAlive = true
            dataSock.tcpNoDelay = true
            // Socket sendBufferSize is left to the OS so TCP auto-tuning keeps working on wired consoles.
            try {
                if (offset > 0L) {
                    val restCmd = sendCommand("REST $offset")
                    if (restCmd.first >= 400) {
                        throw IOException("FTP REST $offset rechazado (${restCmd.second})")
                    }
                }
                val leaf = remotePath.substringAfterLast('/')
                val storCmd = sendCommand("STOR $leaf")
                if (storCmd.first !in 100..199) {
                    throw IOException("FTP STOR rechazado (${storCmd.second})")
                }
                dataSock.getOutputStream().use { out ->
                    val buf = ByteArray(FTP_IO_BUFFER_BYTES)
                    var total = 0L
                    var lastReportedBytes = 0L
                    var lastReportedAtMs = System.currentTimeMillis()
                    while (true) {
                        if (isCancelled()) throw CancellationException("Transferencia FTP cancelada")
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
                        val now = System.currentTimeMillis()
                        if (total - lastReportedBytes >= FTP_PROGRESS_MIN_BYTES ||
                            now - lastReportedAtMs >= FTP_PROGRESS_MIN_INTERVAL_MS
                        ) {
                            lastReportedBytes = total
                            lastReportedAtMs = now
                            onProgress(total)
                        }
                    }
                    if (total > lastReportedBytes) {
                        onProgress(total)
                    }
                    out.flush()
                }
            } finally {
                activeDataSocket = null
                runCatching { dataSock.close() }
            }
            val done = readReply()
            if (done.first >= 400) throw IOException("FTP transferencia incompleta (${done.second})")
        }

        /**
         * Checks [leafName] landed in the current folder: by `SIZE` when the server has it (a
         * different size is an error), otherwise by finding the name in `NLST`. False means the
         * server could not confirm it either way.
         */
        fun confirmUpload(leafName: String, expectedBytes: Long): Boolean {
            val remoteBytes = remoteSize(leafName)
            if (remoteBytes != null) {
                if (expectedBytes > 0L && remoteBytes != expectedBytes) {
                    throw IOException("La consola tiene $remoteBytes bytes de $leafName; se enviaron $expectedBytes.")
                }
                return true
            }
            return listNames().any { it.substringAfterLast('/') == leafName }
        }

        /** Names in the current folder (`NLST`); empty when the server refuses to list. */
        fun listNames(): List<String> = runCatching {
            readDataLines("NLST").map { it.trim() }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        /** Sub-folders of [dir] from a Unix-style `LIST`. */
        fun listDirs(dir: String): List<String> {
            val cwd = sendCommand("CWD $dir")
            if (cwd.first >= 400) throw IOException("No pude abrir $dir en $host (${cwd.second})")
            return parseUnixListDirs(readDataLines("LIST"))
        }

        fun delete(leafName: String): Boolean = sendCommand("DELE $leafName").first in 200..299

        private fun readDataLines(command: String): List<String> {
            val (dataHost, dataPort) = enterPasv()
            val dataSock = Socket()
            dataSock.connect(InetSocketAddress(dataHost, dataPort), timeoutMs)
            dataSock.soTimeout = 30_000
            val lines = try {
                val start = sendCommand(command)
                if (start.first !in 100..199) {
                    // Some servers answer an empty folder with 450/550 straight away.
                    if (start.first in 200..299) return emptyList()
                    throw IOException("FTP $command rechazado (${start.second})")
                }
                dataSock.getInputStream().bufferedReader(Charsets.UTF_8).readLines()
            } finally {
                runCatching { dataSock.close() }
            }
            val done = readReply()
            if (done.first >= 400) throw IOException("FTP $command incompleto (${done.second})")
            return lines
        }

        /** Queries RFC 3659 `SIZE` for [leafName] in the current directory; returns null if unsupported. */
        fun remoteSize(leafName: String): Long? = runCatching {
            val reply = sendCommand("SIZE $leafName")
            if (reply.first == 213) {
                reply.second.substringAfter("213", "").trim().toLongOrNull()
            } else {
                null
            }
        }.getOrNull()

        private fun enterPasv(): Pair<String, Int> {
            val res = sendCommand("PASV")
            if (res.first == 227) {
                parsePasvReply(res.second, host)?.let { return it }
            }
            val epsv = sendCommand("EPSV")
            if (epsv.first == 229) {
                parseEpsvPort(epsv.second)?.let { port -> return host to port }
            }
            throw IOException("FTP PASV/EPSV falló (${res.second})")
        }

        private fun sendCommand(cmd: String): Pair<Int, String> {
            val w = writer ?: throw IOException("FTP no conectado")
            w.write(cmd)
            w.write("\r\n")
            w.flush()
            return readReply()
        }

        private fun readReply(): Pair<Int, String> {
            if (socket == null) throw IOException("FTP cerrado")
            val sb = StringBuilder()
            var code = 0
            while (true) {
                val line = reader?.readLine() ?: throw IOException("Conexión FTP cerrada inesperadamente")
                sb.appendLine(line)
                if (line.length >= 3 && line.take(3).all(Char::isDigit)) {
                    code = line.take(3).toInt()
                    if (line.length == 3 || line[3] == ' ') break
                }
            }
            return code to sb.toString().trim()
        }

        @Volatile
        private var activeDataSocket: Socket? = null

        fun abortSockets() {
            runCatching { activeDataSocket?.close() }
            runCatching { socket?.close() }
        }

        override fun close() {
            runCatching { sendCommand("QUIT") }
            runCatching { activeDataSocket?.close() }
            runCatching { reader?.close() }
            runCatching { writer?.close() }
            runCatching { socket?.close() }
        }
    }
}

internal const val FTP_IO_BUFFER_BYTES = 256 * 1024
internal const val FTP_PROGRESS_MIN_BYTES = 512L * 1024L
internal const val FTP_PROGRESS_MIN_INTERVAL_MS = 250L

/** Parses RFC 959 PASV `(h1,h2,h3,h4,p1,p2)` falling back to [controlHost] for NAT/0.0.0.0. */
internal fun parsePasvReply(reply: String, controlHost: String): Pair<String, Int>? {
    val m = Regex("""\((\d+),(\d+),(\d+),(\d+),(\d+),(\d+)\)""").find(reply) ?: return null
    val g = m.groupValues
    val advertised = "${g[1]}.${g[2]}.${g[3]}.${g[4]}"
    val targetHost = if (advertised == "0.0.0.0" || advertised.startsWith("127.")) controlHost else advertised
    val targetPort = (g[5].toInt() shl 8) or g[6].toInt()
    return targetHost to targetPort
}

/** Parses RFC 2428 EPSV `(|||port|)` response. */
internal fun parseEpsvPort(reply: String): Int? =
    Regex("""\(\|\|\|(\d+)\|\)""").find(reply)?.groupValues?.getOrNull(1)?.toIntOrNull()

internal fun formatFtpBytes(bytes: Long): String = when {
    bytes < 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    bytes < 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

/** Folder names from Unix-style `LIST` lines (`drwxr-xr-x 1 user group 0 Jan 1 00:00 name`). */
internal fun parseUnixListDirs(lines: List<String>): List<String> =
    lines.mapNotNull { line ->
        val trimmed = line.trimEnd()
        if (!trimmed.startsWith("d")) return@mapNotNull null
        val parts = trimmed.split(Regex("\\s+"), limit = 9)
        parts.getOrNull(8)?.takeIf { it.isNotBlank() && it != "." && it != ".." }
    }.distinct().sorted()
