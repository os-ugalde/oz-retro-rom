package cl.gakuto.kizuna.util

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.ArtworkMode
import cl.gakuto.kizuna.data.GameEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

object ArtworkResolver {
    private val localIndexes = ConcurrentHashMap<String, Map<String, String>>()
    private val indexingTrees = ConcurrentHashMap.newKeySet<String>()
    private val loadedCoverUrls = ConcurrentHashMap<String, String>()
    private val resolverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _localIndexVersion = MutableStateFlow(0L)
    val localIndexVersion: StateFlow<Long> = _localIndexVersion

    fun recordLoadedUrl(gameId: String, url: String) {
        if (gameId.isNotBlank() && url.isNotBlank()) {
            loadedCoverUrls[gameId] = url
        }
    }

    fun cachedLoadedUrl(gameId: String): String? =
        if (gameId.isBlank()) null else loadedCoverUrls[gameId]

    /**
     * Game logo candidates, tried in order: libretro-thumbnails `Named_Logos` (exists for PS1,
     * SNES, Genesis, GBA, Dreamcast, N64; not for FBNeo), then the SteamGridDB logo the game page
     * already cached. Empty list = show the title as text.
     */
    fun logoCandidates(preferences: AppPreferences, game: GameEntity): List<String> {
        val remoteGame = syncedAlias(preferences, game)
        val libretro = LibretroThumbnailHelper.candidateUrls(
            remoteGame.thumbnailRepo,
            remoteGame.systemId,
            remoteGame.title,
            folders = listOf("Named_Logos"),
            maxUrls = 4,
        )
        return (libretro + listOfNotNull(preferences.cachedLogoUrl(game.id))).distinct()
    }

