package cl.gakuto.kizuna.patcher

import cl.gakuto.kizuna.data.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

data class SpanishPatchCandidate(
    val title: String,
    val identifier: String,
    val filename: String,
    val patchUrl: String,
    val format: String,
    val sizeBytes: Long,
)

object PatchSearchClient {
    private const val MAX_DOWNLOAD_BYTES = 25 * 1024 * 1024
    private const val MAX_PATCH_BYTES = 25 * 1024 * 1024

    private val STOP_WORDS = setOf("the", "of", "and", "for", "edition", "version", "del", "los", "las", "una")
    private val NON_PATCH_HINTS = listOf("manual", "boxart", "cover", "soundtrack", "ost", "music", "mp3", "pdf", "artwork", "thumbs", "video")
    private val SPANISH_HINTS = listOf("espanol", "spanish", "castellano", "traduccion", "trad", "[es]", "(es)", "_es", "-es", "esp", "spa", "t-es", "t+es")

    suspend fun searchSpanishPatches(gameTitle: String): List<SpanishPatchCandidate> =
        searchTranslationPatches(gameTitle, AppLanguage.ES)

    suspend fun searchTranslationPatches(
        gameTitle: String,
        language: AppLanguage = AppLanguage.ES,
    ): List<SpanishPatchCandidate> = withContext(Dispatchers.IO) {
        val clean = normalizeForSearch(gameTitle)
        if (clean.length < 3) return@withContext emptyList()

        val tokens = significantTokens(clean)
        val andTokens = tokens.take(3).joinToString(" AND ")
        val langHints = language.patchFileHints
        val queries = buildList {
            // Tier 1: Direct target-language translation / patch search
            add("(\"$clean\" OR ($andTokens)) AND ${language.patchQueryTerms}")
            // Tier 2: Broader patch/translation search for multi-game packs & ROMhacking archives
            add("($andTokens) AND (ips OR bps OR patch OR traduccion OR translation)")
        }

        val seenIds = linkedSetOf<String>()
        val scored = mutableListOf<Pair<Int, SpanishPatchCandidate>>()

        for (rawQuery in queries) {
            val q = URLEncoder.encode(rawQuery, "UTF-8")
            val searchUrl = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier&fl[]=title&rows=10&output=json"
            val jsonText = httpGetText(searchUrl) ?: continue
            val docs = JSONObject(jsonText).optJSONObject("response")?.optJSONArray("docs") ?: continue

            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val id = doc.optString("identifier")
                val itemTitle = doc.optString("title", id)
                if (id.isBlank() || !seenIds.add(id)) continue

                val filesJson = httpGetText("https://archive.org/metadata/${URLEncoder.encode(id, "UTF-8")}/files") ?: continue
                val files = JSONObject(filesJson).optJSONArray("result") ?: continue

                val normItemTitle = normalizeForSearch(itemTitle)
                val itemTitleMatches = tokens.count { it in normItemTitle }
                val itemHasLang = langHints.any { it in normItemTitle || it in id.lowercase(Locale.ROOT) }

                for (fIdx in 0 until files.length()) {
                    val f = files.optJSONObject(fIdx) ?: continue
                    val name = f.optString("name")
                    val lower = name.lowercase(Locale.ROOT)
                    if (!lower.endsWith(".bps") && !lower.endsWith(".ips") && !lower.endsWith(".zip")) continue
                    if (NON_PATCH_HINTS.any { it in lower }) continue

                    val size = f.optString("size").toLongOrNull() ?: 0L
                    if (size <= 0L || size > MAX_DOWNLOAD_BYTES) continue

                    val baseName = name.substringAfterLast('/')
                    val normFile = normalizeForSearch(baseName)
                    val fileTokenMatches = tokens.count { it in normFile }

                    // Require genuine match to the game (either filename or item title must match tokens)
                    if (fileTokenMatches == 0 && itemTitleMatches < tokens.size.coerceAtMost(2)) continue

                    val fileHasLang = langHints.any { it in lower }
                    if (!fileHasLang && !itemHasLang && lower.endsWith(".zip")) continue

                    val fmt = when {
                        lower.endsWith(".bps") -> "BPS"
                        lower.endsWith(".ips") -> "IPS"
                        else -> "ZIP"
                    }

                    var score = 0
                    score += when (fmt) {
                        "BPS" -> 60
                        "IPS" -> 55
                        else -> 20
                    }
                    score += fileTokenMatches * 28
                    score += itemTitleMatches * 10
                    if (fileHasLang) score += 25
                    if (itemHasLang) score += 12
                    if ("patch" in lower || "parche" in lower) score += 15

                    val encId = URLEncoder.encode(id, "UTF-8")
                    val encName = name.split('/').joinToString("/") { seg ->
                        URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
                    }
                    scored += score to SpanishPatchCandidate(
                        title = itemTitle,
                        identifier = id,
                        filename = baseName,
                        patchUrl = "https://archive.org/download/$encId/$encName",
                        format = fmt,
                        sizeBytes = size,
                    )
                }
            }

            if (scored.count { it.first >= 75 } >= 4) break
        }

        scored
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.patchUrl }
            .take(12)
    }

    internal fun normalizeForSearch(raw: String): String {
        val noBrackets = raw.replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
        val decomposed = Normalizer.normalize(noBrackets, Normalizer.Form.NFD)
        val noDiacritics = decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
        return noDiacritics
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    internal fun significantTokens(normalized: String): List<String> {
        val parts = normalized.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }
        return if (parts.isNotEmpty()) parts else normalized.split(' ').filter { it.isNotBlank() }
    }

    suspend fun downloadPatchBytes(urlString: String): ByteArray = withContext(Dispatchers.IO) {
        val url = URL(urlString)
        require(url.protocol.equals("https", true)) {
            "La URL del parche debe usar HTTPS seguro."
        }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OzRetroRom/1.0.0")
        }
        try {
            if (conn.responseCode !in 200..299) {
                error("Error HTTP ${conn.responseCode} al descargar el parche.")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            require(bytes.size <= MAX_PATCH_BYTES) { "El parche supera el límite de 25 MB." }
            bytes
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetText(urlString: String): String? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OzRetroRom/1.0.0")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
