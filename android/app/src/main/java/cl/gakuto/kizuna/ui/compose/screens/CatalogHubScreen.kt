package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.catalog.CatalogSearchItem
import cl.gakuto.kizuna.catalog.DynamicSmartList
import cl.gakuto.kizuna.catalog.VaultCatalogSearchEngine
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.CollectionKind
import cl.gakuto.kizuna.data.CollectionSummary
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.OZ_NDS_COVER_ASPECT_RATIO
import cl.gakuto.kizuna.ui.compose.components.HylianGameCard
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.components.OzFourCoverMosaic
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudSectionHeader
import cl.gakuto.kizuna.ui.compose.components.gridColumnsForDensity
import cl.gakuto.kizuna.ui.compose.surface.OzSurfaceTile
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.LibretroThumbnailHelper
import kotlinx.coroutines.launch

@Composable
fun CatalogHubScreen(
    viewModel: OzViewModel,
    onOpenGame: (String) -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenSmartList: (String) -> Unit,
) {
    val query by viewModel.catalogQuery.collectAsStateWithLifecycle()
    val platformFilter by viewModel.catalogPlatformFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.catalogSearchResults.collectAsStateWithLifecycle()
    val searching by viewModel.catalogSearching.collectAsStateWithLifecycle()
    val shardCount by viewModel.catalogShardCount.collectAsStateWithLifecycle()
    val summaries by viewModel.collectionSummaries.collectAsStateWithLifecycle()
    val smartLists by viewModel.dynamicSmartLists.collectAsStateWithLifecycle()
    val density by viewModel.gameGridDensity.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    var materializingId by remember { mutableStateOf<String?>(null) }

    val hasActiveSearch = query.trim().length >= 2 || platformFilter.isNotBlank()

    val systemsSummaries = remember(summaries) {
        summaries.filter { it.collection.collectionKind == CollectionKind.SYSTEM }
    }
    val curatedSummaries = remember(summaries) {
        summaries.filter { it.collection.collectionKind == CollectionKind.CURATED }
    }
    val personalSummaries = remember(summaries) {
        summaries.filter {
            it.collection.collectionKind == CollectionKind.AUTOMATIC ||
                it.collection.collectionKind == CollectionKind.MANUAL
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg),
    ) {
        val wide = maxWidth >= 720.dp || maxWidth > maxHeight
        val cols = gridColumnsForDensity(density, wide, maxWidth.value)

        Column(modifier = Modifier.fillMaxSize()) {
            // Modern console header (borderless, tonal, crisp hierarchy)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Catálogo y listas",
                        style = OzTypography.hero.copy(fontSize = if (wide) 22.sp else 24.sp),
                        color = OzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (shardCount > 0) "Explora consolas, colecciones y $shardCount títulos"
                        else "Preparando tu biblioteca de consolas…",
                        style = OzTypography.meta,
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasActiveSearch) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(OzColors.SurfaceElevated)
                            .clickable { viewModel.clearCatalogSearch() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = OzColors.AccentPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Limpiar",
                            style = OzTypography.meta,
                            color = OzColors.TextPrimary,
                        )
                    }
                }
            }

            // Sleek borderless search bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                OzHudSearchField(
                    value = query,
                    onValueChange = viewModel::setCatalogQuery,
                    placeholder = "Buscar juegos, consolas o colecciones…",
                    onClear = { viewModel.setCatalogQuery("") },
                )
            }

            Spacer(Modifier.height(10.dp))

            // Single-row console filter strip using OZ tonal chips (zero rest borders)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(VaultCatalogSearchEngine.PLATFORMS, key = { it.id }) { plat ->
                    val selected = platformFilter == plat.id
                    OzHudChip(
                        label = plat.label,
                        selected = selected,
                        onClick = { viewModel.setCatalogPlatformFilter(plat.id) },
                    )
                }
            }

            if (searching) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    color = OzColors.AccentPrimary,
                    trackColor = OzColors.SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            if (hasActiveSearch) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val activeLabel = VaultCatalogSearchEngine.PLATFORMS
                        .firstOrNull { it.id == platformFilter }?.label ?: "Todas"
                    Text(
                        text = if (searching && searchResults.isEmpty()) "Buscando en $activeLabel…"
                        else "${searchResults.size} resultados · $activeLabel",
                        style = OzTypography.meta,
                        color = OzColors.TextSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.clearCatalogSearch() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = OzColors.AccentPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Listas y consolas",
                            style = OzTypography.meta,
                            color = OzColors.AccentPrimary,
                        )
                    }
                }

                if (searchResults.isEmpty() && !searching) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                text = if (shardCount == 0) "Preparando catálogo…"
                                else "Sin coincidencias para \"$query\"",
                                style = OzTypography.section,
                                color = OzColors.TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Prueba con otro título o cambia la consola arriba.",
                                style = OzTypography.body,
                                color = OzColors.TextSecondary,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(searchResults, key = { it.id }) { item ->
                            CatalogSearchTile(
                                item = item,
                                busy = materializingId == item.id,
                                onOpenDetail = {
                                    if (materializingId == null) {
                                        scope.launch {
                                            materializingId = item.id
                                            runCatching { viewModel.materializeCatalogItem(item) }
                                                .onSuccess { entity -> onOpenGame(entity.id) }
                                            materializingId = null
                                        }
                                    }
                                },
                                onQuickPlay = {
                                    if (materializingId == null) {
                                        scope.launch {
                                            materializingId = item.id
                                            runCatching { viewModel.materializeCatalogItem(item) }
                                                .onSuccess { entity -> onPlayGame(entity) }
                                            materializingId = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            } else {
                // Clean discovery shelves: Consolas + Listas dinámicas + Curadas + Tu bóveda
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    if (systemsSummaries.isNotEmpty() || VaultCatalogSearchEngine.PLATFORMS.size > 1) {
                        item {
                            OzHudSectionHeader(title = "CONSOLAS")
                            Spacer(Modifier.height(10.dp))
                            if (systemsSummaries.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(systemsSummaries, key = { it.collection.id }) { summary ->
                                        CatalogCollectionTile(
                                            summary = summary,
                                            preferences = viewModel.preferences,
                                            onClick = {
                                                val sysId = summary.collection.id.removePrefix("system-")
                                                val searchKey = when (sysId) {
                                                    "arcade-fbneo" -> "arcade"
                                                    "dreamcast" -> "dc"
                                                    "gamecube" -> "gc"
                                                    else -> sysId
                                                }
                                                if (VaultCatalogSearchEngine.PLATFORMS.any { it.id == searchKey && it.offlineSharded }) {
                                                    viewModel.setCatalogPlatformFilter(searchKey)
                                                } else {
                                                    onOpenCollection(summary.collection.id)
                                                }
                                            },
                                        )
                                    }
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(
                                        VaultCatalogSearchEngine.PLATFORMS.filter { it.id.isNotBlank() && it.offlineSharded },
                                        key = { it.id },
                                    ) { plat ->
                                        val visual = ConsolePalette.forSystem(plat.id, isLightTheme = OzColors.isLightTheme)
                                        Box(
                                            modifier = Modifier
                                                .width(156.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            visual.accent.copy(alpha = if (OzColors.isLightTheme) 0.16f else 0.22f),
                                                            OzColors.SurfaceElevated,
                                                        ),
                                                    ),
                                                )
                                                .clickable { viewModel.setCatalogPlatformFilter(plat.id) }
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(visual.shortLabel, style = OzTypography.section, color = visual.accent)
                                                Text(
                                                    visual.fullName,
                                                    style = OzTypography.meta,
                                                    color = OzColors.TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (smartLists.isNotEmpty()) {
                        item {
                            OzHudSectionHeader(title = "LISTAS DINÁMICAS")
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(smartLists, key = { it.id }) { smart ->
                                    DynamicSmartListCard(
                                        smartList = smart,
                                        preferences = viewModel.preferences,
                                        onClick = { onOpenSmartList(smart.id) },
                                    )
                                }
                            }
                        }
                    }

                    if (curatedSummaries.isNotEmpty()) {
                        item {
                            OzHudSectionHeader(title = "CURADAS POR OZ")
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(curatedSummaries, key = { it.collection.id }) { summary ->
                                    CatalogCollectionTile(
                                        summary = summary,
                                        preferences = viewModel.preferences,
                                        onClick = { onOpenCollection(summary.collection.id) },
                                    )
                                }
                            }
                        }
                    }

                    if (personalSummaries.isNotEmpty()) {
                        item {
                            OzHudSectionHeader(title = "TU BÓVEDA Y LISTAS")
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(personalSummaries, key = { it.collection.id }) { summary ->
                                    CatalogCollectionTile(
                                        summary = summary,
                                        preferences = viewModel.preferences,
                                        onClick = { onOpenCollection(summary.collection.id) },
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun CatalogSearchTile(
    item: CatalogSearchItem,
    busy: Boolean,
    onOpenDetail: () -> Unit,
    onQuickPlay: () -> Unit,
) {
    val isLight = OzColors.isLightTheme
    val visual = remember(item.platform, isLight) { ConsolePalette.forSystem(item.platform, isLightTheme = isLight) }
    val candidates = remember(item.id, item.title, item.thumbnailRepo, item.platform) {
        LibretroThumbnailHelper.candidateUrls(
            repo = item.thumbnailRepo.ifBlank { null },
            systemId = item.platform,
            title = item.title,
            folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps"),
            maxUrls = 10,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(OZ_NDS_COVER_ASPECT_RATIO)
            .clip(RoundedCornerShape(12.dp))
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onOpenDetail),
    ) {
        OzCoverImage(
            candidates = candidates,
            title = item.title,
            systemId = item.platform,
            contentScale = ContentScale.Crop,
            showTitleOnFallback = true,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.50f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(OzColors.Bg.copy(alpha = 0.72f))
                .clickable(onClick = onQuickPlay),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = OzColors.AccentPrimary,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(13.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Jugar",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
            Text(
                item.title,
                style = OzTypography.meta.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(visual.shortLabel, item.edition.takeIf { it.isNotBlank() && it.length <= 16 })
                    .joinToString(" · "),
                style = OzTypography.meta.copy(fontSize = 8.5.sp),
                color = visual.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DynamicSmartListCard(
    smartList: DynamicSmartList,
    preferences: AppPreferences,
    onClick: () -> Unit,
) {
    val accent = remember(smartList.accentHex) {
        ConsolePalette.parseHexColor(smartList.accentHex, OzColors.AccentPrimary)
    }
    Row(
        modifier = Modifier
            .width(264.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
                .background(OzColors.Surface),
        ) {
            OzFourCoverMosaic(
                games = smartList.games,
                preferences = preferences,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = if (OzColors.isLightTheme) 0.14f else 0.20f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        smartList.badge,
                        style = OzTypography.meta.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                    )
                }
                Text(
                    smartList.title,
                    style = OzTypography.tileTitle,
                    color = OzColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    smartList.subtitle,
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${smartList.games.size} juegos ›",
                style = OzTypography.meta.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = accent,
            )
        }
    }
}

@Composable
private fun CatalogCollectionTile(
    summary: CollectionSummary,
    preferences: AppPreferences,
    onClick: () -> Unit,
) {
    val accent = remember(summary.collection.accent) {
        ConsolePalette.parseHexColor(summary.collection.accent, OzColors.AccentPrimary)
    }
    Row(
        modifier = Modifier
            .width(236.dp)
            .height(140.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight()
                .background(OzColors.Surface),
        ) {
            OzFourCoverMosaic(
                games = summary.covers,
                preferences = preferences,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                summary.collection.name,
                style = OzTypography.cardTitle,
                color = OzColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text("${summary.gameCount} títulos", style = OzTypography.meta, color = accent)
            if (summary.localCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "${summary.localCount} en bóveda",
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.Positive,
                )
            }
        }
    }
}

@Composable
fun SmartListDetailScreen(
    viewModel: OzViewModel,
    listId: String,
    onBack: () -> Unit,
    onGame: (String) -> Unit,
    onStartGame: (GameEntity) -> Unit,
) {
    val smartLists by viewModel.dynamicSmartLists.collectAsStateWithLifecycle()
    val density by viewModel.gameGridDensity.collectAsStateWithLifecycle()
    val smart = remember(smartLists, listId) { smartLists.firstOrNull { it.id == listId } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg),
    ) {
        val wide = maxWidth >= 720.dp || maxWidth > maxHeight
        val cols = gridColumnsForDensity(density, wide, maxWidth.value)

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(OzColors.SurfaceElevated)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = OzColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        smart?.title ?: "Lista dinámica",
                        style = OzTypography.hero.copy(fontSize = 20.sp),
                        color = OzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        smart?.subtitle ?: "Selección adaptativa",
                        style = OzTypography.meta,
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (smart == null || smart.games.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Cargando recomendaciones…", style = OzTypography.body, color = OzColors.TextSecondary)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(smart.games, key = { it.id }) { game ->
                        HylianGameCard(
                            game = game,
                            preferences = viewModel.preferences,
                            onOpen = { onGame(game.id) },
                            onStart = { onStartGame(game) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
