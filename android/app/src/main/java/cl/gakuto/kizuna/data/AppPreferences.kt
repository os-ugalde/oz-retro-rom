package cl.gakuto.kizuna.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.Locale

enum class ArtworkMode(val key: String, val label: String) {
    AUTO("auto", "Automático"),
    BOXART("boxart", "Carátula"),
    TITLE_SCREEN("title", "Pantalla de título"),
    SNAP("snap", "Captura del juego"),
    LOCAL_FOLDER("local", "Carpeta local"),
    CUSTOM("custom", "Imagen personalizada");

    companion object {
        fun fromKey(value: String?): ArtworkMode = entries.firstOrNull { it.key == value } ?: AUTO
    }
}

enum class GameTileStyle(val key: String, val label: String) {
    COMPACT_ICON("compact_icon", "Iconos compactos"),
    CLASSIC_COVER("classic_cover", "Carátulas clásicas");

    companion object {
        fun fromKey(value: String?): GameTileStyle = entries.firstOrNull { it.key == value } ?: COMPACT_ICON
    }
}

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val shortBadge: String,
    val patchQueryTerms: String,
    val patchFileHints: List<String>,
) {
    ES(
        code = "es",
        nativeName = "Español",
        shortBadge = "ES",
        patchQueryTerms = "(spanish OR espanol OR castellano OR traduccion OR \"t-es\" OR parche)",
        patchFileHints = listOf("espanol", "spanish", "castellano", "traduccion", "trad", "[es]", "(es)", "_es", "-es", "esp", "spa", "t-es", "t+es"),
    ),
    EN(
        code = "en",
        nativeName = "English",
        shortBadge = "EN",
        patchQueryTerms = "(english OR \"t-en\" OR \"t+eng\" OR translation OR patch)",
        patchFileHints = listOf("english", "eng", "t-en", "t+eng", "[en]", "(en)", "_en", "-en", "translation"),
    ),
    ZH(
        code = "zh",
        nativeName = "中文",
        shortBadge = "ZH",
        patchQueryTerms = "(chinese OR zhongwen OR chs OR cht OR \"t-chs\" OR \"t-cht\" OR hanhua)",
        patchFileHints = listOf("chinese", "chs", "cht", "cn", "zh", "t-chs", "t-cht", "hanhua", "[cn]", "(cn)"),
    ),
    JA(
        code = "ja",
        nativeName = "日本語",
        shortBadge = "JA",
        patchQueryTerms = "(japanese OR nihongo OR jpn OR \"t-ja\" OR patch)",
        patchFileHints = listOf("japanese", "jpn", "jp", "ja", "nihongo", "[jp]", "(jp)"),
    ),
    DE(
        code = "de",
        nativeName = "Deutsch",
        shortBadge = "DE",
        patchQueryTerms = "(german OR deutsch OR \"t-ger\" OR \"t-de\" OR ubersetzung)",
        patchFileHints = listOf("german", "deutsch", "ger", "deu", "t-ger", "[de]", "(de)", "_de", "-de"),
    ),
    FR(
        code = "fr",
        nativeName = "Français",
        shortBadge = "FR",
        patchQueryTerms = "(french OR francais OR \"t-fre\" OR \"t-fr\" OR traduction)",
        patchFileHints = listOf("french", "francais", "fre", "fra", "traduction", "t-fre", "[fr]", "(fr)", "_fr", "-fr"),
    );

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ES
    }
}

enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "Sistema"),
    DARK("dark", "Oscuro"),
    LIGHT("light", "Claro");

    companion object {
        fun fromKey(value: String?): AppThemeMode = entries.firstOrNull { it.key == value } ?: DARK
    }
}

enum class AppThemePreset(val key: String, val label: String) {
    CYBER_VAULT("cyber_vault", "Cyber Vault"),
    HYLIAN("hylian", "Hylian"),
    ARCADE_NEON("arcade_neon", "Arcade neón"),
    CRT_PHOSPHOR("crt_phosphor", "CRT fósforo"),
    CONSOLE_GRAY_90S("console_gray_90s", "Consola gris 90s"),
    SYNTHWAVE_SUNSET("synthwave_sunset", "Atardecer synthwave"),
    ANTIGRAVITY_OBSIDIAN("antigravity_obsidian", "Antigravity Obsidian");

    companion object {
        fun fromKey(value: String?): AppThemePreset = entries.firstOrNull { it.key == value } ?: CYBER_VAULT
    }
}

enum class AppOrientationMode(val key: String, val label: String) {
    AUTOMATIC("automatic", "Automática"),
    PORTRAIT("portrait", "Vertical"),
    LANDSCAPE("landscape", "Horizontal");

    companion object {
        fun fromKey(value: String?): AppOrientationMode =
            entries.firstOrNull { it.key == value } ?: AUTOMATIC
    }
}

enum class GameGridDensity(val key: String, val label: String, val minCellDp: Int) {
    AUTO("auto", "Automática", 104),
    SMALL("small", "Pequeña", 88),
    NORMAL("normal", "Normal", 112),
    LARGE("large", "Grande", 142);

    companion object {
        fun fromKey(value: String?): GameGridDensity =
            entries.firstOrNull { it.key == value } ?: AUTO
    }
}

enum class OzMediaKind(val key: String) {
    IMAGE("image"),
    ANIMATED_IMAGE("animated_image"),
    VIDEO("video");

    companion object {
        fun fromKey(value: String?): OzMediaKind =
            entries.firstOrNull { it.key == value } ?: IMAGE
    }
}

enum class CatalogPerformanceMode(val key: String, val label: String, val pageSize: Int) {
    FLUID("fluid", "Fluido (recomendado) · 80 por carga", 80),
    BALANCED("balanced", "Equilibrado · 120 por carga", 120),
    LARGE("large", "Más juegos por carga · 200", 200);

    companion object {
        fun fromKey(value: String?): CatalogPerformanceMode = entries.firstOrNull { it.key == value } ?: FLUID
    }
}

enum class EngineMode(val key: String, val label: String) {
    AUTO("auto", "Automático recomendado por Oz RetroRom"),
    RETROARCH("retroarch", "RetroArch"),
    EXTERNAL("external", "Emulador externo"),
    ASK("ask", "Preguntar al jugar");

    companion object {
        fun fromKey(value: String?): EngineMode = entries.firstOrNull { it.key == value } ?: AUTO
    }
}

data class AuthorizedSource(
    val value: String,
    val expectedFileName: String? = null,
    val torrentFileIndex: Int? = null,
    val torrentFilePath: String? = null,
    val expectedSize: Long = -1L,
    val sourceLabel: String? = null,
    val requiresInternetArchiveAuth: Boolean = false,
    val expectedSha1: String? = null,
    val expectedCrc32: String? = null,
) {
    val isMagnet: Boolean get() = value.startsWith("magnet:", ignoreCase = true)
    val isHttp: Boolean get() = value.startsWith("http://", true) || value.startsWith("https://", true)
    val isFtp: Boolean get() = value.startsWith("ftp://", true)
    val isContent: Boolean get() = value.startsWith("content://", true) || value.startsWith("file://", true)
    val isFilePath: Boolean get() = value.startsWith("/") || value.matches(Regex("^[A-Za-z]:[\\/].*"))
}

/**
 * Facade delegating app preferences to reactive Jetpack DataStore ([OzSettingsDataStore])
 * and per-game syncable metadata to Room v7 ([GameMetadataStore]).
 * Zero synchronous SharedPreferences("oz_retrorom") I/O remains.
 */
class AppPreferences(context: Context) {
    internal val settingsStore = OzSettingsDataStore.get(context)
    private val gameStore = GameMetadataStore.get(context)