    /**
     * libretro-thumbnails stores many files as git symlinks: raw.githubusercontent then serves a
     * short text body naming the real file (e.g. "Dance Dance Revolution (Japan).png"). Returns the
     * first candidate that is a real image, following one such link. Null = none found.
     */
    suspend fun resolveFirstImage(candidates: List<String>): String? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        for (url in candidates) {
            val resolved = runCatching { probeImage(url) }.getOrNull()
            if (resolved != null) return@withContext resolved
        }
        null
    }

    private fun probeImage(url: String, depth: Int = 0): String? {
        if (!url.startsWith("https://raw.githubusercontent.com/")) return url
        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 4_000
        }
        try {
            if (conn.responseCode != 200) return null
            val head = conn.inputStream.use { input -> ByteArray(256).let { buf -> buf.copyOf(input.read(buf).coerceAtLeast(0)) } }
            if (head.size >= 4 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte()) return url
            val text = String(head, Charsets.UTF_8).trim()
            if (depth == 0 && text.endsWith(".png", ignoreCase = true) && '\n' !in text && text.length < 200) {
                val folder = url.substringBeforeLast('/')
                val target = folder + "/" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")
                    .replace("%28", "(").replace("%29", ")").replace("%2C", ",")
                return probeImage(target, depth + 1)
            }
            return null
        } finally {
            conn.disconnect()
        }
    }

    fun candidates(context: Context, preferences: AppPreferences, game: GameEntity): List<String> {
        val mode = preferences.gameArtworkMode(game.id) ?: preferences.artworkMode
        val custom = listOfNotNull(
            preferences.customArtworkUri(game.id)?.toString(),
            preferences.customArtworkUrl(game.id),
        )
        val syncedLocal = preferences.syncedArtworkLocalUri(game.id)?.let { listOf(it) }.orEmpty()
        val local = localArtwork(context, preferences, game)?.let { listOf(it) }.orEmpty()
        val remoteGame = syncedAlias(preferences, game)

        val copy = copyOf(preferences, game)
        fun remote(vararg folders: String) = LibretroThumbnailHelper.candidateUrls(
            remoteGame.thumbnailRepo,
            remoteGame.systemId,
            remoteGame.title,
            folders.toList(),
            copy = copy,
        )

        return when (mode) {
            // Explicit collection artwork sync is a durable local cache for AUTO mode.
            // User-selected custom art still wins, while explicit BOXART/TITLE/SNAP modes keep
            // their semantic meaning and continue to target the requested upstream category.
            ArtworkMode.AUTO -> {
                val all = remote("Named_Boxarts", "Named_Titles", "Named_Snaps")
                val own = LibretroThumbnailHelper.copyUrls(
                    remoteGame.thumbnailRepo,
                    remoteGame.systemId,
                    remoteGame.title,
                    "Named_Boxarts",
                    copy,
                )
                // The synced image was picked without looking at the copy, so the copy's own go first.
                if (own.isEmpty()) custom + syncedLocal + local + all else custom + local + own + syncedLocal + all
            }
            ArtworkMode.BOXART -> custom + remote("Named_Boxarts")
            ArtworkMode.TITLE_SCREEN -> custom + remote("Named_Titles")
            ArtworkMode.SNAP -> custom + remote("Named_Snaps")
            ArtworkMode.LOCAL_FOLDER -> custom + local
            ArtworkMode.CUSTOM -> custom
        }.distinct()
    }

    /**
     * The copy of [game] the user has or picked: the saved file, the chosen download, a title that
     * still carries its tags, and last the catalog region. Null = nothing known. No disk, no network.
     */
    fun copyOf(preferences: AppPreferences, game: GameEntity): CoverCopy? {
        if (LibretroThumbnailHelper.isArcade(game.systemId)) return null
        return CoverCopy.fromContentUri(game.contentUri, game.region)
            ?: CoverCopy.fromFileName(preferences.authorizedSource(game.id)?.expectedFileName, game.region)
            ?: CoverCopy.fromTitle(game.title)
            ?: CoverCopy.fromRegion(game.region)
    }

    /** Single stored candidate (picked image or synced cover) for contexts that show one image only. */
    fun singleCandidate(context: Context, preferences: AppPreferences, game: GameEntity): String? =
        listOfNotNull(
            preferences.customArtworkUri(game.id)?.toString(),
            preferences.customArtworkUrl(game.id),
            preferences.syncedArtworkLocalUri(game.id),
            localArtwork(context, preferences, game),
        ).firstOrNull()

    /**
     * Artwork candidates for navigation tiles: the same chain as [candidates]. SteamGridDB square
     * icons are community art (app icons, pixel art), not covers, so they never stand in for one.
     */
    fun tileCandidates(context: Context, preferences: AppPreferences, game: GameEntity): List<String> =
        candidates(context, preferences, game)

    fun label(preferences: AppPreferences, gameId: String): String =
        (preferences.gameArtworkMode(gameId) ?: preferences.artworkMode).label

    fun clearLocalCache() {
        localIndexes.clear()
        indexingTrees.clear()
        loadedCoverUrls.clear()
        _localIndexVersion.value = _localIndexVersion.value + 1L
    }

    /** Remote candidates using Libretro title/repository fallback chain for [game]. */
    fun remoteCandidates(game: GameEntity): List<String> =
        LibretroThumbnailHelper.candidateUrls(
            repo = game.thumbnailRepo,
            systemId = game.systemId,
            title = game.title,
            folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps"),
        )

    private fun syncedAlias(preferences: AppPreferences, game: GameEntity): GameEntity {
        val title = preferences.syncedArtworkTitle(game.id) ?: return game
        val repository = preferences.syncedArtworkRepo(game.id) ?: return game
        return game.copy(title = title, thumbnailRepo = repository)
    }

    private fun remote(game: GameEntity, folder: String): String? {
        val repository = game.thumbnailRepo?.takeIf { it.isNotBlank() }
            ?: LibretroThumbnailHelper.repoForSystem(game.systemId)
            ?: return null
        return LibretroThumbnailHelper.buildUrl(repository, folder, game.title)
    }

    private fun localArtwork(context: Context, preferences: AppPreferences, game: GameEntity): String? {
        val treeUri = preferences.localArtworkTreeUri ?: return null
        val key = treeUri.toString()
        val index = localIndexes[key]
        if (index == null) {
            warmLocalIndexAsync(context, treeUri)
            return null
        }
        val stems = listOf(game.id, sanitizeTitle(game.title), game.title).map(::normalizeFileStem).distinct()
        val system = normalizeFileStem(game.systemId)
        return stems.firstNotNullOfOrNull { stem -> index["$system/$stem"] ?: index[stem] }
    }

    fun warmLocalIndexAsync(context: Context, treeUri: Uri) {
        val key = treeUri.toString()
        if (localIndexes.containsKey(key) || !indexingTrees.add(key)) return
        val appContext = context.applicationContext ?: context
        resolverScope.launch {
            try {
                val built = buildLocalIndex(appContext, treeUri)
                localIndexes[key] = built
                _localIndexVersion.value = _localIndexVersion.value + 1L
            } finally {
                indexingTrees.remove(key)
            }
        }
    }

    private fun buildLocalIndex(context: Context, treeUri: Uri): Map<String, String> {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyMap()
        val result = linkedMapOf<String, String>()
        root.listFiles().forEach { file ->
            when {
                file.isFile && isArtwork(file.name) -> {
                    val stem = normalizeFileStem(file.name.orEmpty().substringBeforeLast('.'))
                    result.putIfAbsent(stem, file.uri.toString())
                }
                file.isDirectory -> {
                    val system = normalizeFileStem(file.name.orEmpty())
                    file.listFiles().filter { it.isFile && isArtwork(it.name) }.forEach { artwork ->
                        val stem = normalizeFileStem(artwork.name.orEmpty().substringBeforeLast('.'))
                        result.putIfAbsent("$system/$stem", artwork.uri.toString())
                    }
                }
            }
        }
        return result
    }

    private fun isArtwork(name: String?): Boolean =
        name?.substringAfterLast('.', "")?.lowercase() in setOf("png", "jpg", "jpeg", "webp")

    private fun sanitizeTitle(title: String): String = title.replace('/', '_').replace('\\', '_')
    private fun normalizeFileStem(value: String): String = TextNormalizer.normalize(value).replace(Regex("[^a-z0-9]+"), "")
}
