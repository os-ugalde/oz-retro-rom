package cl.gakuto.kizuna.ui.compose.components

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.zIndex
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.GameGridDensity
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.util.CatalogFilters
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade

/** Nintendo DS retail box art proportion (~137mm x 124mm / Libretro 512x460). */
const val OZ_NDS_COVER_ASPECT_RATIO = 1.11f

/** Uniform immersive portrait cover ratio (3:4). */
const val OZ_IMMERSIVE_COVER_ASPECT_RATIO = 0.75f

/** Square 3DS-icon style ratio (1:1) for Home & Library game cards. */
const val OZ_SQUARE_ICON_ASPECT_RATIO = 1f

/**
 * Column count resolver for Library & Catalog grids.
 * Preserves the legacy 3-param signature while supporting `OzShellLayout.LANDSCAPE_HANDHELD` (5 cols default).
 */
fun gridColumnsForDensity(
    density: GameGridDensity,
    wide: Boolean,
    maxWidthDp: Float,
    shellLayout: OzShellLayout? = null,
): Int = when (shellLayout) {
    OzShellLayout.LANDSCAPE_HANDHELD -> when (density) {
        GameGridDensity.SMALL -> 6
        GameGridDensity.LARGE -> 4
        GameGridDensity.AUTO,
        GameGridDensity.NORMAL -> 5
    }
    OzShellLayout.DESKTOP_WIDE -> when (density) {
        GameGridDensity.SMALL -> if (maxWidthDp >= 1040f) 7 else 6
        GameGridDensity.LARGE -> 4
        GameGridDensity.AUTO,
        GameGridDensity.NORMAL -> if (maxWidthDp >= 1040f) 6 else 5
    }
    OzShellLayout.PORTRAIT_PHONE -> when (density) {
        GameGridDensity.SMALL -> 4
        GameGridDensity.LARGE -> 2
        GameGridDensity.AUTO,
        GameGridDensity.NORMAL -> 3
    }
    null -> if (!wide) {
        when (density) {
            GameGridDensity.SMALL -> 4
            GameGridDensity.LARGE -> 2
            GameGridDensity.AUTO,
            GameGridDensity.NORMAL -> 3
        }
    } else {
        when (density) {
            GameGridDensity.SMALL -> if (maxWidthDp >= 1040f) 7 else 6
            GameGridDensity.LARGE -> 4
            GameGridDensity.AUTO,
            GameGridDensity.NORMAL -> if (maxWidthDp >= 1040f) 6 else 5
        }
    }
}

/**
 * Resilient box-art image with stylized console-themed technical fallback (never a flat grey box).
 */
/**
 * Session-scoped verified cover cache shared across Library, Search, and Sagas.
 * Prevents re-trying dead 404 Libretro URLs on recomposition and deduplicates
 * automatic SteamGridDB fallbacks when Libretro thumbnails are exhausted.
 */
object OzCoverRuntimeCache {
    private val verifiedUrls = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val sgdbUrls = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val sgdbAttempted = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val _revision = kotlinx.coroutines.flow.MutableStateFlow(0)
    val revision: kotlinx.coroutines.flow.StateFlow<Int> = _revision

    /** [variant] keeps two regions or editions of one title from sharing a cover. */
    fun key(systemId: String, cleanTitle: String, variant: String = ""): String {
        val base = "${systemId.trim().lowercase(java.util.Locale.ROOT)}|${cleanTitle.trim().lowercase(java.util.Locale.ROOT)}"
        return if (variant.isBlank()) base else "$base|$variant"
    }

    /** Name of the first libretro box art of the list; empty when there is none. */
    fun variantOf(candidates: List<String>): String = candidates.firstOrNull { BOXART in it }
        ?.substringAfterLast('/')
        ?.lowercase(java.util.Locale.ROOT)
        ?.removeSuffix(".png")
        .orEmpty()