    /** Reads a Keystore-encrypted secret; legacy plain-text values are migrated encrypted on first read. */
    private fun getSecret(key: String): String {
        val stored = settingsStore.getString(key, "").orEmpty()
        if (stored.isEmpty()) return ""
        secretCache[stored]?.let { return it }
        val plain = cl.gakuto.kizuna.security.LocalSecretCipher.decryptOrNull(stored) ?: return ""
        if (!cl.gakuto.kizuna.security.LocalSecretCipher.isEncrypted(stored)) {
            cl.gakuto.kizuna.security.LocalSecretCipher.encryptOrNull(plain)?.let { encrypted ->
                settingsStore.putString(key, encrypted)
                secretCache[encrypted] = plain
            }
        } else {
            secretCache[stored] = plain
        }
        return plain
    }

    /** Stores a secret encrypted with AndroidKeyStore AES-GCM; falls back to plain text only if unavailable (JVM tests). */
    private fun putSecret(key: String, value: String) {
        if (value.isEmpty()) {
            settingsStore.putString(key, "")
            return
        }
        val encrypted = cl.gakuto.kizuna.security.LocalSecretCipher.encryptOrNull(value)
        settingsStore.putString(key, encrypted ?: value)
        if (encrypted != null) secretCache[encrypted] = value
    }

    init {
        migrateLegacyKizunaIfNeeded(context)
        migrateDefaultThemeToCyberVaultIfNeeded()
    }

    private fun migrateDefaultThemeToCyberVaultIfNeeded() {
        if (settingsStore.getBoolean(KEY_CYBER_VAULT_THEME_MIGRATED, false)) return
        settingsStore.updateSync(
            mapOf(
                KEY_CYBER_VAULT_THEME_MIGRATED to true,
                KEY_APP_THEME_PRESET to AppThemePreset.CYBER_VAULT.key,
                KEY_APP_THEME_MODE to AppThemeMode.DARK.key,
            ),
        ) { prefs ->
            prefs[booleanPreferencesKey(KEY_CYBER_VAULT_THEME_MIGRATED)] = true
            prefs[stringPreferencesKey(KEY_APP_THEME_PRESET)] = AppThemePreset.CYBER_VAULT.key
            prefs[stringPreferencesKey(KEY_APP_THEME_MODE)] = AppThemeMode.DARK.key
        }
    }

    var globalVirtualTreeUri: Uri?
        get() = settingsStore.getString(KEY_GLOBAL_VIRTUAL_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_GLOBAL_VIRTUAL_TREE, value?.toString())

    fun systemVirtualTreeUri(systemId: String): Uri? =
        settingsStore.getString("$KEY_SYSTEM_VIRTUAL_TREE$systemId", null)?.let(Uri::parse)

    fun setSystemVirtualTreeUri(systemId: String, value: Uri?) =
        settingsStore.putString("$KEY_SYSTEM_VIRTUAL_TREE$systemId", value?.toString())

    fun virtualTreeUriFor(systemId: String): Uri? = systemVirtualTreeUri(systemId) ?: globalVirtualTreeUri

    var globalRomTreeUri: Uri?
        get() = settingsStore.getString(KEY_GLOBAL_ROM_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_GLOBAL_ROM_TREE, value?.toString())

    fun systemRomTreeUri(systemId: String): Uri? =
        settingsStore.getString("$KEY_SYSTEM_ROM_TREE$systemId", null)?.let(Uri::parse)

    fun setSystemRomTreeUri(systemId: String, value: Uri?) =
        settingsStore.putString("$KEY_SYSTEM_ROM_TREE$systemId", value?.toString())

    fun romTreeUriFor(systemId: String): Uri? = systemRomTreeUri(systemId) ?: globalRomTreeUri

    var iisuAssetsTreeUri: Uri?
        get() = settingsStore.getString(KEY_IISU_ASSETS_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_IISU_ASSETS_TREE, value?.toString())

    var iisuIntegrationEnabled: Boolean
        get() = if (settingsStore.contains(KEY_IISU_INTEGRATION_ENABLED)) {
            settingsStore.getBoolean(KEY_IISU_INTEGRATION_ENABLED, false)
        } else {
            globalVirtualTreeUri != null || settingsStore.keysStartingWith(KEY_SYSTEM_VIRTUAL_TREE).isNotEmpty()
        }
        set(value) = settingsStore.putBoolean(KEY_IISU_INTEGRATION_ENABLED, value)

    var iisuLastSyncAt: Long
        get() = settingsStore.getLong(KEY_IISU_LAST_SYNC_AT, 0L)
        set(value) = settingsStore.putLong(KEY_IISU_LAST_SYNC_AT, value)

    var iisuLastSyncDescriptors: Int
        get() = settingsStore.getInt(KEY_IISU_LAST_SYNC_DESCRIPTORS, 0)
        set(value) = settingsStore.putInt(KEY_IISU_LAST_SYNC_DESCRIPTORS, value.coerceAtLeast(0))

    var iisuLastSyncSystems: Int
        get() = settingsStore.getInt(KEY_IISU_LAST_SYNC_SYSTEMS, 0)
        set(value) = settingsStore.putInt(KEY_IISU_LAST_SYNC_SYSTEMS, value.coerceAtLeast(0))

    fun recordIisuSync(descriptors: Int, systems: Int, syncedAt: Long = System.currentTimeMillis()) {
        settingsStore.putLong(KEY_IISU_LAST_SYNC_AT, syncedAt)
        settingsStore.putInt(KEY_IISU_LAST_SYNC_DESCRIPTORS, descriptors.coerceAtLeast(0))
        settingsStore.putInt(KEY_IISU_LAST_SYNC_SYSTEMS, systems.coerceAtLeast(0))
    }

    var localArtworkTreeUri: Uri?
        get() = settingsStore.getString(KEY_LOCAL_ARTWORK_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_LOCAL_ARTWORK_TREE, value?.toString())

    var fbneoBiosTreeUri: Uri?
        get() = settingsStore.getString(KEY_FBNEO_BIOS_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_FBNEO_BIOS_TREE, value?.toString())

    var artworkMode: ArtworkMode
        get() = ArtworkMode.fromKey(settingsStore.getString(KEY_ARTWORK_MODE, ArtworkMode.AUTO.key))
        set(value) = settingsStore.putString(KEY_ARTWORK_MODE, value.key)

    var gameTileStyle: GameTileStyle
        get() = GameTileStyle.fromKey(settingsStore.getString(KEY_GAME_TILE_STYLE, GameTileStyle.COMPACT_ICON.key))
        set(value) = settingsStore.putString(KEY_GAME_TILE_STYLE, value.key)

    var appThemeMode: AppThemeMode
        get() = AppThemeMode.fromKey(settingsStore.getString(KEY_APP_THEME_MODE, AppThemeMode.DARK.key))
        set(value) = settingsStore.putString(KEY_APP_THEME_MODE, value.key)

    var appThemePreset: AppThemePreset
        get() = AppThemePreset.fromKey(settingsStore.getString(KEY_APP_THEME_PRESET, AppThemePreset.ANTIGRAVITY_OBSIDIAN.key))
        set(value) = settingsStore.putString(KEY_APP_THEME_PRESET, value.key)

    var appOrientationMode: AppOrientationMode
        get() = AppOrientationMode.fromKey(settingsStore.getString(KEY_APP_ORIENTATION_MODE, AppOrientationMode.AUTOMATIC.key))
        set(value) = settingsStore.putString(KEY_APP_ORIENTATION_MODE, value.key)

    var gameGridDensity: GameGridDensity
        get() = GameGridDensity.fromKey(settingsStore.getString(KEY_GAME_GRID_DENSITY, GameGridDensity.AUTO.key))
        set(value) = settingsStore.putString(KEY_GAME_GRID_DENSITY, value.key)

    var wallpaperUri: Uri?
        get() = settingsStore.getString(KEY_WALLPAPER_URI, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_WALLPAPER_URI, value?.toString())

