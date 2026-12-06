package cl.gakuto.kizuna.catalog.minerva

import cl.gakuto.kizuna.launch.DownloadSourcePlan
import cl.gakuto.kizuna.launch.LogicalDownloadIdentity
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/**
 * Where a console's games live inside MiNERVA. [collections] are exact folder names taken from
 * real MiNERVA paths (ROMgi's catalog lists them per link); [collectionRule] is used only for
 * consoles ROMgi doesn't know, and is always combined with an exact file-name match.
 */
internal data class MinervaSystem(
    val group: String,
    val collections: Set<String> = emptySet(),
    val collectionRule: ((String) -> Boolean)? = null,
) {
    fun accepts(collection: String): Boolean =
        collection in collections || collectionRule?.invoke(collection) == true
}

/**
 * MiNERVA's live catalog (`/v1/api/rom/search` + the record page) for single-file consoles:
 * cartridges, handhelds and computers. A game is accepted only when a MiNERVA file has exactly the
 * catalog's No-Intro name, so a wrong revision, region or a hack is never substituted. Disc
 * consoles stay with the offline MiNERVA shard and ROMgi, which keep multi-disc editions whole.
 *
 * Includes a bounded TTL cache ([cacheTtlMs]) so repeated lookups for the same title do not
 * hammer MiNERVA's API or stall the UI when re-entering a game page.
 */
