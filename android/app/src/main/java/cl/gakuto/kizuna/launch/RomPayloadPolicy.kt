package cl.gakuto.kizuna.launch

import android.os.StatFs
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipFile

/**
 * Shared download & payload validation policy:
 * - Per-console inclusive (`>=`) minimum ROM sizes (supporting 2-4 KB Atari 2600 & tiny .scummvm).
 * - Single source of truth for preferred/native ROM extensions per systemId.
 * - HTML response / saved web page detection (Content-Type + magic bytes).
 * - Real StatFs free-space calculation (including reading uncompressed size from ZIP central directory).
 * - Optional SHA-1 / CRC32 integrity verification when catalog metadata provides a hash.
 */
object RomPayloadPolicy {
    private const val DEFAULT_MIN_BYTES = 4_096L
    private const val LARGE_SYSTEM_MIN_BYTES = 8_192L
    private const val MIN_SPACE_MARGIN_BYTES = 32L * 1024L * 1024L
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z", "rar")

    private val LARGE_PAYLOAD_SYSTEMS = setOf(
        "snes", "n64", "n64dd", "genesis", "sega-32x", "32x",
        "nds", "dsi", "3ds", "n3ds",
        "ps1", "psx", "ps2", "psp",
        "sega-cd", "segacd", "saturn", "dreamcast", "dc",
        "pc-engine-cd", "pc-fx", "gamecube", "gc", "wii",
        "atari-jaguar", "amiga",
    )

    /** Hardware-grounded minimum sizes used when filtering real remote catalog files (e.g. Internet Archive). */
    private val CATALOG_HARDWARE_MIN_BYTES: Map<String, Long> = mapOf(
        "scummvm" to 1L,
        "commodore-64" to 1_024L,
        "atari-2600" to 2_048L,
        "atari2600" to 2_048L,
        "atari-5200" to 4_096L,
        "arcade-fbneo" to 4_096L,
        "arcade" to 4_096L,
        "colecovision" to 8_192L,
        "msx" to 8_192L,
        "pokemon-mini" to 8_192L,
        "nes" to 16_384L,
        "atari-7800" to 16_384L,
        "msx2" to 16_384L,
        "gb" to 32_768L,
        "gbc" to 32_768L,
        "gba" to 32_768L,
        "master-system" to 32_768L,
        "sms" to 32_768L,
        "game-gear" to 32_768L,
        "gg" to 32_768L,
        "fds" to 65_500L,
        "atari-lynx" to 65_536L,
        "virtual-boy" to 65_536L,
        "genesis" to 131_072L,
        "pc-engine" to 131_072L,
        "wonderswan" to 131_072L,
        "nds" to 131_072L,
        "dsi" to 131_072L,
        "snes" to 262_144L,
        "wonderswan-color" to 524_288L,
        "ngp" to 524_288L,
        "ngpc" to 524_288L,
        "amiga" to 901_120L,
        "n64" to 4_194_304L,
        "n64dd" to 1_048_576L,
        "3ds" to 1_048_576L,
        "sega-32x" to 1_048_576L,
        "atari-jaguar" to 1_048_576L,
        "ps1" to 1_048_576L,
        "psx" to 1_048_576L,
        "ps2" to 1_048_576L,
        "psp" to 1_048_576L,
        "sega-cd" to 1_048_576L,
        "saturn" to 1_048_576L,
        "dreamcast" to 1_048_576L,
        "dc" to 1_048_576L,
        "pc-engine-cd" to 1_048_576L,
        "pc-fx" to 1_048_576L,
        "gamecube" to 1_048_576L,
        "gc" to 1_048_576L,
        "wii" to 1_048_576L,
    )

