package cl.gakuto.kizuna.launch

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class RaUserSummary(
    val username: String,
    val totalPoints: Int,
    val totalSoftcorePoints: Int,
    val motto: String,
)

data class RaAchievement(
    val id: String,
    val title: String,
    val description: String,
    val points: Int,
    val badgeName: String,
    val unlockedAt: String?,
) {
    val isUnlocked: Boolean get() = !unlockedAt.isNullOrBlank()
    val badgeUrl: String
        get() = "https://media.retroachievements.org/Badge/$badgeName.png"
}

sealed interface RaGameProgress {
    data object NotConfigured : RaGameProgress
    data object UnsupportedSystem : RaGameProgress
    data class NotFound(val raConsoleId: Int) : RaGameProgress
    data class Error(val message: String) : RaGameProgress
    data class Loaded(
        val raGameId: Int,
        val raTitle: String,
        val totalAchievements: Int,
        val unlockedCount: Int,
        val earnedPoints: Int,
        val totalPoints: Int,
        val achievements: List<RaAchievement>,
    ) : RaGameProgress
}

/**
 * Cliente real de la API oficial de RetroAchievements (`https://retroachievements.org/API/`).
 * Nunca inventa ni simula logros: si no hay credenciales o no hay coincidencia real,
 * devuelve el estado honesto correspondiente.
 */
object RetroAchievementsClient {

    private const val API_BASE = "https://retroachievements.org/API"
    private const val TIMEOUT_MS = 10_000

    private val consoleListCache = mutableMapOf<Int, List<Pair<Int, String>>>()

    fun mapSystemIdToRaConsoleId(systemId: String): Int? = when (systemId.lowercase(Locale.ROOT)) {
        "megadrive", "genesis", "md" -> 1
        "n64" -> 2
        "snes", "sfc" -> 3
        "gb" -> 4
        "gba" -> 5
        "gbc" -> 6
        "nes", "fds" -> 7
        "pce", "pcengine", "pc-engine" -> 8
        "pc-engine-cd", "pcecd", "tgcd" -> 76
        "pc-fx", "pcfx" -> 49
        "segacd", "sega-cd" -> 9
        "32x", "sega-32x" -> 10
        "sms", "mastersystem", "master-system" -> 11
        "ps1", "psx" -> 12
        "lynx", "atari-lynx" -> 13
        "ngp", "ngpc" -> 14
        "gamegear", "gg", "game-gear" -> 15
        "gc", "gamecube" -> 16
        "jaguar", "atari-jaguar" -> 17
        "nds", "ds" -> 18
        "dsi" -> 78
        "wii" -> 19
        "wiiu" -> 20
        "ps2" -> 21
        "pokemon-mini", "pokemini" -> 24
        "atari-2600", "atari2600" -> 25
        "arcade", "arcade-fbneo", "fbneo", "mame", "neogeo" -> 27
        "virtual-boy", "virtualboy", "vb" -> 28
        "msx", "msx2" -> 29
        "saturn" -> 39
        "dc", "dreamcast" -> 40
        "psp" -> 41
        "colecovision" -> 44
        "atari-7800", "atari7800" -> 51
        "wonderswan", "wonderswan-color", "ws", "wsc" -> 53
        "3ds" -> 62
        else -> null
    }

    suspend fun verifyCredentials(username: String, apiKey: String): Result<RaUserSummary> =
        withContext(Dispatchers.IO) {
            val cleanUser = username.trim()
            val cleanKey = apiKey.trim()
            if (cleanUser.isBlank() || cleanKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Ingresa usuario y Web API Key."))
            }
            runCatching {
                val url = "$API_BASE/API_GetUserProfile.php?z=${enc(cleanUser)}&y=${enc(cleanKey)}&u=${enc(cleanUser)}"
                val body = httpGet(url)
                parseUserProfileJson(cleanUser, body)
            }
        }

    suspend fun fetchGameProgress(
        username: String,
        apiKey: String,
        gameTitle: String,
        systemId: String,
    ): RaGameProgress = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        if (cleanUser.isBlank() || cleanKey.isBlank()) return@withContext RaGameProgress.NotConfigured

