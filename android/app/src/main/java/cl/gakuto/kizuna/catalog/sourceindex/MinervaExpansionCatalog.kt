package cl.gakuto.kizuna.catalog.sourceindex

import android.content.Context
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.DownloadSourceCandidate
import cl.gakuto.kizuna.launch.DownloadSourcePlan
import cl.gakuto.kizuna.launch.LogicalDownloadIdentity
import cl.gakuto.kizuna.util.CatalogFilters
import cl.gakuto.kizuna.util.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Offline MiNERVA Expansion catalog reader for Android, matching Windows Hub's `python-hub/app/minerva.py`.
 * Reads `assets/source-index/minerva-expansion.json.gz.bin` (PS1 Redump 11,170 titles, N64 1,290 titles,
 * Arcade FBNeo 8,033 sets) so Android can resolve and download the exact same MiNERVA sources as Windows.
 */
internal object MinervaExpansionCatalog {
    private const val SHARD_ASSET = "source-index/minerva-expansion.json.gz.bin"

    internal data class Entry(
        val platform: String,
        val infoHash: String,
        val directory: String,
        val fileIndex: Int,
        val filename: String,
        val title: String,
        val edition: String,
        val size: Long,
        val normalizedTitle: String,
        val normalizedFilename: String,
    ) {
        val exactFullPath: String
            get() = if (directory.isNotBlank()) "$directory/$filename" else filename

        fun candidateId(): String {
            val raw = "minerva\u0000$platform\u0000$infoHash\u0000$fileIndex\u0000$exactFullPath"
            return MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

        fun toAuthorizedSource(): AuthorizedSource {
            val magnet = buildString {
                append("magnet:?xt=urn:btih:").append(infoHash.lowercase(Locale.ROOT))
                append("&dn=").append(URLEncoder.encode(title.ifBlank { filename }, Charsets.UTF_8.name()))
                TRACKERS.forEach { tr ->
                    append("&tr=").append(URLEncoder.encode(tr, Charsets.UTF_8.name()))
                }
            }
            return AuthorizedSource(
                value = magnet,
                expectedFileName = filename,
                expectedSize = size,
                torrentFileIndex = fileIndex,
                torrentFilePath = exactFullPath,
                sourceLabel = "MiNERVA",
            )
        }

        fun toSourcePlan(gameId: String): DownloadSourcePlan {
            val source = toAuthorizedSource()
            return DownloadSourcePlan(
                logicalIdentity = LogicalDownloadIdentity.forTask(gameId, detectRegion(), filename, size),
                candidates = listOf(DownloadSourceCandidate(identity = candidateId(), source = source)),
                selectedCandidateIndex = 0,
            )
        }

        fun detectRegion(): String {
            val blob = "$edition $filename".lowercase(Locale.ROOT)
            return when {
                "world" in blob -> "World"
                "usa" in blob -> "USA"
                "europe" in blob -> "Europe"
                "japan" in blob -> "Japan"
                "spain" in blob -> "Spain"
                else -> "Unknown"
            }
        }
    }

    @Volatile
    private var cachedByPlatform: Map<String, List<Entry>>? = null

    fun supportsSystem(systemId: String?): Boolean = normalizePlatform(systemId) != null

    private fun normalizePlatform(systemId: String?): String? = when (systemId?.trim()?.lowercase(Locale.ROOT)) {
        "ps1", "psx" -> "ps1"
        "n64" -> "n64"
        "arcade", "arcade-fbneo", "fbneo" -> "arcade"
        else -> null
    }

    suspend fun load(context: Context): Map<String, List<Entry>> = cachedByPlatform ?: withContext(Dispatchers.IO) {
        synchronized(this@MinervaExpansionCatalog) {
            cachedByPlatform ?: run {
                val jsonText = context.applicationContext.assets.open(SHARD_ASSET).use { raw ->
                    GZIPInputStream(raw).bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                val root = JSONObject(jsonText)
                val collections = root.optJSONArray("collections")
                val grouped = linkedMapOf<String, MutableList<Entry>>()
                if (collections != null) {
                    for (c in 0 until collections.length()) {
                        val col = collections.optJSONObject(c) ?: continue
                        val plat = col.optString("platform").trim().lowercase(Locale.ROOT)
                        val infoHash = col.optString("infoHash").trim()
                        val dir = col.optString("directory").trim()
                        val files = col.optJSONArray("files") ?: continue
                        if (plat.isBlank() || infoHash.isBlank()) continue
                        val bucket = grouped.getOrPut(plat) { ArrayList(files.length()) }
                        for (i in 0 until files.length()) {
                            val f = files.optJSONObject(i) ?: continue
                            val filename = f.optString("filename").trim()
                            if (filename.isBlank()) continue
                            val title = f.optString("title").trim().ifBlank { filename.substringBeforeLast('.') }
                            val edition = f.optString("edition").trim()
                            val fileIdx = f.optInt("index", i)
                            val size = f.optLong("size", 0L)
                            bucket += Entry(
                                platform = plat,
                                infoHash = infoHash,
                                directory = dir,
                                fileIndex = fileIdx,
                                filename = filename,
                                title = title,
                                edition = edition,
                                size = size,
                                normalizedTitle = TextNormalizer.normalize(title),
                                normalizedFilename = filename.lowercase(Locale.ROOT),
                            )
                        }
                    }
                }
                grouped.also { cachedByPlatform = it }
            }
        }
    }

    /**
     * Resolves the best matching MiNERVA Expansion entry for [game], mirroring Windows Hub's
     * offline MiNERVA search + region preference ranking.
     */
    suspend fun resolveBest(
        context: Context,
        game: GameEntity,
        preferredRegion: String,
    ): Entry? = withContext(Dispatchers.IO) {
        val plat = normalizePlatform(game.systemId) ?: return@withContext null
        val pool = load(context)[plat].orEmpty()
        if (pool.isEmpty()) return@withContext null

        // Arcade exact romSet match takes top priority
        val romSet = game.romSet?.trim()?.lowercase(Locale.ROOT)
        if (plat == "arcade" && !romSet.isNullOrBlank()) {
            val exactArchive = "$romSet.zip"
            pool.firstOrNull { it.normalizedFilename == exactArchive }?.let { return@withContext it }
        }

        val cleanDisplay = CatalogFilters.displayTitle(game.title).ifBlank { game.title }
        val wantedNorm = TextNormalizer.normalize(cleanDisplay)
        val wantedTokens = wantedNorm.split(' ').filter { it.length >= 2 }
        if (wantedNorm.isBlank() || wantedTokens.isEmpty()) return@withContext null

        val prefReg = preferredRegion.trim().lowercase(Locale.ROOT)
        val candidates = pool.filter { entry ->
            entry.normalizedTitle == wantedNorm ||
                entry.normalizedTitle.startsWith(wantedNorm) ||
                wantedNorm.startsWith(entry.normalizedTitle) ||
                wantedTokens.all { tok -> tok in entry.normalizedTitle }
        }
        if (candidates.isEmpty()) return@withContext null

        candidates.sortedWith(
            compareByDescending<Entry> { it.normalizedTitle == wantedNorm }
                .thenByDescending {
                    val lower = "${it.edition} ${it.filename}".lowercase(Locale.ROOT)
                    !listOf("(demo", "(beta", "(proto", "(sample", "(unl").any { noise -> noise in lower }
                }
                .thenByDescending {
                    val reg = it.detectRegion().lowercase(Locale.ROOT)
                    when {
                        prefReg.isNotBlank() && prefReg in reg -> 4
                        "usa" in reg -> 3
                        "world" in reg -> 2
                        "europe" in reg -> 1
                        else -> 0
                    }
                }
                .thenByDescending {
                    val lower = it.filename.lowercase(Locale.ROOT)
                    "disc 1" in lower || "disc " !in lower
                }
                .thenBy { kotlin.math.abs(it.normalizedTitle.length - wantedNorm.length) },
        ).firstOrNull()
    }

    private val TRACKERS = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://bt1.archive.org:6969/announce",
        "udp://bt2.archive.org:6969/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://exodus.desync.com:6969/announce",
        "https://tracker.tamersunion.org:443/announce",
    )
}