    /**
     * Order in which a card tries its images: the user's own (everything before the first libretro
     * one), then the [remembered] one that already loaded, then the rest, and SteamGridDB last.
     */
    fun ordered(candidates: List<String>, remembered: String?, steamGrid: String?): List<String> {
        val own = candidates.takeWhile { LIBRETRO !in it }
        return (own + listOfNotNull(remembered?.takeIf { it.isNotBlank() }) + candidates +
            listOfNotNull(steamGrid?.takeIf { it.isNotBlank() })).distinct()
    }

    /** SteamGridDB is asked by title, so its answer is stored under the key without variant. */
    fun steamGrid(baseKey: String): String? = sgdbUrls[baseKey]

    fun putSteamGrid(baseKey: String, url: String) {
        if (url.isNotBlank() && sgdbUrls.put(baseKey, url) != url) notifyUpdated()
    }

    private const val LIBRETRO = "/libretro-thumbnails/"
    private const val BOXART = "/Named_Boxarts/"

    fun get(cacheKey: String): String? = verifiedUrls[cacheKey]

    fun put(cacheKey: String, url: String) {
        if (url.isNotBlank()) {
            val prev = verifiedUrls.put(cacheKey, url)
            if (prev != url) {
                _revision.value = _revision.value + 1
            }
        }
    }

    fun notifyUpdated() {
        _revision.value = _revision.value + 1
    }

    fun markSgdbAttempted(cacheKey: String): Boolean = sgdbAttempted.add(cacheKey)

    fun resetAttempt(cacheKey: String) {
        sgdbAttempted.remove(cacheKey)
    }
}

