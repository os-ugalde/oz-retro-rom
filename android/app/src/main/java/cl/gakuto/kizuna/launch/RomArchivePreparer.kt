package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.util.DiagnosticLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile

/**
 * Prepares downloaded ROM archives before an external RetroArch launch.
 *
 * ROMgi itself advertises automatic ZIP/7z extraction. Oz previously persisted a downloaded ZIP
 * unchanged for cartridge platforms and could then hand that archive to an externally launched
 * core. Mainline Snes9x documents .sfc/.smc/etc. as content extensions, not .zip, so this class
 * extracts the real cartridge ROM from a simple ZIP before persistence/launch.
 *
 * ZIP and 7z archives follow the same rules (native extensions, safe names, size limits checked
 * on the declared size and while copying). Arcade/FBNeo intentionally keeps its romset archive
 * intact. CUE + BIN discs of [CUE_BUNDLE_SYSTEMS] are extracted together (descriptor and every
 * referenced track); GDI is still rejected.
 */
object RomArchivePreparer {
    suspend fun prepare(
        game: GameEntity,
        downloaded: File,
        store: SessionFileStore,
        diagnostics: DiagnosticLogger.Session,
        onProgress: ((extractedBytes: Long, totalBytes: Long) -> Unit)? = null,
    ): File = withContext(Dispatchers.IO) {
        if (!downloaded.isFile) return@withContext downloaded
        if (isArchiveAsRomset(game.systemId)) return@withContext downloaded
        if (downloaded.extension.lowercase(Locale.ROOT) !in EXTRACTABLE_ARCHIVES) return@withContext downloaded

        val nativeExtensions = nativeExtensions(game.systemId)
        if (nativeExtensions.isEmpty()) return@withContext downloaded

        val extracted = prepareArchive(
            systemId = game.systemId,
            platform = game.platform,
            downloaded = downloaded,
            targetForName = store::file,
            onProgress = onProgress,
        )
        diagnostics.info(
            "ROM_ARCHIVE_EXTRACTED",
            "system=${game.systemId} archive=${downloaded.name} entry=${extracted.entryName} bytes=${extracted.file.length()}",
        )
        extracted.file
    }

    internal data class PreparedZipEntry(
        val entryName: String,
        val file: File,
        val companionFiles: List<File> = emptyList(),
    )

