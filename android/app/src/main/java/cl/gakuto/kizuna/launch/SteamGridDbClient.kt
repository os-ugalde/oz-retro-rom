package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.util.TextNormalizer
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Unified SteamGridDB API client for manual artwork selection and batch sync.
 */
object SteamGridDbClient {
    private const val BASE_URL = "https://www.steamgriddb.com/api/v2"

    data class GameMatch(val id: Int, val name: String, val verified: Boolean)
    data class Asset(val id: Int, val url: String, val thumb: String, val style: String, val score: Int)

    fun searchGames(query: String, apiKey: String): List<GameMatch> {
        if (query.isBlank() || apiKey.isBlank()) return emptyList()
        val data = requestData("/search/autocomplete/${encodePath(query)}", apiKey)
        return (0 until data.length()).mapNotNull { i ->
            data.optJSONObject(i)?.let { item ->
                val id = item.optInt("id", -1)
                val name = item.optString("name")
                if (id > 0 && name.isNotBlank()) GameMatch(id, name, item.optBoolean("verified", false)) else null
            }
        }
    }

    /** Styles: grids, icons, heroes, logos */
    fun fetchAssets(gameId: Int, style: String, apiKey: String): List<Asset> {
        if (gameId <= 0 || apiKey.isBlank()) return emptyList()
        // SteamGridDB uses plural endpoints: /grids/game/{id}, /icons/game/{id}, etc.
        val data = requestData("/$style/game/$gameId?nsfw=false&humor=false", apiKey)
        return (0 until data.length()).mapNotNull { i ->
            val item = data.optJSONObject(i) ?: return@mapNotNull null
            val url = item.optString("url")
            if (!url.startsWith("https://")) return@mapNotNull null
            Asset(
                id = item.optInt("id"),
                url = url,
                thumb = item.optString("thumb").takeIf { it.isNotBlank() } ?: url,
                style = item.optString("style"),
                score = item.optInt("score", 0)
            )
        }
    }

    private fun requestData(path: String, apiKey: String): JSONArray {
        val connection = URL("$BASE_URL$path").openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 8_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("Authorization", "Bearer $apiKey")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "OzRetroRom/1.0.0 SteamGridDB-Client")
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                if (code == 401 || code == 403) throw IOException("API Key de SteamGridDB inválida.")
                if (code == 429) throw IOException("SteamGridDB: Límite de solicitudes alcanzado.")
                return JSONArray()
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            if (!json.optBoolean("success", false)) return JSONArray()
            return when (val data = json.opt("data")) {
                is JSONArray -> data
                is JSONObject -> JSONArray().put(data)
                else -> JSONArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun encodePath(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    fun searchableTitle(title: String): String = title
        .replace(Regex("\\s*\\([^)]*(USA|Europe|Japan|World|Asia|Rev|Disc|Disk|Beta|Proto)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private val sagaNoiseTokens = setOf(
        "mod", "fangame", "hack", "randomizer", "demake", "parody", "soundtrack", "ost",
        "dlc", "demo", "beta", "maker", "pinball", "kart", "party", "tennis", "golf",
        "soccer", "olympics", "vr", "collection", "trilogy", "anthology", "remastered",
    )

    private val nonAlnumRegex = Regex("""[^a-z0-9]+""")

    private fun normalizeSagaText(value: String): String =
        nonAlnumRegex.replace(value.lowercase(java.util.Locale.ROOT), " ").trim()

    /**
     * Strictly validates SteamGridDB search matches for a franchise/saga name so unrelated
     * games, fangames, or mods are rejected instead of caching a wrong logo.
     * Returns null when no trustworthy match exists (caller should render the Oxanium wordmark).
     */
    fun pickTrustedSagaMatch(sagaName: String, matches: List<GameMatch>): GameMatch? {
        val normTarget = normalizeSagaText(sagaName)
        if (normTarget.isBlank() || matches.isEmpty()) return null
        val targetTokens = normTarget.split(' ').filter { it.isNotBlank() }
        if (targetTokens.isEmpty()) return null
        val targetTokenSet = targetTokens.toSet()

        val scored = matches.mapNotNull { candidate ->
            val normCand = normalizeSagaText(candidate.name)
            if (normCand.isBlank()) return@mapNotNull null
            val candTokens = normCand.split(' ').filter { it.isNotBlank() }
            val candTokenSet = candTokens.toSet()

            // Reject fangames, mods, soundtracks, or spin-off noise unless part of the saga name itself
            val hasForbiddenNoise = candTokenSet.any { token ->
                token in sagaNoiseTokens && token !in targetTokenSet
            }
            if (hasForbiddenNoise) return@mapNotNull null

            val extraTokens = candTokens.size - targetTokens.size
            val allTargetTokensPresent = targetTokens.all { it in candTokenSet }

            val score = when {
                normCand == normTarget -> 0
                normCand == "$normTarget bros" || normCand == "the $normTarget" -> 1
                normCand.startsWith("$normTarget ") && extraTokens in 1..2 &&
                    !Regex("""\b(2|3|4|5|ii|iii|iv|galaxy|deluxe|remake|hd|plus|dx)\b""").containsMatchIn(normCand) ->
                    5 + extraTokens
                allTargetTokensPresent && extraTokens in 0..1 && candidate.verified ->
                    12 + extraTokens
                else -> null
            } ?: return@mapNotNull null

            // Prefer verified SteamGridDB entries on ties
            val verifiedBonus = if (candidate.verified) 0 else 2
            candidate to (score * 10 + verifiedBonus + normCand.length.coerceAtMost(40))
        }

        return scored.minByOrNull { it.second }?.first
    }
}