internal class MinervaLiveCatalog(
    private val http: MinervaHttpClient = MinervaHttpClient(::minervaHttpGet),
    private val maxPages: Int = 2,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private data class CacheEntry(
        val match: Match?,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    data class Match(
        val systemId: String,
        val collection: String,
        val recordId: Long,
        val fileName: String,
        val size: Long,
        val region: String,
        val infoHash: String,
        val torrentFileIndex: Int,
        val torrentFilePath: String,
        val magnetUri: String,
        val sha1: String?,
        val crc32: String?,
    ) {
        fun toSourcePlan(gameId: String): DownloadSourcePlan {
            val source = cl.gakuto.kizuna.data.AuthorizedSource(
                value = magnetUri,
                expectedFileName = fileName,
                torrentFileIndex = torrentFileIndex,
                torrentFilePath = torrentFilePath,
                expectedSize = size,
                sourceLabel = "MiNERVA",
                expectedSha1 = sha1,
                expectedCrc32 = crc32,
            )
            return DownloadSourcePlan(
                logicalIdentity = LogicalDownloadIdentity.forTask(gameId, region, fileName, size),
                candidates = listOf(
                    cl.gakuto.kizuna.launch.DownloadSourceCandidate(
                        identity = stableMinervaIdentity(
                            MINERVA_PROVIDER, collection, infoHash, torrentFileIndex.toString(), torrentFilePath, size.toString(),
                        ),
                        source = source,
                    ),
                ),
            )
        }
    }

    fun supports(systemId: String, title: String): Boolean =
        systemId in SYSTEMS && !DISC_MARKER.containsMatchIn(title)

    fun clearCache() {
        cache.clear()
    }

    /**
     * The exact MiNERVA file for [title] (a No-Intro name, without extension), or null. [romName]
     * is the DAT's ROM file stem, accepted too when it differs from the title.
     */
    fun resolve(systemId: String, title: String, romName: String? = null): Match? {
        val system = SYSTEMS[systemId] ?: return null
        val wanted = title.trim()
        if (wanted.isBlank() || DISC_MARKER.containsMatchIn(wanted)) return null
        val normalizedRom = romName?.trim()?.takeIf(String::isNotBlank)
        val cacheKey = buildCacheKey(systemId, wanted, normalizedRom)
        val now = nowMillis()
        if (cacheTtlMs > 0L) {
            cache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let { return it.match }
        }

        val accepted = listOfNotNull(wanted, normalizedRom)
        val hits = mutableListOf<Pair<Long, String>>()
        for (page in 0 until maxPages) {
            val url = buildString {
                append(MINERVA_BASE_URL).append("/v1/api/rom/search?query=").append(urlEncode(searchQuery(wanted)))
                append("&group=").append(urlEncode(system.group))
                append("&offset=").append(page * PAGE_SIZE)
            }
            val rows = JSONArray(http.get(url))
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val fullPath = row.optString("full_path").removePrefix("./")
                val parts = fullPath.split('/')
                if (parts.size != 3 || parts[0] != system.group || !system.accepts(parts[1])) continue
                val stem = parts[2].substringBeforeLast('.')
                if (accepted.none { stem.equals(it, ignoreCase = true) }) continue
                hits += row.getLong("id") to fullPath
            }
            if (hits.isNotEmpty() || rows.length() < PAGE_SIZE) break
        }
        // Prefer the console's main collections; two equally good hits are ambiguous, so none wins.
        val ranked = hits.distinctBy { it.second }.sortedBy { (_, path) ->
            if (path.split('/')[1] in system.collections) 0 else 1
        }
        val best = ranked.firstOrNull()
        val runnerUp = ranked.getOrNull(1)
        val resolved = if (best == null || (runnerUp != null && rank(system, runnerUp.second) == rank(system, best.second))) {
            null
        } else {
            record(systemId, best.first, best.second)
        }
        if (cacheTtlMs > 0L) {
            if (cache.size >= MAX_CACHE_ENTRIES) {
                cache.entries.removeIf { it.value.expiresAtMs <= now }
                if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
            }
            cache[cacheKey] = CacheEntry(resolved, now + cacheTtlMs)
        }
        return resolved
    }

    private fun rank(system: MinervaSystem, path: String) = if (path.split('/')[1] in system.collections) 0 else 1

    private fun record(systemId: String, recordId: Long, fullPath: String): Match? {
        val html = http.get("$MINERVA_BASE_URL/rom?id=$recordId")
        val detail = extractDetailJson(html)?.let(::JSONObject) ?: return null
        val detailPath = detail.optString("full_path").removePrefix("./")
        val fileName = detail.optString("file_name")
        if (detailPath != fullPath || fileName != fullPath.substringAfterLast('/')) return null
        val magnet = MAGNET_HREF.find(html)?.groupValues?.get(1)?.replace("&amp;", "&")
            ?: detail.optString("magnet").takeIf { it.startsWith("magnet:") }
            ?: return null
        val infoHash = magnet.substringAfter("urn:btih:", "").substringBefore('&').lowercase(Locale.ROOT)
        if (!infoHash.matches(Regex("[a-f0-9]{40}"))) return null
        val size = detail.optLong("size", -1L).takeIf { it > 0 } ?: return null
        val fileIndex = detail.optInt("so_id", -1).takeIf { it >= 0 } ?: return null
        val torrentRoot = magnet.substringAfter("&dn=", "").substringBefore('&')
            .takeIf(String::isNotBlank)?.let { URLDecoder.decode(it, Charsets.UTF_8.name()) }
        return Match(
            systemId = systemId,
            collection = fullPath.substringBeforeLast('/'),
            recordId = recordId,
            fileName = fileName,
            size = size,
            region = detail.optString("region").ifBlank { "Unknown" },
            infoHash = infoHash,
            torrentFileIndex = fileIndex,
            torrentFilePath = torrentRoot?.let { "$it/$fullPath" } ?: fullPath,
            magnetUri = magnet,
            sha1 = detail.optional("sha1"),
            crc32 = detail.optional("crc32"),
        )
    }

    companion object {
        private const val PAGE_SIZE = 100
        private const val DEFAULT_CACHE_TTL_MS = 10L * 60L * 1_000L
        private const val MAX_CACHE_ENTRIES = 256
        private val MAGNET_HREF = Regex("<a\\s+id=\"magnet\"\\s+href=\"([^\"]+)\"")
        private val DISC_MARKER = Regex("\\(Disc \\d+\\)", RegexOption.IGNORE_CASE)

        /** Shared app-wide instance so lookups reuse the in-memory TTL cache. */
        val shared: MinervaLiveCatalog by lazy { MinervaLiveCatalog() }

        private fun buildCacheKey(systemId: String, title: String, romName: String?): String =
            "${systemId.lowercase(Locale.ROOT)}|${title.lowercase(Locale.ROOT)}|${romName?.lowercase(Locale.ROOT).orEmpty()}"

        /** The search API tokenises the query; punctuation only narrows it by accident. */
        internal fun searchQuery(title: String): String =
            title.replace(Regex("[()\\[\\],!&+:;]"), " ").replace(Regex("\\s+"), " ").trim()

        private fun noIntro(vararg collections: String) = MinervaSystem("No-Intro", collections.toSet())
        private fun noIntroRule(rule: (String) -> Boolean) = MinervaSystem("No-Intro", collectionRule = rule)

        /** OZ console id -> MiNERVA location. Exact folder names come from real MiNERVA paths. */
        internal val SYSTEMS: Map<String, MinervaSystem> = mapOf(
            "nes" to noIntro("Nintendo - Nintendo Entertainment System (Headered)"),
            "fds" to noIntro("Nintendo - Family Computer Disk System (FDS)"),
            "snes" to noIntro("Nintendo - Super Nintendo Entertainment System"),
            "n64" to noIntro("Nintendo - Nintendo 64 (BigEndian)"),
            "n64dd" to noIntro("Nintendo - Nintendo 64DD"),
            "gb" to noIntro("Nintendo - Game Boy"),
            "gbc" to noIntro("Nintendo - Game Boy Color"),
            "gba" to noIntro("Nintendo - Game Boy Advance"),
            "nds" to noIntro("Nintendo - Nintendo DS (Decrypted)"),
            "dsi" to noIntro("Nintendo - Nintendo DSi (Decrypted)", "Nintendo - Nintendo DSi (Digital) (CDN) (Decrypted)"),
            "pokemon-mini" to noIntro("Nintendo - Pokemon Mini"),
            "virtual-boy" to noIntro("Nintendo - Virtual Boy"),
            "master-system" to noIntro("Sega - Master System - Mark III"),
            "genesis" to noIntro("Sega - Mega Drive - Genesis"),
            "game-gear" to noIntro("Sega - Game Gear"),
            "sega-32x" to noIntro("Sega - 32X"),
            "pc-engine" to noIntro("NEC - PC Engine - TurboGrafx-16"),
            "atari-2600" to noIntro("Atari - Atari 2600"),
            "atari-5200" to noIntro("Atari - Atari 5200"),
            "atari-7800" to noIntro("Atari - Atari 7800 (A78)", "Atari - Atari 7800 (BIN)"),
            "atari-jaguar" to noIntro("Atari - Atari Jaguar (J64)"),
            "atari-lynx" to noIntro("Atari - Atari Lynx (LNX)"),
            "colecovision" to noIntro("Coleco - ColecoVision"),
            // Consoles ROMgi doesn't know: matched by console name inside No-Intro, plus the exact
            // file name. Private/aftermarket folders never win over an exact retail name tie.
            "wonderswan" to noIntroRule { it.contains("WonderSwan", true) && !it.contains("Color", true) },
            "wonderswan-color" to noIntroRule { it.contains("WonderSwan Color", true) },
            "ngp" to noIntroRule { it.contains("Neo Geo Pocket", true) && !it.contains("Color", true) },
            "ngpc" to noIntroRule { it.contains("Neo Geo Pocket Color", true) },
            "commodore-64" to noIntroRule { it.contains("Commodore 64", true) },
            "amiga" to noIntroRule { it.contains("Amiga", true) && !it.contains("CD", false) },
            "msx" to noIntroRule { it.contains("MSX", false) && !it.contains("MSX2", false) && !it.contains("Turbo", true) },
            "msx2" to noIntroRule { it.contains("MSX2", false) },
        )
    }
}
