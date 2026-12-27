package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.HylianGameCard
import cl.gakuto.kizuna.ui.compose.components.OZ_IMMERSIVE_COVER_ASPECT_RATIO
import cl.gakuto.kizuna.ui.compose.components.OzChamferShape
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzFanartBackdrop
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudCard
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudSectionHeader
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.components.OzShelfBackdrop
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.components.ozNeonGlow
import cl.gakuto.kizuna.ui.compose.domain.QuickResumeHero
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.util.CatalogFilters

/**
 * Core View 1 ("Inicio") — clean rewrite driven by `LocalOzShellLayout.current`:
 * - Panoramic Quick Resume Hero with real cover backdrop + dark high-contrast scrim + crisp cover thumbnail.
 * - `LANDSCAPE_HANDHELD`: compact 148dp horizontal hero → `JUGADOS RECIENTEMENTE` immediately below → `COLECCIONES` → `RECOMENDADOS`.
 * - `PORTRAIT_PHONE` / `DESKTOP_WIDE`: cinematic hero → `JUGADOS RECIENTEMENTE` → `COLECCIONES` → `RECOMENDADOS`.
 */
@Composable
fun OzHomeScreen(
    viewModel: OzViewModel,
    onLaunchGame: (GameEntity) -> Unit,
    onOpenGame: (String) -> Unit,
    onStartGameMenu: (GameEntity) -> Unit,
    onOpenLibraryPlatform: (String) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSaga: (String) -> Unit = {},
) {
    val shellLayout = LocalOzShellLayout.current
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val local by viewModel.local.collectAsStateWithLifecycle()
    val quickResumeHero by viewModel.quickResumeHero.collectAsStateWithLifecycle()
    val allSagas by viewModel.sagas.collectAsStateWithLifecycle()
    // "Tus sagas": only sagas with at least one game in the vault, most complete first.
    val yourSagas = remember(allSagas) {
        allSagas.filter { it.localOwnedCount > 0 }
            .sortedWith(compareByDescending<cl.gakuto.kizuna.sagas.SagaSnapshot> { it.localOwnedCount.toFloat() / it.totalCount.coerceAtLeast(1) }.thenBy { it.name })
    }
    val artworkSyncUi by viewModel.artworkSyncUi.collectAsStateWithLifecycle()
    val artworkSyncVersion = artworkSyncUi.resolved
    val favoriteIds = remember(favorites) { favorites.mapTo(hashSetOf()) { it.id } }

    // Only consoles that really have downloaded games, counted in SQL (not every catalog system).
    val localSystemCounts by viewModel.localSystemCounts.collectAsStateWithLifecycle()
    val platformSystems = remember(localSystemCounts) { localSystemCounts.take(12) }
    val heroTargetGame = quickResumeHero?.game ?: recent.firstOrNull() ?: favorites.firstOrNull() ?: local.firstOrNull()
    // Shelves never repeat the hero, and "En tu bóveda" never repeats what "Jugados recientemente" shows.
    val recentShelf = remember(recent, heroTargetGame?.id) { recent.filter { it.id != heroTargetGame?.id }.take(12) }
    val recommendedPool = remember(favorites, local, recentShelf, heroTargetGame?.id) {
        val shown = recentShelf.mapTo(hashSetOf()) { it.id } + listOfNotNull(heroTargetGame?.id)
        (favorites + local).distinctBy { it.id }.filter { it.id !in shown }.take(12)
    }

    val isLandscape = shellLayout == OzShellLayout.LANDSCAPE_HANDHELD
    val isDesktop = shellLayout == OzShellLayout.DESKTOP_WIDE
    val horizontalPad = when (shellLayout) {
        OzShellLayout.DESKTOP_WIDE -> 24.dp
        OzShellLayout.LANDSCAPE_HANDHELD -> 14.dp
        OzShellLayout.PORTRAIT_PHONE -> 14.dp
    }
    val verticalGap = if (isLandscape) 12.dp else 16.dp
    val cardWidth = when (shellLayout) {
        OzShellLayout.LANDSCAPE_HANDHELD -> 126.dp
        OzShellLayout.DESKTOP_WIDE -> 164.dp
        OzShellLayout.PORTRAIT_PHONE -> 138.dp
    }

    if (isLandscape) {
        // One window per tab, no scroll. L1/R1 already switch app sections, so tabs use L2/R2.
        var activeTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
        val tabLabels = remember { listOf("Destacado", "Continuar", "Consolas") }
        val heroFocus = remember { FocusRequester() }
        val continueTabFocus = remember { FocusRequester() }
        val consolesTabFocus = remember { FocusRequester() }
        var homeHasFocus by remember { mutableStateOf(false) }
        val inputMode = androidx.compose.ui.platform.LocalInputModeManager.current.inputMode
        androidx.compose.runtime.LaunchedEffect(activeTab, inputMode) {
            if (inputMode == androidx.compose.ui.input.InputMode.Keyboard) {
                kotlinx.coroutines.delay(100)
                val target = when (activeTab) {
                    0 -> heroFocus
                    1 -> continueTabFocus
                    else -> consolesTabFocus
                }
                runCatching { target.requestFocus() }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OzColors.Bg)
                .onFocusChanged { homeHasFocus = it.hasFocus }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.ButtonL2 -> { activeTab = (activeTab - 1 + tabLabels.size) % tabLabels.size; true }
                        Key.ButtonR2 -> { activeTab = (activeTab + 1) % tabLabels.size; true }
                        else -> false
                    }
                }
                // Same top as the floating time pill (12dp + 48dp), so content always starts below it.
                .padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 128.dp, end = horizontalPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    OzHudChip(
                        label = label,
                        selected = activeTab == idx,
                        compact = true,
                        onClick = { activeTab = idx },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("L2 · R2", style = OzTypography.meta.copy(fontSize = 10.sp), color = OzColors.TextSecondary)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (activeTab) {
                    0 -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OzHomeHeroBanner(
                                hero = quickResumeHero,
                                fallbackGame = heroTargetGame,
                                preferences = viewModel.preferences,
                                artworkSyncVersion = artworkSyncVersion,
                                shellLayout = shellLayout,
                                horizontalPad = horizontalPad,
                                onContinueNow = onLaunchGame,
                                onOpenGame = { g -> onOpenGame(g.id) },
                                onMoreActions = onStartGameMenu,
                                onExplore = onOpenExplore,
                                onSearch = onOpenSearch,
                                continueFocus = heroFocus,
                            )
                            val quickPool = if (recentShelf.isNotEmpty()) recentShelf.take(10) else recommendedPool
                            if (quickPool.isNotEmpty()) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                OzHomeCarousel(
                                    title = if (recentShelf.isNotEmpty()) "Jugados recientemente" else "En tu bóveda",
                                    games = quickPool,
                                    favoriteIds = favoriteIds,
                                    preferences = viewModel.preferences,
                                    artworkSyncVersion = artworkSyncVersion,
                                    cardWidth = homeRowCardWidth(maxHeight, maxWidth = cardWidth + 24.dp),
                                    horizontalPad = horizontalPad,
                                    onOpen = onOpenGame,
                                    onStart = onStartGameMenu,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onViewAll = { onOpenLibraryPlatform("") },
                                )
                            }
                        }
                    }
                    1 -> {
                        val continuePool = (recent + recommendedPool).distinctBy { it.id }.take(16)
                        if (continuePool.isNotEmpty()) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                            // Square art + ~46dp of text + ~34dp header must fit the tab without scrolling.
                            val fillCard = homeRowCardWidth(maxHeight, footer = 66.dp, minWidth = 126.dp)
                            OzHomeCarousel(
                                title = if (recent.isNotEmpty()) "Continuar jugando" else "Recomendados y favoritos",
                                games = continuePool,
                                favoriteIds = favoriteIds,
                                preferences = viewModel.preferences,
                                artworkSyncVersion = artworkSyncVersion,
                                cardWidth = fillCard,
                                horizontalPad = horizontalPad,
                                onOpen = onOpenGame,
                                onStart = onStartGameMenu,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onViewAll = { onOpenLibraryPlatform("") },
                                showFocusHint = true,
                                firstCardFocus = continueTabFocus,
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Explora la Biblioteca o Sagas para comenzar.", style = OzTypography.body, color = OzColors.TextSecondary)
                            }
                        }
                    }
                    else -> {
                        // Compact 2-row layout in Landscape (411dp): no verticalScroll.
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = horizontalPad),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (yourSagas.isNotEmpty()) {
                                OzHudSectionHeader(
                                    title = "Tus sagas",
                                    actionLabel = "Ver todas",
                                    actionFocusable = false,
                                    onAction = onOpenExplore,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(vertical = OZ_HOME_FOCUS_ROOM, horizontal = 4.dp),
                                ) {
                                    items(yourSagas.size, key = { "your-saga-${yourSagas[it].id}" }) { idx ->
                                        val saga = yourSagas[idx]
                                        SagaBannerCard(
                                            saga = saga,
                                            onClick = { onOpenSaga(saga.id) },
                                            compact = true,
                                            modifier = Modifier
                                                .width(236.dp)
                                                .then(if (idx == 0) Modifier.focusRequester(consolesTabFocus) else Modifier),
                                        )
                                    }
                                }
                            }
                            OzHudSectionHeader(
                                title = "Consolas y colecciones",
                                actionLabel = "Explorar Sagas",
                                actionFocusable = false,
                                onAction = onOpenExplore,
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(platformSystems.size, key = { platformSystems[it].systemId }) { idx ->
                                    val sys = platformSystems[idx]
                                    val meta = ConsolePalette.forSystem(sys.systemId, isLightTheme = OzColors.isLightTheme)
                                    OzHudChip(
                                        label = "${meta.shortLabel} · ${sys.count}",
                                        selected = false,
                                        compact = false,
                                        accent = meta.accent,
                                        onClick = { onOpenLibraryPlatform(sys.systemId) },
                                        modifier = if (yourSagas.isEmpty() && idx == 0) Modifier.focusRequester(consolesTabFocus) else Modifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg),
        contentPadding = PaddingValues(
            bottom = if (isDesktop) 16.dp else 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(verticalGap),
    ) {
        item(key = "hero") {
            OzHomeHeroBanner(
                hero = quickResumeHero,
                fallbackGame = heroTargetGame,
                preferences = viewModel.preferences,
                artworkSyncVersion = artworkSyncVersion,
                shellLayout = shellLayout,
                horizontalPad = horizontalPad,
                onContinueNow = onLaunchGame,
                onOpenGame = { g -> onOpenGame(g.id) },
                onMoreActions = onStartGameMenu,
                onExplore = onOpenExplore,
                onSearch = onOpenSearch,
            )
        }

        if (recentShelf.isNotEmpty()) {
            item(key = "recent") {
                OzHomeCarousel(
                    title = "Jugados recientemente",
                    games = recentShelf,
                    favoriteIds = favoriteIds,
                    preferences = viewModel.preferences,
                    artworkSyncVersion = artworkSyncVersion,
                    cardWidth = cardWidth,
                    horizontalPad = horizontalPad,
                    onOpen = onOpenGame,
                    onStart = onStartGameMenu,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onViewAll = { onOpenLibraryPlatform("") },
                )
            }
        }

        if (yourSagas.isNotEmpty()) {
            item(key = "your-sagas") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OzHudSectionHeader(
                        title = "Tus sagas",
                        actionLabel = "Ver todas",
                        onAction = onOpenExplore,
                        modifier = Modifier.padding(horizontal = horizontalPad),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = OZ_HOME_FOCUS_ROOM),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(yourSagas, key = { "portrait-saga-${it.id}" }) { saga ->
                            SagaBannerCard(
                                saga = saga,
                                onClick = { onOpenSaga(saga.id) },
                                compact = true,
                                modifier = Modifier.width(if (isDesktop) 248.dp else 212.dp),
                            )
                        }
                    }
                }
            }
        }

        if (platformSystems.isNotEmpty()) {
            item(key = "collections") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OzHudSectionHeader(
                        title = "Tus consolas",
                        actionLabel = "Ver todo",
                        onAction = onOpenExplore,
                        modifier = Modifier.padding(horizontal = horizontalPad),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = horizontalPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(platformSystems, key = { it.systemId }) { sys ->
                            val meta = ConsolePalette.forSystem(sys.systemId, isLightTheme = OzColors.isLightTheme)
                            OzHudChip(
                                label = "${meta.shortLabel} · ${sys.count}",
                                selected = false,
                                compact = true,
                                accent = meta.accent,
                                onClick = { onOpenLibraryPlatform(sys.systemId) },
                            )
                        }
                    }
                }
            }
        }

        if (recommendedPool.isNotEmpty()) {
            item(key = "recommended") {
                OzHomeCarousel(
                    title = if (favorites.isNotEmpty()) "Recomendados y favoritos" else "En tu bóveda",
                    games = recommendedPool,
                    favoriteIds = favoriteIds,
                    preferences = viewModel.preferences,
                    artworkSyncVersion = artworkSyncVersion,
                    cardWidth = cardWidth,
                    horizontalPad = horizontalPad,
                    onOpen = onOpenGame,
                    onStart = onStartGameMenu,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onViewAll = { onOpenLibraryPlatform("") },
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(if (isDesktop) 16.dp else 10.dp))
        }
    }
}

