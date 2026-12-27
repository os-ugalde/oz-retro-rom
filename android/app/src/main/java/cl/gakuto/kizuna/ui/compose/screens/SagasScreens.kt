package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.ui.compose.components.OzDownloadCopy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.components.ozPlasticCase
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.SteamGridDbClient
import cl.gakuto.kizuna.sagas.SagaEntryItem
import cl.gakuto.kizuna.sagas.SagaSnapshot
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.ConsoleBadge
import cl.gakuto.kizuna.ui.compose.components.OZ_NDS_COVER_ASPECT_RATIO
import cl.gakuto.kizuna.ui.compose.components.OzFanartBackdrop
import cl.gakuto.kizuna.ui.compose.components.OzHudCard
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzStatusPill
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShapes
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/** Optional filters: none selected = every saga (no redundant "Todas" chip). */
private enum class SagasFilterScope(val label: String) {
    IN_VAULT("En mi bóveda"),
    ALMOST_DONE("A punto de completar"),
    HOUSE_NINTENDO("Nintendo"),
    HOUSE_SEGA("Sega"),
    HOUSE_KONAMI_CAPCOM("Konami · Capcom"),
    HOUSE_SQUARE_JRPG("Square · JRPG"),
    ERA_3D_ARCADE("3D y Arcade"),
}

@Composable
fun SagasGalleryScreen(
    viewModel: OzViewModel,
    onSagaClick: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onBackToCollections: () -> Unit = {},
) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refreshSagas()
    }
    val sagas by viewModel.sagas.collectAsState()
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf<SagasFilterScope?>(null) }

    val filtered = remember(sagas, query, scope) {
        val needle = query.trim().lowercase()
        sagas.filter { saga ->
            val creatorLow = saga.creator.lowercase()
            val nameLow = saga.name.lowercase()
            val scopeOk = when (scope) {
                null -> true
                SagasFilterScope.IN_VAULT -> saga.localOwnedCount > 0
                SagasFilterScope.ALMOST_DONE -> saga.localOwnedCount > 0 && (saga.totalCount - saga.localOwnedCount) in 1..3
                SagasFilterScope.HOUSE_NINTENDO -> listOf("nintendo", "hal", "game freak", "intelligent").any { it in creatorLow } ||
                    saga.id in setOf("super-mario", "the-legend-of-zelda", "metroid", "donkey-kong", "kirby", "pokemon")
                SagasFilterScope.HOUSE_SEGA -> "sega" in creatorLow || "sonic team" in creatorLow || "am2" in creatorLow
                SagasFilterScope.HOUSE_KONAMI_CAPCOM -> "konami" in creatorLow || "bemani" in creatorLow || "capcom" in creatorLow
                SagasFilterScope.HOUSE_SQUARE_JRPG -> listOf("square", "enix", "dream team", "tri-ace", "quintet", "atlus").any { it in creatorLow } ||
                    listOf("final fantasy", "chrono", "dragon quest", "mana", "breath of fire", "lufia", "phantasy star", "shining").any { it in nameLow }
                SagasFilterScope.ERA_3D_ARCADE -> saga.consoles.any {
                    it in setOf("arcade", "arcade-fbneo", "fbneo", "mame", "ps1", "n64", "dc", "saturn", "psp", "gc", "ps2")
                }
            }
            val queryOk = needle.isEmpty() ||
                saga.name.lowercase().contains(needle) ||
                saga.creator.lowercase().contains(needle) ||
                saga.tagline.lowercase().contains(needle) ||
                saga.consoles.any { it.lowercase().contains(needle) }
            scopeOk && queryOk
        }
    }

    val sagasWithOwned = remember(sagas) { sagas.count { it.localOwnedCount > 0 } }
    val galleryContext = LocalContext.current
    var showSagaIntro by remember { mutableStateOf(true) }
    val introCoverPool = remember(sagas) {
        sagas.flatMap { it.keyArtCandidates + it.heroBannerCandidates + listOf(it.keyArtUrl, it.heroBannerUrl) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(24)
    }
    androidx.compose.runtime.LaunchedEffect(sagas.size) {
        if (sagas.isNotEmpty()) SagaLogoPrefetch.prefetch(galleryContext, sagas, viewModel.preferences)
    }
    val showSpotlight = query.isBlank() && scope == null && filtered.size > 1
    val spotlight = remember(showSpotlight, filtered) {
        if (!showSpotlight) null
        else {
            filtered.maxWithOrNull(
                compareBy<SagaSnapshot> { s -> s.entries.maxOfOrNull { it.game?.lastPlayedAt ?: 0L } ?: 0L }
                    .thenBy { s -> if (s.localOwnedCount in 1 until s.totalCount) 1 else 0 }
                    .thenBy { s -> s.localOwnedCount.toFloat() / s.totalCount.coerceAtLeast(1) }
                    .thenBy { s -> if (s.featured) 1 else 0 },
            ) ?: filtered.firstOrNull()
        }
    }
    val gridSagas = remember(filtered, spotlight?.id) {
        if (spotlight != null) filtered.filter { it.id != spotlight.id } else filtered
    }
    val almostCompleteSagas = remember(sagas, spotlight?.id, query, scope) {
        if (query.isNotBlank() || scope != null) emptyList()
        else sagas.filter {
            it.id != spotlight?.id &&
                it.localOwnedCount > 0 &&
                (it.totalCount - it.localOwnedCount) in 1..3
        }.sortedBy { it.totalCount - it.localOwnedCount }
    }

    // The background follows the focused saga: its colour and blurred art, like a console menu.
    var ambientSaga by remember { mutableStateOf<SagaSnapshot?>(null) }
    val scopes = remember { listOf<SagasFilterScope?>(null) + SagasFilterScope.entries }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.DeepSpace)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step = when (event.key) {
                    Key.ButtonL2 -> -1
                    Key.ButtonR2 -> 1
                    else -> return@onPreviewKeyEvent false
                }
                val idx = scopes.indexOf(scope)
                scope = scopes[(idx + step + scopes.size) % scopes.size]
                true
            },
    ) {
        SagaAmbientBackdrop(ambientSaga)
        val isWide = maxWidth >= 720.dp || maxWidth > maxHeight
        val cols = when {
            maxWidth >= 1080.dp -> 5
            isWide -> 4
            else -> 2
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isWide) 14.dp else 14.dp,
                    vertical = if (isWide) 6.dp else 12.dp,
                ),
        ) {
            if (!isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SAGAS", style = OzTypography.hero, color = OzColors.TextPrimary)
                        Text(
                            if (sagas.isNotEmpty()) {
                                "${sagas.size} cronologías curadas · $sagasWithOwned con juegos en tu bóveda"
                            } else {
                                "Cargando cronologías…"
                            },
                            style = OzTypography.meta,
                            color = OzColors.Cyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SagaSearchInput(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                SagaScopeRow(scope = scope, onSelect = { scope = it })
                Spacer(Modifier.height(8.dp))
            } else {
                // Handheld landscape: single compact filter bar cleared past the floating status pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 118.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SagaScopeRow(
                        scope = scope,
                        onSelect = { scope = it },
                        modifier = Modifier.weight(1f),
                    )
                    SagaSearchInput(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.widthIn(min = 210.dp).weight(0.95f),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            if (sagas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = OzColors.AccentPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Text("Abriendo bóveda de sagas…", style = OzTypography.bodyMedium, color = OzColors.TextSecondary)
                    }
                }
            } else if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No hay sagas con ese filtro", style = OzTypography.section, color = OzColors.TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Quita el filtro o limpia el buscador.",
                            style = OzTypography.body,
                            color = OzColors.TextSecondary,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    horizontalArrangement = Arrangement.spacedBy(if (isWide) 14.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 16.dp),
                    // Room for the focused saga's ring, lift and glow.
                    contentPadding = PaddingValues(
                        start = SAGA_FOCUS_ROOM,
                        end = SAGA_FOCUS_ROOM,
                        top = SAGA_FOCUS_ROOM,
                        bottom = if (isWide) 16.dp else 24.dp,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (spotlight != null) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "spotlight-${spotlight.id}") {
                            SagaSpotlightCard(
                                saga = spotlight,
                                onClick = { onSagaClick(spotlight.id) },
                                compact = isWide,
                                onFocused = { ambientSaga = it },
                            )
                        }
                    }
                    if (almostCompleteSagas.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "almost-complete-shelf") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "A punto de completar",
                                        style = OzTypography.section.copy(fontSize = 14.sp),
                                        color = OzColors.TextPrimary,
                                    )
                                    OzHudTag(
                                        text = "${almostCompleteSagas.size} ${if (almostCompleteSagas.size == 1) "saga" else "sagas"}",
                                        accent = OzColors.Positive,
                                    )
                                }
                                if (almostCompleteSagas.size == 1 && !isWide) {
                                    val single = almostCompleteSagas.first()
                                    SagaBannerCard(
                                        saga = single,
                                        onClick = { onSagaClick(single.id) },
                                        compact = false,
                                        aspectRatio = 1.95f,
                                        onFocused = { ambientSaga = it },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(almostCompleteSagas, key = { "almost-${it.id}" }) { nearSaga ->
                                            SagaBannerCard(
                                                saga = nearSaga,
                                                onClick = { onSagaClick(nearSaga.id) },
                                                compact = true,
                                                onFocused = { ambientSaga = it },
                                                modifier = Modifier.width(228.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(gridSagas, key = { it.id }) { saga ->
                        SagaBannerCard(
                            saga = saga,
                            onClick = { onSagaClick(saga.id) },
                            compact = isWide,
                            onFocused = { ambientSaga = it },
                        )
                    }
                }
            }
        }
        if (showSagaIntro && introCoverPool.isNotEmpty()) {
            SagaLettersIntroOverlay(
                coverPool = introCoverPool,
                accent = ambientSaga?.let { ConsolePalette.parseHexColor(it.accentHex, OzColors.AccentPrimary) }
                    ?: OzColors.AccentPrimary,
                onDone = { showSagaIntro = false },
            )
        }
    }
}

