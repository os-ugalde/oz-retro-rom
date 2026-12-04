package cl.gakuto.kizuna.catalog.sourceindex

import android.content.Context
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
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
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Direct Internet Archive ROM resolver for Android, matching Windows Hub's `python-hub/app/ia_client.py`.
 * Queries `archive.org/advancedsearch.php` + `archive.org/metadata/{id}/files` to obtain clean direct HTTPS
 * ROM downloads (CHD/ISO/PBP for PS1, ISO/CSO for PSP, RVZ/ISO for GC/Wii, NDS, ZIP, etc.).
 */
internal object InternetArchiveDirectResolver {

    internal data class ResolvedIaFile(
        val identifier: String,
        val title: String,
        val fileName: String,
        val downloadUrl: String,
        val size: Long,
        val region: String,
        val requiresAuth: Boolean,
        val sha1: String? = null,
        val crc32: String? = null,
    ) {
        fun toSourcePlan(gameId: String): DownloadSourcePlan {
            val source = AuthorizedSource(
                value = downloadUrl,
                expectedFileName = fileName,
                expectedSize = size,
                requiresInternetArchiveAuth = requiresAuth,
                sourceLabel = "Internet Archive",
                expectedSha1 = sha1,
                expectedCrc32 = crc32,
            )
            return DownloadSourcePlan(
                logicalIdentity = LogicalDownloadIdentity.forTask(gameId, region, fileName, size),
                candidates = listOf(DownloadSourceCandidate.from(source)),
                selectedCandidateIndex = 0,
            )
        }
    }

    internal val PLATFORM_TERMS = mapOf(
        "ps1" to "(\"PlayStation\" OR PS1 OR PSX OR \"Sony - PlayStation\")",
        "psx" to "(\"PlayStation\" OR PS1 OR PSX OR \"Sony - PlayStation\")",
        "ps2" to "(\"PlayStation 2\" OR PS2)",
        "psp" to "(PSP OR \"PlayStation Portable\")",
        "nds" to "(\"Nintendo DS\" OR NDS)",
        "dsi" to "(\"Nintendo DSi\" OR DSiWare)",
        "3ds" to "(\"Nintendo 3DS\" OR 3DS)",
        "n64" to "(\"Nintendo 64\" OR N64)",
        "n64dd" to "(\"Nintendo 64DD\" OR 64DD)",
        "gamecube" to "(GameCube OR \"Nintendo GameCube\")",
        "gc" to "(GameCube OR \"Nintendo GameCube\")",
        "wii" to "(Wii OR \"Nintendo Wii\")",
        "dreamcast" to "(Dreamcast)",
        "dc" to "(Dreamcast)",
        "saturn" to "(Saturn)",
        "sega-cd" to "(\"Sega CD\" OR \"Mega-CD\")",
        "segacd" to "(\"Sega CD\" OR \"Mega-CD\")",
        "sega-32x" to "(\"Sega 32X\" OR \"32X\")",
        "32x" to "(\"Sega 32X\" OR \"32X\")",
        "gb" to "(\"Game Boy\" AND NOT Advance AND NOT Color)",
        "gbc" to "(\"Game Boy Color\")",
        "gba" to "(\"Game Boy Advance\" OR GBA)",
        "snes" to "(\"Super Nintendo\" OR SNES)",
        "nes" to "(\"Nintendo Entertainment System\" OR NES)",
        "fds" to "(\"Famicom Disk System\" OR \"Family Computer Disk System\")",
        "genesis" to "(\"Genesis\" OR \"Mega Drive\")",
        "master-system" to "(\"Master System\")",
        "sms" to "(\"Master System\")",
        "game-gear" to "(\"Game Gear\")",
        "gg" to "(\"Game Gear\")",
        "pc-engine" to "(\"PC Engine\" OR TurboGrafx)",
        "pc-engine-cd" to "(\"PC Engine CD\" OR \"TurboGrafx-CD\")",
        "pc-fx" to "(\"PC-FX\")",
        "atari-2600" to "(\"Atari 2600\")",
        "atari-5200" to "(\"Atari 5200\")",
        "atari-7800" to "(\"Atari 7800\")",
        "atari-lynx" to "(\"Atari Lynx\" OR Lynx)",
        "atari-jaguar" to "(\"Atari Jaguar\")",
        "wonderswan" to "(WonderSwan)",
        "wonderswan-color" to "(\"WonderSwan Color\")",
        "ngp" to "(\"Neo Geo Pocket\")",
        "ngpc" to "(\"Neo Geo Pocket Color\")",
        "colecovision" to "(ColecoVision)",
        "commodore-64" to "(\"Commodore 64\" OR C64)",
        "amiga" to "(Amiga)",
        "msx" to "(MSX)",
        "msx2" to "(MSX2)",
        "pokemon-mini" to "(\"Pokemon Mini\" OR \"Pokémon Mini\")",
        "virtual-boy" to "(\"Virtual Boy\")",
        "scummvm" to "(ScummVM)",
        "arcade-fbneo" to "(MAME OR collection:internetarcade OR FBNeo OR Arcade)",
        "arcade" to "(MAME OR collection:internetarcade OR FBNeo OR Arcade)",
    )