    /** Single canonical extension priority table for remote resolution and preparation. */
    fun preferredExtensions(systemId: String): List<String> = when (systemId.trim().lowercase(Locale.ROOT)) {
        "ps1", "psx" -> listOf("chd", "pbp", "iso")
        "ps2" -> listOf("chd", "iso")
        "psp" -> listOf("chd", "cso", "iso")
        // Own lists (NT-05): GameCube has no .wbfs, Wii has no .gcm; each console downloads only what its core opens.
        "gamecube", "gc" -> listOf("rvz", "iso", "gcm")
        "wii" -> listOf("rvz", "iso", "wbfs")
        "dreamcast", "dc", "saturn", "sega-cd", "segacd", "pc-engine-cd", "pc-fx" -> listOf("chd", "cdi", "iso")
        "nds" -> listOf("nds", "zip")
        "dsi" -> listOf("nds", "dsi", "zip")
        // No .cia: no engine opens an installable package (Azahar and the 3DS profile list none).
        "3ds", "n3ds" -> listOf("3ds", "cci", "zip")
        "n64" -> listOf("z64", "n64", "v64", "zip")
        "n64dd" -> listOf("ndd", "zip")
        "snes" -> listOf("sfc", "smc", "zip")
        "nes" -> listOf("nes", "zip")
        "fds" -> listOf("fds", "zip")
        "genesis" -> listOf("md", "bin", "gen", "zip")
        "master-system", "sms" -> listOf("sms", "zip")
        "game-gear", "gg" -> listOf("gg", "zip")
        "sega-32x", "32x" -> listOf("32x", "zip")
        "gba" -> listOf("gba", "zip")
        "gbc" -> listOf("gbc", "zip")
        "gb" -> listOf("gb", "zip")
        "pc-engine" -> listOf("pce", "zip")
        "atari-2600", "atari2600" -> listOf("a26", "bin", "zip")
        "atari-5200" -> listOf("a52", "bin", "zip")
        "atari-7800" -> listOf("a78", "bin", "zip")
        "atari-lynx" -> listOf("lnx", "zip")
        "atari-jaguar" -> listOf("j64", "jag", "zip")
        "wonderswan" -> listOf("ws", "zip")
        "wonderswan-color" -> listOf("wsc", "zip")
        "ngp" -> listOf("ngp", "zip")
        "ngpc" -> listOf("ngc", "zip")
        "colecovision" -> listOf("col", "rom", "zip")
        "commodore-64" -> listOf("d64", "t64", "prg", "crt", "zip")
        "amiga" -> listOf("adf", "lha", "zip")
        "msx", "msx2" -> listOf("rom", "mx1", "mx2", "dsk", "zip")
        "pokemon-mini" -> listOf("min", "zip")
        "virtual-boy" -> listOf("vb", "zip")
        "scummvm" -> listOf("scummvm", "zip")
        "arcade-fbneo", "arcade" -> listOf("zip")
        else -> RomArchivePreparer.nativeExtensions(systemId).toList()
            .takeIf { it.isNotEmpty() }
            ?.plus("zip")
            ?: listOf("chd", "iso", "zip")
    }

    /** Inclusive (`>=`) minimum payload size for local validation. */
    fun minPayloadBytes(systemId: String?, extension: String? = null): Long {
        val sys = systemId?.trim()?.lowercase(Locale.ROOT)
        val ext = extension?.trim()?.lowercase(Locale.ROOT)
        if (sys == "scummvm" && ext == "scummvm") return 1L
        return when (sys) {
            "commodore-64" -> 1_024L
            "atari-2600", "atari2600", "a2600" -> 2_048L
            in LARGE_PAYLOAD_SYSTEMS -> LARGE_SYSTEM_MIN_BYTES
            else -> DEFAULT_MIN_BYTES
        }
    }

    /** Inclusive (`>=`) hardware minimum size for filtering remote catalog candidates (e.g. Internet Archive). */
    fun catalogMinPayloadBytes(systemId: String?): Long {
        val sys = systemId?.trim()?.lowercase(Locale.ROOT) ?: return DEFAULT_MIN_BYTES
        return CATALOG_HARDWARE_MIN_BYTES[sys] ?: DEFAULT_MIN_BYTES
    }

    fun isPlausibleSize(systemId: String?, length: Long, extension: String? = null): Boolean =
        length >= minPayloadBytes(systemId, extension)

    fun isPlausibleCatalogSize(systemId: String?, length: Long): Boolean =
        length >= catalogMinPayloadBytes(systemId)

