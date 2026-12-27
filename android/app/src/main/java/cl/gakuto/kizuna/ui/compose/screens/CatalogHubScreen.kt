package cl.gakuto.kizuna.ui.compose.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import cl.gakuto.kizuna.ui.compose.components.HylianGameCard
import cl.gakuto.kizuna.ui.compose.components.OZ_NDS_COVER_ASPECT_RATIO
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzFourCoverMosaic
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudSectionHeader
import cl.gakuto.kizuna.ui.compose.components.OzHudSegmentedBar
import cl.gakuto.kizuna.ui.compose.components.gridColumnsForDensity
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.LibretroThumbnailHelper
import kotlinx.coroutines.launch

enum class CatalogHubTab(val label: String) {
    DISCOVER("Descubrir"),
    CONSOLES("Consolas"),
    MY_LISTS("Mis listas"),
}

private data class CatalogConsoleEntry(
    val id: String,
    val searchKey: String,
    val manufacturer: String,
    val summary: CollectionSummary?,
    val offlineSharded: Boolean,
)

private val MANUFACTURER_ORDER = listOf("Nintendo", "Sony", "Sega", "Arcade", "Otras")

private fun canonicalConsoleKey(rawId: String): String = when (rawId.trim().lowercase()) {
    "arcade-fbneo", "fbneo" -> "arcade"
    "dreamcast" -> "dc"
    "gamecube" -> "gc"
    "psx" -> "ps1"
    "megadrive" -> "genesis"
    else -> rawId.trim().lowercase()
}

private fun manufacturerForConsole(rawId: String): String = when (canonicalConsoleKey(rawId)) {
    "snes", "nes", "gba", "n64", "nds", "gc", "wii", "gb", "gbc", "3ds", "n3ds", "virtualboy" -> "Nintendo"
    "ps1", "psp", "ps2", "psvita", "vita" -> "Sony"
    "genesis", "dc", "saturn", "segacd", "sms", "gg", "32x" -> "Sega"
    "arcade", "mame", "neogeo", "cps1", "cps2", "cps3" -> "Arcade"
    else -> "Otras"
}

