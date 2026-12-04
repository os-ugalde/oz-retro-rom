package cl.gakuto.kizuna.ftp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.launch.PersistentRomLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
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

    suspend fun testTarget(target: FtpTargetConfig): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (target.host.isBlank()) return@withContext false to "Host vacío."
        runCatching {
            FtpClientSession(target.host.trim(), target.port).use { ftp ->
                ftp.connectAndLogin(target.username.ifBlank { "anonymous" }, target.password)
                val pwd = ftp.pwd()
                true to "Conexión FTP OK ($pwd)"
            }
        }.getOrElse { err ->
            false to (err.message ?: "No se pudo conectar a ${target.host}:${target.port}")
        }
    }

    fun enqueueGameTransfer(
        context: Context,
        preferences: AppPreferences,
        game: GameEntity,
        target: FtpTargetConfig,
        patchedLocalFile: File? = null,
    ): FtpTransferJob {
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

        val stored = PersistentRomLibrary(context, preferences, OzDatabase.get(context)).resolve(game)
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

            FtpClientSession(target.host.trim(), target.port).use { ftp ->
                activeSessions[jobId] = ftp
                try {
                ftp.connectAndLogin(target.username.ifBlank { "anonymous" }, target.password)
                val resolvedDir = ftp.ensureRemoteDir(remoteDir)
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
                    unit.openStream().buffered().use { input ->
                        ftp.stor(
                            remotePath = finalRemote,
                            input = input,
                            isCancelled = { isCancelled(jobId) },
                        ) { sent ->
                            sentForUnit = sent
                            val combined = completedBeforeCurrent + sent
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
                    val expectedBytes = if (unit.sizeBytes > 0L) unit.sizeBytes else sentForUnit
                    val remoteBytes = ftp.remoteSize(unit.fileName)
                    if (remoteBytes != null) {
                        if (expectedBytes > 0L && remoteBytes != expectedBytes) {
                            throw IOException("Verificación SIZE falló para ${unit.fileName}: enviado=$expectedBytes, remoto=$remoteBytes")
                        }
                        verifiedCount += 1
                    }
                    completedBeforeCurrent += expectedBytes
                }

                val summaryMsg = buildString {
                    append("Completado en ${target.name}")
                    if (units.size > 1) append(" (${units.size} archivos)")
                    if (verifiedCount == units.size && verifiedCount > 0) append(" · SIZE OK")
                }
                updateJob(jobId) {
                    it.copy(
                        remotePath = lastRemotePath,
                        totalBytes = if (aggregateTotal > 0L) aggregateTotal else completedBeforeCurrent,
                        transferredBytes = if (aggregateTotal > 0L) aggregateTotal else completedBeforeCurrent,
                        state = FtpTransferState.COMPLETE,
                        message = summaryMsg,
                    )
                }
                notifyProgress(context, jobId, "${game.title} enviado", summaryMsg, 100, ongoing = false)
                } finally {
                    activeSessions.remove(jobId)
                }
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

    /** Minimal pure-Kotlin RFC 959 FTP client with GoldHEN read-only `/` fallback. */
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
            sock.soTimeout = 30_000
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
        }

        fun pwd(): String {
            val r = sendCommand("PWD")
            val m = Regex("\"([^\"]+)\"").find(r.second)
            return m?.groupValues?.getOrNull(1) ?: "/"
        }

        fun ensureRemoteDir(rawDir: String): String {
            val cleaned = rawDir.trim().replace('\\', '/')
            if (cleaned.isBlank() || cleaned == "/") return "/"
            val candidates = mutableListOf<String>()
            if (cleaned.startsWith("/")) {
                candidates += cleaned
            } else {
                candidates += cleaned
                candidates += "/data/EmuSuNi/${cleaned.trimStart('/')}"
            }

            var lastErr: String = ""
            for (cand in candidates.distinct()) {
                val res = tryWalkOrCreate(cand)
                if (res.isSuccess) return cand
                lastErr = res.exceptionOrNull()?.message.orEmpty()
            }
            throw IOException(lastErr.ifBlank { "No se pudo abrir ni crear $cleaned en FTP." })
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
            isCancelled: () -> Boolean = { false },
            onProgress: (Long) -> Unit,
        ) {
            val (dataHost, dataPort) = enterPasv()
            val dataSock = Socket()
            activeDataSocket = dataSock
            dataSock.connect(InetSocketAddress(dataHost, dataPort), timeoutMs)
            dataSock.soTimeout = 30_000
            try {
                val leaf = remotePath.substringAfterLast('/')
                val storCmd = sendCommand("STOR $leaf")
                if (storCmd.first !in 100..199) {
                    throw IOException("FTP STOR rechazado (${storCmd.second})")
                }
                dataSock.getOutputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        if (isCancelled()) throw CancellationException("Transferencia FTP cancelada")
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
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
            if (res.first != 227) throw IOException("FTP PASV falló (${res.second})")
            val m = Regex("""\((\d+),(\d+),(\d+),(\d+),(\d+),(\d+)\)""").find(res.second)
                ?: throw IOException("Respuesta PASV inválida: ${res.second}")
            val g = m.groupValues
            // Use control host when PASV advertises 0.0.0.0 or internal NAT
            val advertised = "${g[1]}.${g[2]}.${g[3]}.${g[4]}"
            val targetHost = if (advertised == "0.0.0.0" || advertised.startsWith("127.")) host else advertised
            val targetPort = (g[5].toInt() shl 8) or g[6].toInt()
            return targetHost to targetPort
        }

        private fun sendCommand(cmd: String): Pair<Int, String> {
            val w = writer ?: throw IOException("FTP no conectado")
            w.write(cmd)
            w.write("\r\n")
            w.flush()
            return readReply()
        }

        private fun readReply(): Pair<Int, String> {
            val r = BufferedInputStream(socket?.getInputStream() ?: throw IOException("FTP cerrado"))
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
