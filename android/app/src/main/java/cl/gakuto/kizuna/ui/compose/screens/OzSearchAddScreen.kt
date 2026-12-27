package cl.gakuto.kizuna.ui.compose.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.catalog.GameMood
import cl.gakuto.kizuna.catalog.VaultCatalogSearchEngine
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.HylianGameCard
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudCard
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudSectionHeader
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver
import kotlinx.coroutines.launch

/**
 * Core View 3 ("Buscar y Añadir"):
 * - Zero idle borders, 100% vector icons
 * - `LANDSCAPE_HANDHELD`: compact 44dp top action bar (search + Import ROM + filter) so platform chips & results are visible immediately without scrolling.
 */
@Composable
fun OzSearchAddScreen(
    viewModel: OzViewModel,
    focusCommand: Int,
    onOpenGame: (String) -> Unit,
    onStartGameMenu: (cl.gakuto.kizuna.data.GameEntity) -> Unit,
    onOpenFullCatalog: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shellLayout = LocalOzShellLayout.current
    val isLandscape = shellLayout == OzShellLayout.LANDSCAPE_HANDHELD

    val query by viewModel.catalogQuery.collectAsStateWithLifecycle()
    val platformFilter by viewModel.catalogPlatformFilter.collectAsStateWithLifecycle()
    val results by viewModel.catalogSearchResults.collectAsStateWithLifecycle()
    val searching by viewModel.catalogSearching.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val localGames by viewModel.local.collectAsStateWithLifecycle()
    val moodPicks by viewModel.moodPicks.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    var materializingId by remember { mutableStateOf<String?>(null) }
    var showPlatformRow by remember { mutableStateOf(true) }
    var moodRollOffset by remember { mutableStateOf(0) }
    val favoriteIds = remember(favorites) { favorites.mapTo(hashSetOf()) { it.id } }

    // Do not auto-open IME on gamepad navigation into Search; user opens keyboard explicitly via A or touch.
    LaunchedEffect(Unit) {
        if (moodPicks.isEmpty()) viewModel.rollMoodPicks(GameMood.QUICK, 0)
    }
    LaunchedEffect(focusCommand) {
        if (focusCommand > 0) {
            kotlinx.coroutines.delay(60)
            runCatching { focusRequester.requestFocus() }
        }
    }

    val romFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.preferences.globalRomTreeUri = uri
            viewModel.prepareCompleteCatalog()
        }
    }

    val needle = query.trim().lowercase()
    val localMatches = remember(localGames, needle, platformFilter) {
        if (needle.length < 2) emptyList()
        else localGames.filter {
            (platformFilter.isBlank() || it.systemId.equals(platformFilter, ignoreCase = true)) &&
                (it.title.lowercase().contains(needle) || it.platform.lowercase().contains(needle))
        }.take(6)
    }

    val quickQueries = remember {
        listOf("Chrono Cross", "Final Fantasy VII", "Metal Slug 3", "Zelda", "Symphony of the Night")
    }
    val aiCarousel = remember(moodPicks, localGames) {
        if (moodPicks.isNotEmpty()) moodPicks.take(6) else localGames.take(6)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg)
            .imePadding(),
    ) {
        val wide = maxWidth >= 780.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (wide) 18.dp else 14.dp,
                vertical = if (isLandscape) 10.dp else 14.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 14.dp),
        ) {
            if (isLandscape) {
                // Landscape top action bar: 3 controls cleared past the floating status pill.
                // "Actualizar catálogo" lives in Ajustes › MiNERVA.
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(start = 118.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzHudSearchField(
                            value = query,
                            onValueChange = viewModel::setCatalogQuery,
                            placeholder = "Buscar juegos, plataformas o géneros…",
                            height = 38.dp,
                            focusRequester = focusRequester,
                            onClear = viewModel::clearCatalogSearch,
                            modifier = Modifier.weight(1f),
                        )
                        OzHudButton(
                            text = "Catálogo y listas",
                            leadingVector = Icons.Rounded.AutoStories,
                            primary = false,
                            compact = true,
                            onClick = onOpenFullCatalog,
                        )
                        OzHudButton(
                            text = "Importar ROM",
                            leadingVector = Icons.Rounded.FolderOpen,
                            primary = true,
                            compact = true,
                            onClick = { romFolderPicker.launch(viewModel.preferences.globalRomTreeUri) },
                        )
                    }
                }
            } else {
                item {
                    OzHudSectionHeader(
                        title = "BUSCAR Y EXPLORAR",
                        actionLabel = "Catálogo y listas",
                        onAction = onOpenFullCatalog,
                    )
                }

                item {
                    OzHudSearchField(
                        value = query,
                        onValueChange = viewModel::setCatalogQuery,
                        placeholder = "Buscar juegos, plataformas o géneros…",
                        focusRequester = focusRequester,
                        onClear = viewModel::clearCatalogSearch,
                        trailingAction = {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (showPlatformRow) OzColors.AccentPrimary.copy(alpha = 0.20f) else OzColors.SurfaceElevated)
                                    .clickable { showPlatformRow = !showPlatformRow },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = "Filtros",
                                    tint = OzColors.AccentPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("SUGERENCIAS", style = OzTypography.meta, color = OzColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickQueries) { q ->
                                OzHudChip(
                                    label = q,
                                    selected = query.equals(q, ignoreCase = true),
                                    onClick = { viewModel.setCatalogQuery(q) },
                                )
                            }
                        }
                        AddGameSpotlightCard(
                            onImportRom = { romFolderPicker.launch(viewModel.preferences.globalRomTreeUri) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (showPlatformRow) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isLandscape) {
                            Text("PLATAFORMA RÁPIDA", style = OzTypography.meta, color = OzColors.TextSecondary)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(VaultCatalogSearchEngine.PLATFORMS.take(12), key = { it.id }) { p ->
                                OzHudChip(
                                    label = p.label,
                                    selected = platformFilter == p.id,
                                    compact = true,
                                    onClick = {
                                        viewModel.setCatalogPlatformFilter(if (platformFilter == p.id) "" else p.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Local matches (instant)
            if (localMatches.isNotEmpty()) {
                item {
                    OzHudSectionHeader(title = "En tu biblioteca (${localMatches.size})")
                }
                items(localMatches, key = { "loc-${it.id}" }) { game ->
                    val isLight = OzColors.isLightTheme
    val meta = remember(game.systemId, isLight) { ConsolePalette.forSystem(game.systemId, isLightTheme = isLight) }
                    val candidates = remember(game.id) { ArtworkResolver.tileCandidates(context, viewModel.preferences, game) }
                    SearchHorizontalRow(
                        title = game.title,
                        platformLabel = meta.shortLabel,
                        subtitle = "En tu bóveda · ${game.genre}",
                        candidates = candidates,
                        systemId = game.systemId,
                        isFavorite = game.id in favoriteIds,
                        actionIcon = Icons.Rounded.PlayArrow,
                        onRowClick = { onOpenGame(game.id) },
                        onActionClick = { onOpenGame(game.id) },
                        onToggleFav = { viewModel.toggleFavorite(game.id) },
                    )
                }
            }

            // MiNERVA + Catalog results
            if (searching) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OzColors.AccentPrimary)
                        Text("Buscando en Catálogo, MiNERVA y Myrient…", style = OzTypography.meta, color = OzColors.AccentPrimary)
                    }
                }
            }

            if (results.isNotEmpty()) {
                item {
                    OzHudSectionHeader(
                        title = "Resultados de catálogo (${results.size})",
                        actionLabel = "Ver todo",
                        onAction = onOpenFullCatalog,
                    )
                }
                items(results.take(12), key = { it.id }) { item ->
                    val isLight = OzColors.isLightTheme
    val meta = remember(item.platform, isLight) { ConsolePalette.forSystem(item.platform, isLightTheme = isLight) }
                    val coverCandidates = remember(item.id, item.platform, item.title) {
                        cl.gakuto.kizuna.util.LibretroThumbnailHelper.candidateUrls(
                            repo = null,
                            systemId = item.platform,
                            title = item.title,
                            folders = listOf("Named_Boxarts", "Named_Titles"),
                            maxUrls = 8,
                        )
                    }
                    SearchHorizontalRow(
                        title = item.title,
                        platformLabel = meta.shortLabel,
                        subtitle = listOfNotNull(
                            item.provider,
                            item.edition.takeIf { it.isNotBlank() && !it.equals(item.provider, ignoreCase = true) },
                            formatCatalogSize(item.size).takeIf { item.size > 0L },
                        ).joinToString(" · "),
                        candidates = coverCandidates,
                        systemId = item.platform,
                        isFavorite = false,
                        actionIcon = Icons.Rounded.Add,
                        onRowClick = {
                            if (materializingId == null) {
                                scope.launch {
                                    materializingId = item.id
                                    runCatching { viewModel.materializeCatalogItem(item) }
                                        .onSuccess { onOpenGame(it.id) }
                                    materializingId = null
                                }
                            }
                        },
                        onActionClick = {
                            if (materializingId == null) {
                                scope.launch {
                                    materializingId = item.id
                                    runCatching { viewModel.materializeCatalogItem(item) }
                                        .onSuccess { onOpenGame(it.id) }
                                    materializingId = null
                                }
                            }
                        },
                    )
                }
            }

            // OZ AI RECOMMENDS
            if (aiCarousel.isNotEmpty()) {
                item {
                    OzHudCard(cut = 12.dp, elevated = true) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isLandscape) 12.dp else 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("RECOMENDADOS PARA TI", style = OzTypography.section.copy(fontSize = 13.5.sp), color = OzColors.AccentPrimary)
                                    OzHudTag(text = "CURADO", accent = OzColors.AccentSecondary)
                                }
                                var changeFocused by remember { mutableStateOf(false) }
                                val changeShape = remember { RoundedCornerShape(7.dp) }
                                Row(
                                    modifier = Modifier
                                        .ozFocusHalo(ozFocusProgress(changeFocused), corner = 7.dp, scale = 1.05f, lift = 1.dp, glow = 8.dp)
                                        .clip(changeShape)
                                        .then(if (changeFocused) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), changeShape) else Modifier)
                                        .onFocusChanged { changeFocused = it.isFocused }
                                        .clickable {
                                            moodRollOffset += 1
                                            val mood = GameMood.entries[moodRollOffset % GameMood.entries.size]
                                            viewModel.rollMoodPicks(mood, moodRollOffset)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Actualizar",
                                        tint = OzColors.AccentPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text("CAMBIAR", style = OzTypography.hudTag, color = OzColors.AccentPrimary)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(aiCarousel, key = { "ai-${it.id}" }) { game ->
                                    HylianGameCard(
                                        game = game,
                                        preferences = viewModel.preferences,
                                        isFavorite = game.id in favoriteIds,
                                        onToggleFavorite = { viewModel.toggleFavorite(game.id) },
                                        onOpen = { onOpenGame(game.id) },
                                        onStart = { onStartGameMenu(game) },
                                        modifier = Modifier.width(if (isLandscape) 114.dp else 124.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun AddGameSpotlightCard(
    onImportRom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(12.dp) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        OzColors.AccentSecondary.copy(alpha = 0.16f),
                        OzColors.SurfaceElevated,
                    ),
                ),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("AÑADIR JUEGO", style = OzTypography.section.copy(fontSize = 14.sp), color = OzColors.AccentPrimary)
        }
        Text(
            "Importa tus ROMs locales o carpeta de juegos; Oz organiza carátulas y núcleos automáticamente.",
            style = OzTypography.body.copy(fontSize = 12.5.sp),
            color = OzColors.TextSecondary,
        )
        OzHudButton(
            text = "Importar ROM",
            leadingVector = Icons.Rounded.FolderOpen,
            primary = true,
            onClick = onImportRom,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SearchHorizontalRow(
    title: String,
    platformLabel: String,
    subtitle: String,
    candidates: List<String>,
    systemId: String,
    isFavorite: Boolean,
    actionIcon: ImageVector,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit,
    onToggleFav: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    OzHudCard(
        cut = 10.dp,
        focused = focused,
        modifier = Modifier
            .ozFocusHalo(ozFocusProgress(focused), corner = 10.dp, scale = 1.015f, lift = 1.dp, glow = 8.dp)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.ButtonStart) {
                    onActionClick()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged { focused = it.isFocused },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClick = onRowClick)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OzCoverImage(
                candidates = candidates,
                title = title,
                systemId = systemId,
                adaptiveBlur = true,
                showTitleOnFallback = false,
                modifier = Modifier
                    .size(46.dp, 56.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title.uppercase(),
                    style = OzTypography.cardTitle,
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OzHudTag(text = platformLabel, accent = OzColors.AccentPrimary)
                    Text(
                        text = subtitle,
                        style = OzTypography.body.copy(fontSize = 12.sp),
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onToggleFav != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .focusProperties { canFocus = false }
                        .clickable(onClick = onToggleFav),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) OzColors.AccentSecondary else OzColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(OzColors.AccentPrimary.copy(alpha = 0.16f))
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onActionClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = "Abrir",
                    tint = OzColors.AccentPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun formatCatalogSize(bytes: Long): String {
    if (bytes <= 0L) return "Catálogo"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format("%.1f MB", mb) else "${bytes / 1024L} KB"
}