    private val CUE_FILE_REGEX = Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))

    /** Extracts referenced track filenames from a `.cue` descriptor (e.g. `FILE "Game (Track 1).bin" BINARY`). */
    internal fun parseCueReferencedFiles(cueText: String): List<String> =
        CUE_FILE_REGEX.findAll(cueText)
            .mapNotNull { match ->
                val raw = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
                raw.substringAfterLast('/').substringAfterLast('\\').takeIf { it.isNotBlank() }
            }
            .distinct()
            .toList()

    /** One file inside a ZIP or 7z archive, as declared by the archive's directory. */
    internal class ArchiveItem(val name: String, val size: Long, internal val handle: Any)

    /** The minimum both archive readers share: list the files and open one of them. */
    internal interface ArchiveReader : AutoCloseable {
        val kind: String
        val files: List<ArchiveItem>
        fun open(item: ArchiveItem): InputStream
    }

    private class ZipReader(file: File) : ArchiveReader {
        private val zip = ZipFile(file)
        override val kind = "ZIP"
        override val files = zip.entries().asSequence().filterNot { it.isDirectory }
            .map { ArchiveItem(it.name, it.size, it) }.toList()
        override fun open(item: ArchiveItem): InputStream = zip.getInputStream(item.handle as java.util.zip.ZipEntry)
        override fun close() = zip.close()
    }

    private class SevenZReader(file: File) : ArchiveReader {
        private val archive = SevenZFile.builder().setFile(file).get()
        override val kind = "7z"
        override val files = archive.entries.filter { !it.isDirectory && !it.isAntiItem && it.hasStream() }
            .map { ArchiveItem(it.name, it.size, it) }
        override fun open(item: ArchiveItem): InputStream = archive.getInputStream(item.handle as SevenZArchiveEntry)
        override fun close() = archive.close()
    }

    private fun openArchive(file: File): ArchiveReader =
        if (file.extension.equals("7z", ignoreCase = true)) SevenZReader(file) else ZipReader(file)

    /** Kept for callers and tests written before 7z support; ZIP and 7z share [prepareArchive]. */
    internal fun prepareZip(
        systemId: String,
        platform: String,
        downloaded: File,
        targetForName: (String) -> File,
    ): PreparedZipEntry = prepareArchive(systemId, platform, downloaded, targetForName = targetForName)

    /** Pure host-testable ZIP/7z contract used by the Android session-store adapter above. */
    internal fun prepareArchive(
        systemId: String,
        platform: String,
        downloaded: File,
        onProgress: ((extractedBytes: Long, totalBytes: Long) -> Unit)? = null,
        targetForName: (String) -> File,
    ): PreparedZipEntry {
        require(downloaded.isFile) { "El archivo comprimido descargado no existe." }
        return openArchive(downloaded).use { zip ->
            val kind = zip.kind
            val allFiles = zip.files
            val nativeExtensions = nativeExtensions(systemId)
            val candidates = allFiles.filter { entry ->
                val extension = entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                extension in nativeExtensions
            }

            require(candidates.isNotEmpty()) {
                "El $kind descargado no contiene una ROM compatible para $platform."
            }

            if (systemId in CUE_BUNDLE_SYSTEMS) {
                val cueEntries = allFiles.filter {
                    it.name.substringAfterLast('.', "").lowercase(Locale.ROOT) == "cue"
                }
                val binEntries = allFiles.filter {
                    it.name.substringAfterLast('.', "").lowercase(Locale.ROOT) == "bin"
                }
                if (cueEntries.size == 1 && binEntries.isNotEmpty()) {
                    return@use extractCueBinBundle(
                        zip = zip,
                        systemId = systemId,
                        cueEntry = cueEntries.single(),
                        binEntries = binEntries,
                        platform = platform,
                        downloaded = downloaded,
                        targetForName = targetForName,
                        onProgress = onProgress,
                    )
                }
                // A lone track or several descriptors can't be persisted as one playable disc.
                require(cueEntries.isEmpty() && binEntries.isEmpty()) {
                    "El $kind trae un disco CUE/BIN incompleto o con varios .cue para $platform. " +
                        "Oz conserva el archivo para revisión."
                }
            }

            if (systemId == "ps1") {
                // Single self-contained PS1 disc (CHD, ISO, PBP)
                require(
                    candidates.size == 1 &&
                        candidates.single().name.substringAfterLast('.', "").lowercase(Locale.ROOT) in
                        setOf("chd", "iso", "pbp") &&
                        allFiles.none {
                            it.name.substringAfterLast('.', "").lowercase(Locale.ROOT) in
                                setOf("cue", "bin", "gdi", "m3u")
                        },
                ) {
                    "El $kind PS1 debe contener un único disco CHD, ISO, PBP o un conjunto válido CUE + BIN. " +
                        "Oz conserva el archivo para revisión."
                }
            }

            val selected = candidates.maxWithOrNull(
                compareBy<ArchiveItem> { extensionPriority(it.name, systemId) }
                    .thenBy { it.size },
            ) ?: error("No se encontró una ROM válida dentro del $kind.")

            require(isSafeArchiveEntryName(selected.name)) {
                "El $kind contiene una ruta de archivo no válida."
            }

            val candidateExtensions = candidates
                .map { it.name.substringAfterLast('.', "").lowercase(Locale.ROOT) }
                .toSet()
            require(!requiresUnsupportedBundlePersistence(systemId, candidateExtensions)) {
                "El $kind contiene una imagen óptica multiarchivo (CUE/GDI + pistas). " +
                    "Oz todavía no puede persistir el conjunto completo de forma segura; " +
                    "elige una fuente CHD/ISO/CDI o un archivo propio."
            }

            // The old global 4 GiB limit rejected valid DVD9 images used by PS2/Wii.
            val maxBytes = extractionLimit(systemId)
            if (selected.size > 0L) {
                require(selected.size <= maxBytes) {
                    "La ROM dentro del $kind excede el límite de seguridad para $platform."
                }
            }

            val safeName = selected.name.substringAfterLast('/').substringAfterLast('\\')
            require(safeName.isNotBlank() && safeName != "." && safeName != "..") {
                "El $kind contiene un nombre de archivo no válido."
            }
            val target = targetForName(safeName)
            target.parentFile?.mkdirs()
            // Check StatFs against the exact uncompressed entry size declared by the archive directory.
            if (selected.size > 0L) {
                RomPayloadPolicy.requireSpace(
                    target.parentFile ?: downloaded.parentFile ?: File("."),
                    RomPayloadPolicy.requiredExtractionBytes(selected.size),
                )
            }
            var copied = 0L
            var lastEmitAt = 0L
            val extractBufSize = 64 * 1024
            zip.open(selected).buffered(extractBufSize).use { input ->
                FileOutputStream(target, false).buffered(extractBufSize).use { output ->
                    val buffer = ByteArray(extractBufSize)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        require(copied <= maxBytes) {
                            "La ROM extraída excede el límite de seguridad para $platform."
                        }
                        output.write(buffer, 0, read)
                        if (onProgress != null) {
                            val now = System.currentTimeMillis()
                            if (now - lastEmitAt >= 250L) {
                                lastEmitAt = now
                                onProgress(copied, selected.size)
                            }
                        }
                    }
                }
            }
            onProgress?.invoke(copied, selected.size.takeIf { it > 0L } ?: copied)
            val extractedExt = safeName.substringAfterLast('.', "")
            require(RomPayloadPolicy.isPlausibleSize(systemId, copied, extractedExt)) {
                "La ROM extraída está vacía o incompleta."
            }
            PreparedZipEntry(selected.name, target)
        }
    }

    fun needsNativeExtraction(systemId: String, extension: String): Boolean =
        !isArchiveAsRomset(systemId) && extension.lowercase(Locale.ROOT) in EXTRACTABLE_ARCHIVES &&
            nativeExtensions(systemId).isNotEmpty()

    /**
     * Platform Factory V1 — Shared Foundation Slice C: makes [MediaKind.ARCHIVE_AS_ROMSET] an
     * explicit runtime choke point instead of the historical `systemId == "arcade-fbneo"` literal.
     */
    internal fun isArchiveAsRomset(
        systemId: String,
        profile: PlatformMediaProfile? = PlatformMediaProfiles.forSystem(systemId),
    ): Boolean = profile?.let { it.mediaKind == MediaKind.ARCHIVE_AS_ROMSET } ?: (systemId == "arcade-fbneo")

    /**
     * Platform Factory V1: for a systemId with a registered [PlatformMediaProfile], that profile
     * is the sole source of truth for native extensions — never mixed with [legacyNativeExtensions]
     * for the same systemId. Every other systemId keeps its unchanged legacy table entry.
     */
    fun nativeExtensions(systemId: String): Set<String> =
        PlatformMediaProfiles.forSystem(systemId)?.nativeExtensions ?: legacyNativeExtensions(systemId)

    private fun legacyNativeExtensions(systemId: String): Set<String> = when (systemId.lowercase(Locale.ROOT)) {
        "gb" -> setOf("gb")
        "gbc" -> setOf("gbc", "gb")
        "fds" -> setOf("fds")
        "nds" -> setOf("nds")
        "dsi" -> setOf("nds", "dsi")
        "3ds", "n3ds" -> setOf("3ds", "cci")
        "psp" -> setOf("iso", "cso", "pbp", "chd")
        "master-system", "sms" -> setOf("sms", "bin")
        "game-gear", "gg" -> setOf("gg", "bin")
        "sega-32x", "32x" -> setOf("32x", "bin", "md")
        "ngp" -> setOf("ngp", "ngc")
        "ngpc" -> setOf("ngc", "ngp")
        "pc-engine", "pce" -> setOf("pce")
        "wonderswan" -> setOf("ws")
        "wonderswan-color" -> setOf("wsc", "ws")
        "atari-lynx", "lynx" -> setOf("lnx")
        "atari-2600" -> setOf("a26", "bin")
        "atari-5200" -> setOf("a52", "bin")
        "atari-7800" -> setOf("a78", "bin")
        "ps1", "psx" -> setOf("chd", "pbp", "iso", "cue", "bin")
        "ps2" -> setOf("iso", "chd", "cso", "gz", "bin")
        "gamecube", "gc" -> setOf("rvz", "iso", "gcm", "gcz", "ciso", "wia")
        "wii" -> setOf("rvz", "wbfs", "wia", "iso", "gcz", "ciso")
        "dreamcast", "dc" -> setOf("chd", "gdi", "cdi", "cue", "bin", "iso")
        "saturn" -> setOf("chd", "iso", "cue", "bin")
        "sega-cd", "segacd" -> setOf("chd", "cue", "bin", "iso")
        "pc-engine-cd" -> setOf("chd", "cue", "bin")
        "pc-fx" -> setOf("chd", "cue", "bin")
        else -> emptySet()
    }

    private fun extensionPriority(name: String, systemId: String): Int {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val preferred = PlatformMediaProfiles.forSystem(systemId)
            ?.let { it.preferredExtension ?: it.nativeExtensions.firstOrNull() }
            ?: legacyPreferredExtension(systemId)
        return if (extension == preferred) 2 else 1
    }

    private fun legacyPreferredExtension(systemId: String): String = when (systemId) {
        "gbc" -> "gbc"
        "ngpc" -> "ngc"
        "wonderswan-color" -> "wsc"
        "ps2" -> "iso"
        "gamecube", "wii" -> "rvz"
        else -> legacyNativeExtensions(systemId).firstOrNull().orEmpty()
    }

    private fun extractCueBinBundle(
        zip: ArchiveReader,
        systemId: String,
        cueEntry: ArchiveItem,
        binEntries: List<ArchiveItem>,
        platform: String,
        downloaded: File,
        onProgress: ((extractedBytes: Long, totalBytes: Long) -> Unit)? = null,
        targetForName: (String) -> File,
    ): PreparedZipEntry {
        require(isSafeArchiveEntryName(cueEntry.name)) { "El ${zip.kind} contiene una ruta CUE no válida." }
        binEntries.forEach { entry ->
            require(isSafeArchiveEntryName(entry.name)) { "El ${zip.kind} contiene una ruta BIN no válida." }
        }
        val maxBytes = extractionLimit(systemId)
        val declaredTotal = (listOf(cueEntry) + binEntries).sumOf { it.size.coerceAtLeast(0L) }
        if (declaredTotal > 0L) {
            require(declaredTotal <= maxBytes) {
                "El disco dentro del ${zip.kind} excede el límite de seguridad para $platform."
            }
        }

        val cueLeaf = cueEntry.name.substringAfterLast('/').substringAfterLast('\\')
        require(cueLeaf.isNotBlank() && cueLeaf != "." && cueLeaf != "..") {
            "El archivo CUE dentro del ${zip.kind} no tiene un nombre válido."
        }
        val probeTarget = targetForName(cueLeaf)
        val bundleDir = File(
            probeTarget.parentFile ?: downloaded.parentFile ?: File("."),
            cueLeaf.substringBeforeLast('.').replace(Regex("""[<>:"/\\|?*]"""), "_").ifBlank { "disc" },
        )
        bundleDir.mkdirs()

        if (declaredTotal > 0L) {
            RomPayloadPolicy.requireSpace(bundleDir, RomPayloadPolicy.requiredExtractionBytes(declaredTotal))
        }

        var cumulativeBytes = 0L
        var lastEmitAt = 0L
        val extractBufSize = 64 * 1024
        fun copyEntry(entry: ArchiveItem, destination: File) {
            zip.open(entry).buffered(extractBufSize).use { input ->
                FileOutputStream(destination, false).buffered(extractBufSize).use { output ->
                    val buffer = ByteArray(extractBufSize)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        cumulativeBytes += read
                        require(cumulativeBytes <= maxBytes) {
                            "La ROM extraída excede el límite de seguridad para $platform."
                        }
                        output.write(buffer, 0, read)
                        if (onProgress != null) {
                            val now = System.currentTimeMillis()
                            if (now - lastEmitAt >= 250L) {
                                lastEmitAt = now
                                onProgress(cumulativeBytes, declaredTotal)
                            }
                        }
                    }
                }
            }
        }

        val cueFile = File(bundleDir, cueLeaf)
        val extractedBins = mutableListOf<File>()
        try {
            copyEntry(cueEntry, cueFile)
            val cueText = cueFile.readText(Charsets.UTF_8)
            val referenced = parseCueReferencedFiles(cueText)

            binEntries.forEach { binEntry ->
                val binLeaf = binEntry.name.substringAfterLast('/').substringAfterLast('\\')
                require(binLeaf.isNotBlank() && binLeaf != "." && binLeaf != "..") {
                    "Una pista BIN dentro del ${zip.kind} no tiene nombre válido."
                }
                val binFile = File(bundleDir, binLeaf)
                copyEntry(binEntry, binFile)
                require(binFile.length() > 0L) { "La pista $binLeaf extraída está vacía." }
                extractedBins += binFile
            }

            if (referenced.isNotEmpty()) {
                val extractedNames = extractedBins.map { it.name.lowercase(Locale.ROOT) }.toSet()
                val missing = referenced.filterNot { it.lowercase(Locale.ROOT) in extractedNames }
                require(missing.isEmpty()) {
                    "Al ${zip.kind} le faltan pistas referenciadas por el .cue: ${missing.joinToString()}"
                }
            }
            require(extractedBins.isNotEmpty()) { "El ${zip.kind} no contiene pistas .bin válidas." }
        } catch (err: Throwable) {
            runCatching { cueFile.delete() }
            extractedBins.forEach { runCatching { it.delete() } }
            throw err
        }

        return PreparedZipEntry(cueEntry.name, cueFile, companionFiles = extractedBins)
    }

    internal fun requiresUnsupportedBundlePersistence(
        systemId: String,
        candidateExtensions: Set<String>,
    ): Boolean {
        if (systemId !in MULTI_FILE_OPTICAL_SYSTEMS) return false
        if (systemId in CUE_BUNDLE_SYSTEMS && "cue" in candidateExtensions && "gdi" !in candidateExtensions) {
            return false
        }
        return candidateExtensions.any { it in MULTI_FILE_DESCRIPTOR_EXTENSIONS }
    }

    internal fun isSafeArchiveEntryName(name: String): Boolean {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith('/') || DRIVE_PREFIX.containsMatchIn(normalized)) return false
        return normalized.split('/').none { segment -> segment.isBlank() || segment == "." || segment == ".." }
    }

    private fun extractionLimit(systemId: String): Long = when (systemId.lowercase(Locale.ROOT)) {
        "ps2", "wii" -> MAX_DVD_IMAGE_BYTES
        "gamecube", "gc" -> MAX_GAMECUBE_IMAGE_BYTES
        else -> MAX_GENERIC_ROM_BYTES
    }

    /**
     * Disc consoles whose CUE + BIN tracks Oz extracts and persists together (one folder per disc,
     * see PersistentRomLibrary). GDI stays unsupported.
     */
    internal val CUE_BUNDLE_SYSTEMS = setOf(
        "ps1", "psx", "sega-cd", "segacd", "pc-engine-cd", "pc-fx", "saturn", "dreamcast", "dc",
    )

    private val MULTI_FILE_OPTICAL_SYSTEMS = setOf(
        "ps1", "psx", "dreamcast", "dc", "saturn", "sega-cd", "segacd", "pc-engine-cd", "pc-fx",
    )
    private val MULTI_FILE_DESCRIPTOR_EXTENSIONS = setOf("cue", "gdi")
    private val DRIVE_PREFIX = Regex("^[A-Za-z]:")
    private val EXTRACTABLE_ARCHIVES = setOf("zip", "7z")

    private const val MAX_GENERIC_ROM_BYTES = 4L * 1024L * 1024L * 1024L
    private const val MAX_GAMECUBE_IMAGE_BYTES = 3L * 1024L * 1024L * 1024L
    private const val MAX_DVD_IMAGE_BYTES = 16L * 1024L * 1024L * 1024L
}