@Composable
private fun SagaSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OzHudSearchField(
        value = value,
        onValueChange = onValueChange,
        placeholder = "Buscar saga, creador o consola…",
        onClear = if (value.isNotBlank()) ({ onValueChange("") }) else null,
        modifier = modifier,
    )
}

@Composable
private fun SagaScopeRow(
    scope: SagasFilterScope?,
    onSelect: (SagasFilterScope?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SagasFilterScope.entries) { entry ->
            OzHudChip(
                label = entry.label,
                selected = entry == scope,
                compact = true,
                // Tapping the active filter again clears it (back to every saga).
                onClick = { onSelect(if (entry == scope) null else entry) },
            )
        }
    }
}

/**
 * Saga logos come only from SteamGridDB (needs the user's key). To make them appear at once,
 * the gallery resolves missing ones in the background (3 at a time), stores the URL in the
 * logo cache and warms Coil, so opening a saga shows its logo without waiting for the network.
 */
internal object SagaLogoPrefetch {
    private val matchIds = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val misses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun matchFor(sagaName: String, apiKey: String): Int? {
        matchIds[sagaName]?.let { return it }
        if (sagaName in misses) return null
        val match = runCatching {
            SteamGridDbClient.pickTrustedSagaMatch(sagaName, SteamGridDbClient.searchGames(sagaName, apiKey))
        }.getOrNull()
        if (match == null) misses += sagaName else matchIds[sagaName] = match.id
        return match?.id
    }

    suspend fun prefetch(context: android.content.Context, sagas: List<SagaSnapshot>, preferences: AppPreferences) {
        val apiKey = preferences.steamGridDbApiKey.trim()
        val loader = coil3.SingletonImageLoader.get(context)
        val gate = kotlinx.coroutines.sync.Semaphore(3)
        kotlinx.coroutines.coroutineScope {
            sagas.forEach { saga ->
                launch(Dispatchers.IO) {
                    gate.acquire()
                    try {
                        val key = "saga-v2-${saga.id}"
                        var url = preferences.cachedLogoUrl(key)
                        if (url.isNullOrBlank() && apiKey.isNotBlank()) {
                            val id = matchFor(saga.name, apiKey)
                            url = id?.let { runCatching { SteamGridDbClient.fetchAssets(it, "logos", apiKey).firstOrNull()?.url }.getOrNull() }
                            if (!url.isNullOrBlank()) preferences.setCachedLogoUrl(key, url)
                        }
                        if (!url.isNullOrBlank()) {
                            loader.enqueue(ImageRequest.Builder(context).data(url).build())
                        }
                    } finally {
                        gate.release()
                    }
                }
            }
        }
    }
}

private object SagaArtSessionCache {
    private val sgdbArtBySagaId = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    fun get(sagaId: String): List<String>? = sgdbArtBySagaId[sagaId]
    fun put(sagaId: String, urls: List<String>) {
        sgdbArtBySagaId[sagaId] = urls
    }
}

@Composable
private fun rememberSagaSgdbFallback(saga: SagaSnapshot): List<String> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val apiKey = remember(context) { AppPreferences(context).steamGridDbApiKey.trim() }
    var urls by remember(saga.id) { mutableStateOf(SagaArtSessionCache.get(saga.id).orEmpty()) }
    androidx.compose.runtime.LaunchedEffect(saga.id, apiKey) {
        if (apiKey.isBlank() || SagaArtSessionCache.get(saga.id) != null) return@LaunchedEffect
        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                val matches = SteamGridDbClient.searchGames(saga.name, apiKey)
                val match = SteamGridDbClient.pickTrustedSagaMatch(saga.name, matches) ?: return@runCatching emptyList()
                val grids = SteamGridDbClient.fetchAssets(match.id, "grids", apiKey).take(2).map { it.url }
                val heroes = SteamGridDbClient.fetchAssets(match.id, "heroes", apiKey).take(2).map { it.url }
                (heroes + grids).distinct()
            }.getOrDefault(emptyList())
        }
        SagaArtSessionCache.put(saga.id, fetched)
        urls = fetched
    }
    return urls
}

