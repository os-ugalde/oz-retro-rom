package cl.gakuto.kizuna.ui.compose

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import cl.gakuto.kizuna.OzApplication
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
import cl.gakuto.kizuna.catalog.CatalogSearchItem
import cl.gakuto.kizuna.catalog.CatalogSystem
import cl.gakuto.kizuna.catalog.DynamicSmartList
import cl.gakuto.kizuna.catalog.GameMood
import cl.gakuto.kizuna.catalog.GameSynopsis
import cl.gakuto.kizuna.catalog.LibretroCatalogRepository
import cl.gakuto.kizuna.data.AppOrientationMode
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.CollectionSummary
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.GameGridDensity
import cl.gakuto.kizuna.data.LibraryRepository
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.ftp.FtpTargetConfig
import cl.gakuto.kizuna.ftp.FtpTransferJob
import cl.gakuto.kizuna.hub.DiscoveredLanHub
import cl.gakuto.kizuna.hub.HubRemoteGame
import cl.gakuto.kizuna.launch.SteamGridDbClient
import cl.gakuto.kizuna.patcher.SpanishPatchCandidate
import cl.gakuto.kizuna.sagas.SagaAiAuditReport
import cl.gakuto.kizuna.sagas.SagaSnapshot
import cl.gakuto.kizuna.sagas.SagaSummaryRef
import cl.gakuto.kizuna.ui.compose.domain.CatalogDomainHolder
import cl.gakuto.kizuna.ui.compose.domain.HomeDomainHolder
import cl.gakuto.kizuna.ui.compose.domain.HubSyncDomainHolder
import cl.gakuto.kizuna.ui.compose.domain.SagasDomainHolder
import cl.gakuto.kizuna.ui.compose.domain.SettingsDomainHolder
import cl.gakuto.kizuna.util.CatalogFilterState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class LibrarySection(val label: String) {
    ALL("Todos"),
    FAVORITES("Favoritos"),
    RECENT("Recientes"),
    DOWNLOADED("Descargados"),
    IMPORTED("Importados"),
    PLATFORM("Por consola"),
}

data class CollectionDownloadUi(
    val running: Boolean = false,
    val stage: String = "",
    val gameTitle: String = "",
    val completed: Int = 0,
    val total: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
)

data class CollectionArtworkSyncUi(
    val running: Boolean = false,
    val stage: String = "",
    val gameTitle: String = "",
    val completed: Int = 0,
    val total: Int = 0,
    val resolved: Int = 0,
    val missing: Int = 0,
    val syncedAt: Long = 0L,
)

data class InlineDownloadUi(
    val gameId: String,
    val gameTitle: String = "",
    val active: Boolean = false,
    val stage: String = "",
    val downloaded: Long = 0L,
    val total: Long = -1L,
    val bytesPerSecond: Long = 0L,
    val peers: Int = 0,
    val isTorrent: Boolean = false,
    val sourceLabel: String = "",
    val candidateIndex: Int = 0,
    val candidateCount: Int = 1,
    val speedHistory: List<Long> = emptyList(),
    val etaSeconds: Long? = null,
    val error: String? = null,
    val completed: Boolean = false,
) {
    val canSwitchSource: Boolean
        get() = active && candidateCount > 1 && candidateIndex + 1 < candidateCount
}

data class CatalogPreparationUi(
    val running: Boolean = false,
    val readySystems: Int = 0,
    val totalSystems: Int = 0,
    val gameCount: Int = 0,
    val currentSystem: String = "",
    val stage: String = "",
    val failures: Int = 0,
    val elapsedMillis: Long = 0L,
)

/**
 * Compatibility facade composing cohesive domain holders:
 * [HomeDomainHolder], [CatalogDomainHolder], [SagasDomainHolder], [HubSyncDomainHolder], [SettingsDomainHolder].
 */
class OzViewModel(application: Application) : AndroidViewModel(application) {
    private val database: OzDatabase = (application as? OzApplication)?.database ?: OzDatabase.get(application)
    private val repository = LibraryRepository(database)
    private val catalogRepo = LibretroCatalogRepository(application, database)
    val preferences = AppPreferences(application)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val _appLanguage = kotlinx.coroutines.flow.MutableStateFlow(preferences.appLanguage)
    val appLanguage: StateFlow<cl.gakuto.kizuna.data.AppLanguage> = _appLanguage
    fun setAppLanguage(language: cl.gakuto.kizuna.data.AppLanguage) {
        preferences.appLanguage = language
        _appLanguage.value = language
    }

    val sagasDomain = SagasDomainHolder(
        application = application,
        scope = viewModelScope,
        repository = repository,
        preferences = preferences,
        messages = messages,
    )

    val hubSyncDomain = HubSyncDomainHolder(
        application = application,
        scope = viewModelScope,
        database = database,
        preferences = preferences,
        messages = messages,
        onSyncSagasCatalog = { baseUrl -> sagasDomain.syncCatalogFromHub(baseUrl) },
    )

    val homeDomain = HomeDomainHolder(
        application = application,
        scope = viewModelScope,
        database = database,
        repository = repository,
        preferences = preferences,
        hubSyncRepository = hubSyncDomain.hubSyncRepository,
        messages = messages,
    )

    val catalogDomain = CatalogDomainHolder(
        application = application,
        scope = viewModelScope,
        database = database,
        repository = repository,
        catalog = catalogRepo,
        preferences = preferences,
        collectionSummaries = homeDomain.collectionSummaries,
        pcHubUrlProvider = { hubSyncDomain.pcHubUrl.value },
        messages = messages,
    )

    val settingsDomain = SettingsDomainHolder(
        application = application,
        scope = viewModelScope,
        repository = repository,
        preferences = preferences,
        messages = messages,
        onGameRefresh = { gameId -> homeDomain.refreshSelectedGameIfMatches(gameId) },
    )