        val consoleId = mapSystemIdToRaConsoleId(systemId) ?: return@withContext RaGameProgress.UnsupportedSystem
        try {
            val gameList = synchronized(consoleListCache) { consoleListCache[consoleId] } ?: run {
                val listUrl = "$API_BASE/API_GetGameList.php?z=${enc(cleanUser)}&y=${enc(cleanKey)}&i=$consoleId&h=1"
                val parsed = parseGameListJson(httpGet(listUrl))
                synchronized(consoleListCache) { consoleListCache[consoleId] = parsed }
                parsed
            }
            val matched = findBestMatchingRaGameId(gameTitle, gameList)
                ?: return@withContext RaGameProgress.NotFound(consoleId)

            val infoUrl = "$API_BASE/API_GetGameInfoAndUserProgress.php?z=${enc(cleanUser)}&y=${enc(cleanKey)}&u=${enc(cleanUser)}&g=${matched.first}"
            parseGameProgressJson(matched.first, matched.second, httpGet(infoUrl))
        } catch (t: Throwable) {
            RaGameProgress.Error(t.message ?: "Error al consultar RetroAchievements")
        }
    }

    internal fun parseUserProfileJson(fallbackUser: String, jsonText: String): RaUserSummary {
        val obj = JSONObject(jsonText)
        if (obj.has("Errors")) {
            throw IllegalStateException(obj.optString("Errors", "Credenciales inválidas"))
        }
        val resolvedUser = obj.optString("User").ifBlank { fallbackUser }
        if (resolvedUser.isBlank() && !obj.has("TotalPoints")) {
            throw IllegalStateException("Usuario no encontrado en RetroAchievements")
        }
        return RaUserSummary(
            username = resolvedUser,
            totalPoints = obj.optInt("TotalPoints", 0),
            totalSoftcorePoints = obj.optInt("TotalSoftcorePoints", 0),
            motto = obj.optString("Motto", ""),
        )
    }

    internal fun parseGameListJson(jsonText: String): List<Pair<Int, String>> {
        val arr = JSONArray(jsonText)
        val out = ArrayList<Pair<Int, String>>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optInt("ID", 0)
            val title = item.optString("Title", "")
            val numAchievements = item.optInt("NumAchievements", 0)
            if (id > 0 && title.isNotBlank() && numAchievements > 0) {
                out.add(id to title)
            }
        }
        return out
    }

    internal fun findBestMatchingRaGameId(
        localTitle: String,
        raGames: List<Pair<Int, String>>,
    ): Pair<Int, String>? {
        val normTarget = normalizeTitle(localTitle)
        if (normTarget.isBlank() || raGames.isEmpty()) return null

        // 1. Exact normalized match
        raGames.firstOrNull { normalizeTitle(it.second) == normTarget }?.let { return it }

        // 2. Token overlap score
        val targetTokens = normTarget.split(' ').filter { it.length > 1 }.toSet()
        if (targetTokens.isEmpty()) return null

        var best: Pair<Int, String>? = null
        var bestScore = 0.0
        for (candidate in raGames) {
            val candNorm = normalizeTitle(candidate.second)
            val candTokens = candNorm.split(' ').filter { it.length > 1 }.toSet()
            if (candTokens.isEmpty()) continue
            val intersection = targetTokens.intersect(candTokens).size
            if (intersection == 0) continue
            val union = targetTokens.union(candTokens).size
            val jaccard = intersection.toDouble() / union.toDouble()
            if (jaccard > bestScore) {
                bestScore = jaccard
                best = candidate
            }
        }
        return if (bestScore >= 0.55) best else null
    }

    internal fun parseGameProgressJson(
        raGameId: Int,
        fallbackTitle: String,
        jsonText: String,
    ): RaGameProgress.Loaded {
        val root = JSONObject(jsonText)
        val title = root.optString("Title").ifBlank { fallbackTitle }
        val achObj = root.optJSONObject("Achievements") ?: JSONObject()
        val list = mutableListOf<RaAchievement>()
        var earnedPoints = 0
        var totalPoints = 0
        var unlockedCount = 0

        val keys = achObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = achObj.optJSONObject(key) ?: continue
            val pts = item.optInt("Points", 0)
            val unlocked = item.optString("DateEarnedHardcore")
                .ifBlank { item.optString("DateEarned") }
                .takeIf { it.isNotBlank() }
            totalPoints += pts
            if (unlocked != null) {
                unlockedCount++
                earnedPoints += pts
            }
            list.add(
                RaAchievement(
                    id = item.optString("ID").ifBlank { key },
                    title = item.optString("Title", ""),
                    description = item.optString("Description", ""),
                    points = pts,
                    badgeName = item.optString("BadgeName", ""),
                    unlockedAt = unlocked,
                ),
            )
        }
        val sorted = list.sortedWith(
            compareByDescending<RaAchievement> { it.isUnlocked }
                .thenByDescending { it.points }
                .thenBy { it.title },
        )
        return RaGameProgress.Loaded(
            raGameId = raGameId,
            raTitle = title,
            totalAchievements = sorted.size,
            unlockedCount = unlockedCount,
            earnedPoints = earnedPoints,
            totalPoints = totalPoints,
            achievements = sorted,
        )
    }

    private fun normalizeTitle(raw: String): String =
        raw.replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*\\]"), " ")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "OzRetroRom/1.0")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${text.take(140)}")
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