    var wallpaperKind: OzMediaKind
        get() = OzMediaKind.fromKey(settingsStore.getString(KEY_WALLPAPER_KIND, OzMediaKind.IMAGE.key))
        set(value) = settingsStore.putString(KEY_WALLPAPER_KIND, value.key)

    var navigationSoundtrackUri: Uri?
        get() = settingsStore.getString(KEY_NAV_SOUNDTRACK_URI, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_NAV_SOUNDTRACK_URI, value?.toString())

    var navigationSoundtrackEnabled: Boolean
        get() = settingsStore.getBoolean(KEY_NAV_SOUNDTRACK_ENABLED, true)
        set(value) = settingsStore.putBoolean(KEY_NAV_SOUNDTRACK_ENABLED, value)

    fun heroMediaUri(gameId: String): Uri? =
        settingsStore.getString("$KEY_HERO_MEDIA_URI$gameId", null)?.let(Uri::parse)

    fun heroMediaKind(gameId: String): OzMediaKind =
        OzMediaKind.fromKey(settingsStore.getString("$KEY_HERO_MEDIA_KIND$gameId", OzMediaKind.VIDEO.key))

    fun heroMediaAudioEnabled(gameId: String): Boolean =
        settingsStore.getBoolean("$KEY_HERO_MEDIA_AUDIO$gameId", false)

    fun setHeroMedia(gameId: String, uri: Uri?, kind: OzMediaKind = OzMediaKind.VIDEO) {
        if (uri == null) {
            settingsStore.removeAll(
                listOf("$KEY_HERO_MEDIA_URI$gameId", "$KEY_HERO_MEDIA_KIND$gameId", "$KEY_HERO_MEDIA_AUDIO$gameId")
            )
        } else {
            settingsStore.putString("$KEY_HERO_MEDIA_URI$gameId", uri.toString())
            settingsStore.putString("$KEY_HERO_MEDIA_KIND$gameId", kind.key)
        }
    }

    fun setHeroMediaAudioEnabled(gameId: String, enabled: Boolean) =
        settingsStore.putBoolean("$KEY_HERO_MEDIA_AUDIO$gameId", enabled)

    data class SurfacePlacement(
        val page: Int = 0,
        val slot: Int = 0,
        val size: String = "1x1",
    )

    fun surfacePlacement(gameId: String): SurfacePlacement? {
        val raw = settingsStore.getString("$KEY_SURFACE_PLACEMENT$gameId", null) ?: return null
        val parts = raw.split('|')
        if (parts.size != 3) return null
        return SurfacePlacement(
            page = parts[0].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            slot = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            size = parts[2].takeIf { it in SURFACE_SIZES } ?: "1x1",
        )
    }

    fun setSurfacePlacement(gameId: String, page: Int, slot: Int, size: String) {
        val safeSize = size.takeIf { it in SURFACE_SIZES } ?: "1x1"
        settingsStore.putString(
            "$KEY_SURFACE_PLACEMENT$gameId",
            "${page.coerceAtLeast(0)}|${slot.coerceAtLeast(0)}|$safeSize",
        )
    }

    fun setSurfaceSize(gameId: String, size: String) {
        val resized = resizedSurfacePlacement(surfacePlacement(gameId), size)
        setSurfacePlacement(gameId, resized.page, resized.slot, resized.size)
    }

    fun clearSurfacePlacement(gameId: String) =
        settingsStore.putString("$KEY_SURFACE_PLACEMENT$gameId", null)

    var steamGridDbApiKey: String
        get() = getSecret(KEY_STEAMGRIDDB_API_KEY)
        set(value) = putSecret(KEY_STEAMGRIDDB_API_KEY, value.trim())

    var retroAchievementsUser: String
        get() = settingsStore.getString(KEY_RA_USER, "").orEmpty()
        set(value) = settingsStore.putString(KEY_RA_USER, value.trim().takeIf { it.isNotBlank() })

    var retroAchievementsApiKey: String
        get() = getSecret(KEY_RA_API_KEY)
        set(value) = putSecret(KEY_RA_API_KEY, value.trim())

    fun gameArtworkMode(gameId: String): ArtworkMode? =
        settingsStore.getString("$KEY_GAME_ARTWORK_MODE$gameId", null)?.let(ArtworkMode::fromKey)

    fun setGameArtworkMode(gameId: String, value: ArtworkMode?) =
        settingsStore.putString("$KEY_GAME_ARTWORK_MODE$gameId", value?.key)

    // Per-game syncable metadata stored in Room v7 (game_sync_metadata)
    fun customArtworkUrl(gameId: String): String? =
        gameStore.get(gameId)?.customArtworkUrl ?: settingsStore.getString("$KEY_CUSTOM_ARTWORK_URL$gameId", null)

    fun setCustomArtworkUrl(gameId: String, value: String?) {
        gameStore.saveCustomArtworkUrl(gameId, value)
        settingsStore.putString("$KEY_CUSTOM_ARTWORK_URL$gameId", value?.trim()?.takeIf { it.isNotBlank() })
    }

    fun customArtworkUri(gameId: String): Uri? =
        (gameStore.get(gameId)?.customArtworkUri ?: settingsStore.getString("$KEY_CUSTOM_ARTWORK_URI$gameId", null))?.let(Uri::parse)

    fun setCustomArtworkUri(gameId: String, value: Uri?) {
        gameStore.saveCustomArtworkUri(gameId, value?.toString())
        settingsStore.putString("$KEY_CUSTOM_ARTWORK_URI$gameId", value?.toString())
    }

    fun syncedArtworkTitle(gameId: String): String? =
        (gameStore.get(gameId)?.syncedArtworkTitle ?: settingsStore.getString("$KEY_SYNCED_ARTWORK_TITLE$gameId", null))
            ?.takeIf { it.isNotBlank() }

    fun syncedArtworkRepo(gameId: String): String? =
        (gameStore.get(gameId)?.syncedArtworkRepo ?: settingsStore.getString("$KEY_SYNCED_ARTWORK_REPO$gameId", null))
            ?.takeIf { it.isNotBlank() }

    fun syncedArtworkLocalUri(gameId: String): String? =
        (gameStore.get(gameId)?.syncedArtworkLocalUri ?: settingsStore.getString("$KEY_SYNCED_ARTWORK_LOCAL_URI$gameId", null))
            ?.takeIf { it.isNotBlank() }

    fun syncedGameIconLocalUri(gameId: String): String? =
        (gameStore.get(gameId)?.syncedGameIconLocalUri ?: settingsStore.getString("$KEY_SYNCED_GAME_ICON_LOCAL_URI$gameId", null))
            ?.takeIf { it.isNotBlank() }

    fun setSyncedGameIconLocalUri(gameId: String, value: String?) =
        gameStore.saveSyncedGameIconLocalUri(gameId, value)

    /** Ids of games whose metadata still points at a SteamGridDB square icon (legacy). */
    fun gamesWithSyncedIcon(): Set<String> =
        gameStore.gameIdsWithSyncedIcon().toSet() +
            settingsStore.keysStartingWith(KEY_SYNCED_GAME_ICON_LOCAL_URI).map { it.removePrefix(KEY_SYNCED_GAME_ICON_LOCAL_URI) }

    /** Forgets every SteamGridDB square icon pointer, in Room and in the legacy settings keys. */
    fun clearAllSyncedGameIcons() {
        gameStore.gameIdsWithSyncedIcon().forEach { gameStore.saveSyncedGameIconLocalUri(it, null) }
        settingsStore.removeAll(settingsStore.keysStartingWith(KEY_SYNCED_GAME_ICON_LOCAL_URI))
    }

    var steamGridIconsCleared: Boolean
        get() = settingsStore.getBoolean(KEY_STEAMGRID_ICONS_CLEARED, false)
        set(value) = settingsStore.putBoolean(KEY_STEAMGRID_ICONS_CLEARED, value)

