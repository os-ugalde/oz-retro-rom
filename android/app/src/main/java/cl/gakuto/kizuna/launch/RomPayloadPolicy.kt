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
        "gamecube", "gc", "wii" -> listOf("rvz", "iso", "wbfs", "gcm")
        "dreamcast", "dc", "saturn", "sega-cd", "segacd", "pc-engine-cd", "pc-fx" -> listOf("chd", "cdi", "iso")
        "nds", "dsi" -> listOf("nds", "dsi", "zip")
        "3ds", "n3ds" -> listOf("3ds", "cci", "cia", "zip")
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

    fun requireSpace(directory: File, requiredBytes: Long?) {
        requiredBytes ?: return
        val dir = generateSequence(directory) { it.parentFile }.firstOrNull { it.exists() } ?: return
        val stat = runCatching { StatFs(dir.path) }.getOrNull()
        // In JVM unit tests (returnDefaultValues=true), StatFs stubs return 0L for totalBytes; fall back to File.usableSpace.
        val free = when {
            stat != null && stat.totalBytes > 0L -> stat.availableBytes
            dir.totalSpace > 0L -> dir.usableSpace
            else -> return
        }
        if (free < requiredBytes) {
            throw TransferFailureException(
                failure = TransferFailure.NoSpace,
                message = "No hay espacio suficiente: se necesitan ${formatBytes(requiredBytes)} libres y quedan " +
                    "${formatBytes(free)}. Libera espacio y vuelve a intentar; lo ya descargado se conserva.",
            )
        }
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