@Composable
fun CatalogHubScreen(
    viewModel: OzViewModel,
    onOpenGame: (String) -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenSmartList: (String) -> Unit,
    onBack: (() -> Unit)? = null,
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
    var activeTabOrdinal by rememberSaveable { mutableStateOf(CatalogHubTab.DISCOVER.ordinal) }
    val activeTab = CatalogHubTab.entries[activeTabOrdinal.coerceIn(0, CatalogHubTab.entries.lastIndex)]
    val tabLabels = remember { CatalogHubTab.entries.map { it.label } }
    val firstContentFocus = remember { FocusRequester() }

    val hasActiveSearch = query.trim().length >= 2 || platformFilter.isNotBlank()

    BackHandler(enabled = hasActiveSearch) {
        viewModel.clearCatalogSearch()
    }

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

    val myListsSummaries = remember(personalSummaries, curatedSummaries) {
        (personalSummaries + curatedSummaries).distinctBy { it.collection.id }
    }

    val groupedConsoles = remember(systemsSummaries) {
        val shardedIds = VaultCatalogSearchEngine.PLATFORMS
            .filter { it.id.isNotBlank() && it.offlineSharded }
            .map { it.id }
            .toSet()

        val entriesByKey = linkedMapOf<String, CatalogConsoleEntry>()
        systemsSummaries.forEach { summary ->
            val rawId = summary.collection.id.removePrefix("system-")
            val key = canonicalConsoleKey(rawId)
            entriesByKey[key] = CatalogConsoleEntry(
                id = summary.collection.id,
                searchKey = key,
                manufacturer = manufacturerForConsole(key),
                summary = summary,
                offlineSharded = key in shardedIds,
            )
        }
        VaultCatalogSearchEngine.PLATFORMS
            .filter { it.id.isNotBlank() && it.offlineSharded }
            .forEach { plat ->
                val key = canonicalConsoleKey(plat.id)
                if (key !in entriesByKey) {
                    entriesByKey[key] = CatalogConsoleEntry(
                        id = "platform-$key",
                        searchKey = key,
                        manufacturer = manufacturerForConsole(key),
                        summary = null,
                        offlineSharded = true,
                    )
                }
            }

        val grouped = entriesByKey.values.groupBy { it.manufacturer }
        MANUFACTURER_ORDER.mapNotNull { mfr ->
            grouped[mfr]?.takeIf { it.isNotEmpty() }?.let { mfr to it }
        }
    }

    val switchTab: (Int) -> Unit = { newIndex ->
        val clamped = (newIndex % CatalogHubTab.entries.size + CatalogHubTab.entries.size) % CatalogHubTab.entries.size
        activeTabOrdinal = clamped
        if (hasActiveSearch) {
            viewModel.clearCatalogSearch()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonL2 -> {
                        switchTab(activeTabOrdinal - 1)
                        true
                    }
                    Key.ButtonR2 -> {
                        switchTab(activeTabOrdinal + 1)
                        true
                    }
                    Key.ButtonB, Key.Escape -> {
                        if (hasActiveSearch) {
                            viewModel.clearCatalogSearch()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        val wide = maxWidth >= 600.dp || maxWidth > maxHeight
        val cols = gridColumnsForDensity(density, wide, maxWidth.value)
        val consoleCols = if (wide) 4 else 2
        val listCols = if (wide) 3 else 1
        val showBackButton = hasActiveSearch || onBack != null
        val onBackAction: () -> Unit = {
            if (hasActiveSearch) viewModel.clearCatalogSearch() else onBack?.invoke()
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact single-row header on landscape/wide; tidy stacked header on narrow portrait
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showBackButton) {
                        CatalogBackCircleButton(onClick = onBackAction)
                    }
                    OzHudSegmentedBar(
                        items = tabLabels,
                        selectedIndex = activeTabOrdinal,
                        onSelect = switchTab,
                        scrollable = true,
                        compact = true,
                    )
                    Text(
                        text = "L2 · R2",
                        style = OzTypography.meta.copy(fontSize = 10.sp),
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                    )
                    OzHudSearchField(
                        value = query,
                        onValueChange = viewModel::setCatalogQuery,
                        placeholder = if (shardCount > 0) "Buscar en $shardCount títulos…" else "Buscar juegos o consolas…",
                        onClear = { viewModel.clearCatalogSearch() },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showBackButton) {
                            CatalogBackCircleButton(onClick = onBackAction)
                        }
                        OzHudSegmentedBar(
                            items = tabLabels,
                            selectedIndex = activeTabOrdinal,
                            onSelect = switchTab,
                            scrollable = false,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OzHudSearchField(
                        value = query,
                        onValueChange = viewModel::setCatalogQuery,
                        placeholder = if (shardCount > 0) "Buscar en $shardCount títulos…" else "Buscar juegos o consolas…",
                        onClear = { viewModel.clearCatalogSearch() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (searching) {
                LinearProgressIndicator(
                    color = OzColors.AccentPrimary,
                    trackColor = OzColors.SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }

            if (hasActiveSearch) {
                CatalogSearchResultsView(
                    query = query,
                    platformFilter = platformFilter,
                    searchResults = searchResults,
                    searching = searching,
                    shardCount = shardCount,
                    cols = cols,
                    materializingId = materializingId,
                    onClear = { viewModel.clearCatalogSearch() },
                    onOpenDetail = { item ->
                        if (materializingId == null) {
                            scope.launch {
                                materializingId = item.id
                                runCatching { viewModel.materializeCatalogItem(item) }
                                    .onSuccess { entity -> onOpenGame(entity.id) }
                                materializingId = null
                            }
                        }
                    },
                    onQuickPlay = { item ->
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
            } else {
                when (activeTab) {
                    CatalogHubTab.DISCOVER -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            if (smartLists.isNotEmpty()) {
                                item(key = "sec-smart-lists") {
                                    OzHudSectionHeader(title = "LISTAS DINÁMICAS")
                                    Spacer(Modifier.height(10.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp),
                                    ) {
                                        itemsIndexed(smartLists, key = { _, it -> it.id }) { idx, smart ->
                                            DynamicSmartListCard(
                                                smartList = smart,
                                                preferences = viewModel.preferences,
                                                onClick = { onOpenSmartList(smart.id) },
                                                modifier = if (idx == 0) Modifier.focusRequester(firstContentFocus) else Modifier,
                                            )
                                        }
                                    }
                                }
                            }

                            if (curatedSummaries.isNotEmpty()) {
                                item(key = "sec-curated") {
                                    OzHudSectionHeader(title = "CURADAS POR OZ")
                                    Spacer(Modifier.height(10.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp),
                                    ) {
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
                                item(key = "sec-personal-quick") {
                                    OzHudSectionHeader(
                                        title = "TU BÓVEDA Y LISTAS",
                                        actionLabel = "Ver todas ›",
                                        onAction = { switchTab(CatalogHubTab.MY_LISTS.ordinal) },
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp),
                                    ) {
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

                            if (smartLists.isEmpty() && curatedSummaries.isEmpty() && personalSummaries.isEmpty()) {
                                item(key = "discover-empty") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "Aún no hay colecciones listas",
                                                style = OzTypography.section,
                                                color = OzColors.TextPrimary,
                                            )
                                            Text(
                                                text = "Explora la pestaña Consolas o usa el buscador superior.",
                                                style = OzTypography.body,
                                                color = OzColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }

                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }

                    CatalogHubTab.CONSOLES -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            groupedConsoles.forEachIndexed { groupIdx, (manufacturer, entries) ->
                                item(key = "mfr-$manufacturer") {
                                    OzHudSectionHeader(title = "${manufacturer.uppercase()} · ${entries.size}")
                                    Spacer(Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        entries.chunked(consoleCols).forEachIndexed { rowIdx, rowEntries ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                rowEntries.forEachIndexed { colIdx, entry ->
                                                    val isFirst = groupIdx == 0 && rowIdx == 0 && colIdx == 0
                                                    ConsoleManufacturerTile(
                                                        entry = entry,
                                                        onClick = {
                                                            if (entry.offlineSharded) {
                                                                viewModel.setCatalogPlatformFilter(entry.searchKey)
                                                            } else if (entry.summary != null) {
                                                                onOpenCollection(entry.summary.collection.id)
                                                            } else {
                                                                viewModel.setCatalogPlatformFilter(entry.searchKey)
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .then(if (isFirst) Modifier.focusRequester(firstContentFocus) else Modifier),
                                                    )
                                                }
                                                repeat(consoleCols - rowEntries.size) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }

                    CatalogHubTab.MY_LISTS -> {
                        if (myListsSummaries.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Sin listas todavía",
                                        style = OzTypography.section,
                                        color = OzColors.TextPrimary,
                                    )
                                    Text(
                                        text = "Tus colecciones personales, automáticas y curadas aparecerán aquí.",
                                        style = OzTypography.body,
                                        color = OzColors.TextSecondary,
                                    )
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(listCols),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(myListsSummaries, key = { it.collection.id }) { summary ->
                                    CatalogCollectionTile(
                                        summary = summary,
                                        preferences = viewModel.preferences,
                                        onClick = { onOpenCollection(summary.collection.id) },
                                        fillWidth = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSearchResultsView(
    query: String,
    platformFilter: String,
    searchResults: List<CatalogSearchItem>,
    searching: Boolean,
    shardCount: Int,
    cols: Int,
    materializingId: String?,
    onClear: () -> Unit,
    onOpenDetail: (CatalogSearchItem) -> Unit,
    onQuickPlay: (CatalogSearchItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activeLabel = VaultCatalogSearchEngine.PLATFORMS
                .firstOrNull { canonicalConsoleKey(it.id) == canonicalConsoleKey(platformFilter) }?.label
                ?: if (platformFilter.isBlank()) "Todas" else platformFilter.uppercase()
            Text(
                text = if (searching && searchResults.isEmpty()) "Buscando en $activeLabel…"
                else "${searchResults.size} resultados · $activeLabel",
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
            )
            CatalogTextPillButton(
                label = "Limpiar filtro",
                onClick = onClear,
                leadingClose = true,
            )
        }

        if (searchResults.isEmpty() && !searching) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = if (shardCount == 0) "Preparando catálogo…"
                        else if (query.isNotBlank()) "Sin coincidencias para \"$query\""
                        else "Sin títulos disponibles para esta consola",
                        style = OzTypography.section,
                        color = OzColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Prueba con otro título o vuelve a Consolas.",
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
                        onOpenDetail = { onOpenDetail(item) },
                        onQuickPlay = { onQuickPlay(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogBackCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "catalog-back-focus")
    Box(
        modifier = modifier
            .size(48.dp)
            .ozFocusHalo(progress = progress, corner = 24.dp, accent = OzColors.AccentPrimary, scale = 1.04f, lift = 0.dp)
            .clip(CircleShape)
            .background(OzColors.SurfaceElevated)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
            tint = OzColors.TextPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CatalogTextPillButton(
    label: String,
    onClick: () -> Unit,
    leadingClose: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "catalog-pill-focus")
    Row(
        modifier = Modifier
            .ozFocusHalo(progress = progress, corner = 999.dp, accent = OzColors.AccentPrimary, scale = 1.03f, lift = 0.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(OzColors.SurfaceElevated)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = OzColors.AccentPrimary,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = label,
            style = OzTypography.meta,
            color = OzColors.TextPrimary,
        )
    }
}

@Composable
private fun ConsoleManufacturerTile(
    entry: CatalogConsoleEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = OzColors.isLightTheme
    val visual = remember(entry.searchKey, isLight) {
        ConsolePalette.forSystem(entry.searchKey, isLightTheme = isLight)
    }
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "console-tile-focus")

    Box(
        modifier = modifier
            .height(82.dp)
            .ozFocusHalo(
                progress = progress,
                corner = 14.dp,
                accent = visual.accent,
                scale = 1.03f,
                lift = 1.dp,
            )
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        visual.accent.copy(alpha = if (isLight) 0.14f else 0.20f),
                        OzColors.SurfaceElevated,
                    ),
                ),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(visual.badgeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = visual.shortLabel,
                        style = OzTypography.meta.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = visual.accent,
                        maxLines = 1,
                    )
                }
                val localCount = entry.summary?.localCount ?: 0
                if (localCount > 0) {
                    Text(
                        text = "$localCount en bóveda",
                        style = OzTypography.meta.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                        color = OzColors.Positive,
                        maxLines = 1,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = visual.fullName,
                    style = OzTypography.cardTitle.copy(fontSize = 12.5.sp),
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val countText = when {
                    entry.summary != null && entry.summary.gameCount > 0 -> "${entry.summary.gameCount} títulos"
                    entry.offlineSharded -> "Catálogo local"
                    else -> "Explorar"
                }
                Text(
                    text = countText,
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 1,
                )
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
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "catalog-search-tile")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(OZ_NDS_COVER_ASPECT_RATIO)
            .ozFocusHalo(progress = progress, corner = 12.dp, accent = visual.accent, scale = 1.03f, lift = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OzColors.SurfaceElevated)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.ButtonStart) {
                    onQuickPlay()
                    true
                } else {
                    false
                }
            }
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

        // Touch shortcut only — D-pad keeps 1 single stop per tile (START triggers quick action/menu).
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(OzColors.Bg.copy(alpha = 0.72f))
                .focusProperties { canFocus = false }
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
    modifier: Modifier = Modifier,
) {
    val accent = remember(smartList.accentHex) {
        ConsolePalette.parseHexColor(smartList.accentHex, OzColors.AccentPrimary)
    }
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "smart-list-card")

    Row(
        modifier = modifier
            .width(264.dp)
            .height(148.dp)
            .ozFocusHalo(progress = progress, corner = 16.dp, accent = accent, scale = 1.03f, lift = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OzColors.SurfaceElevated)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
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
    fillWidth: Boolean = false,
) {
    val accent = remember(summary.collection.accent) {
        ConsolePalette.parseHexColor(summary.collection.accent, OzColors.AccentPrimary)
    }
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, label = "collection-tile")

    Row(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(236.dp))
            .height(140.dp)
            .ozFocusHalo(progress = progress, corner = 16.dp, accent = accent, scale = 1.03f, lift = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OzColors.SurfaceElevated)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CatalogBackCircleButton(onClick = onBack)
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