    private val NON_ROM_WORDS = listOf(
        "holder", "stand ", "3d print", "thingiverse", ".stl", "soundtrack",
        "ost ", "manual", "strategy guide", "tas wip", "boxart", "commercial",
        "magazine", "demo disc", "sampler",
    )

    private val IGNORED_EXTS = setOf(
        "xml", "sqlite", "torrent", "png", "jpg", "jpeg", "gif", "webp",
        "txt", "log", "json", "md5", "sha1", "sha256", "sfv", "nfo", "pdf", "mp3", "mp4",
    )

    private fun preferredExtensionsFor(systemId: String): List<String> =
        cl.gakuto.kizuna.launch.RomPayloadPolicy.preferredExtensions(systemId)

    suspend fun resolveBest(
        context: Context,
        game: GameEntity,
        preferredRegion: String,
    ): ResolvedIaFile? = withContext(Dispatchers.IO) {
        val sys = game.systemId.trim().lowercase(Locale.ROOT)
        val term = PLATFORM_TERMS[sys] ?: return@withContext null
        val cleanTitle = CatalogFilters.displayTitle(game.title).ifBlank { game.title }
        // Strip Lucene operators (especially '-' which means NOT in Archive.org search!)
        val safeQuery = cleanTitle
            .replace(Regex("""["()\[\]:/\\\-–—+!&|]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (safeQuery.length < 2) return@withContext null

        val authManager = InternetArchiveAuthManager(context)
        val headers = authManager.headersFor("https://archive.org/advancedsearch.php")

        fun runIaSearch(query: String, rows: Int = 14): org.json.JSONArray? {
            val searchUrl = "https://archive.org/advancedsearch.php" +
                "?q=${urlEncode(query)}" +
                "&fl[]=identifier&fl[]=title&fl[]=item_size" +
                "&rows=$rows&page=1&output=json"
            return runCatching {
                val body = httpGet(searchUrl, headers, timeoutMs = 11_000)
                JSONObject(body).optJSONObject("response")?.optJSONArray("docs")
            }.getOrNull()
        }

        val strictQuery = "title:($safeQuery) AND $term AND mediatype:(software OR data)"
        val docs = runIaSearch(strictQuery, rows = 12)?.takeIf { it.length() > 0 }
            ?: runIaSearch("($safeQuery) AND $term AND mediatype:(software OR data)", rows = 14)
            ?: return@withContext null

        val wantedNorm = TextNormalizer.normalize(cleanTitle)
        val wantedTokens = wantedNorm.split(' ').filter { it.length >= 2 }
        val allowedExts = preferredExtensionsFor(sys)
        val prefReg = preferredRegion.trim().lowercase(Locale.ROOT)

        data class DocCandidate(val id: String, val title: String, val score: Int)
        val docCandidates = buildList {
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val ident = doc.optString("identifier").trim()
                val title = doc.optString("title").trim().ifBlank { ident }
                if (ident.isBlank()) continue
                val blob = "$title $ident".lowercase(Locale.ROOT)
                if (NON_ROM_WORDS.any { it in blob }) continue
                val normDoc = TextNormalizer.normalize(title)
                var score = 0
                if (normDoc == wantedNorm) score += 200
                else if (wantedNorm in normDoc) score += 120
                else if (wantedTokens.all { it in normDoc }) score += 80
                if (("chd" in blob || "pbp" in blob) && sys in setOf("ps1", "psx")) score += 140
                else if ("chd" in blob && sys in setOf("ps2", "psp", "dreamcast", "dc", "saturn")) score += 90
                if ("redump" in blob || "no-intro" in blob) score += 40
                if (score > 0) add(DocCandidate(ident, title, score))
            }
        }.sortedByDescending { it.score }.take(4)

        val isPs1 = sys in setOf("ps1", "psx")
        var fallbackZipCandidate: ResolvedIaFile? = null

        for (doc in docCandidates) {
            val metaUrl = "https://archive.org/metadata/${urlEncodePathSegment(doc.id)}/files"
            val filesArr = runCatching {
                val metaBody = httpGet(metaUrl, authManager.headersFor(metaUrl), timeoutMs = 10_000)
                JSONObject(metaBody).optJSONArray("result")
            }.getOrNull() ?: continue

            data class FileCand(
                val name: String,
                val size: Long,
                val extRank: Int,
                val titleMatch: Int,
                val regionRank: Int,
                val requiresAuth: Boolean,
                val region: String,
                val sha1: String?,
                val crc32: String?,
            )

            val fileMatches = buildList {
                for (j in 0 until filesArr.length()) {
                    val f = filesArr.optJSONObject(j) ?: continue
                    val name = f.optString("name").trim()
                    if (name.isBlank()) continue
                    val base = name.substringAfterLast('/')
                    val ext = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext in IGNORED_EXTS || ext !in allowedExts) continue
                    val size = f.optString("size").toLongOrNull() ?: f.optLong("size", 0L)
                    if (!cl.gakuto.kizuna.launch.RomPayloadPolicy.isPlausibleCatalogSize(sys, size)) continue
                    val lower = base.lowercase(Locale.ROOT)
                    if (listOf("(demo", "(beta", "(proto", "(sample").any { it in lower }) continue
                    val normBase = TextNormalizer.normalize(base.substringBeforeLast('.'))
                    val titleScore = when {
                        normBase == wantedNorm -> 200
                        wantedNorm in normBase -> 140
                        wantedTokens.all { it in normBase } -> 100
                        wantedTokens.count { it in normBase } >= (wantedTokens.size * 2 / 3).coerceAtLeast(1) -> 50
                        else -> 0
                    }
                    if (titleScore == 0 && docCandidates.size > 1) continue
                    val reg = detectRegion(base)
                    val regLower = reg.lowercase(Locale.ROOT)
                    val effectivePref = if (prefReg.isBlank() || prefReg == "auto") "usa" else prefReg
                    val regRank = when {
                        effectivePref in regLower -> 0
                        "world" in regLower -> 1
                        "usa" in regLower -> 2
                        "japan" in regLower && sys in setOf("snes", "nes", "n64", "genesis") -> 3
                        "europe" in regLower -> 4
                        else -> 5
                    }
                    val isPrivate = f.optString("private").equals("true", ignoreCase = true)
                    val sha1 = f.optString("sha1").trim().takeIf { it.length == 40 }
                    val crc32 = f.optString("crc32").trim().takeIf { it.length == 8 }
                    add(
                        FileCand(
                            name = name,
                            size = size,
                            extRank = allowedExts.indexOf(ext).let { if (it >= 0) it else 99 },
                            titleMatch = titleScore,
                            regionRank = regRank,
                            requiresAuth = isPrivate,
                            region = reg,
                            sha1 = sha1,
                            crc32 = crc32,
                        ),
                    )
                }
            }

            val best = fileMatches.sortedWith(
                if (isPs1) {
                    compareByDescending<FileCand> { it.titleMatch >= 100 }
                        .thenBy {
                            when (it.name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                                "chd" -> 0
                                "pbp" -> 1
                                "iso" -> 2
                                else -> 3 + it.extRank
                            }
                        }
                        .thenByDescending { it.titleMatch }
                        .thenBy { it.regionRank }
                        .thenByDescending { "disc 1" in it.name.lowercase(Locale.ROOT) || "disc " !in it.name.lowercase(Locale.ROOT) }
                        .thenByDescending { it.size }
                } else {
                    compareByDescending<FileCand> { it.titleMatch }
                        .thenBy { it.regionRank }
                        .thenBy { it.extRank }
                        .thenByDescending { "disc 1" in it.name.lowercase(Locale.ROOT) || "disc " !in it.name.lowercase(Locale.ROOT) }
                        .thenByDescending { it.size }
                },
            ).firstOrNull()

            if (best != null) {
                val encodedPath = best.name.split('/').joinToString("/") { urlEncodePathSegment(it) }
                val downloadUrl = "https://archive.org/download/${urlEncodePathSegment(doc.id)}/$encodedPath"
                val resolved = ResolvedIaFile(
                    identifier = doc.id,
                    title = doc.title,
                    fileName = best.name.substringAfterLast('/'),
                    downloadUrl = downloadUrl,
                    size = best.size,
                    region = best.region,
                    requiresAuth = best.requiresAuth,
                    sha1 = best.sha1,
                    crc32 = best.crc32,
                )
                val bestExt = resolved.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (isPs1 && bestExt == "zip") {
                    if (fallbackZipCandidate == null) fallbackZipCandidate = resolved
                    continue
                }
                return@withContext resolved
            }
        }
        fallbackZipCandidate
    }

    private fun detectRegion(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            "world" in lower -> "World"
            "usa" in lower -> "USA"
            "europe" in lower -> "Europe"
            "japan" in lower -> "Japan"
            "spain" in lower -> "Spain"
            else -> "Unknown"
        }
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun urlEncodePathSegment(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun httpGet(url: String, headers: Map<String, String>, timeoutMs: Int): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OzRetroRom/1.0.0")
            setRequestProperty("Accept", "application/json")
            headers.forEach(::setRequestProperty)
        }
        return try {
            require(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