    fun steamGridDbGameId(gameId: String): Int? =
        settingsStore.getInt("$KEY_STEAMGRIDDB_GAME_ID$gameId", -1).takeIf { it > 0 }

    fun setSteamGridDbGameId(gameId: String, value: Int?) {
        if (value == null || value <= 0) settingsStore.removeAll(listOf("$KEY_STEAMGRIDDB_GAME_ID$gameId"))
        else settingsStore.putInt("$KEY_STEAMGRIDDB_GAME_ID$gameId", value)
    }

    fun setSyncedArtworkLocalUri(gameId: String, value: String?) =
        gameStore.saveSyncedArtworkLocalUri(gameId, value)

    fun setSyncedArtworkAlias(gameId: String, title: String?, repository: String?) =
        gameStore.saveSyncedArtworkAlias(gameId, title, repository)

    data class CollectionArtworkSyncSnapshot(
        val resolved: Int,
        val total: Int,
        val syncedAt: Long,
    )

    fun collectionArtworkSyncSnapshot(collectionId: String): CollectionArtworkSyncSnapshot? {
        val syncedAt = settingsStore.getLong("$KEY_COLLECTION_ARTWORK_SYNC_AT$collectionId", 0L)
        if (syncedAt <= 0L) return null
        return CollectionArtworkSyncSnapshot(
            resolved = settingsStore.getInt("$KEY_COLLECTION_ARTWORK_SYNC_RESOLVED$collectionId", 0),
            total = settingsStore.getInt("$KEY_COLLECTION_ARTWORK_SYNC_TOTAL$collectionId", 0),
            syncedAt = syncedAt,
        )
    }

    fun setCollectionArtworkSyncSnapshot(collectionId: String, resolved: Int, total: Int, syncedAt: Long = System.currentTimeMillis()) {
        settingsStore.putInt("$KEY_COLLECTION_ARTWORK_SYNC_RESOLVED$collectionId", resolved.coerceAtLeast(0))
        settingsStore.putInt("$KEY_COLLECTION_ARTWORK_SYNC_TOTAL$collectionId", total.coerceAtLeast(0))
        settingsStore.putLong("$KEY_COLLECTION_ARTWORK_SYNC_AT$collectionId", syncedAt)
    }

    fun authorizedSource(gameId: String): AuthorizedSource? {
        val value = settingsStore.getString("$KEY_SOURCE$gameId", null)?.takeIf { it.isNotBlank() } ?: return null
        return AuthorizedSource(value, settingsStore.getString("$KEY_SOURCE_FILENAME$gameId", null)?.takeIf { it.isNotBlank() })
    }

    /**
     * The size the catalog gave when the source was remembered; -1 when it did not or the source is
     * older than this value. Kept apart from [authorizedSource] on purpose: a size there would
     * change the identity of downloads already in progress. It is only for showing, never to download.
     */
    fun authorizedSourceSize(gameId: String): Long =
        settingsStore.getLong("$KEY_SOURCE_SIZE$gameId", -1L).takeIf { it > 0L } ?: -1L

    fun setAuthorizedSource(gameId: String, source: AuthorizedSource?) {
        if (source == null) {
            settingsStore.removeAll(listOf("$KEY_SOURCE$gameId", "$KEY_SOURCE_FILENAME$gameId", "$KEY_SOURCE_SIZE$gameId"))
        } else {
            settingsStore.putString("$KEY_SOURCE$gameId", source.value.trim())
            settingsStore.putString("$KEY_SOURCE_FILENAME$gameId", source.expectedFileName?.trim()?.takeIf { it.isNotBlank() })
            if (source.expectedSize > 0L) {
                settingsStore.putLong("$KEY_SOURCE_SIZE$gameId", source.expectedSize)
            } else {
                settingsStore.removeAll(listOf("$KEY_SOURCE_SIZE$gameId"))
            }
        }
    }

    /** Atomically marks a BIOS notice key on first display so concurrent launches show it at most once. */
    fun markBiosNoticeIfFirst(key: String): Boolean = synchronized(BIOS_NOTICE_LOCK) {
        if (settingsStore.getBoolean(key, false)) {
            false
        } else {
            settingsStore.putBoolean(key, true)
            true
        }
    }