@Composable
fun OzCoverImage(
    candidates: List<String>,
    title: String,
    systemId: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    showTitleOnFallback: Boolean = true,
    showConsoleBadgeOnFallback: Boolean = true,
    /** Without art: a designed console card (accent band + console name) instead of a bare tag. */
    consoleCardOnFallback: Boolean = false,
    adaptiveBlur: Boolean = true,
    onLoadedUrl: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    val consoleVisual = remember(systemId, isLight) { ConsolePalette.forSystem(systemId, isLightTheme = isLight) }
    val cleanTitle = remember(title) { CatalogFilters.displayTitle(title).ifBlank { title } }
    val baseKey = remember(systemId, cleanTitle) { OzCoverRuntimeCache.key(systemId, cleanTitle) }
    val cacheKey = remember(systemId, cleanTitle, candidates) {
        OzCoverRuntimeCache.key(systemId, cleanTitle, OzCoverRuntimeCache.variantOf(candidates))
    }
    val cacheRevision by OzCoverRuntimeCache.revision.collectAsState()
    val cachedResolvedUrl = remember(cacheKey, cacheRevision) { OzCoverRuntimeCache.get(cacheKey) }
    val steamGridUrl = remember(baseKey, cacheRevision) { OzCoverRuntimeCache.steamGrid(baseKey) }
    val effectiveCandidates = remember(candidates, cachedResolvedUrl, steamGridUrl) {
        OzCoverRuntimeCache.ordered(candidates, cachedResolvedUrl, steamGridUrl)
    }
    var candidateIndex by remember(cacheKey, effectiveCandidates) { mutableStateOf(0) }
    var loaded by remember(cacheKey, cachedResolvedUrl) { mutableStateOf(false) }
    var exhausted by remember(cacheKey, effectiveCandidates) { mutableStateOf(effectiveCandidates.isEmpty()) }

    // Automatic SteamGridDB fallback whenever Libretro candidates are exhausted (fixes missing covers in Search & Sagas)
    LaunchedEffect(exhausted, cacheKey, cacheRevision) {
        if (!exhausted || !cachedResolvedUrl.isNullOrBlank() || !steamGridUrl.isNullOrBlank()) return@LaunchedEffect
        val apiKey = cl.gakuto.kizuna.data.AppPreferences(context).steamGridDbApiKey.trim()
        if (apiKey.isBlank() || cleanTitle.length < 2) return@LaunchedEffect
        if (!OzCoverRuntimeCache.markSgdbAttempted(baseKey)) return@LaunchedEffect
        val sgdbUrl = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val query = cl.gakuto.kizuna.launch.SteamGridDbClient.searchableTitle(cleanTitle)
                val matches = cl.gakuto.kizuna.launch.SteamGridDbClient.searchGames(query, apiKey)
                // Only a title match counts: "first verified result" once put Mega Man X on Dance Dance Revolution.
                val match = cl.gakuto.kizuna.launch.SteamGridDbClient.pickTrustedSagaMatch(query, matches)
                    ?: return@runCatching null
                cl.gakuto.kizuna.launch.SteamGridDbClient.fetchAssets(match.id, "grids", apiKey)
                    .firstOrNull()?.url
            }.getOrNull()
        }
        if (!sgdbUrl.isNullOrBlank()) {
            OzCoverRuntimeCache.putSteamGrid(baseKey, sgdbUrl)
        }
    }

    val activeUrl = if (!exhausted) effectiveCandidates.getOrNull(candidateIndex) else null

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    consoleVisual.badgeBg.copy(alpha = 0.95f),
                    OzColors.SurfaceElevated,
                    OzColors.Bg,
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        // Sleek console-tinted radial glow fallback when artwork is missing or still loading (zero blueprint grid lines)
        if (!loaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                consoleVisual.accent.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            if (consoleCardOnFallback) {
                OzConsoleFallbackCard(consoleVisual)
            } else if (showConsoleBadgeOnFallback || showTitleOnFallback) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (showConsoleBadgeOnFallback) {
                        OzHudTag(
                            text = consoleVisual.shortLabel,
                            accent = consoleVisual.accent,
                        )
                    }
                    if (showTitleOnFallback) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = cleanTitle,
                            style = OzTypography.cardTitle.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = OzColors.TextPrimary.copy(alpha = 0.90f),
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (activeUrl != null) {
            if (adaptiveBlur && loaded) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(activeUrl)
                        .crossfade(160)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(alpha = 0.52f)
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(20.dp) else Modifier),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OzColors.Bg.copy(alpha = 0.36f)),
                )
            }

            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(activeUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(100)
                    .build(),
                contentDescription = cleanTitle,
                contentScale = if (adaptiveBlur) ContentScale.Fit else contentScale,
                modifier = Modifier.fillMaxSize(),
                onSuccess = {
                    loaded = true
                    // Only remote covers are shared across screens: a local file belongs to the
                    // screen that chose it and must not jump ahead of another screen's own chain.
                    if (activeUrl.startsWith("https://", ignoreCase = true)) OzCoverRuntimeCache.put(cacheKey, activeUrl)
                    onLoadedUrl(activeUrl)
                },
                onError = {
                    if (candidateIndex < effectiveCandidates.lastIndex) {
                        candidateIndex += 1
                    } else {
                        exhausted = true
                    }
                },
            )
        }
    }
}

/**
 * Full-bleed immersive fanart / artwork backdrop with smooth automatic rotation (`Crossfade`),
 * safe `Modifier.blur(...)` (API 31+ with clean scrim fallback on API < 31 / headless Roborazzi),
 * and theme-adaptive vertical + atmospheric scrims so text always maintains high contrast.
 */