    // Settings streams & actions
    val appThemeMode: StateFlow<AppThemeMode> = settingsDomain.appThemeMode
    val appThemePreset = settingsDomain.appThemePreset
    val appOrientationMode: StateFlow<AppOrientationMode> = settingsDomain.appOrientationMode
    val gameGridDensity: StateFlow<GameGridDensity> = settingsDomain.gameGridDensity
    val autoLaunchAfterDownload: StateFlow<Boolean> = settingsDomain.autoLaunchAfterDownload
    val retroAutoInstallCores: StateFlow<Boolean> = settingsDomain.retroAutoInstallCores
    val internetArchiveState: StateFlow<InternetArchiveAuthManager.State> = settingsDomain.internetArchiveState
    val isValidatingIA: StateFlow<Boolean> = settingsDomain.isValidatingIA
    val artworkCandidates: StateFlow<List<SteamGridDbClient.Asset>> = settingsDomain.artworkCandidates
    val isFetchingArtwork: StateFlow<Boolean> = settingsDomain.isFetchingArtwork
    val geminiApiKey: StateFlow<String> = settingsDomain.geminiApiKey
    val geminiModel: StateFlow<String> = settingsDomain.geminiModel

    fun setGeminiApiKey(key: String) = settingsDomain.setGeminiApiKey(key)
    fun setGeminiModel(model: String) = settingsDomain.setGeminiModel(model)
    fun setAppThemeMode(mode: AppThemeMode) = settingsDomain.setAppThemeMode(mode)
    fun setAppThemePreset(preset: cl.gakuto.kizuna.data.AppThemePreset) = settingsDomain.setAppThemePreset(preset)
    fun setAppOrientationMode(mode: AppOrientationMode) = settingsDomain.setAppOrientationMode(mode)
    fun setGameGridDensity(value: GameGridDensity) = settingsDomain.setGameGridDensity(value)
    fun setAutoLaunchAfterDownload(enabled: Boolean) = settingsDomain.setAutoLaunchAfterDownload(enabled)
    fun setRetroAutoInstallCores(enabled: Boolean) = settingsDomain.setRetroAutoInstallCores(enabled)
    fun refreshInternetArchiveState(validate: Boolean = false) = settingsDomain.refreshInternetArchiveState(validate)
    fun disconnectInternetArchive() = settingsDomain.disconnectInternetArchive()
    fun publishGameToIisu(game: GameEntity) = settingsDomain.publishGameToIisu(game)
    fun syncSelectedCollectionWithIisu() = settingsDomain.syncSelectedCollectionWithIisu(catalogDomain.selectedCollectionId.value)
    fun fetchArtworkCandidates(game: GameEntity, style: String) = settingsDomain.fetchArtworkCandidates(game, style)
    fun setManualArtwork(gameId: String, url: String) = settingsDomain.setManualArtwork(gameId, url)
    fun restoreAutomaticArtwork(gameId: String) = settingsDomain.restoreAutomaticArtwork(gameId)

    // Home streams & actions
    val recent: StateFlow<List<GameEntity>> = homeDomain.recent
    val favorites: StateFlow<List<GameEntity>> = homeDomain.favorites
    val local: StateFlow<List<GameEntity>> = homeDomain.local
    val localSystemCounts: StateFlow<List<cl.gakuto.kizuna.data.SystemGameCount>> = homeDomain.localSystemCounts
    val librarySystemCounts: StateFlow<List<cl.gakuto.kizuna.data.SystemGameCount>> = homeDomain.librarySystemCounts
    val continuePlaying: StateFlow<List<GameEntity>> = homeDomain.continuePlaying
    val quickResumeHero = homeDomain.quickResumeHero
    val collectionSummaries: StateFlow<List<CollectionSummary>> = homeDomain.collectionSummaries
    val featuredCollections: StateFlow<List<CollectionSummary>> = homeDomain.featuredCollections
    val dynamicSmartLists: StateFlow<List<DynamicSmartList>> = homeDomain.dynamicSmartLists
    val selectedGame: StateFlow<GameEntity?> = homeDomain.selectedGame
    val selectedSynopsis: StateFlow<GameSynopsis?> = homeDomain.selectedSynopsis
    val selectedPatchedRom: StateFlow<AppPreferences.PatchedRomMeta?> = homeDomain.selectedPatchedRom
    val patchCandidates: StateFlow<List<SpanishPatchCandidate>> = homeDomain.patchCandidates
    val isSearchingPatches: StateFlow<Boolean> = homeDomain.isSearchingPatches
    val isApplyingPatch: StateFlow<Boolean> = homeDomain.isApplyingPatch
    val moodPicks: StateFlow<List<GameEntity>> = homeDomain.moodPicks

    fun openGame(gameId: String) = homeDomain.openGame(gameId)
    fun hasPatchedRom(gameId: String): Boolean = homeDomain.hasPatchedRom(gameId)
    fun rollMoodPicks(mood: GameMood, offset: Int) = homeDomain.rollMoodPicks(mood, offset)
    fun searchSpanishPatches(game: GameEntity) = homeDomain.searchSpanishPatches(game)
    fun applyLocalPatchUri(game: GameEntity, patchUri: android.net.Uri, label: String = "") = homeDomain.applyLocalPatchUri(game, patchUri, label)
    fun applyRemoteSpanishPatch(game: GameEntity, candidate: SpanishPatchCandidate) = homeDomain.applyRemoteSpanishPatch(game, candidate)
    fun clearPatchedRom(gameId: String) = homeDomain.clearPatchedRom(gameId)
    fun toggleFavorite(gameId: String) = homeDomain.toggleFavorite(gameId)
    fun toggleCollection(collectionId: String, gameId: String) = homeDomain.toggleCollection(collectionId, gameId)
    fun markImported(gameId: String, uri: String) = homeDomain.markImported(gameId, uri)
    fun deleteDownloadedRom(gameId: String) = homeDomain.deleteDownloadedRom(gameId)