    fun multiDiscSources(gameId: String): List<AuthorizedSource> {
        val raw = settingsStore.getString("$KEY_MULTIDISC_SOURCES$gameId", null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val url = obj.optString("value").trim()
                if (url.isBlank()) return@mapNotNull null
                AuthorizedSource(
                    value = url,
                    expectedFileName = obj.optString("file").takeIf { it.isNotBlank() },
                    expectedSize = obj.optLong("size", -1L),
                    sourceLabel = obj.optString("label").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun setMultiDiscSources(gameId: String, sources: List<AuthorizedSource>?) {
        if (sources.isNullOrEmpty()) {
            settingsStore.removeAll(listOf("$KEY_MULTIDISC_SOURCES$gameId"))
            return
        }
        val arr = org.json.JSONArray()
        sources.forEach { src ->
            arr.put(
                org.json.JSONObject().apply {
                    put("value", src.value.trim())
                    src.expectedFileName?.let { put("file", it) }
                    if (src.expectedSize > 0L) put("size", src.expectedSize)
                    src.sourceLabel?.let { put("label", it) }
                },
            )
        }
        settingsStore.putString("$KEY_MULTIDISC_SOURCES$gameId", arr.toString())
    }

    var romgiAutoEnabled: Boolean
        get() = settingsStore.getBoolean(KEY_ROMGI_AUTO, true)
        set(value) = settingsStore.putBoolean(KEY_ROMGI_AUTO, value)

    var romgiWifiOnly: Boolean
        get() = settingsStore.getBoolean(KEY_ROMGI_WIFI_ONLY, false)
        set(value) = settingsStore.putBoolean(KEY_ROMGI_WIFI_ONLY, value)

    var romgiTorrentsEnabled: Boolean
        get() = settingsStore.getBoolean(KEY_ROMGI_TORRENTS, true)
        set(value) = settingsStore.putBoolean(KEY_ROMGI_TORRENTS, value)

    var preferredRegion: String
        get() = RomRegionPreference.fromStored(settingsStore.getString(KEY_PREFERRED_REGION, null)).key
        set(value) = settingsStore.putString(KEY_PREFERRED_REGION, RomRegionPreference.fromStored(value).key)

    var retroArchPackage: String
        get() = settingsStore.getString(KEY_RETROARCH_PACKAGE, "com.retroarch.aarch64") ?: "com.retroarch.aarch64"
        set(value) = settingsStore.putString(KEY_RETROARCH_PACKAGE, value.trim().ifBlank { "com.retroarch.aarch64" })

    var retroArchCoreTreeUri: Uri?
        get() = settingsStore.getString(KEY_RETROARCH_CORE_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_RETROARCH_CORE_TREE, value?.toString())

    var retroArchSystemTreeUri: Uri?
        get() = settingsStore.getString(KEY_RETROARCH_SYSTEM_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_RETROARCH_SYSTEM_TREE, value?.toString())

    var retroArchOverlayTreeUri: Uri?
        get() = settingsStore.getString(KEY_RETROARCH_OVERLAY_TREE, null)?.let(Uri::parse)
        set(value) = settingsStore.putString(KEY_RETROARCH_OVERLAY_TREE, value?.toString())

    var retroArchAutoInstallCores: Boolean
        get() = settingsStore.getBoolean(KEY_RETROARCH_AUTO_INSTALL_CORES, true)
        set(value) = settingsStore.putBoolean(KEY_RETROARCH_AUTO_INSTALL_CORES, value)

    var inGameOverlayEnabled: Boolean
        get() = settingsStore.getBoolean(KEY_IN_GAME_OVERLAY_ENABLED, true)
        set(value) = settingsStore.putBoolean(KEY_IN_GAME_OVERLAY_ENABLED, value)

    var overlayVideoSignal: String
        get() = settingsStore.getString(KEY_OVERLAY_VIDEO_SIGNAL, "RGB").orEmpty().ifBlank { "RGB" }
        set(value) = settingsStore.putString(KEY_OVERLAY_VIDEO_SIGNAL, value.trim())

    var overlayShaderPreset: String
        get() = settingsStore.getString(KEY_OVERLAY_SHADER_PRESET, cl.gakuto.kizuna.launch.RetroShaderPreset.NONE.id)
            .orEmpty()
            .ifBlank { cl.gakuto.kizuna.launch.RetroShaderPreset.NONE.id }
        set(value) = settingsStore.putString(KEY_OVERLAY_SHADER_PRESET, value.trim())

    var overlayAspectRatio: String
        get() = settingsStore.getString(KEY_OVERLAY_ASPECT_RATIO, cl.gakuto.kizuna.launch.RetroAspectPreset.CORE_PROVIDED.id)
            .orEmpty()
            .ifBlank { cl.gakuto.kizuna.launch.RetroAspectPreset.CORE_PROVIDED.id }
        set(value) = settingsStore.putString(KEY_OVERLAY_ASPECT_RATIO, value.trim())

    var retroShaderPreset: cl.gakuto.kizuna.launch.RetroShaderPreset
        get() = cl.gakuto.kizuna.launch.RetroShaderPreset.fromId(overlayShaderPreset)
        set(value) { overlayShaderPreset = value.id }

    /** True when the user picked a global shader in OZ; false means RetroArch's per-core preset rules. */
    val hasGlobalShaderChoice: Boolean
        get() = settingsStore.contains(KEY_OVERLAY_SHADER_PRESET)

    fun clearGlobalShaderChoice() {
        settingsStore.removeAll(listOf(KEY_OVERLAY_SHADER_PRESET))
    }

    var retroAspectPreset: cl.gakuto.kizuna.launch.RetroAspectPreset
        get() = cl.gakuto.kizuna.launch.RetroAspectPreset.fromId(overlayAspectRatio)
        set(value) { overlayAspectRatio = value.id }

    fun platformShaderPreset(systemId: String): cl.gakuto.kizuna.launch.RetroShaderPreset? {
        val key = systemId.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        return cl.gakuto.kizuna.launch.RetroShaderPreset.fromIdOrNull(
            settingsStore.getString(KEY_PLATFORM_SHADER_PRESET + key, null),
        )
    }

    fun setPlatformShaderPreset(systemId: String, preset: cl.gakuto.kizuna.launch.RetroShaderPreset?) {
        val key = systemId.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return
        settingsStore.putString(KEY_PLATFORM_SHADER_PRESET + key, preset?.id)
    }

    fun platformAspectPreset(systemId: String): cl.gakuto.kizuna.launch.RetroAspectPreset? {
        val key = systemId.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        return cl.gakuto.kizuna.launch.RetroAspectPreset.fromIdOrNull(
            settingsStore.getString(KEY_PLATFORM_ASPECT_PRESET + key, null),
        )
    }

    fun setPlatformAspectPreset(systemId: String, preset: cl.gakuto.kizuna.launch.RetroAspectPreset?) {
        val key = systemId.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return
        settingsStore.putString(KEY_PLATFORM_ASPECT_PRESET + key, preset?.id)
    }

    fun gameShaderPreset(gameId: String): cl.gakuto.kizuna.launch.RetroShaderPreset? {
        if (gameId.isBlank()) return null
        return cl.gakuto.kizuna.launch.RetroShaderPreset.fromIdOrNull(
            settingsStore.getString(KEY_GAME_SHADER_PRESET + gameId, null),
        )
    }

    fun setGameShaderPreset(gameId: String, preset: cl.gakuto.kizuna.launch.RetroShaderPreset?) {
        if (gameId.isBlank()) return
        settingsStore.putString(KEY_GAME_SHADER_PRESET + gameId, preset?.id)
    }

    fun gameAspectPreset(gameId: String): cl.gakuto.kizuna.launch.RetroAspectPreset? {
        if (gameId.isBlank()) return null
        return cl.gakuto.kizuna.launch.RetroAspectPreset.fromIdOrNull(
            settingsStore.getString(KEY_GAME_ASPECT_PRESET + gameId, null),
        )
    }

    fun setGameAspectPreset(gameId: String, preset: cl.gakuto.kizuna.launch.RetroAspectPreset?) {
        if (gameId.isBlank()) return
        settingsStore.putString(KEY_GAME_ASPECT_PRESET + gameId, preset?.id)
    }

    fun resolveVideoProfile(gameId: String, systemId: String): cl.gakuto.kizuna.launch.ResolvedRetroVideoProfile {
        val gameShader = gameShaderPreset(gameId)
        val platformShader = platformShaderPreset(systemId)
        // Only an explicit choice in OZ overrides RetroArch; otherwise its per-core preset rules.
        val globalShader = if (settingsStore.contains(KEY_OVERLAY_SHADER_PRESET)) retroShaderPreset else null
        val shader = gameShader ?: platformShader ?: globalShader ?: retroShaderPreset
        val shaderFromOz = gameShader != null || platformShader != null || globalShader != null
        val shaderSource = when {
            gameShader != null -> "Juego"
            platformShader != null -> "Plataforma"
            globalShader != null -> "Global"
            else -> "RetroArch"
        }

        val gameAspect = gameAspectPreset(gameId)
        val platformAspect = platformAspectPreset(systemId)
        val aspect = gameAspect ?: platformAspect ?: retroAspectPreset
        val aspectSource = when {
            gameAspect != null -> "Juego"
            platformAspect != null -> "Plataforma"
            else -> "Global"
        }

        return cl.gakuto.kizuna.launch.ResolvedRetroVideoProfile(
            shader = shader,
            aspect = aspect,
            shaderSource = shaderSource,
            aspectSource = aspectSource,
            shaderFromOz = shaderFromOz,
        )
    }

    var overlayBackdropOpacity: Float
        get() = settingsStore.getString(KEY_OVERLAY_BACKDROP_OPACITY, "0.80")?.toFloatOrNull()?.coerceIn(0.55f, 0.96f) ?: 0.80f
        set(value) = settingsStore.putString(KEY_OVERLAY_BACKDROP_OPACITY, value.coerceIn(0.55f, 0.96f).toString())

    var overlayAutoPause: Boolean
        get() = settingsStore.getBoolean(KEY_OVERLAY_AUTO_PAUSE, true)
        set(value) = settingsStore.putBoolean(KEY_OVERLAY_AUTO_PAUSE, value)

    /** Active UI & translation language (ES, EN, ZH, JA, DE, FR). */
    var appLanguage: AppLanguage
        get() = AppLanguage.fromCode(settingsStore.getString(KEY_APP_LANGUAGE, AppLanguage.ES.code))
        set(value) = settingsStore.putString(KEY_APP_LANGUAGE, value.code)

    /** Optional user-selected animated GIF / image URI for the game launch loading screen. */
    var customLoadingGifUri: String?
        get() = settingsStore.getString(KEY_CUSTOM_LOADING_GIF_URI, null)?.takeIf { it.isNotBlank() }
        set(value) = settingsStore.putString(KEY_CUSTOM_LOADING_GIF_URI, value?.trim()?.takeIf { it.isNotBlank() })

    /** Side of the screen the floating OZ button snaps to: true = left, false = right. */
    var overlayButtonOnLeft: Boolean
        get() = settingsStore.getBoolean(KEY_OVERLAY_BUTTON_LEFT, false)
        set(value) = settingsStore.putBoolean(KEY_OVERLAY_BUTTON_LEFT, value)

    /** Vertical position of the floating OZ button as a fraction of the free screen height. */
    var overlayButtonY: Float
        get() = settingsStore.getString(KEY_OVERLAY_BUTTON_Y, "0.30")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.30f
        set(value) = settingsStore.putString(KEY_OVERLAY_BUTTON_Y, value.coerceIn(0f, 1f).toString())

    /** Per-orientation floating OZ button memory (Antigravity Signature). */
    fun overlayButtonOnLeftFor(landscape: Boolean): Boolean {
        val key = if (landscape) KEY_OVERLAY_BUTTON_LEFT_LAND else KEY_OVERLAY_BUTTON_LEFT_PORT
        return if (settingsStore.contains(key)) settingsStore.getBoolean(key, false) else overlayButtonOnLeft
    }

    fun overlayButtonYFor(landscape: Boolean): Float {
        val key = if (landscape) KEY_OVERLAY_BUTTON_Y_LAND else KEY_OVERLAY_BUTTON_Y_PORT
        return settingsStore.getString(key, null)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: overlayButtonY
    }

    fun saveOverlayButtonPositionFor(landscape: Boolean, onLeft: Boolean, yFraction: Float) {
        val clamped = yFraction.coerceIn(0f, 1f)
        overlayButtonOnLeft = onLeft
        overlayButtonY = clamped
        val leftKey = if (landscape) KEY_OVERLAY_BUTTON_LEFT_LAND else KEY_OVERLAY_BUTTON_LEFT_PORT
        val yKey = if (landscape) KEY_OVERLAY_BUTTON_Y_LAND else KEY_OVERLAY_BUTTON_Y_PORT
        settingsStore.putBoolean(leftKey, onLeft)
        settingsStore.putString(yKey, clamped.toString())
    }

    /**
     * Opacity of the floating OZ button after a few seconds untouched. It never goes below
     * [OVERLAY_BUTTON_MIN_IDLE_ALPHA]: the button is the way into the menu, so it can't vanish.
     */
    var overlayButtonIdleAlpha: Float
        get() = settingsStore.getString(KEY_OVERLAY_BUTTON_IDLE_ALPHA, "0.45")?.toFloatOrNull()
            ?.coerceIn(OVERLAY_BUTTON_MIN_IDLE_ALPHA, 1f) ?: 0.45f
        set(value) = settingsStore.putString(KEY_OVERLAY_BUTTON_IDLE_ALPHA, value.coerceIn(OVERLAY_BUTTON_MIN_IDLE_ALPHA, 1f).toString())

    /**
     * Last real evidence about RetroArch's command port: "ok" (GET_STATUS answered during a game)
     * or "not_listening" (it never answered). Null until a game has been played with OZ.
     */
    var retroArchCommandsLastResult: String?
        get() = settingsStore.getString(KEY_RA_COMMANDS_LAST_RESULT, null)?.takeIf { it.isNotBlank() }
        set(value) = settingsStore.putString(KEY_RA_COMMANDS_LAST_RESULT, value)

    /** When [retroArchCommandsLastResult] was recorded (epoch millis), 0 if never. */
    var retroArchCommandsLastCheckedAt: Long
        get() = settingsStore.getString(KEY_RA_COMMANDS_LAST_AT, null)?.toLongOrNull() ?: 0L
        set(value) = settingsStore.putString(KEY_RA_COMMANDS_LAST_AT, value.toString())

    fun recordRetroArchCommands(answered: Boolean, now: Long = System.currentTimeMillis()) {
        retroArchCommandsLastResult = if (answered) RA_COMMANDS_OK else RA_COMMANDS_NOT_LISTENING
        retroArchCommandsLastCheckedAt = now
    }

    var onboardingCompleted: Boolean
        get() = settingsStore.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = settingsStore.putBoolean(KEY_ONBOARDING_COMPLETED, value)

    var onboardingStep: Int
        get() = settingsStore.getInt(KEY_ONBOARDING_STEP, 0)
        set(value) = settingsStore.putInt(KEY_ONBOARDING_STEP, value.coerceAtLeast(0))

    fun cachedLogoUrl(gameId: String): String? =
        settingsStore.getString(KEY_CACHED_LOGO_URL + gameId, null)?.takeIf { it.isNotBlank() }

    fun setCachedLogoUrl(gameId: String, url: String?) {
        settingsStore.putString(KEY_CACHED_LOGO_URL + gameId, url?.trim()?.takeIf { it.isNotBlank() })
    }

    var autoLaunchAfterDownload: Boolean
        get() = settingsStore.getBoolean(KEY_AUTO_LAUNCH_AFTER_DOWNLOAD, true)
        set(value) = settingsStore.putBoolean(KEY_AUTO_LAUNCH_AFTER_DOWNLOAD, value)

    var ftpTargetsJson: String
        get() = getSecret(KEY_FTP_TARGETS_JSON)
        set(value) = putSecret(KEY_FTP_TARGETS_JSON, value)

    var pcHubUrl: String
        get() = settingsStore.getString(KEY_PC_HUB_URL, "").orEmpty()
        set(value) = settingsStore.putString(KEY_PC_HUB_URL, value.trim())

    /** Pairing code shown by the PC Hub (Ajustes › Red LAN); sent as X-Oz-Token. */
    var pcHubPairingToken: String
        get() = getSecret(KEY_PC_HUB_TOKEN)
        set(value) = putSecret(KEY_PC_HUB_TOKEN, value.trim())

    var geminiApiKey: String
        get() = getSecret(KEY_GEMINI_API_KEY)
        set(value) = putSecret(KEY_GEMINI_API_KEY, value.trim())

    var geminiModel: String
        get() = settingsStore.getString(KEY_GEMINI_MODEL, "gemini-2.5-flash").orEmpty().ifBlank { "gemini-2.5-flash" }
        set(value) = settingsStore.putString(KEY_GEMINI_MODEL, value.trim().ifBlank { "gemini-2.5-flash" })

    fun cachedDescription(gameId: String): String? =
        (gameStore.get(gameId)?.cachedDescription ?: settingsStore.getString("$KEY_GAME_DESCRIPTION$gameId", null))
            ?.takeIf { it.isNotBlank() }

    fun setCachedDescription(gameId: String, description: String) =
        gameStore.saveCachedDescription(gameId, description)

    data class PatchedRomMeta(
        val path: String,
        val label: String,
        val format: String,
    )

    fun patchedRom(gameId: String): PatchedRomMeta? {
        val roomRow = gameStore.get(gameId)
        val path = roomRow?.patchedRomPath?.takeIf { it.isNotBlank() }
            ?: settingsStore.getString("$KEY_PATCHED_ROM_PATH$gameId", null)?.takeIf { it.isNotBlank() }
            ?: return null
        val file = java.io.File(path)
        if (!file.isFile || !file.canRead()) return null
        return PatchedRomMeta(
            path = path,
            label = roomRow?.patchedRomLabel ?: settingsStore.getString("$KEY_PATCHED_ROM_LABEL$gameId", "Traducción [ES]").orEmpty(),
            format = roomRow?.patchedRomFormat ?: settingsStore.getString("$KEY_PATCHED_ROM_FORMAT$gameId", "IPS").orEmpty(),
        )
    }

    fun setPatchedRom(gameId: String, path: String, label: String, format: String) =
        gameStore.savePatchedRom(gameId, path, label, format)

    fun clearPatchedRom(gameId: String) =
        gameStore.clearPatchedRom(gameId)

    fun isRetroArchCoreConfirmed(packageName: String, coreName: String): Boolean =
        settingsStore.getStringSet(KEY_RETROARCH_CONFIRMED_CORES)
            .contains("${packageName.trim()}|${coreName.trim().lowercase()}")

    fun setRetroArchCoreConfirmed(packageName: String, coreName: String, confirmed: Boolean) {
        val key = "${packageName.trim()}|${coreName.trim().lowercase()}"
        val values = settingsStore.getStringSet(KEY_RETROARCH_CONFIRMED_CORES).toMutableSet()
        if (confirmed) values += key else values -= key
        settingsStore.putStringSet(KEY_RETROARCH_CONFIRMED_CORES, values)
    }

    fun engineMode(systemId: String): EngineMode =
        EngineMode.fromKey(settingsStore.getString("$KEY_ENGINE_MODE$systemId", EngineMode.AUTO.key))

    fun setEngineMode(systemId: String, mode: EngineMode) =
        settingsStore.putString("$KEY_ENGINE_MODE$systemId", mode.key)

    fun externalEmulatorPackage(systemId: String): String? =
        settingsStore.getString("$KEY_EXTERNAL_PACKAGE$systemId", null)?.takeIf(String::isNotBlank)

    fun setExternalEmulatorPackage(systemId: String, packageName: String?) =
        settingsStore.putString("$KEY_EXTERNAL_PACKAGE$systemId", packageName?.trim()?.takeIf { it.isNotBlank() })

    fun restoreAutomaticEngine(systemId: String) =
        settingsStore.removeAll(listOf("$KEY_ENGINE_MODE$systemId", "$KEY_EXTERNAL_PACKAGE$systemId"))

    fun restoreAllAutomaticEngines(systemIds: Collection<String>) {
        val keys = systemIds.flatMap { listOf("$KEY_ENGINE_MODE$it", "$KEY_EXTERNAL_PACKAGE$it") }
        settingsStore.removeAll(keys)
    }

    var ps2EmulatorPackage: String
        get() = settingsStore.getString(KEY_PS2_PACKAGE, "").orEmpty()
        set(value) = settingsStore.putString(KEY_PS2_PACKAGE, value.trim())

    var threeDsEmulatorPackage: String
        get() = settingsStore.getString(KEY_3DS_PACKAGE, "").orEmpty()
        set(value) = settingsStore.putString(KEY_3DS_PACKAGE, value.trim())

    var deleteAfterPlay: Boolean
        get() = settingsStore.getBoolean(KEY_DELETE_AFTER_PLAY, true)
        set(value) = settingsStore.putBoolean(KEY_DELETE_AFTER_PLAY, value)

    var skipIndexedSystems: Boolean
        get() = settingsStore.getBoolean(KEY_SKIP_INDEXED, true)
        set(value) = settingsStore.putBoolean(KEY_SKIP_INDEXED, value)

    var catalogPerformanceMode: CatalogPerformanceMode
        get() = CatalogPerformanceMode.fromKey(settingsStore.getString(KEY_CATALOG_PERFORMANCE, CatalogPerformanceMode.FLUID.key))
        set(value) = settingsStore.putString(KEY_CATALOG_PERFORMANCE, value.key)

    private fun migrateLegacyKizunaIfNeeded(context: Context) {
        if (settingsStore.getBoolean(KEY_LEGACY_MIGRATED, false)) return
        val legacyFile = java.io.File(context.applicationInfo.dataDir, "shared_prefs/gakuto_kizuna.xml")
        if (!legacyFile.exists()) {
            settingsStore.putBoolean(KEY_LEGACY_MIGRATED, true)
            return
        }
        val legacy = context.getSharedPreferences("gakuto_kizuna", Context.MODE_PRIVATE)
        val cacheUpdates = linkedMapOf<String, Any?>(KEY_LEGACY_MIGRATED to true)
        legacy.getString("library_tree", null)?.takeIf { !settingsStore.contains(KEY_GLOBAL_VIRTUAL_TREE) }?.let {
            cacheUpdates[KEY_GLOBAL_VIRTUAL_TREE] = it
        }
        legacy.getString("iisu_assets_tree", null)?.takeIf { !settingsStore.contains(KEY_IISU_ASSETS_TREE) }?.let {
            cacheUpdates[KEY_IISU_ASSETS_TREE] = it
        }
        legacy.getString("retroarch_package", null)?.takeIf { !settingsStore.contains(KEY_RETROARCH_PACKAGE) }?.let {
            cacheUpdates[KEY_RETROARCH_PACKAGE] = it
        }
        legacy.getString("ps2_package", null)?.takeIf { !settingsStore.contains(KEY_PS2_PACKAGE) }?.let {
            cacheUpdates[KEY_PS2_PACKAGE] = it
        }
        legacy.getString("n3ds_package", null)?.takeIf { !settingsStore.contains(KEY_3DS_PACKAGE) }?.let {
            cacheUpdates[KEY_3DS_PACKAGE] = it
        }
        if (legacy.contains("delete_after_play") && !settingsStore.contains(KEY_DELETE_AFTER_PLAY)) {
            cacheUpdates[KEY_DELETE_AFTER_PLAY] = legacy.getBoolean("delete_after_play", true)
        }
        legacy.all.forEach { (key, value) ->
            when {
                key.startsWith("artwork_") && value is String -> {
                    val gameId = key.removePrefix("artwork_")
                    setCustomArtworkUrl(gameId, value)
                    setGameArtworkMode(gameId, ArtworkMode.CUSTOM)
                }
                key.startsWith("source_") && value is String -> {
                    val gameId = key.removePrefix("source_")
                    if (!settingsStore.contains("$KEY_SOURCE$gameId")) cacheUpdates["$KEY_SOURCE$gameId"] = value
                }
            }
        }
        settingsStore.updateSync(cacheUpdates) { prefs ->
            cacheUpdates.forEach { (k, v) ->
                when (v) {
                    is Boolean -> prefs[booleanPreferencesKey(k)] = v
                    is String -> prefs[stringPreferencesKey(k)] = v
                }
            }
        }
    }

    companion object {
        private val secretCache = java.util.concurrent.ConcurrentHashMap<String, String>()
        internal val SURFACE_SIZES = setOf("1x1", "2x1", "2x2")

        internal fun resizedSurfacePlacement(
            current: SurfacePlacement?,
            requestedSize: String,
        ): SurfacePlacement {
            val safeSize = requestedSize.takeIf { it in SURFACE_SIZES } ?: "1x1"
            return SurfacePlacement(
                page = current?.page?.coerceAtLeast(0) ?: 0,
                slot = current?.slot?.coerceAtLeast(0) ?: 0,
                size = safeSize,
            )
        }

        internal const val KEY_GLOBAL_VIRTUAL_TREE = "global_virtual_tree"
        internal const val KEY_SYSTEM_VIRTUAL_TREE = "system_virtual_tree_"
        internal const val KEY_GLOBAL_ROM_TREE = "global_rom_tree"
        internal const val KEY_SYSTEM_ROM_TREE = "system_rom_tree_"
        internal const val KEY_IISU_ASSETS_TREE = "iisu_assets_tree"
        internal const val KEY_IISU_INTEGRATION_ENABLED = "iisu_integration_enabled"
        internal const val KEY_IISU_LAST_SYNC_AT = "iisu_last_sync_at"
        internal const val KEY_IISU_LAST_SYNC_DESCRIPTORS = "iisu_last_sync_descriptors"
        internal const val KEY_IISU_LAST_SYNC_SYSTEMS = "iisu_last_sync_systems"
        internal const val KEY_LOCAL_ARTWORK_TREE = "local_artwork_tree"
        internal const val KEY_FBNEO_BIOS_TREE = "fbneo_bios_tree"
        internal const val KEY_ARTWORK_MODE = "artwork_mode"
        internal const val KEY_GAME_TILE_STYLE = "game_tile_style"
        internal const val KEY_APP_THEME_MODE = "app_theme_mode"
        internal const val KEY_APP_THEME_PRESET = "app_theme_preset"
        internal const val KEY_CYBER_VAULT_THEME_MIGRATED = "cyber_vault_theme_migrated_v1"
        internal const val KEY_APP_ORIENTATION_MODE = "app_orientation_mode"
        internal const val KEY_GAME_GRID_DENSITY = "game_grid_density"
        internal const val KEY_WALLPAPER_URI = "wallpaper_uri"
        internal const val KEY_WALLPAPER_KIND = "wallpaper_kind"
        internal const val KEY_NAV_SOUNDTRACK_URI = "navigation_soundtrack_uri"
        internal const val KEY_NAV_SOUNDTRACK_ENABLED = "navigation_soundtrack_enabled"
        internal const val KEY_HERO_MEDIA_URI = "hero_media_uri_"
        internal const val KEY_HERO_MEDIA_KIND = "hero_media_kind_"
        internal const val KEY_HERO_MEDIA_AUDIO = "hero_media_audio_"
        internal const val KEY_SURFACE_PLACEMENT = "surface_placement_"
        internal const val KEY_STEAMGRIDDB_API_KEY = "steamgriddb_api_key"
        internal const val KEY_RA_USER = "retroachievements_user"
        internal const val KEY_RA_API_KEY = "retroachievements_api_key"
        internal const val KEY_GAME_ARTWORK_MODE = "game_artwork_mode_"
        internal const val KEY_CUSTOM_ARTWORK_URL = "custom_artwork_url_"
        internal const val KEY_CUSTOM_ARTWORK_URI = "custom_artwork_uri_"
        internal const val KEY_SYNCED_ARTWORK_TITLE = "synced_artwork_title_"
        internal const val KEY_SYNCED_ARTWORK_REPO = "synced_artwork_repo_"
        internal const val KEY_SYNCED_ARTWORK_LOCAL_URI = "synced_artwork_local_uri_"
        internal const val KEY_SYNCED_GAME_ICON_LOCAL_URI = "synced_game_icon_local_uri_"
        internal const val KEY_STEAMGRID_ICONS_CLEARED = "steamgrid_icons_cleared_v1"
        internal const val KEY_STEAMGRIDDB_GAME_ID = "steamgriddb_game_id_"
        internal const val KEY_COLLECTION_ARTWORK_SYNC_RESOLVED = "collection_artwork_sync_resolved_"
        internal const val KEY_COLLECTION_ARTWORK_SYNC_TOTAL = "collection_artwork_sync_total_"
        internal const val KEY_COLLECTION_ARTWORK_SYNC_AT = "collection_artwork_sync_at_"
        internal const val KEY_SOURCE = "authorized_source_"
        internal const val KEY_SOURCE_FILENAME = "authorized_source_filename_"
        internal const val KEY_SOURCE_SIZE = "authorized_source_size_"
        private val BIOS_NOTICE_LOCK = Any()
        internal const val KEY_MULTIDISC_SOURCES = "multidisc_sources_"
        internal const val KEY_ROMGI_AUTO = "romgi_auto_enabled"
        internal const val KEY_ROMGI_WIFI_ONLY = "romgi_wifi_only"
        internal const val KEY_ROMGI_TORRENTS = "romgi_torrents_enabled"
        internal const val KEY_PREFERRED_REGION = "preferred_region"
        internal const val KEY_RETROARCH_PACKAGE = "retroarch_package"
        internal const val KEY_RETROARCH_CORE_TREE = "retroarch_core_tree"
        internal const val KEY_RETROARCH_SYSTEM_TREE = "retroarch_system_tree"
        internal const val KEY_RETROARCH_OVERLAY_TREE = "retroarch_overlay_tree"
        internal const val KEY_RETROARCH_AUTO_INSTALL_CORES = "retroarch_auto_install_cores"
        internal const val KEY_IN_GAME_OVERLAY_ENABLED = "in_game_overlay_enabled"
        internal const val KEY_OVERLAY_VIDEO_SIGNAL = "overlay_video_signal"
        internal const val KEY_OVERLAY_SHADER_PRESET = "overlay_shader_preset"
        internal const val KEY_OVERLAY_ASPECT_RATIO = "overlay_aspect_ratio"
        internal const val KEY_PLATFORM_SHADER_PRESET = "platform_shader_preset_"
        internal const val KEY_PLATFORM_ASPECT_PRESET = "platform_aspect_preset_"
        internal const val KEY_GAME_SHADER_PRESET = "game_shader_preset_"
        internal const val KEY_GAME_ASPECT_PRESET = "game_aspect_preset_"
        internal const val KEY_OVERLAY_BACKDROP_OPACITY = "overlay_backdrop_opacity"
        internal const val KEY_OVERLAY_AUTO_PAUSE = "overlay_auto_pause"
        internal const val KEY_OVERLAY_BUTTON_LEFT = "overlay_button_left"
        internal const val KEY_OVERLAY_BUTTON_Y = "overlay_button_y"
        internal const val KEY_OVERLAY_BUTTON_LEFT_LAND = "overlay_button_left_land"
        internal const val KEY_OVERLAY_BUTTON_Y_LAND = "overlay_button_y_land"
        internal const val KEY_OVERLAY_BUTTON_LEFT_PORT = "overlay_button_left_port"
        internal const val KEY_OVERLAY_BUTTON_Y_PORT = "overlay_button_y_port"
        internal const val KEY_OVERLAY_BUTTON_IDLE_ALPHA = "overlay_button_idle_alpha"
        const val OVERLAY_BUTTON_MIN_IDLE_ALPHA = 0.30f
        internal const val KEY_RA_COMMANDS_LAST_RESULT = "ra_commands_last_result"
        internal const val KEY_RA_COMMANDS_LAST_AT = "ra_commands_last_at"
        const val RA_COMMANDS_OK = "ok"
        const val RA_COMMANDS_NOT_LISTENING = "not_listening"
        internal const val KEY_CUSTOM_LOADING_GIF_URI = "custom_loading_gif_uri"
        internal const val KEY_APP_LANGUAGE = "app_language"
        internal const val KEY_ONBOARDING_COMPLETED = "oz_onboarding_completed"
        internal const val KEY_ONBOARDING_STEP = "oz_onboarding_step"
        internal const val KEY_CACHED_LOGO_URL = "cached_logo_url_"
        internal const val KEY_AUTO_LAUNCH_AFTER_DOWNLOAD = "auto_launch_after_download"
        internal const val KEY_FTP_TARGETS_JSON = "ftp_targets_json"
        internal const val KEY_PC_HUB_URL = "pc_hub_url"
        internal const val KEY_PC_HUB_TOKEN = "pc_hub_pairing_token"
        internal const val KEY_GAME_DESCRIPTION = "game_description_"
        internal const val KEY_PATCHED_ROM_PATH = "patched_rom_path_"
        internal const val KEY_PATCHED_ROM_LABEL = "patched_rom_label_"
        internal const val KEY_PATCHED_ROM_FORMAT = "patched_rom_format_"
        internal const val KEY_RETROARCH_CONFIRMED_CORES = "retroarch_confirmed_cores"
        internal const val KEY_ENGINE_MODE = "engine_mode_"
        internal const val KEY_EXTERNAL_PACKAGE = "external_emulator_package_"
        internal const val KEY_PS2_PACKAGE = "ps2_package"
        internal const val KEY_3DS_PACKAGE = "n3ds_package"
        internal const val KEY_DELETE_AFTER_PLAY = "delete_after_play"
        internal const val KEY_SKIP_INDEXED = "skip_indexed"
        internal const val KEY_CATALOG_PERFORMANCE = "catalog_performance_mode"
        internal const val KEY_LEGACY_MIGRATED = "legacy_preferences_migrated"
        internal const val KEY_GEMINI_API_KEY = "gemini_api_key"
        internal const val KEY_GEMINI_MODEL = "gemini_model"
    }
}