@Composable
fun OzFanartBackdrop(
    candidates: List<String>,
    title: String,
    systemId: String,
    modifier: Modifier = Modifier,
    rotateMillis: Long = 6_000L,
    initialIndex: Int = 0,
    fullBleedBottomMelt: Boolean = true,
    blurRadius: androidx.compose.ui.unit.Dp = 10.dp,
) {
    val distinctArt = remember(candidates) { candidates.distinct().take(6) }
    var activeIndex by remember(distinctArt, initialIndex) {
        mutableStateOf(if (distinctArt.isEmpty()) 0 else ((initialIndex % distinctArt.size) + distinctArt.size) % distinctArt.size)
    }
    val isLight = OzColors.isLightTheme

    LaunchedEffect(distinctArt, rotateMillis) {
        if (distinctArt.size > 1 && rotateMillis > 0L) {
            while (true) {
                delay(rotateMillis)
                activeIndex = (activeIndex + 1) % distinctArt.size
            }
        }
    }

    Box(modifier = modifier) {
        Crossfade(
            targetState = distinctArt.getOrNull(activeIndex),
            animationSpec = tween(durationMillis = 850),
            label = "oz-fanart-rotate",
            modifier = Modifier.fillMaxSize(),
        ) { activeUrl ->
            val ordered = remember(activeUrl, distinctArt) {
                if (activeUrl != null) listOf(activeUrl) + distinctArt.filter { it != activeUrl }
                else distinctArt
            }
            OzCoverImage(
                candidates = ordered,
                title = title,
                systemId = systemId,
                adaptiveBlur = false,
                contentScale = ContentScale.Crop,
                showTitleOnFallback = false,
                showConsoleBadgeOnFallback = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(alpha = if (isLight) 0.64f else 0.84f)
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier),
            )
        }

        // Intelligent horizontal scrim: stronger on text side, open over the fanart side
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to OzColors.Bg.copy(alpha = if (isLight) 0.54f else 0.52f),
                        0.50f to OzColors.Bg.copy(alpha = if (isLight) 0.42f else 0.34f),
                        1.0f to OzColors.Bg.copy(alpha = if (isLight) 0.28f else 0.20f),
                    ),
                ),
        )

        // Progressive vertical scrim: open at top so artwork scenes/silhouettes shine, high contrast over text below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to OzColors.Bg.copy(alpha = if (isLight) 0.34f else 0.14f),
                        0.38f to OzColors.Bg.copy(alpha = if (isLight) 0.66f else 0.48f),
                        0.76f to OzColors.Bg.copy(alpha = if (isLight) 0.90f else 0.88f),
                        1.0f to if (fullBleedBottomMelt) OzColors.Bg else OzColors.Bg.copy(alpha = 0.95f),
                    ),
                ),
        )

        if (isLight) {
            // Soft orchid/lilac atmospheric bloom in Light mode
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                OzColors.LightOrchid.copy(alpha = 0.12f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
    }
}