    // Catalog streams & actions
    val systems: List<CatalogSystem> = catalogDomain.systems
    val sourceIndexCatalogSystems: List<CatalogSystem> = catalogDomain.sourceIndexCatalogSystems
    val catalogQuery: StateFlow<String> = catalogDomain.catalogQuery
    val catalogPlatformFilter: StateFlow<String> = catalogDomain.catalogPlatformFilter
    val catalogSearchResults: StateFlow<List<CatalogSearchItem>> = catalogDomain.catalogSearchResults
    val catalogSearching: StateFlow<Boolean> = catalogDomain.catalogSearching
    val catalogShardCount: StateFlow<Int> = catalogDomain.catalogShardCount
    val catalogFilters: StateFlow<CatalogFilterState> = catalogDomain.catalogFilters
    val catalogPreparation: StateFlow<CatalogPreparationUi> = catalogDomain.catalogPreparation
    val catalogGames: Flow<PagingData<GameEntity>> = catalogDomain.catalogGames
    val collectionQuery: StateFlow<String> = catalogDomain.collectionQuery
    val collectionFilters: StateFlow<CatalogFilterState> = catalogDomain.collectionFilters
    val selectedCollection: StateFlow<CollectionSummary?> = catalogDomain.selectedCollection
    val collectionGames: Flow<PagingData<GameEntity>> = catalogDomain.collectionGames
    val librarySection: StateFlow<LibrarySection> = catalogDomain.librarySection
    val libraryPlatform: StateFlow<String?> = catalogDomain.libraryPlatform
    val libraryQuery: StateFlow<String> = catalogDomain.libraryQuery
    val librarySort = catalogDomain.librarySort
    val libraryGames: Flow<PagingData<GameEntity>> = catalogDomain.libraryGames
    val downloadUi: StateFlow<CollectionDownloadUi> = catalogDomain.downloadUi
    val artworkSyncUi: StateFlow<CollectionArtworkSyncUi> = catalogDomain.artworkSyncUi

    fun setCatalogQuery(value: String) = catalogDomain.setCatalogQuery(value)
    fun setCatalogPlatformFilter(platform: String) = catalogDomain.setCatalogPlatformFilter(platform)
    fun clearCatalogSearch() = catalogDomain.clearCatalogSearch()
    suspend fun materializeCatalogItem(item: CatalogSearchItem): GameEntity = catalogDomain.materializeCatalogItem(item)
    fun setCatalogFilters(value: CatalogFilterState) = catalogDomain.setCatalogFilters(value)
    fun prepareCompleteCatalog() = catalogDomain.prepareCompleteCatalog()
    fun rebuildCompleteCatalog() = catalogDomain.rebuildCompleteCatalog()
    fun cancelCatalogPreparation() = catalogDomain.cancelCatalogPreparation()
    fun openCollection(id: String) = catalogDomain.openCollection(id)
    fun setCollectionQuery(value: String) = catalogDomain.setCollectionQuery(value)
    fun setCollectionFilters(value: CatalogFilterState) = catalogDomain.setCollectionFilters(value)
    fun setLibrarySection(value: LibrarySection) = catalogDomain.setLibrarySection(value)
    fun setLibraryPlatform(systemId: String?) = catalogDomain.setLibraryPlatform(systemId)
    fun setLibraryQuery(value: String) = catalogDomain.setLibraryQuery(value)
    fun setLibrarySort(value: cl.gakuto.kizuna.util.CatalogSort) = catalogDomain.setLibrarySort(value)
    fun downloadSelectedCollection() = catalogDomain.downloadSelectedCollection()
    fun syncSelectedCollectionArtwork() = catalogDomain.syncSelectedCollectionArtwork()
    fun syncAllArtwork(includePcHub: Boolean = true) = catalogDomain.syncAllArtwork(includePcHub)