@Composable
private fun SagaSpotlightCard(
    saga: SagaSnapshot,
    onClick: () -> Unit,
    compact: Boolean = false,
    onFocused: (SagaSnapshot) -> Unit = {},
) {
    val accent = remember(saga.accentHex) { ConsolePalette.parseHexColor(saga.accentHex, OzColors.Cyan) }
    val chronology = remember(saga.id, saga.entries) { SagaChronology.of(saga.entries) }
    var focused by remember(saga.id) { mutableStateOf(false) }
    val focusProgress = ozFocusProgress(focused, "saga-spotlight-focus")
    val progress = remember(saga.localOwnedCount, saga.totalCount) {
        if (saga.totalCount <= 0) 0f else (saga.localOwnedCount.toFloat() / saga.totalCount.toFloat()).coerceIn(0f, 1f)
    }
    val sgdbFallback = rememberSagaSgdbFallback(saga)
    val bannerCands = remember(saga.id, saga.heroBannerUrl, saga.heroBannerCandidates, saga.keyArtCandidates, sgdbFallback) {
        (saga.heroBannerCandidates + saga.keyArtCandidates + listOf(saga.heroBannerUrl, saga.keyArtUrl) + sgdbFallback)
            .filter { it.isNotBlank() }
            .distinct()
    }
    val keyArtCands = remember(saga.id, saga.keyArtUrl, saga.keyArtCandidates) {
        saga.keyArtCandidates.ifEmpty { listOf(saga.keyArtUrl, saga.heroBannerUrl) }
    }
    val primaryConsole = saga.consoles.firstOrNull() ?: "snes"

    val spotlightShape = remember { RoundedCornerShape(16.dp) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 108.dp else 144.dp)
            .zIndex(if (focused) 1f else 0f)
            .ozFocusHalo(focusProgress, corner = 16.dp, accent = accent, scale = 1.03f, lift = 4.dp, ringWidth = 3.5.dp, glow = 18.dp)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused(saga)
            }
            .clip(spotlightShape)
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onClick),
    ) {
        OzCoverImage(
            candidates = bannerCands,
            title = saga.name,
            systemId = primaryConsole,
            contentScale = ContentScale.Crop,
            adaptiveBlur = false,
            showTitleOnFallback = false,
            showConsoleBadgeOnFallback = false,
            modifier = Modifier.matchParentSize().sagaKenBurns(focused),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            OzColors.Bg.copy(alpha = if (OzColors.isLightTheme) 0.92f else 0.90f),
                            OzColors.Bg.copy(alpha = if (OzColors.isLightTheme) 0.72f else 0.68f),
                            OzColors.Bg.copy(alpha = 0.28f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        ) {
            val isMarathon = saga.localOwnedCount > 0
            val nextInMarathon = remember(saga.entries) { SagaChronology.nextMissing(saga.entries) }
            val totalSagaSeconds = remember(saga.entries) { saga.entries.sumOf { it.game?.playtimeSeconds ?: 0L } }
            val totalSagaTime = remember(totalSagaSeconds) {
                cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(totalSagaSeconds, 0)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OzHudTag(
                    text = if (isMarathon && saga.localOwnedCount >= saga.totalCount) "★ Saga 100% preservada"
                    else if (isMarathon) "Tu maratón activa"
                    else "Destacada",
                    accent = if (isMarathon && saga.localOwnedCount >= saga.totalCount) OzColors.Positive else accent,
                )
                if (saga.localOwnedCount > 0) {
                    OzHudTag(text = "${saga.localOwnedCount}/${saga.totalCount} en bóveda", accent = OzColors.Positive)
                }
                if (totalSagaTime != null) {
                    OzHudTag(text = totalSagaTime, accent = OzColors.AccentPrimary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        saga.name,
                        style = OzTypography.hero.copy(
                            fontSize = if (compact) 17.sp else 20.sp,
                            lineHeight = if (compact) 21.sp else 24.sp,
                        ),
                        color = OzColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (isMarathon && nextInMarathon != null) "Siguiente capítulo: ${nextInMarathon.title} (${nextInMarathon.year ?: ""})"
                        else saga.tagline,
                        style = OzTypography.bodyMedium.copy(
                            fontSize = if (compact) 11.5.sp else 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = if (isMarathon && nextInMarathon != null) accent else OzColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val fanEntries = remember(saga.entries) {
                    val main = saga.entries.filter { !it.isExtra }.ifEmpty { saga.entries }
                    when {
                        main.size >= 3 -> listOf(main.first(), main[main.size / 2], main.last())
                        main.size == 2 -> listOf(main.first(), main.last())
                        main.size == 1 -> listOf(main.first())
                        else -> emptyList()
                    }
                }
                if (fanEntries.isNotEmpty()) {
                    val fanSpread by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (focused) 1.18f else 1f,
                        animationSpec = androidx.compose.animation.core.tween(220),
                        label = "oz-saga-fan-spread",
                    )
                    val cardW = if (compact) 48.dp else 56.dp
                    val cardH = if (compact) 62.dp else 72.dp
                    Box(
                        modifier = Modifier.size(width = if (compact) 118.dp else 142.dp, height = cardH + 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        fanEntries.forEachIndexed { idx, entry ->
                            val center = (fanEntries.lastIndex) / 2f
                            val rel = idx - center
                            val angle = rel * 10f * fanSpread
                            val offsetX = rel * (if (compact) 22f else 28f) * fanSpread
                            val offsetY = kotlin.math.abs(rel) * 5f
                            val isCenter = idx == fanEntries.lastIndex / 2
                            Box(
                                modifier = Modifier
                                    .size(width = cardW, height = cardH)
                                    .zIndex(if (isCenter) 2f else idx.toFloat())
                                    .graphicsLayer {
                                        translationX = offsetX.dp.toPx()
                                        translationY = offsetY.dp.toPx()
                                        rotationZ = angle
                                        val s = if (focused && isCenter) 1.07f else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(OzColors.Surface)
                                    .border(
                                        width = if (isCenter && focused) 1.5.dp else 0.75.dp,
                                        color = if (isCenter) accent.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(9.dp),
                                    ),
                            ) {
                                OzCoverImage(
                                    candidates = entry.coverCandidates.ifEmpty { listOfNotNull(entry.coverUrl) },
                                    title = entry.title,
                                    systemId = entry.consoleKey,
                                    contentScale = ContentScale.Crop,
                                    adaptiveBlur = false,
                                    showTitleOnFallback = false,
                                    showConsoleBadgeOnFallback = false,
                                    consoleCardOnFallback = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
            if (chronology.dots.isNotEmpty()) {
                SagaChronologyStrip(
                    chronology = chronology,
                    accent = accent,
                    maxDots = 10,
                    labelColor = OzColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = OzColors.Surface.copy(alpha = 0.75f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

@Composable
fun SagaBannerCard(
    saga: SagaSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    aspectRatio: Float = if (compact) 1.45f else 1f,
    /** Lets the gallery tint its background with the focused saga. */
    onFocused: (SagaSnapshot) -> Unit = {},
) {
    val context = LocalContext.current
    val accent = remember(saga.accentHex) { ConsolePalette.parseHexColor(saga.accentHex, OzColors.AccentPrimary) }
    val chronology = remember(saga.id, saga.entries) { SagaChronology.of(saga.entries) }
    val progress = remember(saga.localOwnedCount, saga.totalCount) {
        if (saga.totalCount <= 0) 0f else (saga.localOwnedCount.toFloat() / saga.totalCount.toFloat()).coerceIn(0f, 1f)
    }
    val cachedLogo = remember(saga.id) { AppPreferences(context).cachedLogoUrl("saga-v2-${saga.id}") }
    val sgdbFallback = rememberSagaSgdbFallback(saga)
    val bannerCands = remember(saga.id, saga.heroBannerUrl, saga.heroBannerCandidates, saga.keyArtUrl, saga.keyArtCandidates, sgdbFallback) {
        (saga.keyArtCandidates + saga.heroBannerCandidates + listOf(saga.keyArtUrl, saga.heroBannerUrl) + sgdbFallback)
            .filter { it.isNotBlank() }
            .distinct()
    }
    val primaryConsole = saga.consoles.firstOrNull() ?: "snes"
    var focused by remember(saga.id) { mutableStateOf(false) }
    val focusProgress = ozFocusProgress(focused, "saga-card-focus")
    val reveal by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(if (focused) 650 else 120),
        label = "saga-chronology-reveal",
    )
    val cardShape = remember { RoundedCornerShape(14.dp) }

    // Saga focus uses the saga's own colour, more lift than a game card, and a living key art.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .zIndex(if (focused) 1f else 0f)
            .ozFocusHalo(focusProgress, corner = 14.dp, accent = accent, scale = 1.07f, lift = 5.dp, ringWidth = 2.dp, glow = 16.dp)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused(saga)
            }
            .clip(cardShape)
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onClick),
    ) {
        OzCoverImage(
            candidates = bannerCands,
            title = saga.name,
            systemId = primaryConsole,
            contentScale = ContentScale.Crop,
            adaptiveBlur = false,
            showTitleOnFallback = false,
            showConsoleBadgeOnFallback = false,
            modifier = Modifier.fillMaxSize().sagaKenBurns(focused),
        )

        val isLightBanner = OzColors.isLightTheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isLightBanner) {
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.36f to OzColors.SurfaceElevated.copy(alpha = 0.55f + 0.12f * focusProgress),
                            1f to OzColors.SurfaceElevated.copy(alpha = 0.96f),
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.34f to Color(0xFF0A0D18).copy(alpha = 0.40f + 0.16f * focusProgress),
                            1f to Color(0xFF0A0D18).copy(alpha = 0.95f),
                        )
                    },
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(5.dp)
                .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.35f)))),
        )
        if (!cachedLogo.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(cachedLogo).crossfade(160).build(),
                contentDescription = saga.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 8.dp, end = 64.dp)
                    .heightIn(max = if (compact) 24.dp else 32.dp)
                    .widthIn(max = 140.dp),
            )
        }
        // A wash of the saga's colour rises from the bottom on focus.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = focusProgress }
                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to accent.copy(alpha = 0.30f))),
        )

        val isComplete = saga.totalCount > 0 && saga.localOwnedCount >= saga.totalCount
        val remaining = (saga.totalCount - saga.localOwnedCount).coerceAtLeast(0)
        val badgeText = when {
            isComplete -> "★ 100%"
            saga.localOwnedCount > 0 && remaining in 1..2 -> "Faltan $remaining"
            saga.localOwnedCount > 0 -> "${saga.localOwnedCount}/${saga.totalCount}"
            else -> "${saga.foundedYear}"
        }
        val badgeColor = when {
            isComplete -> OzColors.Positive
            saga.localOwnedCount > 0 -> OzColors.Positive
            else -> accent
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(if (compact) 6.dp else 8.dp),
        ) {
            OzHudTag(text = badgeText, accent = badgeColor)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(if (compact) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                saga.name,
                style = OzTypography.cardTitle.copy(
                    fontSize = if (compact) 12.5.sp else 14.sp,
                    lineHeight = if (compact) 16.sp else 18.sp,
                ),
                color = if (OzColors.isLightTheme) OzColors.TextPrimary else Color.White,
                maxLines = if (focused) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (focused && saga.creator.isNotBlank()) "${saga.creator} · ${saga.foundedYear}" else "${saga.foundedYear} · ${saga.totalCount} juegos",
                style = OzTypography.meta.copy(fontSize = 11.sp),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (focused && chronology.dots.isNotEmpty()) {
                SagaChronologyStrip(
                    chronology = chronology,
                    accent = accent,
                    reveal = reveal,
                    maxDots = if (compact) 12 else 14,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${saga.localOwnedCount} de ${saga.totalCount} en tu bóveda",
                    style = OzTypography.hudTag.copy(fontSize = 10.sp),
                    color = if (OzColors.isLightTheme) OzColors.TextSecondary else Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                )
            }
            LinearProgressIndicator(
                // The bar fills from 0 together with the chronology when the saga gets focus.
                progress = { if (focused) progress * reveal else progress },
                color = accent,
                trackColor = if (OzColors.isLightTheme) OzColors.SurfaceTonal else Color.White.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (focused) 4.dp else 3.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
fun SagaDetailScreen(
    viewModel: OzViewModel,
    sagaId: String,
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onOpenCatalogSearch: (String) -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refreshSagas()
    }
    val sagas by viewModel.sagas.collectAsState()
    val auditReport by viewModel.sagaAuditReport.collectAsState()
    val isAuditing by viewModel.isAuditingSaga.collectAsState()
    val saga = remember(sagas, sagaId) { sagas.firstOrNull { it.id == sagaId } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var onlyOwned by remember(sagaId) { mutableStateOf(false) }
    var ftpTargetGame by remember { mutableStateOf<GameEntity?>(null) }
    var contextMenuEntry by remember { mutableStateOf<SagaEntryItem?>(null) }

    androidx.compose.runtime.LaunchedEffect(sagaId) {
        viewModel.clearSagaAudit()
        viewModel.refreshSagas()
    }

    if (ftpTargetGame != null) {
        FtpSendDialog(
            game = ftpTargetGame!!,
            viewModel = viewModel,
            usePatched = viewModel.hasPatchedRom(ftpTargetGame!!.id),
            onDismiss = { ftpTargetGame = null },
        )
    }

    if (saga == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OzColors.Bg),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Cargando saga…", style = OzTypography.section, color = OzColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Button(onClick = onBack) { Text("Volver") }
            }
        }
        return
    }

    val accent = remember(saga.accentHex) { ConsolePalette.parseHexColor(saga.accentHex, OzColors.Cyan) }
    val inlineDownloads by viewModel.inlineDownloads.collectAsState()
    val activeEraQueueKey by viewModel.activeEraQueueKey.collectAsState()
    val detailContext = LocalContext.current
    val visibleEntries = remember(saga, onlyOwned) {
        if (onlyOwned) saga.entries.filter { it.localOwned || it.inCatalog } else saga.entries
    }
    val eraGroups = remember(visibleEntries) {
        visibleEntries.groupBy { it.era }.entries.toList()
    }
    var focusedEntry by remember(sagaId) { mutableStateOf<SagaEntryItem?>(null) }
    var inspectedOrder by remember(sagaId) {
        mutableStateOf((SagaChronology.nextMissing(saga.entries) ?: saga.entries.firstOrNull())?.order)
    }
    val inspectedEntry = remember(saga.entries, inspectedOrder) {
        saga.entries.firstOrNull { it.order == inspectedOrder }
            ?: SagaChronology.nextMissing(saga.entries)
            ?: saga.entries.firstOrNull()
    }
    val openEntry: (SagaEntryItem) -> Unit = { entry ->
        scope.launch {
            val game = viewModel.openOrMaterializeSagaEntry(entry)
            onOpenGame(game.id)
        }
    }
    // Single-tap touchscreen selection opens immediately and updates inspectedOrder
    val selectOrOpenEntry: (SagaEntryItem) -> Unit = { entry ->
        inspectedOrder = entry.order
        openEntry(entry)
    }
    val fallbackOpenSession: (GameEntity) -> Unit = { game ->
        detailContext.startActivity(
            android.content.Intent(detailContext, cl.gakuto.kizuna.launch.SessionActivity::class.java)
                .putExtra(cl.gakuto.kizuna.launch.SessionActivity.EXTRA_GAME_ID, game.id),
        )
    }
    val downloadEntryInPlace: (SagaEntryItem, Boolean) -> Unit = { entry, autoPlay ->
        inspectedOrder = entry.order
        viewModel.downloadSagaEntryToVault(
            entry = entry,
            autoLaunchWhenReady = autoPlay,
            onNeedsFolderFallback = fallbackOpenSession,
            onAutoLaunch = { game -> onPlayGame(game) },
        )
    }
    val playEntryNow: (SagaEntryItem) -> Unit = { entry ->
        scope.launch {
            val game = viewModel.openOrMaterializeSagaEntry(entry)
            onPlayGame(game)
        }
    }
    val resolveRevealFor: (SagaEntryItem) -> Float? = { entry ->
        val id = viewModel.expectedSagaEntryGameId(entry)
        val dl = inlineDownloads[id]
        if (dl?.active == true) {
            if (dl.total > 0L) (dl.downloaded.toFloat() / dl.total.toFloat()).coerceIn(0.06f, 1f) else 0.16f
        } else {
            null
        }
    }

    contextMenuEntry?.let { entry ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { contextMenuEntry = null },
            containerColor = OzColors.SurfaceElevated,
            title = { Text(entry.title, style = OzTypography.section, color = OzColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entry.localOwned) {
                        OzHudButton(
                            text = "Jugar ahora",
                            primary = true,
                            onClick = { contextMenuEntry = null; playEntryNow(entry) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OzHudButton(
                            text = "Colorear en bóveda",
                            primary = true,
                            onClick = { contextMenuEntry = null; downloadEntryInPlace(entry, false) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OzHudButton(
                        text = "Ver ficha",
                        primary = false,
                        onClick = { contextMenuEntry = null; openEntry(entry) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (entry.localOwned && entry.game != null) {
                        OzHudButton(
                            text = "Enviar por FTP",
                            primary = false,
                            onClick = { contextMenuEntry = null; ftpTargetGame = entry.game },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { contextMenuEntry = null }) {
                    Text("Cerrar", color = OzColors.TextSecondary)
                }
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(OzColors.DeepSpace)) {
        val isWide = maxWidth >= 760.dp || maxWidth > maxHeight
        val eraColumns = if (maxWidth >= 1040.dp) 4 else 3
        val activeAudit = auditReport?.takeIf { it.sagaId == saga.id }
        if (isWide) {
            // L2/R2 jump from era to era (Historia included), like turning the pages of the saga.
            val eraCycle = remember(eraGroups) { eraGroups.map { it.key } + "Historia" }
            var selectedEra by remember(saga.id, eraCycle) { mutableStateOf(eraCycle.firstOrNull()) }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val step = when (event.key) {
                            Key.ButtonL2 -> -1
                            Key.ButtonR2 -> 1
                            else -> return@onPreviewKeyEvent false
                        }
                        val idx = eraCycle.indexOf(selectedEra).coerceAtLeast(0)
                        selectedEra = eraCycle[(idx + step + eraCycle.size) % eraCycle.size]
                        true
                    }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Left panel scrolls cleanly if content exceeds 411dp; long history stays in its own tab.
                Column(
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    SagaHeroHeader(
                        saga = saga,
                        preferences = viewModel.preferences,
                        accent = accent,
                        onlyOwned = onlyOwned,
                        onToggleOwned = { onlyOwned = it },
                        onBack = onBack,
                        isAuditing = isAuditing,
                        onAuditAi = { viewModel.auditSagaWithAi(saga) },
                        compact = true,
                        focusedEntry = focusedEntry,
                        onOpenEntry = openEntry,
                    )
                }
                val eraNames = remember(eraGroups) { eraGroups.map { it.key } }
                val historyTab = "Historia"
                androidx.compose.runtime.LaunchedEffect(activeAudit?.sagaId) {
                    if (activeAudit != null) selectedEra = historyTab
                }
                val displayedEntries: List<SagaEntryItem> = remember(eraGroups, selectedEra) {
                    eraGroups.firstOrNull { it.key == selectedEra }?.value.orEmpty()
                }
                val entryRows = remember(displayedEntries, eraColumns) { displayedEntries.chunked(eraColumns) }

                Column(
                    modifier = Modifier
                        .weight(0.60f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    run {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(eraNames, key = { "era-tab-$it" }) { eraName ->
                                val count = eraGroups.firstOrNull { it.key == eraName }?.value?.size ?: 0
                                OzHudChip(
                                    label = "$eraName ($count)",
                                    selected = selectedEra == eraName,
                                    compact = true,
                                    accent = accent,
                                    onClick = { selectedEra = eraName },
                                )
                            }
                            item(key = "era-tab-history") {
                                OzHudChip(
                                    label = historyTab,
                                    selected = selectedEra == historyTab,
                                    compact = true,
                                    accent = accent,
                                    onClick = { selectedEra = historyTab },
                                )
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            start = SAGA_FOCUS_ROOM,
                            end = SAGA_FOCUS_ROOM,
                            top = SAGA_FOCUS_ROOM,
                            bottom = 16.dp,
                        ),
                    ) {
                        if (selectedEra == historyTab) {
                            if (activeAudit != null) {
                                item(key = "audit") {
                                    SagaAiAuditCard(
                                        report = activeAudit,
                                        accent = accent,
                                        onDismiss = { viewModel.clearSagaAudit() },
                                    )
                                }
                            }
                            item(key = "history") { SagaHistoryBox(saga = saga, accent = accent) }
                        }
                        if (selectedEra != historyTab && inspectedEntry != null) {
                            item(key = "inspector-wide") {
                                val entryDl = inlineDownloads[viewModel.expectedSagaEntryGameId(inspectedEntry)]
                                SagaMilestoneInspectorCard(
                                    saga = saga,
                                    entry = inspectedEntry,
                                    accent = accent,
                                    preferences = viewModel.preferences,
                                    activeDownload = entryDl,
                                    focusable = false,
                                    onPlayNow = { playEntryNow(inspectedEntry) },
                                    onDownloadOnly = { downloadEntryInPlace(inspectedEntry, false) },
                                    onDownloadAndPlay = { downloadEntryInPlace(inspectedEntry, true) },
                                    onCancelDownload = { viewModel.cancelInlineDownload(viewModel.expectedSagaEntryGameId(inspectedEntry)) },
                                    onOpenFullDetail = { openEntry(inspectedEntry) },
                                )
                            }
                        }
                        if (displayedEntries.isNotEmpty()) {
                            val eraKey = "${saga.id}:${selectedEra.orEmpty()}"
                            item(key = "era-header-${selectedEra ?: "none"}") {
                                SagaEraHeader(
                                    era = selectedEra.orEmpty(),
                                    accent = accent,
                                    entries = displayedEntries,
                                    active = focusedEntry?.era == selectedEra,
                                    markerOrder = inspectedEntry?.order,
                                    isQueueingEra = activeEraQueueKey == eraKey,
                                    onCompleteEra = {
                                        viewModel.queueSagaEraToVault(eraKey, displayedEntries, fallbackOpenSession)
                                    },
                                )
                            }
                        }
                        items(entryRows.size, key = { idx -> "row-${selectedEra ?: "none"}-$idx" }) { idx ->
                            SagaEraGridRow(
                                entries = entryRows[idx],
                                columns = eraColumns,
                                accent = accent,
                                inspectedOrder = inspectedEntry?.order,
                                revealFor = resolveRevealFor,
                                onOpenEntry = selectOrOpenEntry,
                                onStartEntry = { contextMenuEntry = it },
                                onFocusEntry = {
                                    focusedEntry = it
                                    inspectedOrder = it.order
                                },
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SagaHeroHeader(
                        saga = saga,
                        preferences = viewModel.preferences,
                        accent = accent,
                        onlyOwned = onlyOwned,
                        onToggleOwned = { onlyOwned = it },
                        onBack = onBack,
                        isAuditing = isAuditing,
                        onAuditAi = { viewModel.auditSagaWithAi(saga) },
                        focusedEntry = focusedEntry,
                        onOpenEntry = openEntry,
                    )
                }
                if (activeAudit != null) {
                    item {
                        SagaAiAuditCard(
                            report = activeAudit,
                            accent = accent,
                            onDismiss = { viewModel.clearSagaAudit() },
                        )
                    }
                }
                if (inspectedEntry != null) {
                    item(key = "inspector-portrait") {
                        val entryDl = inlineDownloads[viewModel.expectedSagaEntryGameId(inspectedEntry)]
                        SagaMilestoneInspectorCard(
                            saga = saga,
                            entry = inspectedEntry,
                            accent = accent,
                            preferences = viewModel.preferences,
                            activeDownload = entryDl,
                            onPlayNow = { playEntryNow(inspectedEntry) },
                            onDownloadOnly = { downloadEntryInPlace(inspectedEntry, false) },
                            onDownloadAndPlay = { downloadEntryInPlace(inspectedEntry, true) },
                            onCancelDownload = { viewModel.cancelInlineDownload(viewModel.expectedSagaEntryGameId(inspectedEntry)) },
                            onOpenFullDetail = { openEntry(inspectedEntry) },
                        )
                    }
                }
                item {
                    SagaHistoryBox(saga = saga, accent = accent)
                }
                eraGroups.forEach { (era, groupEntries) ->
                    val eraKey = "${saga.id}:$era"
                    item(key = "header-$era") {
                        SagaEraHeader(
                            era = era,
                            accent = accent,
                            entries = groupEntries,
                            active = focusedEntry?.era == era,
                            markerOrder = inspectedEntry?.order,
                            isQueueingEra = activeEraQueueKey == eraKey,
                            onCompleteEra = {
                                viewModel.queueSagaEraToVault(eraKey, groupEntries, fallbackOpenSession)
                            },
                        )
                    }
                    val rows = groupEntries.chunked(3)
                    items(rows.size, key = { idx -> "row-$era-$idx" }) { idx ->
                        SagaEraGridRow(
                            entries = rows[idx],
                            columns = 3,
                            accent = accent,
                            inspectedOrder = inspectedEntry?.order,
                            revealFor = resolveRevealFor,
                            onOpenEntry = selectOrOpenEntry,
                            onFocusEntry = {
                                focusedEntry = it
                                inspectedOrder = it.order
                            },
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SagaHeroHeader(
    saga: SagaSnapshot,
    preferences: AppPreferences,
    accent: Color,
    onlyOwned: Boolean,
    onToggleOwned: (Boolean) -> Unit,
    onBack: () -> Unit,
    isAuditing: Boolean,
    onAuditAi: () -> Unit,
    compact: Boolean = false,
    focusedEntry: SagaEntryItem? = null,
    onOpenEntry: (SagaEntryItem) -> Unit = {},
) {
    val context = LocalContext.current
    val chronology = remember(saga.entries) { SagaChronology.of(saga.entries) }
    val nextMissing = remember(saga.entries) { SagaChronology.nextMissing(saga.entries) }
    val progress = if (saga.totalCount <= 0) 0f else (saga.localOwnedCount.toFloat() / saga.totalCount.toFloat()).coerceIn(0f, 1f)
    val bannerCands = remember(saga.id, saga.heroBannerUrl, saga.heroBannerCandidates) {
        saga.heroBannerCandidates.ifEmpty { listOf(saga.heroBannerUrl, saga.keyArtUrl) }
    }
    val keyArtCands = remember(saga.id, saga.keyArtUrl, saga.keyArtCandidates) {
        saga.keyArtCandidates.ifEmpty { listOf(saga.keyArtUrl, saga.heroBannerUrl) }
    }
    val primaryConsole = saga.consoles.firstOrNull() ?: "snes"

    // Official franchise logo via versioned local cache -> strictly validated SteamGridDB /logos -> Oxanium wordmark fallback
    val sagaLogoKey = remember(saga.id) { "saga-v2-${saga.id}" }
    var franchiseLogoUrl by remember(saga.id) { mutableStateOf(preferences.cachedLogoUrl(sagaLogoKey)) }
    var franchiseHeroes by remember(saga.id) { mutableStateOf<List<String>>(emptyList()) }
    var franchiseLogoLoaded by remember(saga.id, franchiseLogoUrl) { mutableStateOf(false) }
    val syncScope = androidx.compose.runtime.rememberCoroutineScope()
    var isSyncingCovers by remember(saga.id) { mutableStateOf(false) }
    var syncCoverStatus by remember(saga.id) { mutableStateOf<String?>(null) }

    val syncSagaCoversNow: () -> Unit = {
        if (!isSyncingCovers) {
            isSyncingCovers = true
            syncCoverStatus = "Sincronizando…"
            syncScope.launch(Dispatchers.IO) {
                runCatching {
                    val apiKey = preferences.steamGridDbApiKey.trim()
                    if (apiKey.isNotBlank()) {
                        val matches = SteamGridDbClient.searchGames(saga.name, apiKey)
                        val match = SteamGridDbClient.pickTrustedSagaMatch(saga.name, matches)
                        if (match != null) {
                            val resolvedLogo = SteamGridDbClient.fetchAssets(match.id, "logos", apiKey).firstOrNull()?.url
                            if (!resolvedLogo.isNullOrBlank()) {
                                franchiseLogoUrl = resolvedLogo
                                preferences.setCachedLogoUrl(sagaLogoKey, resolvedLogo)
                            }
                            val heroes = SteamGridDbClient.fetchAssets(match.id, "heroes", apiKey).take(4).map { it.url }.distinct()
                            if (heroes.isNotEmpty()) franchiseHeroes = heroes
                        }
                    }
                    var resolvedCount = 0
                    val total = saga.entries.size
                    saga.entries.forEachIndexed { idx, entry ->
                        syncCoverStatus = "Carátulas ${idx + 1}/$total"
                        val cleanEntry = cl.gakuto.kizuna.util.CatalogFilters.displayTitle(entry.title).ifBlank { entry.title }
                        val cacheKey = cl.gakuto.kizuna.ui.compose.components.OzCoverRuntimeCache.key(entry.consoleKey, cleanEntry)
                        cl.gakuto.kizuna.ui.compose.components.OzCoverRuntimeCache.resetAttempt(cacheKey)
                        var winner: String? = null
                        if (apiKey.isNotBlank()) {
                            runCatching {
                                val query = SteamGridDbClient.searchableTitle(cleanEntry)
                                val matches = SteamGridDbClient.searchGames(query, apiKey)
                                // Only a title match counts: "first verified result" once put Mega Man X on Dance Dance Revolution.
                                val match = SteamGridDbClient.pickTrustedSagaMatch(query, matches)
                                if (match != null) {
                                    winner = SteamGridDbClient.fetchAssets(match.id, "grids", apiKey).firstOrNull()?.url
                                }
                            }
                        }
                        if (!winner.isNullOrBlank()) {
                            cl.gakuto.kizuna.ui.compose.components.OzCoverRuntimeCache.put(cacheKey, winner!!)
                            resolvedCount += 1
                        }
                    }
                    cl.gakuto.kizuna.ui.compose.components.OzCoverRuntimeCache.notifyUpdated()
                    syncCoverStatus = if (resolvedCount > 0) "OK ($resolvedCount/$total)" else "Verificadas"
                }.onFailure {
                    syncCoverStatus = "Sin red"
                }
                isSyncingCovers = false
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(saga.id, preferences.steamGridDbApiKey) {
        val apiKey = preferences.steamGridDbApiKey.trim()
        if (apiKey.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                // Session cache first: the gallery prefetch may already have the match and art.
                val match = SagaLogoPrefetch.matchFor(saga.name, apiKey) ?: return@runCatching
                if (franchiseLogoUrl.isNullOrBlank()) {
                    val resolvedLogo = SteamGridDbClient.fetchAssets(match, "logos", apiKey).firstOrNull()?.url
                    if (!resolvedLogo.isNullOrBlank()) {
                        franchiseLogoUrl = resolvedLogo
                        preferences.setCachedLogoUrl(sagaLogoKey, resolvedLogo)
                    }
                }
                franchiseHeroes = SteamGridDbClient.fetchAssets(match, "heroes", apiKey).take(4).map { it.url }.distinct()
            }
        }
    }

    val unifiedBannerCands = remember(franchiseHeroes, bannerCands) {
        (franchiseHeroes + bannerCands).distinct()
    }

    val actionShape = remember { RoundedCornerShape(9.dp) }
    // Unified frameless flagship Saga banner melting directly into OzColors.Bg (zero separated box)
    Box(modifier = Modifier.fillMaxWidth()) {
        OzFanartBackdrop(
            candidates = unifiedBannerCands,
            title = saga.name,
            systemId = primaryConsole,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 176.dp else 276.dp),
            rotateMillis = 6_500L,
            fullBleedBottomMelt = true,
            blurRadius = 6.dp,
        )

        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(actionShape)
                        .background(OzColors.SurfaceElevated.copy(alpha = 0.88f))
                        .then(if (compact) Modifier.focusProperties { canFocus = false } else Modifier)
                        .clickable(onClick = onBack)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = OzColors.AccentPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        "Volver",
                        style = OzTypography.meta.copy(fontSize = 10.sp),
                        color = OzColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (compact) {
                    var toolsExpanded by remember { mutableStateOf(false) }
                    var toolsFocused by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(actionShape)
                                .background(OzColors.SurfaceElevated.copy(alpha = 0.90f))
                                .then(if (toolsFocused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), actionShape) else Modifier)
                                .onFocusChanged { toolsFocused = it.isFocused }
                                .clickable { toolsExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Herramientas de saga",
                                tint = OzColors.AccentPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = syncCoverStatus ?: if (isAuditing) "ANALIZANDO…" else "Opciones",
                                style = OzTypography.meta.copy(fontSize = 10.sp),
                                color = OzColors.AccentPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = toolsExpanded,
                            onDismissRequest = { toolsExpanded = false },
                            containerColor = OzColors.SurfaceElevated,
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(syncCoverStatus ?: "Sincronizar carátulas", style = OzTypography.body, color = OzColors.TextPrimary) },
                                enabled = !isSyncingCovers,
                                onClick = {
                                    toolsExpanded = false
                                    syncSagaCoversNow()
                                },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (isAuditing) "Analizando con IA…" else "Revisar saga con IA", style = OzTypography.body, color = OzColors.TextPrimary) },
                                enabled = !isAuditing,
                                onClick = {
                                    toolsExpanded = false
                                    onAuditAi()
                                },
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        var coversFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .clip(actionShape)
                                .background(OzColors.SurfaceElevated.copy(alpha = 0.90f))
                                .then(if (coversFocused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), actionShape) else Modifier)
                                .onFocusChanged { coversFocused = it.isFocused }
                                .clickable(enabled = !isSyncingCovers, onClick = syncSagaCoversNow)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sincronizar carátulas de la saga",
                                tint = OzColors.AccentPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                syncCoverStatus ?: "Carátulas",
                                style = OzTypography.meta.copy(fontSize = 10.sp),
                                color = OzColors.AccentPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        var aiFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .clip(actionShape)
                                .background(OzColors.SurfaceElevated.copy(alpha = 0.90f))
                                .then(if (aiFocused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), actionShape) else Modifier)
                                .onFocusChanged { aiFocused = it.isFocused }
                                .clickable(enabled = !isAuditing, onClick = onAuditAi)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FactCheck,
                                contentDescription = "Revisar con IA",
                                tint = OzColors.AccentPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                if (isAuditing) "ANALIZANDO…" else "IA",
                                style = OzTypography.meta.copy(fontSize = 10.sp),
                                color = OzColors.AccentPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

            // Unified Flagship Sagas Crest: Book icon + OZ SAGAS emblem + mastery badge (no floating card wrapper)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(OzColors.AccentPrimary, OzColors.AccentSecondary),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = "Oz Sagas",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(
                                text = "OZ ARCHIVE",
                                style = OzTypography.hudTag.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
                                color = OzColors.AccentPrimary,
                            )
                            Text(
                                text = "SAGAS",
                                style = OzTypography.hero.copy(fontSize = 15.5.sp, letterSpacing = 2.8.sp),
                                color = OzColors.TextPrimary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(OzColors.TextSecondary.copy(alpha = 0.28f)),
                        )
                        Text(
                            text = "${saga.totalCount} ENTREGAS",
                            style = OzTypography.hudTag.copy(fontSize = 9.sp),
                            color = OzColors.TextSecondary,
                        )
                    }
                }
                OzHudTag(
                    text = "${(progress * 100).toInt()}% COMPLETADA",
                    accent = if (OzColors.isLightTheme) OzColors.AccentPrimary else accent,
                )
            }

            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                if (OzColors.isLightTheme) OzColors.AccentPrimary else accent,
                                OzColors.AccentSecondary.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            Spacer(Modifier.height(if (compact) 6.dp else 12.dp))

            // Centered Official Franchise Logo / Emblem directly over the fanart canvas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!franchiseLogoLoaded) {
                        Text(
                            text = saga.name,
                            style = OzTypography.hero.copy(
                                fontSize = if (compact) 22.sp else 28.sp,
                                lineHeight = if (compact) 25.sp else 32.sp,
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            color = OzColors.TextPrimary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!franchiseLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(franchiseLogoUrl)
                                .crossfade(180)
                                .build(),
                            contentDescription = saga.name,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            onSuccess = { franchiseLogoLoaded = true },
                            onError = { franchiseLogoLoaded = false },
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .heightIn(max = if (compact) 52.dp else 64.dp),
                        )
                    }
                }
                Text(
                    "Desde ${saga.foundedYear} · ${saga.creator}",
                    style = OzTypography.meta.copy(fontSize = 10.5.sp),
                    color = OzColors.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    saga.tagline,
                    style = OzTypography.body.copy(fontSize = 12.5.sp, lineHeight = 17.5.sp),
                    color = OzColors.TextPrimary.copy(alpha = 0.88f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                saga.consoles.forEach { sys ->
                    val meta = ConsolePalette.forSystem(sys, isLightTheme = OzColors.isLightTheme)
                    OzHudTag(text = meta.shortLabel, accent = meta.accent)
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            if (chronology.dots.isNotEmpty()) {
                // The saga as a line through time; the gamepad's game gets a "you are here" pointer.
                SagaChronologyStrip(
                    chronology = chronology,
                    accent = if (OzColors.isLightTheme) OzColors.AccentPrimary else accent,
                    maxDots = 40,
                    markerOrder = focusedEntry?.takeIf { !it.isExtra }?.order,
                    markerColor = OzColors.TextPrimary,
                    labelColor = OzColors.TextSecondary,
                    hollowFill = OzColors.Bg,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = OzColors.SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Spacer(Modifier.height(6.dp))
            val playedCount = remember(saga.entries) {
                saga.entries.count { (it.game?.sessionCount ?: 0) > 0 || (it.game?.playtimeSeconds ?: 0L) > 0L }
            }
            val totalPlaytimeSec = remember(saga.entries) {
                saga.entries.sumOf { it.game?.playtimeSeconds ?: 0L }
            }
            val sagaTimeText = remember(totalPlaytimeSec) {
                cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(totalPlaytimeSec, 0)
            }
            val statsLine = buildString {
                append("${saga.localOwnedCount} de ${saga.totalCount} entregas en tu bóveda · ${saga.catalogCount} en catálogo")
                if (playedCount > 0) append(" · $playedCount ${if (playedCount == 1) "jugado" else "jugados"}")
                if (sagaTimeText != null) append(" · $sagaTimeText")
            }
            Text(
                statsLine,
                style = OzTypography.meta.copy(fontSize = 10.sp),
                color = OzColors.TextSecondary,
            )

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    nextMissing != null -> OzHudButton(
                        text = "Siguiente: ${nextMissing.title}",
                        onClick = { onOpenEntry(nextMissing) },
                        compact = true,
                        leadingVector = Icons.Rounded.SkipNext,
                        modifier = Modifier.widthIn(max = 240.dp),
                    )
                    chronology.isComplete -> OzHudTag(
                        text = "Saga completa ✓",
                        accent = OzColors.Positive,
                    )
                }
                OzHudChip(
                    label = "Cronología (${saga.totalCount})",
                    selected = !onlyOwned,
                    compact = true,
                    accent = accent,
                    onClick = { onToggleOwned(false) },
                )
                OzHudChip(
                    label = "Disponibles (${saga.catalogCount + saga.localOwnedCount})",
                    selected = onlyOwned,
                    compact = true,
                    accent = OzColors.Positive,
                    onClick = { onToggleOwned(true) },
                )
            }
        }
    }
}

@Composable
private fun SagaHistoryBox(saga: SagaSnapshot, accent: Color) {
    val headingColor = if (OzColors.isLightTheme) OzColors.AccentPrimary else accent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(OzColors.TextSecondary.copy(alpha = 0.14f)),
        )
        Text("Sobre la saga", style = OzTypography.meta.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = headingColor)
        Text(
            saga.history,
            style = OzTypography.body.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
            color = OzColors.TextPrimary.copy(alpha = 0.92f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SagaMilestoneInspectorCard(
    saga: SagaSnapshot,
    entry: SagaEntryItem,
    accent: Color,
    preferences: AppPreferences,
    activeDownload: cl.gakuto.kizuna.ui.compose.InlineDownloadUi?,
    onPlayNow: () -> Unit,
    onDownloadOnly: () -> Unit,
    onDownloadAndPlay: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenFullDetail: () -> Unit,
    focusable: Boolean = true,
) {
    val owned = entry.localOwned
    val isLight = OzColors.isLightTheme
    val consoleVisual = remember(entry.consoleKey, isLight) { ConsolePalette.forSystem(entry.consoleKey, isLightTheme = isLight) }
    val playtimeLabel = remember(entry.game?.playtimeSeconds, entry.game?.sessionCount) {
        cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(
            entry.game?.playtimeSeconds ?: 0L,
            entry.game?.sessionCount ?: 0,
        )
    }
    var synopsisText by remember(entry.title, entry.gameId) {
        mutableStateOf(
            entry.game?.let { preferences.cachedDescription(it.id) }
                ?: cl.gakuto.kizuna.catalog.GameDescriptions.lookupCurated(entry.title),
        )
    }
    androidx.compose.runtime.LaunchedEffect(entry.title, entry.gameId) {
        if (!synopsisText.isNullOrBlank()) return@LaunchedEffect
        val targetGame = entry.game ?: return@LaunchedEffect
        val resolved = withContext(Dispatchers.IO) {
            runCatching { cl.gakuto.kizuna.catalog.GameDescriptions.resolve(targetGame, preferences) }.getOrNull()
        }
        if (resolved != null && resolved.source != "local") {
            synopsisText = resolved.description
        }
    }

    val shape = remember { RoundedCornerShape(14.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!focusable) Modifier.focusProperties { canFocus = false } else Modifier)
            .clip(shape)
            .background(
                if (OzColors.isLightTheme) OzColors.Surface.copy(alpha = 0.94f)
                else OzColors.PanelRaised.copy(alpha = 0.90f),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            OzHudTag(
                text = if (entry.isExtra) "Spin-off · ${entry.era}" else "Hito #${entry.order} de ${saga.totalCount}",
                accent = accent,
            )
            OzHudTag(text = consoleVisual.shortLabel, accent = consoleVisual.accent)
            entry.year?.let { OzHudTag(text = "$it", accent = OzColors.AccentPrimary) }
            OzHudTag(
                text = if (owned) "En tu bóveda · A color" else "Lámina B&N · Por preservar",
                accent = if (owned) OzColors.Positive else OzColors.TextSecondary,
            )
            if (playtimeLabel != null) {
                OzHudTag(text = playtimeLabel, accent = OzColors.Positive)
            }
        }
        Text(
            text = entry.title,
            style = OzTypography.section.copy(fontSize = 15.5.sp),
            color = OzColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = synopsisText?.takeIf { it.isNotBlank() }
                ?: "Capítulo de ${saga.name} (${entry.era}). Presérvalo en tu bóveda para desbloquear su carátula a todo color.",
            style = OzTypography.body.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = OzColors.TextSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        if (activeDownload?.active == true) {
            val pct = if (activeDownload.total > 0L) {
                (activeDownload.downloaded.toFloat() / activeDownload.total.toFloat()).coerceIn(0f, 1f)
            } else null
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Coloreando lámina${pct?.let { " · ${(it * 100).toInt()}%" }.orEmpty()} — ${OzDownloadCopy.friendlyStage(activeDownload.stage)}",
                        style = OzTypography.meta.copy(fontSize = 10.5.sp),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    OzHudChip(label = "Cancelar", selected = false, compact = true, onClick = onCancelDownload)
                }
                if (pct != null) {
                    LinearProgressIndicator(
                        progress = { pct },
                        color = accent,
                        trackColor = OzColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (owned) {
                    OzHudButton(
                        text = "Jugar ahora",
                        onClick = onPlayNow,
                        primary = true,
                        compact = true,
                    )
                    OzHudButton(
                        text = "Ficha completa",
                        onClick = onOpenFullDetail,
                        primary = false,
                        compact = true,
                    )
                } else {
                    OzHudButton(
                        text = "Colorear en bóveda",
                        onClick = onDownloadOnly,
                        primary = true,
                        compact = true,
                    )
                    OzHudButton(
                        text = "Descargar y jugar",
                        onClick = onDownloadAndPlay,
                        primary = false,
                        compact = true,
                    )
                    OzHudButton(
                        text = "Ver ficha",
                        onClick = onOpenFullDetail,
                        primary = false,
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun SagaEraHeader(
    era: String,
    accent: Color,
    entries: List<SagaEntryItem> = emptyList(),
    active: Boolean = false,
    markerOrder: Int? = null,
    isQueueingEra: Boolean = false,
    onCompleteEra: (() -> Unit)? = null,
) {
    val glow = ozFocusProgress(active, "saga-era-active")
    val owned = entries.count { it.localOwned }
    val missingCount = (entries.size - owned).coerceAtLeast(0)
    val eraChronology = remember(entries) { SagaChronology.of(entries) }
    val labelColor = if (OzColors.isLightTheme) OzColors.TextPrimary else accent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f * glow), Color.Transparent)),
                )
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp + 2.dp * glow)
                    .height(15.dp + 5.dp * glow)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                era,
                style = OzTypography.meta.copy(fontWeight = FontWeight.Bold, fontSize = (12f + 2f * glow).sp),
                color = labelColor,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entries.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "$owned de ${entries.size} en tu bóveda",
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            if (missingCount > 0 && onCompleteEra != null) {
                OzHudChip(
                    label = if (isQueueingEra) "Coloreando era…" else "Completar era ($missingCount)",
                    selected = isQueueingEra,
                    compact = true,
                    accent = accent,
                    onClick = { if (!isQueueingEra) onCompleteEra() },
                )
            } else if (entries.isNotEmpty() && missingCount == 0) {
                OzHudTag(text = "Era preservada ✓", accent = OzColors.Positive)
            }
        }
        if (eraChronology.dots.size > 1) {
            SagaChronologyStrip(
                chronology = eraChronology,
                accent = accent,
                maxDots = 16,
                markerOrder = markerOrder,
                markerColor = OzColors.TextPrimary,
                labelColor = OzColors.TextSecondary,
                hollowFill = OzColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SagaEraGridRow(
    entries: List<SagaEntryItem>,
    columns: Int,
    accent: Color,
    inspectedOrder: Int? = null,
    revealFor: (SagaEntryItem) -> Float? = { null },
    onOpenEntry: (SagaEntryItem) -> Unit,
    onStartEntry: (SagaEntryItem) -> Unit = {},
    onFocusEntry: (SagaEntryItem) -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        entries.forEach { entry ->
            SagaEraCoverCard(
                entry = entry,
                accent = accent,
                isInspected = inspectedOrder == entry.order,
                revealFraction = revealFor(entry),
                modifier = Modifier.weight(1f),
                onFocused = onFocusEntry,
                onStart = { onStartEntry(entry) },
                onClick = { onOpenEntry(entry) },
            )
        }
        repeat((columns - entries.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SagaEraCoverCard(
    entry: SagaEntryItem,
    accent: Color,
    isInspected: Boolean = false,
    revealFraction: Float? = null,
    modifier: Modifier = Modifier,
    onFocused: (SagaEntryItem) -> Unit = {},
    onStart: () -> Unit = {},
    onClick: () -> Unit,
) {
    val coverCands = remember(entry.title, entry.coverUrl, entry.coverCandidates) {
        entry.coverCandidates.ifEmpty { listOfNotNull(entry.coverUrl) }
    }
    val owned = entry.localOwned
    val isDownloading = !owned && revealFraction != null
    val statusDotColor = when {
        owned -> accent
        isDownloading -> OzColors.Positive
        entry.inCatalog -> OzColors.Cyan
        else -> OzColors.TextSecondary.copy(alpha = 0.5f)
    }
    val statusLabel = when {
        owned -> "En tu bóveda"
        isDownloading -> "Coloreando ${(revealFraction!! * 100).toInt()}%"
        entry.inCatalog -> "Catálogo"
        else -> "Descargar"
    }
    var focused by remember(entry.title, entry.order) { mutableStateOf(false) }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = focused || pressed
    val focusProgress = ozFocusProgress(active, "saga-entry-focus")
    val cardShape = remember { RoundedCornerShape(10.dp) }
    val gameAmbient = cl.gakuto.kizuna.ui.compose.theme.rememberOzAmbientPalette(
        cacheKey = "saga-entry-${entry.gameId ?: entry.title}",
        imageUrl = coverCands.firstOrNull(),
        fallbackPrimary = accent,
        fallbackSecondary = OzColors.AccentPrimary,
    )
    val dynamicAccent = gameAmbient.primaryGlow
    // Vault = full color; outside the vault = black & white (or live bottom-up color wipe while downloading).
    val muted = !owned

    Column(
        modifier = modifier
            .zIndex(if (active) 1f else 0f)
            // Glow + frame activate ONLY when selected/focused, never kept permanently lit in idle
            .ozFocusHalo(
                progress = focusProgress,
                corner = 10.dp,
                accent = dynamicAccent,
                scale = 1.06f,
                lift = 4.dp,
                ringWidth = 2.dp,
                glow = 16.dp,
            )
            .clip(cardShape)
            .background(
                when {
                    active -> OzColors.SurfaceElevated
                    owned -> OzColors.Surface
                    else -> OzColors.Surface.copy(alpha = 0.45f)
                },
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.ButtonStart) {
                    onStart()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused(entry)
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(OZ_NDS_COVER_ASPECT_RATIO)
                .clip(RoundedCornerShape(8.dp))
                .background(OzColors.Bg.copy(alpha = 0.65f)),
        ) {
            OzCoverImage(
                candidates = coverCands,
                title = entry.title,
                systemId = entry.consoleKey,
                contentScale = ContentScale.Crop,
                showTitleOnFallback = false,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        when {
                            !muted -> Modifier
                            revealFraction != null -> Modifier.sagaColorRevealWipe(revealFraction, accent)
                            else -> Modifier.sagaMissingCover()
                        },
                    )
                    .ozPlasticCase(focused = focused, corner = 8.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusDotColor),
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            entry.title,
            style = OzTypography.cardTitle.copy(fontSize = 11.5.sp, lineHeight = 14.5.sp),
            color = if (muted && !isDownloading) OzColors.TextSecondary else OzColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                listOfNotNull(entry.year?.toString(), statusLabel).joinToString(" · "),
                style = OzTypography.meta.copy(fontSize = 9.5.sp),
                color = if (owned && OzColors.isLightTheme) OzColors.TextPrimary else statusDotColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (focusProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .graphicsLayer { alpha = focusProgress }
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.2f)))),
            )
        }
    }
}

/** Greys out and dims a cover whose game isn't in the vault yet. */
private fun Modifier.sagaMissingCover(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = 0.62f }
    .drawWithContent {
        drawContent()
        drawRect(Color.Gray, blendMode = BlendMode.Saturation)
    }

/**
 * Antigravity Color-Reveal Wipe: while downloading into the vault, the bottom [fraction] (0..1)
 * rises in full color with a glowing plasma scanline, while the top (1 - fraction) stays B&W.
 */
private fun Modifier.sagaColorRevealWipe(fraction: Float, accent: Color): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val splitY = (size.height * (1f - fraction.coerceIn(0f, 1f))).coerceIn(0f, size.height)
        if (splitY > 0.5f) {
            clipRect(left = 0f, top = 0f, right = size.width, bottom = splitY) {
                drawRect(Color.Black.copy(alpha = 0.24f))
                drawRect(Color.Gray, blendMode = BlendMode.Saturation)
            }
            drawLine(
                color = accent.copy(alpha = 0.85f),
                start = Offset(0f, splitY),
                end = Offset(size.width, splitY),
                strokeWidth = 3.dp.toPx(),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.90f),
                start = Offset(0f, splitY),
                end = Offset(size.width, splitY),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

@Composable
private fun SagaAiAuditCard(
    report: cl.gakuto.kizuna.sagas.SagaAiAuditReport,
    accent: Color,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = OzShapes.large,
        color = OzColors.PanelRaised,
        border = BorderStroke(1.dp, OzColors.Cyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        report.sourceLabel,
                        style = OzTypography.meta.copy(fontWeight = FontWeight.Bold),
                        color = OzColors.Cyan,
                    )
                    Text(
                        "Salud ${report.score}%",
                        style = OzTypography.meta.copy(fontWeight = FontWeight.Bold),
                        color = if (report.score >= 85) OzColors.Positive else accent,
                        modifier = Modifier
                            .clip(OzShapes.pill)
                            .background(OzColors.DeepSpace.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    "Cerrar",
                    style = OzTypography.meta,
                    color = OzColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(report.summary, style = OzTypography.body, color = OzColors.TextPrimary)
            if (report.issues.isNotEmpty()) {
                report.issues.forEach { issue ->
                    Text("• $issue", style = OzTypography.meta, color = OzColors.Gold)
                }
            }
            if (report.eraSuggestions.isNotEmpty()) {
                report.eraSuggestions.forEach { sug ->
                    Text("→ $sug", style = OzTypography.meta, color = OzColors.TextSecondary)
                }
            }
            if (report.missingHighlights.isNotEmpty()) {
                Text(
                    "Pendientes en bóveda: ${report.missingHighlights.joinToString(" · ")}",
                    style = OzTypography.meta,
                    color = OzColors.Cyan,
                )
            }
        }
    }
}

@Composable
private fun SagaTimelineRow(
    entry: SagaEntryItem,
    accent: Color,
    onOpenGame: (String) -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onSendFtp: (GameEntity) -> Unit,
    onSearchCatalog: (String) -> Unit,
) {
    val game = entry.game
    val statusColor = when {
        entry.localOwned -> OzColors.Positive
        entry.inCatalog -> OzColors.Cyan
        else -> OzColors.TextSecondary
    }
    val statusText = when {
        entry.localOwned -> "En tu bóveda"
        entry.inCatalog -> "Catálogo (descarga auto)"
        else -> "Buscar en MiNERVA"
    }
    val coverCands = remember(entry.title, entry.coverUrl, entry.coverCandidates) {
        entry.coverCandidates.ifEmpty { listOfNotNull(entry.coverUrl) }
    }

    Surface(
        shape = OzShapes.large,
        color = OzColors.PanelRaised.copy(alpha = if (game != null) 0.84f else 0.45f),
        border = BorderStroke(
            1.dp,
            if (entry.localOwned) OzColors.Positive.copy(alpha = 0.48f) else OzColors.Outline.copy(alpha = 0.3f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(OzShapes.large)
            .clickable {
                if (game != null) onOpenGame(game.id) else onSearchCatalog(entry.minervaQuery)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.width(46.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .clip(OzShapes.small)
                        .background(accent.copy(alpha = if (entry.isExtra) 0.14f else 0.25f))
                        .border(1.dp, accent.copy(alpha = 0.6f), OzShapes.small)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        if (entry.isExtra) "+" else "#${entry.order}",
                        style = OzTypography.meta,
                        color = accent,
                    )
                }
                if (entry.year != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("${entry.year}", style = OzTypography.meta.copy(fontSize = 11.sp), color = OzColors.TextSecondary)
                }
            }

            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .width(62.dp)
                    .aspectRatio(OZ_NDS_COVER_ASPECT_RATIO)
                    .clip(OzShapes.small)
                    .border(1.dp, OzColors.Outline.copy(alpha = 0.35f), OzShapes.small),
            ) {
                OzCoverImage(
                    candidates = coverCands,
                    title = entry.title,
                    systemId = entry.consoleKey,
                    contentScale = ContentScale.Crop,
                    showTitleOnFallback = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = OzTypography.tileTitle,
                    color = OzColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsoleBadge(systemId = entry.consoleKey)
                    Text(statusText, style = OzTypography.meta.copy(fontSize = 11.sp), color = statusColor)
                    if (entry.variantCount > 1) {
                        Text("· ${entry.variantCount} ver.", style = OzTypography.meta.copy(fontSize = 10.sp), color = OzColors.Gold)
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            if (game != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (entry.localOwned) {
                        Text(
                            "📡",
                            style = OzTypography.cardTitle,
                            modifier = Modifier
                                .clip(OzShapes.small)
                                .background(OzColors.Panel)
                                .border(1.dp, OzColors.Gold.copy(alpha = 0.45f), OzShapes.small)
                                .clickable { onSendFtp(game) }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                        )
                    }
                    Button(
                        onClick = { onPlayGame(game) },
                        shape = OzShapes.pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (entry.localOwned) OzColors.Positive else OzColors.Cyan,
                            contentColor = OzColors.DeepSpace,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("▶ Jugar", style = OzTypography.meta.copy(fontWeight = FontWeight.Bold))
                    }
                }
            } else {
                Button(
                    onClick = { onSearchCatalog(entry.minervaQuery) },
                    shape = OzShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OzColors.Panel,
                        contentColor = OzColors.Cyan,
                    ),
                    border = BorderStroke(1.dp, OzColors.Cyan.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("+ Buscar", style = OzTypography.meta)
                }
            }
        }
    }
}

/**
 * Gallery background that follows the focused saga: a slow crossfade to its colour and a blurred,
 * dimmed copy of its art. Nothing is drawn until a saga has focus.
 */
@Composable
private fun SagaAmbientBackdrop(saga: SagaSnapshot?) {
    androidx.compose.animation.Crossfade(
        targetState = saga,
        animationSpec = androidx.compose.animation.core.tween(600),
        label = "saga-ambient",
        modifier = Modifier.fillMaxSize(),
    ) { current ->
        if (current == null) return@Crossfade
        val accent = remember(current.accentHex) { ConsolePalette.parseHexColor(current.accentHex, OzColors.AccentPrimary) }
        val art = remember(current.id) {
            (current.heroBannerCandidates + current.keyArtCandidates + listOf(current.heroBannerUrl, current.keyArtUrl))
                .filter { it.isNotBlank() }
                .distinct()
        }
        Box(Modifier.fillMaxSize()) {
            if (art.isNotEmpty() && android.os.Build.VERSION.SDK_INT >= 31) {
                OzCoverImage(
                    candidates = art,
                    title = current.name,
                    systemId = current.consoles.firstOrNull() ?: "snes",
                    contentScale = ContentScale.Crop,
                    adaptiveBlur = false,
                    showTitleOnFallback = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (OzColors.isLightTheme) 0.14f else 0.22f }
                        .blur(36.dp),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0f to accent.copy(alpha = if (OzColors.isLightTheme) 0.14f else 0.22f),
                            1f to Color.Transparent,
                            radius = 1400f,
                        ),
                    ),
            )
        }
    }
}