@Composable
private fun OzHomeHeroBanner(
    hero: QuickResumeHero?,
    fallbackGame: GameEntity?,
    preferences: AppPreferences,
    artworkSyncVersion: Int,
    shellLayout: OzShellLayout,
    horizontalPad: Dp,
    onContinueNow: (GameEntity) -> Unit,
    onOpenGame: (GameEntity) -> Unit,
    onMoreActions: (GameEntity) -> Unit,
    onExplore: () -> Unit,
    onSearch: () -> Unit,
    continueFocus: FocusRequester? = null,
) {
    val context = LocalContext.current
    val game = hero?.game ?: fallbackGame
    val thumbShape = remember { RoundedCornerShape(10.dp) }
    val isLandscape = shellLayout == OzShellLayout.LANDSCAPE_HANDHELD
    val isDesktop = shellLayout == OzShellLayout.DESKTOP_WIDE

    if (game == null) {
        OzHudCard(
            cut = 12.dp,
            elevated = true,
            modifier = Modifier.padding(horizontal = horizontalPad, vertical = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isLandscape) 14.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OzHudTag(text = "Bóveda lista", accent = OzColors.AccentPrimary)
                Text("OZ RETROROM", style = OzTypography.hero, color = OzColors.TextPrimary)
                Text(
                    "Explora colecciones curadas o añade tu carpeta de ROMs desde Buscar.",
                    style = OzTypography.body,
                    color = OzColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OzHudButton(
                        text = "Explorar",
                        onClick = onExplore,
                        primary = true,
                        compact = isLandscape,
                        leadingVector = Icons.Rounded.PlayArrow,
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = "Buscar",
                        onClick = onSearch,
                        primary = false,
                        compact = isLandscape,
                        leadingVector = Icons.Rounded.Search,
                    )
                }
            }
        }
        return
    }

    val candidates = remember(
        context,
        game.id,
        game.title,
        game.thumbnailRepo,
        preferences.artworkMode,
        preferences.customArtworkUrl(game.id),
        preferences.syncedArtworkLocalUri(game.id),
        artworkSyncVersion,
    ) {
        ArtworkResolver.tileCandidates(context, preferences, game)
    }
    val isLight = OzColors.isLightTheme
    val consoleVisual = remember(game.systemId, isLight) { ConsolePalette.forSystem(game.systemId, isLightTheme = isLight) }
    val displayTitle = remember(game.title) { CatalogFilters.displayTitle(game.title).ifBlank { game.title } }
    val playtimeLabel = remember(game.playtimeSeconds, game.sessionCount) {
        cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(game.playtimeSeconds, game.sessionCount)
    }
    val subtitleText = remember(consoleVisual.fullName, game.year, hero?.isQuickResume, hero?.slot, playtimeLabel) {
        buildString {
            append(consoleVisual.fullName)
            if (game.year != null) append(" · ${game.year}")
            if (hero?.isQuickResume == true) append(" · Slot ${hero.slot}")
            if (playtimeLabel != null) append(" · $playtimeLabel")
        }
    }
    val heroHeight = when (shellLayout) {
        OzShellLayout.LANDSCAPE_HANDHELD -> 144.dp
        OzShellLayout.DESKTOP_WIDE -> 212.dp
        OzShellLayout.PORTRAIT_PHONE -> 196.dp
    }

    val ambientPalette = cl.gakuto.kizuna.ui.compose.theme.rememberOzAmbientPalette(
        cacheKey = "home-${game.id}",
        imageUrl = candidates.firstOrNull(),
        fallbackPrimary = consoleVisual.accent,
        fallbackSecondary = OzColors.AccentPrimary,
    )

    // Frameless full-bleed cinematic hero melting seamlessly into OzColors.Bg + Antigravity Paleta Viva aura
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            // START opens the game menu, as it does on every game card.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.ButtonStart) {
                    onMoreActions(game); true
                } else false
            },
    ) {
        OzFanartBackdrop(
            candidates = candidates,
            title = displayTitle,
            systemId = game.systemId,
            modifier = Modifier.matchParentSize(),
            rotateMillis = 6_500L,
            fullBleedBottomMelt = true,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ambientPalette.primaryGlow.copy(alpha = if (OzColors.isLightTheme) 0.16f else 0.30f),
                            ambientPalette.secondaryGlow.copy(alpha = if (OzColors.isLightTheme) 0.06f else 0.12f),
                            androidx.compose.ui.graphics.Color.Transparent,
                        ),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = if (isLandscape) 12.dp else 16.dp,
                    bottom = if (isLandscape) 12.dp else 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 16.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Crisp 3:4 full-bleed cover thumbnail with clean 10.dp rounded corners (zero wireframe border)
            // In Landscape D-pad navigation, keep Hero to a single focus stop ("Continuar").
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(OZ_IMMERSIVE_COVER_ASPECT_RATIO)
                    .clip(thumbShape)
                    .then(if (isLandscape) Modifier.focusProperties { canFocus = false } else Modifier)
                    .clickable { onOpenGame(game) },
            ) {
                OzCoverImage(
                    candidates = candidates,
                    title = displayTitle,
                    systemId = game.systemId,
                    contentScale = ContentScale.Crop,
                    adaptiveBlur = false,
                    showTitleOnFallback = false,
                    consoleCardOnFallback = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Metadata + CTA column floating cleanly over backdrop
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzHudTag(
                            text = if (hero?.isQuickResume == true) "Continuar jugando" else "En bóveda",
                            accent = OzColors.AccentPrimary,
                        )
                        OzHudTag(
                            text = consoleVisual.shortLabel,
                            accent = consoleVisual.accent,
                        )
                    }

                    Text(
                        text = displayTitle,
                        style = OzTypography.hero.copy(
                            fontSize = when (shellLayout) {
                                OzShellLayout.DESKTOP_WIDE -> 22.sp
                                OzShellLayout.LANDSCAPE_HANDHELD -> 18.sp
                                OzShellLayout.PORTRAIT_PHONE -> 17.5.sp
                            },
                            lineHeight = if (isLandscape) 21.sp else 22.sp,
                        ),
                        color = OzColors.TextPrimary,
                        maxLines = if (isLandscape) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = subtitleText,
                        style = OzTypography.bodyMedium.copy(fontSize = if (isLandscape) 12.sp else 12.5.sp),
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OzHudButton(
                        text = "Continuar",
                        leadingVector = Icons.Rounded.PlayArrow,
                        primary = true,
                        compact = isLandscape,
                        onClick = { onContinueNow(game) },
                        modifier = (if (isLandscape || isDesktop) Modifier.width(180.dp) else Modifier.weight(1f))
                            .then(if (continueFocus != null) Modifier.focusRequester(continueFocus) else Modifier),
                    )
                    if (isLandscape) {
                        Text(
                            text = "START · Opciones",
                            style = OzTypography.meta.copy(fontSize = 10.sp),
                            color = OzColors.TextSecondary.copy(alpha = 0.8f),
                            maxLines = 1,
                        )
                    } else {
                        OzHeroOverflowButton(
                            size = 48.dp,
                            onClick = { onMoreActions(game) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OzHeroOverflowButton(
    size: Dp,
    onClick: () -> Unit,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val bgColor = if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.82f) else OzColors.SurfaceElevated.copy(alpha = 0.90f)
    Box(
        modifier = Modifier
            .size(size)
            .ozFocusHalo(ozFocusProgress(focused), corner = 10.dp, scale = 1.06f, lift = 2.dp, glow = 10.dp)
            .clip(shape)
            .background(bgColor)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Más acciones (START)",
                tint = OzColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            // With a gamepad, the same menu is on START: say so where the focus is.
            if (focused) {
                Text("START", style = OzTypography.meta.copy(fontSize = 8.sp), color = OzColors.TextSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun OzHomeCarousel(
    title: String,
    games: List<GameEntity>,
    favoriteIds: Set<String>,
    preferences: AppPreferences,
    artworkSyncVersion: Int,
    cardWidth: Dp,
    horizontalPad: Dp,
    onOpen: (String) -> Unit,
    onStart: (GameEntity) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onViewAll: () -> Unit,
    showFocusHint: Boolean = false,
    firstCardFocus: FocusRequester? = null,
) {
    val isLandscape = LocalOzShellLayout.current == OzShellLayout.LANDSCAPE_HANDHELD
    // Which card holds the gamepad focus, so the rest of the row can step back.
    var rowHasFocus by remember { mutableStateOf(false) }
    var focusedId by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OzHudSectionHeader(
            title = title,
            actionLabel = "Ver todo",
            actionFocusable = !isLandscape,
            onAction = onViewAll,
            modifier = Modifier.padding(horizontal = horizontalPad),
        )
        OzShelfBackdrop(
            horizontalPad = horizontalPad,
            bottomOffset = OZ_HOME_FOCUS_ROOM,
            shelfHeight = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            LazyRow(
                modifier = Modifier.onFocusChanged { rowHasFocus = it.hasFocus },
                // Vertical room so the focus ring, lift and glow are never clipped by the row.
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = OZ_HOME_FOCUS_ROOM),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(games.size, key = { games[it].id }) { idx ->
                    val game = games[idx]
                    HylianGameCard(
                        game = game,
                        preferences = preferences,
                        isFavorite = game.id in favoriteIds,
                        artworkSyncVersion = artworkSyncVersion,
                        onToggleFavorite = { onToggleFavorite(game.id) },
                        onFocused = { focusedId = game.id },
                        dimmed = rowHasFocus && focusedId != null && focusedId != game.id,
                        showFocusHint = showFocusHint,
                        onOpen = { onOpen(game.id) },
                        onStart = { onStart(game) },
                        modifier = Modifier
                            .width(cardWidth)
                            .then(if (idx == 0 && firstCardFocus != null) Modifier.focusRequester(firstCardFocus) else Modifier),
                    )
                }
            }
        }
    }
}

/** Space above/below a card row for the focus ring and lift. */
private val OZ_HOME_FOCUS_ROOM = 12.dp

/**
 * Card width that makes a whole home row (header + square art + footer + focus room) fit
 * [rowHeight]. The art shrinks before the title is cut.
 */
internal fun homeRowCardWidth(rowHeight: Dp, footer: Dp = 50.dp, minWidth: Dp = 84.dp, maxWidth: Dp = 220.dp): Dp {
    val header = 34.dp
    val room = 12.dp * 2
    return (rowHeight - header - room - footer).coerceIn(minWidth, maxWidth)
}