    fun isHtmlContentType(contentType: String?): Boolean =
        contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT) in
            setOf("text/html", "application/xhtml+xml")

    fun looksLikeHtml(file: File): Boolean {
        if (!file.isFile || file.length() == 0L) return false
        val head = runCatching {
            file.inputStream().use { input ->
                val buffer = ByteArray(512)
                val read = input.read(buffer)
                if (read <= 0) return false
                buffer.copyOf(read)
            }
        }.getOrNull() ?: return false
        return looksLikeHtml(head)
    }

    fun looksLikeHtml(head: ByteArray): Boolean {
        var text = String(head, Charsets.ISO_8859_1)
        if (text.startsWith("\u00EF\u00BB\u00BF")) text = text.substring(3)
        text = text.trimStart().lowercase(Locale.ROOT)
        if (!text.startsWith("<")) return false
        return text.startsWith("<!doctype html") ||
            text.startsWith("<html") ||
            text.startsWith("<head") ||
            (text.startsWith("<?xml") && "<html" in text)
    }

    fun requireNotHtml(file: File, hostOrLabel: String = "La fuente") {
        if (looksLikeHtml(file)) {
            throw TransferFailureException(
                failure = TransferFailure.UnexpectedHtml(hostOrLabel),
                message = "$hostOrLabel entregó una página web en vez del juego (login, error o aviso del servidor). " +
                    "No se guardó nada; prueba otra fuente o revisa tu sesión.",
            )
        }
    }

    /**
     * Reads the total uncompressed bytes declared in a ZIP file's central directory.
     * Returns null if [zipFile] cannot be read or contains no entries with known sizes.
     */
    fun zipUncompressedBytes(zipFile: File): Long? {
        if (!zipFile.isFile) return null
        return runCatching {
            ZipFile(zipFile).use { zip ->
                var total = 0L
                var sawKnown = false
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.size > 0L) {
                        total += entry.size
                        sawKnown = true
                    }
                }
                if (sawKnown) total else null
            }
        }.getOrNull()
    }

    /**
     * Bytes required in staging before downloading:
     * - Non-archive: remaining bytes + 10% safety margin (minimum 32 MB).
     * - Archive (.zip/.7z/.rar): remaining bytes + expected archive size (or central-directory
     *   uncompressed size if known) + 10% safety margin.
     */
    fun requiredStagingBytes(
        expectedBytes: Long,
        alreadyDownloaded: Long,
        fileName: String?,
        knownUncompressedBytes: Long? = null,
    ): Long? {
        if (expectedBytes <= 0L) return null
        val remaining = (expectedBytes - alreadyDownloaded).coerceAtLeast(0L)
        val isArchive = fileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT) in ARCHIVE_EXTENSIONS
        val extractionNeed = when {
            knownUncompressedBytes != null && knownUncompressedBytes > 0L -> knownUncompressedBytes
            isArchive -> expectedBytes
            else -> 0L
        }
        val base = remaining + extractionNeed
        val margin = (base / 10L).coerceAtLeast(MIN_SPACE_MARGIN_BYTES)
        return base + margin
    }

    /** Bytes required to extract a known uncompressed ZIP entry (+ 10% margin, minimum 32 MB). */
    fun requiredExtractionBytes(uncompressedBytes: Long): Long? {
        if (uncompressedBytes <= 0L) return null
        val margin = (uncompressedBytes / 10L).coerceAtLeast(MIN_SPACE_MARGIN_BYTES)
        return uncompressedBytes + margin
    }

    /**
     * Free bytes on the volume that holds [directory] (or its nearest existing parent); null when
     * it cannot be read. Never throws.
     */
    fun freeBytes(directory: File): Long? {
        val dir = generateSequence(directory) { it.parentFile }.firstOrNull { it.exists() } ?: return null
        val stat = runCatching { StatFs(dir.path) }.getOrNull()
        // In JVM unit tests (returnDefaultValues=true), StatFs stubs return 0L for totalBytes; fall back to File.usableSpace.
        return when {
            stat != null && stat.totalBytes > 0L -> stat.availableBytes
            dir.totalSpace > 0L -> dir.usableSpace
            else -> null
        }
    }

    /** The one text for "the phone has no room": the download task and the game page say the same. */
    fun noSpaceMessage(requiredBytes: Long, freeBytes: Long): String =
        "No hay espacio suficiente: se necesitan ${formatBytes(requiredBytes)} libres y quedan " +
            "${formatBytes(freeBytes)}. Libera espacio y vuelve a intentar; lo ya descargado se conserva."

    /** The warning for a download that fits but may run short while OZ prepares and saves the game. */
    fun mayRunShortMessage(expectedBytes: Long, neededBytes: Long, freeBytes: Long): String =
        "Puede faltar espacio: este juego pesa ${formatBytes(expectedBytes)} y, mientras OZ lo prepara, " +
            "puede ocupar hasta ${formatBytes(neededBytes)}. Quedan ${formatBytes(freeBytes)} libres."

    fun requireSpace(directory: File, requiredBytes: Long?) {
        requiredBytes ?: return
        val free = freeBytes(directory) ?: return
        if (free < requiredBytes) {
            throw TransferFailureException(
                failure = TransferFailure.NoSpace,
                message = noSpaceMessage(requiredBytes, free),
            )
        }
    }

    /** What the phone's free space says about a download that has not started yet. */
    sealed interface SpaceCheck {
        /** Size or free space unknown: neither warn nor block. */
        data object Unknown : SpaceCheck

        data object Enough : SpaceCheck

        /** Enough to download, but the copy of the torrent and the final copy may not fit. */
        data class MayRunShort(val expectedBytes: Long, val neededBytes: Long, val freeBytes: Long) : SpaceCheck

        /** Not even enough to download: the same bytes the download task itself asks for. */
        data class NotEnough(val neededBytes: Long, val freeBytes: Long) : SpaceCheck
    }

    /**
     * Pure decision taken before a download is queued. [NotEnough] uses exactly the figure the
     * download task checks ([requiredStagingBytes], what is already downloaded discounted), so
     * nothing that downloads today is stopped here. The full need adds the final copy to the
     * games folder and, for a torrent, the copy made from the torrent cache; between the two
     * figures the download goes on with a warning. There is no size limit.
     */
    fun spacePreflight(
        expectedBytes: Long,
        alreadyDownloaded: Long,
        fileName: String?,
        viaTorrent: Boolean,
        freeBytes: Long?,
    ): SpaceCheck {
        if (freeBytes == null || freeBytes < 0L) return SpaceCheck.Unknown
        val staging = requiredStagingBytes(expectedBytes, alreadyDownloaded, fileName) ?: return SpaceCheck.Unknown
        if (freeBytes < staging) return SpaceCheck.NotEnough(staging, freeBytes)
        val remaining = (expectedBytes - alreadyDownloaded).coerceAtLeast(0L)
        val full = staging + (if (viaTorrent) remaining else 0L) + expectedBytes
        return if (freeBytes < full) SpaceCheck.MayRunShort(expectedBytes, full, freeBytes) else SpaceCheck.Enough
    }

    /**
     * The same question for a game about to be queued by either download route (the game page and
     * [SessionActivity]): size from the source or the disc set, what an earlier task of the same
     * source already holds, and the free space where sessions are staged. Disk reads: call off the
     * main thread.
     */
    fun spacePreflight(
        context: android.content.Context,
        gameId: String,
        source: cl.gakuto.kizuna.data.AuthorizedSource,
        downloadSet: RomDownloadSet?,
    ): SpaceCheck {
        val expected = downloadSet?.totalSize?.takeIf { it > 0L } ?: source.expectedSize
        val previous = runCatching { RomDownloadTaskStore(context).get(gameId) }.getOrNull()
        val already = previous
            ?.takeIf { it.source == source && it.downloadSet?.signature == downloadSet?.signature && it.status != RomDownloadStatus.SUCCESS }
            ?.let { runCatching { RomDownloadTaskStore(context).partialBytes(it) }.getOrDefault(0L) }
            ?: 0L
        val sessions = File(context.getExternalFilesDir(null) ?: context.filesDir, "sessions")
        return spacePreflight(
            expectedBytes = expected,
            alreadyDownloaded = already,
            fileName = source.expectedFileName,
            viaTorrent = downloadSet?.items?.any { it.source.isMagnet } ?: source.isMagnet,
            freeBytes = freeBytes(sessions),
        )
    }

    /** Result and the three figures, without paths or names (diagnostics log). */
    fun describe(check: SpaceCheck): String = when (check) {
        SpaceCheck.Unknown -> "result=unknown"
        SpaceCheck.Enough -> "result=enough"
        is SpaceCheck.MayRunShort -> "result=may_run_short expected=${check.expectedBytes} needed=${check.neededBytes} free=${check.freeBytes}"
        is SpaceCheck.NotEnough -> "result=not_enough needed=${check.neededBytes} free=${check.freeBytes}"
    }

    /**
     * Verifies [file] against catalog-provided SHA-1 and/or CRC32 when present.
     * Throws [TransferFailureException] with [TransferFailure.HashMismatch] on mismatch.
     */
    fun verifyExpectedHash(
        file: File,
        expectedSha1: String? = null,
        expectedCrc32: String? = null,
    ) {
        val cleanSha1 = expectedSha1?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.length == 40 }
        val cleanCrc32 = expectedCrc32?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.length == 8 }
        if (cleanSha1 == null && cleanCrc32 == null) return

        val sha1Digest = if (cleanSha1 != null) MessageDigest.getInstance("SHA-1") else null
        val crc32 = if (cleanCrc32 != null) CRC32() else null
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                sha1Digest?.update(buffer, 0, read)
                crc32?.update(buffer, 0, read)
            }
        }
        if (sha1Digest != null && cleanSha1 != null) {
            val actual = sha1Digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != cleanSha1) {
                throw TransferFailureException(
                    failure = TransferFailure.HashMismatch("SHA-1", cleanSha1, actual),
                    message = "La descarga falló la verificación de integridad (SHA-1 no coincide). " +
                        "Se descartó el archivo para evitar una ROM corrupta.",
                )
            }
        }
        if (crc32 != null && cleanCrc32 != null) {
            val actual = "%08x".format(crc32.value)
            if (actual != cleanCrc32) {
                throw TransferFailureException(
                    failure = TransferFailure.HashMismatch("CRC32", cleanCrc32, actual),
                    message = "La descarga falló la verificación de integridad (CRC32 no coincide). " +
                        "Se descartó el archivo para evitar una ROM corrupta.",
                )
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(Locale.US, "%.1f GB", mb / 1024.0)
        else String.format(Locale.US, "%.0f MB", mb)
    }
}