/**
 * Clean 3:4 chamfered HUD game card:
 * - Chamfered 45° corners (`OzChamferShape(10.dp)`), `ozHudBorderBrush`, neon glow on focus
 * - Vector icons only (`Icons.Rounded.*` and clean `Canvas` glyphs — zero Unicode symbols)
 * - Compact footer maximizing the 3:4 cover
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HylianGameCard(
    game: GameEntity,
    preferences: AppPreferences,
    modifier: Modifier = Modifier,
    isRemoteHubOnly: Boolean = false,
    isFavorite: Boolean = false,
    artworkSyncVersion: Int = 0,
    onToggleFavorite: (() -> Unit)? = null,
    onFocused: (String?) -> Unit = {},
    dimmed: Boolean = false,
    showFocusHint: Boolean = false,
    onOpen: () -> Unit,
    onStart: () -> Unit = onOpen,
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    val consoleVisual = remember(game.systemId, isLight) { ConsolePalette.forSystem(game.systemId, isLightTheme = isLight) }
    val displayTitle = remember(game.title) { CatalogFilters.displayTitle(game.title).ifBlank { game.title } }
    val candidates = remember(
        context,
        game.id,
        game.title,
        game.thumbnailRepo,
        game.contentUri,
        preferences.artworkMode,
        preferences.customArtworkUrl(game.id),
        preferences.syncedArtworkLocalUri(game.id),
        artworkSyncVersion,
    ) {
        ArtworkResolver.tileCandidates(context, preferences, game)
    }
    var focused by remember(game.id) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = focused || pressed
    val focusProgress = ozFocusProgress(active, "oz-card-focus")
    val ambientPalette = cl.gakuto.kizuna.ui.compose.theme.rememberOzAmbientPalette(
        cacheKey = "card-${game.id}",
        imageUrl = candidates.firstOrNull(),
        fallbackPrimary = consoleVisual.accent,
        fallbackSecondary = OzColors.AccentPrimary,
    )
    val dynamicAccent = ambientPalette.primaryGlow
    val titleColor by animateColorAsState(
        targetValue = if (active) dynamicAccent else OzColors.TextPrimary,
        label = "oz-card-title",
    )
    val isLocal = !game.contentUri.isNullOrBlank()
    val cardShape = remember { RoundedCornerShape(12.dp) }

    Column(
        modifier = modifier
            .zIndex(if (active) 1f else 0f)
            .ozFocusHalo(
                progress = focusProgress,
                corner = 12.dp,
                accent = dynamicAccent,
                scale = 1.055f,
                lift = 4.dp,
                ringWidth = 2.dp,
                glow = 16.dp,
                dimmed = dimmed && !active,
            )
            .clip(cardShape)
            .background(if (active) OzColors.SurfaceElevated else OzColors.Surface)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused(candidates.firstOrNull())
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonStart -> { onStart(); true }
                    Key.ButtonA, Key.Enter, Key.DirectionCenter -> { onOpen(); true }
                    else -> false
                }
            }
            .focusable()
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    onFocused(candidates.firstOrNull())
                    onOpen()
                },
                onLongClick = if (onStart !== onOpen) onStart else null,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(OZ_SQUARE_ICON_ASPECT_RATIO)
                .ozPlasticCase(focused = active, corner = 12.dp),
        ) {
            OzCoverImage(
                candidates = candidates,
                title = displayTitle,
                systemId = game.systemId,
                contentScale = ContentScale.Crop,
                adaptiveBlur = false,
                showTitleOnFallback = false,
                modifier = Modifier.fillMaxSize(),
            )
            if (onToggleFavorite != null || isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(OzColors.Bg.copy(alpha = 0.45f))
                        .focusProperties { canFocus = false }
                        .let { if (onToggleFavorite != null) it.clickable { onToggleFavorite() } else it },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "Quitar favorito" else "Favorito",
                        tint = if (isFavorite) OzColors.AccentSecondary else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = displayTitle.uppercase(),
                style = OzTypography.cardTitle.copy(fontSize = 11.sp),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OzHudTag(
                    text = consoleVisual.shortLabel,
                    accent = consoleVisual.accent,
                    compact = true,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 3.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        isLocal -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "ROM local",
                            tint = OzColors.Positive,
                            modifier = Modifier.size(12.dp),
                        )
                        isRemoteHubOnly -> OzCloudVectorGlyph(
                            tint = OzColors.AccentPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                        else -> OzDownloadVectorGlyph(
                            tint = OzColors.TextSecondary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(OzChamferShape(4.dp))
                            .focusProperties { canFocus = false }
                            .clickable { onStart() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opciones",
                            tint = OzColors.TextSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OzCloudVectorGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sw = 1.5.dp.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.25f, size.height * 0.74f)
            lineTo(size.width * 0.76f, size.height * 0.74f)
            cubicTo(
                size.width * 0.90f, size.height * 0.74f,
                size.width * 0.92f, size.height * 0.48f,
                size.width * 0.74f, size.height * 0.46f,
            )
            cubicTo(
                size.width * 0.72f, size.height * 0.22f,
                size.width * 0.36f, size.height * 0.20f,
                size.width * 0.32f, size.height * 0.44f,
            )
            cubicTo(
                size.width * 0.14f, size.height * 0.46f,
                size.width * 0.12f, size.height * 0.74f,
                size.width * 0.25f, size.height * 0.74f,
            )
            close()
        }
        drawPath(p, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun OzDownloadVectorGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sw = 1.5.dp.toPx()
        drawLine(tint, Offset(size.width * 0.50f, size.height * 0.16f), Offset(size.width * 0.50f, size.height * 0.66f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.28f, size.height * 0.46f), Offset(size.width * 0.50f, size.height * 0.68f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.72f, size.height * 0.46f), Offset(size.width * 0.50f, size.height * 0.68f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.20f, size.height * 0.84f), Offset(size.width * 0.80f, size.height * 0.84f), sw, StrokeCap.Round)
    }
}

@Composable
fun OzFourCoverMosaic(
    games: List<GameEntity>,
    preferences: AppPreferences,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val items = remember(games) { games.take(4) }
    if (items.isEmpty()) {
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(listOf(OzColors.SurfaceElevated, OzColors.Bg)),
            ),
        )
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items.getOrNull(0)?.let { g ->
                val cands = remember(g.id, g.title, g.thumbnailRepo, g.contentUri) {
                    ArtworkResolver.tileCandidates(context, preferences, g)
                }
                OzCoverImage(
                    candidates = cands,
                    title = g.title,
                    systemId = g.systemId,
                    adaptiveBlur = false,
                    contentScale = ContentScale.Crop,
                    showTitleOnFallback = false,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            if (items.size > 1) {
                val g = items[1]
                val cands = remember(g.id, g.title, g.thumbnailRepo, g.contentUri) {
                    ArtworkResolver.tileCandidates(context, preferences, g)
                }
                OzCoverImage(
                    candidates = cands,
                    title = g.title,
                    systemId = g.systemId,
                    adaptiveBlur = false,
                    contentScale = ContentScale.Crop,
                    showTitleOnFallback = false,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        if (items.size > 2) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val g2 = items[2]
                val cands2 = remember(g2.id, g2.title, g2.thumbnailRepo, g2.contentUri) {
                    ArtworkResolver.tileCandidates(context, preferences, g2)
                }
                OzCoverImage(
                    candidates = cands2,
                    title = g2.title,
                    systemId = g2.systemId,
                    adaptiveBlur = false,
                    contentScale = ContentScale.Crop,
                    showTitleOnFallback = false,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                if (items.size > 3) {
                    val g3 = items[3]
                    val cands3 = remember(g3.id, g3.title, g3.thumbnailRepo, g3.contentUri) {
                        ArtworkResolver.tileCandidates(context, preferences, g3)
                    }
                    OzCoverImage(
                        candidates = cands3,
                        title = g3.title,
                        systemId = g3.systemId,
                        adaptiveBlur = false,
                        contentScale = ContentScale.Crop,
                        showTitleOnFallback = false,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/**
 * Card shown when a game has no cover yet: the console's accent as a diagonal band and its full
 * name, so a grid of missing covers still reads as "which console" instead of repeated titles.
 * Uses only data OZ already has (console palette); no artwork is invented.
 */
@Composable
private fun OzConsoleFallbackCard(visual: cl.gakuto.kizuna.ui.compose.theme.ConsoleVisual) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val band = size.height * 0.22f
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height * 0.62f)
                    lineTo(size.width, size.height * 0.62f - band)
                    lineTo(size.width, size.height * 0.62f)
                    lineTo(0f, size.height * 0.62f + band)
                    close()
                }
                drawPath(path, visual.accent.copy(alpha = 0.22f))
            },
    ) {
        val compactCard = maxWidth <= 68.dp || maxHeight <= 68.dp
        Column(
            modifier = Modifier
                .align(if (compactCard) Alignment.Center else Alignment.TopStart)
                .padding(if (compactCard) 4.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = if (compactCard) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(
                text = visual.shortLabel,
                style = OzTypography.section.copy(
                    fontSize = if (compactCard) 11.sp else 18.sp,
                    letterSpacing = if (compactCard) 0.2.sp else 0.6.sp,
                ),
                color = visual.accent,
                maxLines = 1,
                softWrap = false,
            )
            if (!compactCard) {
                Text(
                    text = visual.fullName,
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