    // Inline ROM downloads (in-place progress in GameDetailScreen + Android foreground notification, no separate SessionActivity window)
    private val _inlineDownloads = kotlinx.coroutines.flow.MutableStateFlow<Map<String, InlineDownloadUi>>(emptyMap())
    val inlineDownloads: StateFlow<Map<String, InlineDownloadUi>> = _inlineDownloads
    private val manualSourceSwitchRequested = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val userCancelledDownloads = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun startInlineDownload(
        game: GameEntity,
        autoLaunchWhenReady: Boolean,
        onNeedsFolderFallback: () -> Unit,
        onAutoLaunch: () -> Unit,
    ) {
        val app = getApplication<Application>()
        if (preferences.romTreeUriFor(game.systemId) == null) {
            onNeedsFolderFallback()
            return
        }
        val currentState = _inlineDownloads.value[game.id]
        if (currentState?.active == true) return

        fun update(ui: InlineDownloadUi) {
            _inlineDownloads.value = _inlineDownloads.value.toMutableMap().apply { put(game.id, ui) }
        }

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val localDb = (app as? OzApplication)?.database ?: OzDatabase.get(app)
            val cleanTitle = cl.gakuto.kizuna.util.CatalogFilters.displayTitle(game.title).ifBlank { game.title }
            userCancelledDownloads.remove(game.id)
            update(InlineDownloadUi(gameId = game.id, gameTitle = cleanTitle, active = true, stage = "Buscando enlace directo…"))
            try {
                // Ensure game exists in Room so BackgroundRomDownloadEngine can resolve it
                if (localDb.gameDao().byId(game.id) == null) {
                    localDb.gameDao().insertAll(listOf(game))
                }
                val candidates = resolveOrderedDownloadPlansForInline(app, game)
                if (candidates.isEmpty()) {
                    update(InlineDownloadUi(gameId = game.id, gameTitle = cleanTitle, active = false, error = "No encontré fuente compatible para este título."))
                    messages.emit("No encontré enlace directo para $cleanTitle")
                    return@launch
                }

                val store = cl.gakuto.kizuna.launch.RomDownloadTaskStore(app)
                val slowPolicy = cl.gakuto.kizuna.launch.SlowSourcePolicy
                var lastError: String? = null
                // A slow source gets one automatic trial of the other kind of source (torrent <-> direct);
                // what was already received is kept, and we return to it if the alternative is not >= 2x faster.
                var slowTrialUsed = false
                var trialFromIdx: Int? = null
                var trialFromRate = 0L
                var keepPartialOnNext = false
                var idx = 0
                while (idx in candidates.indices) {
                    val candidate = candidates[idx]
                    val (source, region, sourcePlan) = candidate
                    val hasNextFallback = idx < candidates.lastIndex
                    val isArchiveHttp = source.isHttp && source.value.contains("archive.org", ignoreCase = true)
                    val isTorrentSource = source.isMagnet
                    val hasDirectFallback = candidates.drop(idx + 1).any { it.first.isHttp }
                    val alternativeIdx = candidates.indices.firstOrNull { other ->
                        other != idx && candidates[other].first.isMagnet != isTorrentSource
                    }
                    val activeSourceLabel = source.sourceLabel?.takeIf { it.isNotBlank() }
                        ?: if (isTorrentSource) "MiNERVA" else "HTTPS"
                    manualSourceSwitchRequested.remove(game.id)
                    update(
                        InlineDownloadUi(
                            gameId = game.id,
                            gameTitle = cleanTitle,
                            active = true,
                            stage = if (idx == 0) {
                                if (isTorrentSource) {
                                    "Obteniendo metadatos del torrent ($activeSourceLabel)…"
                                } else {
                                    "Iniciando descarga directa ($activeSourceLabel)…"
                                }
                            } else {
                                if (isTorrentSource) {
                                    "Cambiando a torrent ($activeSourceLabel)…"
                                } else {
                                    "Cambiando a enlace directo ($activeSourceLabel)…"
                                }
                            },
                            total = source.expectedSize,
                            isTorrent = isTorrentSource,
                            sourceLabel = activeSourceLabel,
                            candidateIndex = idx,
                            candidateCount = candidates.size,
                        ),
                    )
                    val existingSnap = store.get(game.id)
                    if (existingSnap != null &&
                        !existingSnap.isActive &&
                        (
                            !keepPartialOnNext ||
                                existingSnap.source.value != source.value
                            ) &&
                        (
                            existingSnap.status == cl.gakuto.kizuna.launch.RomDownloadStatus.FAILED ||
                                existingSnap.status == cl.gakuto.kizuna.launch.RomDownloadStatus.CANCELLED ||
                                existingSnap.source.value != source.value
                            )
                    ) {
                        store.deletePartial(game.id)
                    }
                    val spaceCheck = cl.gakuto.kizuna.launch.RomPayloadPolicy.spacePreflight(
                        context = app,
                        gameId = game.id,
                        source = source,
                        downloadSet = null,
                    )
                    when (spaceCheck) {
                        is cl.gakuto.kizuna.launch.RomPayloadPolicy.SpaceCheck.NotEnough -> {
                            val msg = cl.gakuto.kizuna.launch.RomPayloadPolicy.noSpaceMessage(spaceCheck.neededBytes, spaceCheck.freeBytes)
                            update(InlineDownloadUi(gameId = game.id, gameTitle = cleanTitle, active = false, error = msg))
                            messages.emit(msg)
                            return@launch
                        }
                        is cl.gakuto.kizuna.launch.RomPayloadPolicy.SpaceCheck.MayRunShort -> {
                            val warn = cl.gakuto.kizuna.launch.RomPayloadPolicy.mayRunShortMessage(
                                spaceCheck.expectedBytes,
                                spaceCheck.neededBytes,
                                spaceCheck.freeBytes,
                            )
                            messages.emit(warn)
                        }
                        else -> Unit
                    }
                    keepPartialOnNext = false
                    cl.gakuto.kizuna.launch.RomDownloadScheduler.schedule(
                        context = app,
                        game = game,
                        source = source,
                        biosSources = emptyList(),
                        resolvedRegion = region,
                        sourcePlan = sourcePlan,
                    )
                    val startedAt = System.currentTimeMillis()
                    var lastDownloadedBytes = 0L
                    var lastProgressAt = startedAt
                    var failoverTriggered = false
                    var nextIdx: Int? = null
                    val speedSamples = ArrayDeque<Long>(24)
                    while (true) {
                        kotlinx.coroutines.delay(550L)
                        val snap = store.get(game.id)
                        if (snap == null) {
                            android.util.Log.w("OzInlineDownload", "snapshot vanished for game=${game.id}")
                            lastError = "Se perdió el registro de la descarga en curso. Vuelve a intentarlo."
                            break
                        }
                        val done = snap.status == cl.gakuto.kizuna.launch.RomDownloadStatus.SUCCESS
                        val failed = snap.status == cl.gakuto.kizuna.launch.RomDownloadStatus.FAILED
                        val cancelled = snap.status == cl.gakuto.kizuna.launch.RomDownloadStatus.CANCELLED
                        val running = !done && !failed && !cancelled
                        val isPostTransferStage = (snap.total > 0L && snap.downloaded >= snap.total - 1L) ||
                            snap.stage.contains("Verificando", ignoreCase = true) ||
                            snap.stage.contains("Copiando", ignoreCase = true) ||
                            snap.stage.contains("Guardando", ignoreCase = true) ||
                            snap.stage.contains("Descomprimiendo", ignoreCase = true) ||
                            snap.stage.contains("Extrayendo", ignoreCase = true) ||
                            snap.stage.contains("Preparando ROM", ignoreCase = true)
                        val nowMs = System.currentTimeMillis()
                        if (!isPostTransferStage && cl.gakuto.kizuna.launch.RomDownloadTaskStore.isOrphaned(snap, nowMs)) {
                            android.util.Log.w(
                                "OzInlineDownload",
                                "orphaned task game=${game.id} stopReason=${snap.stopReason} (${snap.stopReasonLabel}) " +
                                    "downloaded=${snap.downloaded}/${snap.total}; rescheduling",
                            )
                            val rescheduled = runCatching {
                                cl.gakuto.kizuna.launch.RomDownloadScheduler.schedule(
                                    context = app,
                                    game = game,
                                    source = source,
                                    biosSources = emptyList(),
                                    resolvedRegion = region,
                                    sourcePlan = sourcePlan,
                                )
                            }
                            if (rescheduled.isFailure) {
                                lastError = rescheduled.exceptionOrNull()?.message
                                    ?: "No se pudo reanudar la descarga detenida por el sistema."
                                break
                            }
                            lastProgressAt = nowMs
                            continue
                        }
                        val elapsed = nowMs - startedAt
                        if (snap.downloaded > lastDownloadedBytes) {
                            lastDownloadedBytes = snap.downloaded
                            lastProgressAt = nowMs
                        }
                        if (!done && !failed && !cancelled) {
                            if (speedSamples.size >= 24) speedSamples.removeFirst()
                            speedSamples.addLast(snap.bytesPerSecond.coerceAtLeast(0L))
                        }
                        val manualSwitch = hasNextFallback && manualSourceSwitchRequested.remove(game.id) == true
                        val stalledMs = nowMs - lastProgressAt
                        val avgBytesPerSec = if (elapsed > 0L) (snap.downloaded * 1000L) / elapsed else 0L

                        val returnToOriginal = trialFromIdx != null && !isPostTransferStage && (
                            failed || (
                                running && elapsed >= slowPolicy.TRIAL_MS &&
                                    !slowPolicy.trialWins(trialFromRate, snap.bytesPerSecond, snap.downloaded)
                                )
                            )
                        if (returnToOriginal) {
                            val originalIdx = trialFromIdx!!
                            trialFromIdx = null
                            cl.gakuto.kizuna.launch.RomDownloadScheduler.cancel(app, game.id, keepPartial = true)
                            kotlinx.coroutines.delay(450L)
                            val back = candidates[originalIdx].first
                            update(
                                InlineDownloadUi(
                                    gameId = game.id,
                                    gameTitle = cleanTitle,
                                    active = true,
                                    stage = "La fuente alternativa no fue más rápida · retomando fuente anterior…",
                                    isTorrent = back.isMagnet,
                                    sourceLabel = back.sourceLabel ?: if (back.isMagnet) "MiNERVA" else "HTTPS",
                                    candidateIndex = originalIdx,
                                    candidateCount = candidates.size,
                                ),
                            )
                            keepPartialOnNext = true
                            nextIdx = originalIdx
                            break
                        }
                        if (trialFromIdx != null && running && elapsed >= slowPolicy.TRIAL_MS) {
                            // Alternative proved at least 2x faster: commit to it.
                            trialFromIdx = null
                        }
                        if (trialFromIdx == null &&
                            !isPostTransferStage &&
                            running &&
                            alternativeIdx != null &&
                            slowPolicy.shouldTryAlternative(
                                elapsedMs = elapsed,
                                remainingBytes = (snap.total - snap.downloaded).coerceAtLeast(0L),
                                bytesPerSecond = snap.bytesPerSecond,
                                hasAlternative = true,
                                alreadyTried = slowTrialUsed,
                            )
                        ) {
                            slowTrialUsed = true
                            trialFromIdx = idx
                            trialFromRate = snap.bytesPerSecond
                            cl.gakuto.kizuna.launch.RomDownloadScheduler.cancel(app, game.id, keepPartial = true)
                            kotlinx.coroutines.delay(450L)
                            val other = candidates[alternativeIdx].first
                            update(
                                InlineDownloadUi(
                                    gameId = game.id,
                                    gameTitle = cleanTitle,
                                    active = true,
                                    stage = (if (isTorrentSource) "Torrent lento" else "Descarga directa lenta") +
                                        " · probando ${if (other.isMagnet) "torrent" else "enlace directo"} (lo bajado se guarda)…",
                                    isTorrent = other.isMagnet,
                                    sourceLabel = other.sourceLabel ?: if (other.isMagnet) "MiNERVA" else "HTTPS",
                                    candidateIndex = alternativeIdx,
                                    candidateCount = candidates.size,
                                ),
                            )
                            keepPartialOnNext = true
                            nextIdx = alternativeIdx
                            break
                        }

                        // Never kill an active HTTPS download that is steadily receiving bytes (>= 100 KB/s)
                        // or a transfer already in post-download extraction/verification/SAF persistence (99%).
                        val archiveThrottled = hasNextFallback &&
                            trialFromIdx == null &&
                            isArchiveHttp &&
                            !isPostTransferStage &&
                            running &&
                            snap.bytesPerSecond < 100_000L &&
                            (
                                stalledMs >= 45_000L ||
                                    (elapsed >= 45_000L && avgBytesPerSec < 20_000L && snap.bytesPerSecond < 20_000L)
                            )
                        // Auto-failover if a torrent stalls in metadata / 0% when a direct fallback is available
                        val torrentStalled = running &&
                            trialFromIdx == null &&
                            !isPostTransferStage &&
                            cl.gakuto.kizuna.launch.TorrentFallbackPolicy.shouldFallbackToDirect(
                                isTorrent = isTorrentSource,
                                hasDirectFallback = hasDirectFallback,
                                elapsedMs = elapsed,
                                downloadedBytes = snap.downloaded,
                                bytesPerSecond = snap.bytesPerSecond,
                                stage = snap.stage,
                            )

                        val failedAfterTransfer = failed && isPostTransferStage

                        if (manualSwitch || archiveThrottled || torrentStalled || (failed && !failedAfterTransfer && hasNextFallback)) {
                            failoverTriggered = true
                            cl.gakuto.kizuna.launch.RomDownloadScheduler.cancel(app, game.id, keepPartial = false)
                            kotlinx.coroutines.delay(450L)
                            update(
                                InlineDownloadUi(
                                    gameId = game.id,
                                    gameTitle = cleanTitle,
                                    active = true,
                                    stage = when {
                                        manualSwitch -> "Cambiando a la siguiente fuente…"
                                        torrentStalled && snap.stage.contains("metadatos", ignoreCase = true) ->
                                            "Torrent sin metadatos · pasando a enlace directo…"
                                        torrentStalled -> "El torrent no recibió datos · pasando a enlace directo…"
                                        archiveThrottled -> "Archive.org muy lento · cambiando de fuente…"
                                        else -> "Fuente no respondió · probando alternativa…"
                                    },
                                    isTorrent = false,
                                    sourceLabel = activeSourceLabel,
                                    candidateIndex = idx,
                                    candidateCount = candidates.size,
                                ),
                            )
                            break
                        }

                        if (failed) {
                            val errorMsg = snap.error ?: "La descarga se interrumpió."
                            update(
                                InlineDownloadUi(
                                    gameId = game.id,
                                    gameTitle = cleanTitle,
                                    active = false,
                                    stage = "Error al guardar la ROM",
                                    downloaded = 0L,
                                    total = 0L,
                                    bytesPerSecond = 0L,
                                    isTorrent = isTorrentSource,
                                    sourceLabel = activeSourceLabel,
                                    candidateIndex = idx,
                                    candidateCount = candidates.size,
                                    error = errorMsg,
                                    completed = false,
                                ),
                            )
                            if (failedAfterTransfer) {
                                messages.emit(errorMsg)
                                return@launch
                            }
                            lastError = errorMsg
                            break
                        }
                        val etaSeconds = if (snap.bytesPerSecond > 0L && snap.total > snap.downloaded) {
                            ((snap.total - snap.downloaded) / snap.bytesPerSecond).coerceAtLeast(1L)
                        } else {
                            null
                        }
                        update(
                            InlineDownloadUi(
                                gameId = game.id,
                                gameTitle = cleanTitle,
                                active = !done && !cancelled,
                                stage = snap.stage.ifBlank { if (isTorrentSource) "Descargando torrent…" else "Descargando…" },
                                downloaded = snap.downloaded,
                                total = snap.total,
                                bytesPerSecond = snap.bytesPerSecond,
                                peers = snap.peers,
                                isTorrent = isTorrentSource,
                                sourceLabel = activeSourceLabel,
                                candidateIndex = idx,
                                candidateCount = candidates.size,
                                speedHistory = speedSamples.toList(),
                                etaSeconds = etaSeconds,
                                error = null,
                                completed = done,
                            ),
                        )
                        if (done) {
                            homeDomain.openGame(game.id)
                            if (autoLaunchWhenReady) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onAutoLaunch() }
                            }
                            return@launch
                        }
                        if (cancelled) {
                            if (userCancelledDownloads.remove(game.id) == true) {
                                return@launch
                            }
                            val reason = snap.stopReasonLabel?.let { "Descarga detenida por $it." }
                                ?: snap.error
                                ?: "La descarga se canceló inesperadamente."
                            android.util.Log.w(
                                "OzInlineDownload",
                                "unexpected CANCELLED for game=${game.id} stopReason=${snap.stopReason} reason=$reason",
                            )
                            update(
                                InlineDownloadUi(
                                    gameId = game.id,
                                    gameTitle = cleanTitle,
                                    active = false,
                                    stage = "Descarga detenida",
                                    downloaded = snap.downloaded,
                                    total = snap.total,
                                    isTorrent = isTorrentSource,
                                    sourceLabel = activeSourceLabel,
                                    candidateIndex = idx,
                                    candidateCount = candidates.size,
                                    error = reason,
                                    completed = false,
                                ),
                            )
                            messages.emit(reason)
                            return@launch
                        }
                    }
                    idx = nextIdx ?: if (failoverTriggered) idx + 1 else break
                }
                if (lastError != null) {
                    update(InlineDownloadUi(gameId = game.id, gameTitle = cleanTitle, active = false, error = lastError))
                }
            } catch (error: Throwable) {
                update(
                    InlineDownloadUi(
                        gameId = game.id,
                        gameTitle = cleanTitle,
                        active = false,
                        error = error.message ?: "Error al iniciar la descarga.",
                    ),
                )
            }
        }
    }

    fun switchInlineDownloadSource(gameId: String) {
        manualSourceSwitchRequested[gameId] = true
    }

    fun cancelInlineDownload(gameId: String) {
        userCancelledDownloads[gameId] = true
        manualSourceSwitchRequested.remove(gameId)
        cl.gakuto.kizuna.launch.RomDownloadScheduler.cancel(getApplication(), gameId, keepPartial = false)
        _inlineDownloads.value = _inlineDownloads.value.toMutableMap().apply { remove(gameId) }
    }

    private suspend fun resolveOrderedDownloadPlansForInline(
        app: Application,
        game: GameEntity,
    ): List<Triple<cl.gakuto.kizuna.data.AuthorizedSource, String?, cl.gakuto.kizuna.launch.DownloadSourcePlan?>> {
        val out = mutableListOf<Triple<cl.gakuto.kizuna.data.AuthorizedSource, String?, cl.gakuto.kizuna.launch.DownloadSourcePlan?>>()
        // 1-3. The shared automatic chain (own index, Internet Archive, MiNERVA), collecting every
        // source so the inline download can fail over from one to the next.
        cl.gakuto.kizuna.launch.GameSourceChain.standard(app, preferences)
            .resolve(game, torrentsEnabled = preferences.romgiTorrentsEnabled, stopAtFirst = false)
            .candidates
            .forEach { found -> out += Triple(found.source, found.region, found.sourcePlan) }
        // 4. Silent secondary fallback catalog whenever we still lack a direct HTTPS candidate
        // (prevents PS1 MiNERVA magnets from having no direct HTTP failover if metadata stalls)
        if (out.none { it.first.isHttp } && cl.gakuto.kizuna.launch.GameSourceChain.romgiApplies(game.systemId)) {
            runCatching {
                val catalog = cl.gakuto.kizuna.catalog.RomgiCatalog(
                    context = app,
                    allowTorrents = preferences.romgiTorrentsEnabled,
                    preferredRegion = preferences.preferredRegion,
                    internetArchiveAuthenticated = InternetArchiveAuthManager(app).isLoggedIn(),
                )
                catalog.ensureReady {}
                val res = catalog.resolveEditions(cl.gakuto.kizuna.data.GameDescriptor.fromEntity(game))
                val rec = res.recommended
                val first = rec.discs.first().source
                val directHttpsUrl = first.url.takeIf { it.startsWith("https://", true) }
                val magnetUrl = first.magnetUri?.takeIf { it.isNotBlank() && preferences.romgiTorrentsEnabled }
                if (directHttpsUrl != null) {
                    out += Triple(
                        cl.gakuto.kizuna.data.AuthorizedSource(
                            value = directHttpsUrl,
                            expectedFileName = first.fileName,
                            expectedSize = first.size,
                            sourceLabel = "Directo HTTPS · ${first.host.ifBlank { first.sourceId.orEmpty() }}",
                            requiresInternetArchiveAuth = first.requiresAuth,
                        ),
                        rec.region,
                        null,
                    )
                }
                if (magnetUrl != null) {
                    out += Triple(
                        cl.gakuto.kizuna.data.AuthorizedSource(
                            value = magnetUrl,
                            expectedFileName = first.fileName,
                            torrentFileIndex = first.torrentFileIndex,
                            torrentFilePath = first.torrentFilePath,
                            expectedSize = first.size,
                            sourceLabel = "Torrent · ${first.host.ifBlank { first.sourceId.orEmpty() }}",
                            requiresInternetArchiveAuth = first.requiresAuth,
                        ),
                        rec.region,
                        null,
                    )
                }
            }
        }
        return out
    }

    /**
     * Opens an existing Saga game directly, or materializes a playable Room entry immediately so
     * tapping any game in Sagas jumps straight to GameDetailScreen ready for 1-tap download.
     */
    suspend fun openOrMaterializeSagaEntry(entry: cl.gakuto.kizuna.sagas.SagaEntryItem): GameEntity =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            entry.game?.let { existing ->
                homeDomain.openGame(existing.id)
                return@withContext existing
            }
            val app = getApplication<Application>()
            val localDb = (app as? OzApplication)?.database ?: OzDatabase.get(app)
            val sysId = entry.consoleKey.trim().lowercase(java.util.Locale.ROOT).ifBlank { "snes" }
            val slug = cl.gakuto.kizuna.util.TextNormalizer.slug(entry.title).ifBlank { "game" }
            val entityId = "saga-$sysId-$slug"
            localDb.gameDao().byId(entityId)?.let { existing ->
                homeDomain.openGame(existing.id)
                return@withContext existing
            }
            val sysMeta = systems.firstOrNull { it.id.equals(sysId, ignoreCase = true) }
            val consoleVisual = cl.gakuto.kizuna.ui.compose.theme.ConsolePalette.forSystem(sysId, isLightTheme = false)
            val created = GameEntity(
                id = entityId,
                title = entry.title,
                normalizedTitle = cl.gakuto.kizuna.util.TextNormalizer.normalize(entry.title),
                platform = sysMeta?.platform ?: consoleVisual.fullName,
                systemId = sysId,
                year = entry.year,
                region = "USA",
                thumbnailRepo = sysMeta?.thumbnailRepo ?: cl.gakuto.kizuna.util.LibretroThumbnailHelper.repoForSystem(sysId).orEmpty(),
                source = "saga-curated",
                launchValidated = sysMeta?.launchValidated ?: true,
                coreId = sysMeta?.coreId,
                virtualExtension = sysMeta?.virtualExtension ?: if (sysId == "ps1") "chd" else "zip",
                canonicalTitle = cl.gakuto.kizuna.util.CatalogFilters.canonicalTitle(entry.title),
                genre = "Clásico",
            )
            localDb.gameDao().insertAll(listOf(created))
            homeDomain.openGame(created.id)
            created
        }

    // Sagas streams & actions
    val sagas: StateFlow<List<SagaSnapshot>> = sagasDomain.sagas
    val sagaAuditReport: StateFlow<SagaAiAuditReport?> = sagasDomain.sagaAuditReport
    val isAuditingSaga: StateFlow<Boolean> = sagasDomain.isAuditingSaga
    private val _activeEraQueueKey = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val activeEraQueueKey: StateFlow<String?> = _activeEraQueueKey

    fun clearSagaAudit() = sagasDomain.clearSagaAudit()
    fun refreshSagas() = sagasDomain.refreshSagas()
    fun auditSagaWithAi(saga: SagaSnapshot) = sagasDomain.auditSagaWithAi(saga)
    fun sagaForGame(game: GameEntity?): SagaSummaryRef? = sagasDomain.sagaForGame(game)
    fun publishSagaToIisu(saga: SagaSnapshot) = sagasDomain.publishSagaToIisu(saga)

    /** Resolves expected gameId for an entry before materialization so UI can match inline downloads. */
    fun expectedSagaEntryGameId(entry: cl.gakuto.kizuna.sagas.SagaEntryItem): String {
        entry.gameId?.takeIf { it.isNotBlank() }?.let { return it }
        val sysId = entry.consoleKey.trim().lowercase(java.util.Locale.ROOT).ifBlank { "snes" }
        val slug = cl.gakuto.kizuna.util.TextNormalizer.slug(entry.title).ifBlank { "game" }
        return "saga-$sysId-$slug"
    }

    fun downloadSagaEntryToVault(
        entry: cl.gakuto.kizuna.sagas.SagaEntryItem,
        autoLaunchWhenReady: Boolean,
        onNeedsFolderFallback: (GameEntity) -> Unit,
        onAutoLaunch: (GameEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val game = openOrMaterializeSagaEntry(entry)
            startInlineDownload(
                game = game,
                autoLaunchWhenReady = autoLaunchWhenReady,
                onNeedsFolderFallback = { onNeedsFolderFallback(game) },
                onAutoLaunch = {
                    refreshSagas()
                    onAutoLaunch(game)
                },
            )
        }
    }

    /** Enqueues missing entries of a Saga Era sequentially so each B&W card colors up one by one. */
    fun queueSagaEraToVault(
        eraQueueKey: String,
        entries: List<cl.gakuto.kizuna.sagas.SagaEntryItem>,
        onNeedsFolderFallback: (GameEntity) -> Unit,
    ) {
        if (_activeEraQueueKey.value != null) return
        val missing = entries.filter { !it.localOwned }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            _activeEraQueueKey.value = eraQueueKey
            try {
                for (entry in missing) {
                    val game = openOrMaterializeSagaEntry(entry)
                    if (preferences.romTreeUriFor(game.systemId) == null) {
                        onNeedsFolderFallback(game)
                        break
                    }
                    startInlineDownload(
                        game = game,
                        autoLaunchWhenReady = false,
                        onNeedsFolderFallback = { onNeedsFolderFallback(game) },
                        onAutoLaunch = {},
                    )
                    kotlinx.coroutines.delay(250L)
                    _inlineDownloads.first { map -> map[game.id]?.active != true }
                    refreshSagas()
                }
            } finally {
                _activeEraQueueKey.value = null
                refreshSagas()
            }
        }
    }

    // Hub / FTP / LAN mDNS / SSE streams & actions
    val ftpJobs: StateFlow<List<FtpTransferJob>> = hubSyncDomain.ftpJobs
    val ftpTargets: StateFlow<List<FtpTargetConfig>> = hubSyncDomain.ftpTargets
    val discoveredLanHubs: StateFlow<List<DiscoveredLanHub>> = hubSyncDomain.discoveredLanHubs
    val isScanningLanHubs: StateFlow<Boolean> = hubSyncDomain.isScanningLanHubs
    val pcHubSseConnected: StateFlow<Boolean> = hubSyncDomain.pcHubSseConnected
    val latestHubEvent = hubSyncDomain.latestHubEvent
    val pcHubUrl: StateFlow<String> = hubSyncDomain.pcHubUrl
    val pcHubToken: StateFlow<String> = hubSyncDomain.pcHubToken
    val pcHubStatus: StateFlow<String> = hubSyncDomain.pcHubStatus
    val pcHubGames: StateFlow<List<HubRemoteGame>> = hubSyncDomain.pcHubGames

    fun sendGameViaFtp(game: GameEntity, target: FtpTargetConfig, usePatched: Boolean = false) = hubSyncDomain.sendGameViaFtp(game, target, usePatched)
    fun saveFtpTargets(targets: List<FtpTargetConfig>) = hubSyncDomain.saveFtpTargets(targets)
    fun testFtpTarget(target: FtpTargetConfig) = hubSyncDomain.testFtpTarget(target)
    suspend fun listFtpFolders(target: FtpTargetConfig, path: String): Result<List<String>> = hubSyncDomain.listFtpFolders(target, path)
    fun clearFinishedFtpJobs() = hubSyncDomain.clearFinishedFtpJobs()
    fun savePcHubUrl(url: String) = hubSyncDomain.savePcHubUrl(url)
    fun savePcHubToken(token: String) = hubSyncDomain.savePcHubToken(token)
    fun startLanHubDiscovery() = hubSyncDomain.startLanHubDiscovery()
    fun stopLanHubDiscovery() = hubSyncDomain.stopLanHubDiscovery()
    fun pairDiscoveredHub(hub: DiscoveredLanHub) = hubSyncDomain.pairDiscoveredHub(hub)
    fun testAndSyncPcHub(url: String = pcHubUrl.value) = hubSyncDomain.testAndSyncPcHub(url)

    override fun onCleared() {
        hubSyncDomain.clear()
        super.onCleared()
    }

    companion object {
        fun factory(application: OzApplication): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = OzViewModel(application) as T
        }
    }
}
