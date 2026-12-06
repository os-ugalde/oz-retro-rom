package cl.gakuto.kizuna.ui.compose.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.catalog.GameSynopsis
import cl.gakuto.kizuna.data.AppLanguage
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.SessionActivity
import cl.gakuto.kizuna.launch.SteamGridDbClient
import cl.gakuto.kizuna.patcher.PatchSearchClient
import cl.gakuto.kizuna.patcher.SpanishPatchCandidate
import cl.gakuto.kizuna.sagas.SagaSummaryRef
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzFanartBackdrop
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.LocalOzStrings
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.util.CatalogFilters
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * Console-grade Game Detail screen:
 * - Zero technical tags (`CURATED-ES` / `CACHE` removed completely)
 * - Official game logo via SteamGridDB when available (clean typographic fallback)
 * - Natural artwork framing (zero artificial blurred top/bottom bars)
 * - Player-first info strip: Release year, ROM size, Player count + engaging short hook
 * - Dedicated, visually striking RetroAchievements showcase
 * - Full-screen rotating panoramic fanart/snaps backdrop with moderate blur
 */
private object GameDetailBackdropVisitTracker {
    private val visits = mutableMapOf<String, Int>()
    fun nextIndex(gameId: String): Int {
        val current = visits[gameId] ?: 0
        visits[gameId] = current + 1
        return current
    }
}

@Composable
fun GameDetailScreen(
    viewModel: OzViewModel,
    gameId: String,
    onBack: () -> Unit,
    onOpenSaga: (String) -> Unit,
) {
    LaunchedEffect(gameId) {
        viewModel.openGame(gameId)
    }

    val context = LocalContext.current
    val shellLayout = LocalOzShellLayout.current
    val game by viewModel.selectedGame.collectAsState()
    val synopsis by viewModel.selectedSynopsis.collectAsState()
    val patchedRom by viewModel.selectedPatchedRom.collectAsState()
    val patchCandidates by viewModel.patchCandidates.collectAsState()
    val isSearchingPatches by viewModel.isSearchingPatches.collectAsState()
    val isApplyingPatch by viewModel.isApplyingPatch.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val activeLanguage by viewModel.appLanguage.collectAsState()
    val strings = LocalOzStrings.current

    var showFtpDialog by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var videoProfileRev by remember { mutableStateOf(0) }
    var usePatchedForFtp by remember { mutableStateOf(false) }

    val patchPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val currentGame = game ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val filename = resolveDisplayName(context.contentResolver, uri)
            viewModel.applyLocalPatchUri(currentGame, uri, filename)
        }
    }

    val currentGame = game
    if (currentGame == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OzColors.Bg),
            contentAlignment = Alignment.Center,
        ) {
            Text("Cargando juego…", style = OzTypography.section, color = OzColors.TextSecondary)
        }
        return
    }

    if (showDeleteConfirmDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = OzColors.Surface,
            titleContentColor = OzColors.TextPrimary,
            textContentColor = OzColors.TextSecondary,
            title = {
                Text(
                    text = "¿Borrar ROM local?",
                    style = OzTypography.section,
                )
            },
            text = {
                Text(
                    text = "Se eliminará el archivo local de \"${CatalogFilters.displayTitle(currentGame.title).ifBlank { currentGame.title }}\" de tu dispositivo. Tus partidas guardadas en RetroArch no se borran.",
                    style = OzTypography.body,
                )
            },
            dismissButton = {
                OzHudButton(
                    text = "Cancelar",
                    primary = false,
                    compact = true,
                    onClick = { showDeleteConfirmDialog = false },
                )
            },
            confirmButton = {
                OzHudButton(
                    text = "Borrar ROM",
                    primary = true,
                    compact = true,
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteDownloadedRom(currentGame.id)
                    },
                )
            },
        )
    }

    if (showVideoPresetDialog) {
        val resolvedProfile = remember(currentGame.id, currentGame.systemId, videoProfileRev) {
            viewModel.preferences.resolveVideoProfile(currentGame.id, currentGame.systemId)
        }
        val gameShaderOverride = remember(currentGame.id, videoProfileRev) {
            viewModel.preferences.gameShaderPreset(currentGame.id)
        }
        val gameAspectOverride = remember(currentGame.id, videoProfileRev) {
            viewModel.preferences.gameAspectPreset(currentGame.id)
        }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showVideoPresetDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OzColors.Surface)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Video y Shader (RetroArch)",
                    style = OzTypography.section,
                    color = OzColors.TextPrimary,
                )
                Text(
                    text = "Activo: ${resolvedProfile.shader.shortLabel} (${resolvedProfile.shaderSource}) · ${resolvedProfile.aspect.shortLabel} (${resolvedProfile.aspectSource})",
                    style = OzTypography.meta.copy(fontSize = 11.5.sp),
                    color = OzColors.TextSecondary,
                )
                Text(
                    text = "Shader para este juego",
                    style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                    color = OzColors.AccentPrimary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cl.gakuto.kizuna.ui.compose.components.OzHudChip(
                        label = "Por defecto",
                        selected = gameShaderOverride == null,
                        compact = true,
                        onClick = {
                            viewModel.preferences.setGameShaderPreset(currentGame.id, null)
                            videoProfileRev += 1
                        },
                    )
                    cl.gakuto.kizuna.launch.RetroShaderPreset.entries.forEach { preset ->
                        cl.gakuto.kizuna.ui.compose.components.OzHudChip(
                            label = preset.shortLabel,
                            selected = gameShaderOverride == preset,
                            compact = true,
                            onClick = {
                                viewModel.preferences.setGameShaderPreset(currentGame.id, preset)
                                videoProfileRev += 1
                            },
                        )
                    }
                }
                Text(
                    text = "Aspecto y escala",
                    style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                    color = OzColors.AccentPrimary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cl.gakuto.kizuna.ui.compose.components.OzHudChip(
                        label = "Por defecto",
                        selected = gameAspectOverride == null,
                        compact = true,
                        onClick = {
                            viewModel.preferences.setGameAspectPreset(currentGame.id, null)
                            videoProfileRev += 1
                        },
                    )
                    cl.gakuto.kizuna.launch.RetroAspectPreset.entries.forEach { preset ->
                        cl.gakuto.kizuna.ui.compose.components.OzHudChip(
                            label = preset.shortLabel,
                            selected = gameAspectOverride == preset,
                            compact = true,
                            onClick = {
                                viewModel.preferences.setGameAspectPreset(currentGame.id, preset)
                                videoProfileRev += 1
                            },
                        )
                    }
                }
                OzHudButton(
                    text = "Listo",
                    primary = true,
                    compact = true,
                    onClick = { showVideoPresetDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showFtpDialog) {
        FtpSendDialog(
            game = currentGame,
            viewModel = viewModel,
            usePatched = usePatchedForFtp,
            onDismiss = { showFtpDialog = false },
        )
    }

    if (showTranslateDialog) {
        OzTranslateGameDialog(
            game = currentGame,
            initialLanguage = activeLanguage,
            patchedRom = patchedRom,
            isApplying = isApplyingPatch,
            onPickLocalPatch = { patchPickerLauncher.launch(arrayOf("*/*")) },
            onApplyCandidate = { candidate -> viewModel.applyRemoteSpanishPatch(currentGame, candidate) },
            onPlayPatched = {
                showTranslateDialog = false
                val intent = Intent(context, SessionActivity::class.java).apply {
                    putExtra(SessionActivity.EXTRA_GAME_ID, currentGame.id)
                    patchedRom?.path?.takeIf { it.isNotBlank() }?.let {
                        putExtra(SessionActivity.EXTRA_PATCHED_ROM_PATH, it)
                    }
                }
                context.startActivity(intent)
            },
            onClearPatch = { viewModel.clearPatchedRom(currentGame.id) },
            onDismiss = { showTranslateDialog = false },
        )
    }

    val consoleVisual = remember(currentGame.systemId) { ConsolePalette.forSystem(currentGame.systemId) }
    val displayTitle = remember(currentGame.title) { CatalogFilters.displayTitle(currentGame.title).ifBlank { currentGame.title } }
    val isFavorite = remember(currentGame.id, favorites) { favorites.any { it.id == currentGame.id } }
    val sagaRef = remember(currentGame.id, currentGame.title) { viewModel.sagaForGame(currentGame) }
    val localArtVersion by ArtworkResolver.localIndexVersion.collectAsState()
    val artworkCandidates = remember(currentGame.id, currentGame.title, currentGame.thumbnailRepo, localArtVersion) {
        ArtworkResolver.candidates(context, viewModel.preferences, currentGame)
    }
    var loadedCoverUrl by remember(currentGame.id) {
        mutableStateOf(ArtworkResolver.cachedLoadedUrl(currentGame.id))
    }
    val naturalCoverRatio = remember(currentGame.systemId) { naturalCoverAspectRatio(currentGame.systemId) }
    var romSizeLabel by remember(currentGame.id, currentGame.contentUri, currentGame.systemId) {
        mutableStateOf(estimateRomSizeLabel(currentGame))
    }
    LaunchedEffect(currentGame.id, currentGame.contentUri, currentGame.systemId) {
        val resolved = withContext(Dispatchers.IO) {
            resolveRomSizeLabel(context, currentGame)
        }
        romSizeLabel = resolved
    }
    val playersLabel = remember(currentGame.id, currentGame.genre, currentGame.systemId, currentGame.title) {
        resolvePlayersLabel(currentGame)
    }
    val achievementsUi = remember(displayTitle) {
        RetroAchievementsUi(
            gameTitle = displayTitle,
            unlockedCount = 0,
            totalCount = 0,
            earnedPoints = 0,
            totalPoints = 0,
            masteryPercent = 0,
            featured = emptyList(),
            allAchievements = emptyList(),
        )
    }

    // Logo resolution pipeline (SteamGridDB-focused, session-cached):
    // 1) Session memory cache / Local cached logo -> 2) SteamGridDB /logos (when API key is set) -> 3) Clean Oxanium title fallback
    val apiKey = viewModel.preferences.steamGridDbApiKey.trim()
    val sessionCached = remember(currentGame.id, apiKey) {
        if (apiKey.isBlank()) null else GameDetailSteamGridCache.get(currentGame.id, apiKey)
    }
    var steamGridLogoUrl by remember(currentGame.id) {
        mutableStateOf(sessionCached?.logoUrl ?: viewModel.preferences.cachedLogoUrl(currentGame.id))
    }
    var steamGridHeroes by remember(currentGame.id) {
        mutableStateOf(sessionCached?.heroUrls.orEmpty())
    }
    LaunchedEffect(currentGame.id, apiKey) {
        if (apiKey.isBlank()) return@LaunchedEffect
        if (GameDetailSteamGridCache.get(currentGame.id, apiKey) != null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val query = SteamGridDbClient.searchableTitle(displayTitle)
                val match = SteamGridDbClient.searchGames(query, apiKey).firstOrNull()
                if (match == null) {
                    GameDetailSteamGridCache.put(currentGame.id, apiKey, steamGridLogoUrl, emptyList())
                    return@runCatching
                }
                val logos = SteamGridDbClient.fetchAssets(match.id, "logos", apiKey)
                val heroes = SteamGridDbClient.fetchAssets(match.id, "heroes", apiKey)
                val resolvedLogo = logos.firstOrNull()?.url
                val resolvedHeroes = heroes.take(5).map { it.url }.distinct()
                if (!resolvedLogo.isNullOrBlank()) {
                    steamGridLogoUrl = resolvedLogo
                    viewModel.preferences.setCachedLogoUrl(currentGame.id, resolvedLogo)
                }
                steamGridHeroes = resolvedHeroes
                GameDetailSteamGridCache.put(
                    currentGame.id,
                    apiKey,
                    resolvedLogo ?: steamGridLogoUrl,
                    resolvedHeroes,
                )
            }
        }
    }

    val logoCandidates = remember(steamGridLogoUrl) {
        listOfNotNull(steamGridLogoUrl?.takeIf { it.isNotBlank() })
    }

    // Prioritize panoramic SteamGridDB Heroes -> Libretro Named_Snaps / Named_Titles (clean in-game art)
    // and only fall back to Named_Boxarts when no clean fanart/snap is available.
    val cleanSnapBackdropCandidates = remember(currentGame.id, currentGame.title, currentGame.thumbnailRepo, currentGame.systemId) {
        cl.gakuto.kizuna.util.LibretroThumbnailHelper.candidateUrls(
            repo = currentGame.thumbnailRepo,
            systemId = currentGame.systemId,
            title = currentGame.title,
            folders = listOf("Named_Snaps", "Named_Titles"),
        )
    }
    val backdropCandidates = remember(steamGridHeroes, cleanSnapBackdropCandidates, artworkCandidates) {
        (steamGridHeroes + cleanSnapBackdropCandidates + artworkCandidates).distinct()
    }
    // Rotate backdrop on each entry / return to this game rather than auto-cycling while reading
    val backdropVisitIndex = remember(gameId) { GameDetailBackdropVisitTracker.nextIndex(gameId) }

    val launchGame: (downloadOnly: Boolean, patchedPath: String?) -> Unit = { downloadOnly, patchedPath ->
        val intent = Intent(context, SessionActivity::class.java).apply {
            putExtra(SessionActivity.EXTRA_GAME_ID, currentGame.id)
            if (downloadOnly) {
                putExtra(SessionActivity.EXTRA_DOWNLOAD_ONLY, true)
            }
            if (!patchedPath.isNullOrBlank()) {
                putExtra(SessionActivity.EXTRA_PATCHED_ROM_PATH, patchedPath)
            }
            loadedCoverUrl?.takeIf { it.isNotBlank() }?.let {
                putExtra(SessionActivity.EXTRA_COVER_URL, it)
            }
        }
        context.startActivity(intent)
    }

    val hasLocal = !currentGame.contentUri.isNullOrBlank()
    val inlineDownloads by viewModel.inlineDownloads.collectAsState()
    val activeDownload = inlineDownloads[currentGame.id]
    val triggerDownloadOrPlay: (downloadOnly: Boolean) -> Unit = { downloadOnly ->
        if (hasLocal && !downloadOnly) {
            launchGame(false, null)
        } else {
            viewModel.startInlineDownload(
                game = currentGame,
                autoLaunchWhenReady = !downloadOnly,
                onNeedsFolderFallback = { launchGame(downloadOnly, null) },
                onAutoLaunch = { launchGame(false, null) },
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg),
    ) {
        val isWide = shellLayout != OzShellLayout.PORTRAIT_PHONE || maxWidth >= 680.dp || maxWidth > maxHeight

        // Prominent panoramic fanart backdrop at the top; changes cleanly on re-entry (zero distracting timer while reading)
        OzFanartBackdrop(
            candidates = backdropCandidates,
            title = displayTitle,
            systemId = currentGame.systemId,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isWide) 280.dp else 360.dp),
            rotateMillis = 0L,
            initialIndex = backdropVisitIndex,
            fullBleedBottomMelt = true,
            blurRadius = 6.dp,
        )

        if (isWide) {
            // Clean 2-column handheld detail layout: static left cover + single unified right column (no dual scroll)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Left column (32%): Static, zero independent scroll — Back + Cover + Console/Size/Local state
                Column(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzBackPill(onClick = onBack)
                        OzHudTag(text = consoleVisual.shortLabel, accent = consoleVisual.accent)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(if (naturalCoverRatio >= 1.15f) 0.96f else 0.78f)
                            .heightIn(max = 220.dp)
                            .aspectRatio(naturalCoverRatio)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        OzCoverImage(
                            candidates = artworkCandidates,
                            title = displayTitle,
                            systemId = currentGame.systemId,
                            contentScale = ContentScale.Crop,
                            adaptiveBlur = false,
                            showTitleOnFallback = true,
                            onLoadedUrl = { url ->
                                loadedCoverUrl = url
                                ArtworkResolver.recordLoadedUrl(currentGame.id, url)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzHudTag(
                            text = if (hasLocal) "En bóveda" else "Catálogo",
                            accent = if (hasLocal) OzColors.Positive else OzColors.AccentPrimary,
                        )
                        if (romSizeLabel.isNotBlank()) {
                            Text(
                                text = romSizeLabel,
                                style = OzTypography.meta.copy(fontSize = 11.sp),
                                color = OzColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Right column (68%): Single-window compact console flow — Title -> CTA -> Actions -> Synopsis
                LazyColumn(
                    modifier = Modifier
                        .weight(0.68f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item {
                        GameHeaderMetaBlock(
                            displayTitle = displayTitle,
                            logoCandidates = logoCandidates,
                            game = currentGame,
                            accent = consoleVisual.accent,
                            patchedRom = patchedRom,
                            romSizeLabel = romSizeLabel,
                            playersLabel = playersLabel,
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (patchedRom != null) {
                                OzHudButton(
                                    text = "Jugar versión [ES]",
                                    leadingVector = Icons.Rounded.PlayArrow,
                                    primary = true,
                                    compact = true,
                                    onClick = { launchGame(false, patchedRom?.path) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (activeDownload != null && (activeDownload.active || activeDownload.error != null)) {
                                InlineDownloadProgressCard(
                                    state = activeDownload,
                                    onRetry = { triggerDownloadOrPlay(false) },
                                    onCancel = { viewModel.cancelInlineDownload(currentGame.id) },
                                    onSwitchSource = { viewModel.switchInlineDownloadSource(currentGame.id) },
                                )
                            } else {
                                SourceAvailabilityBadge(
                                    systemId = currentGame.systemId,
                                    hasLocalRom = hasLocal,
                                    torrentsEnabled = viewModel.preferences.romgiTorrentsEnabled,
                                    autoDownloadEnabled = viewModel.preferences.romgiAutoEnabled,
                                )
                                OzHudButton(
                                    text = if (hasLocal) "Jugar ahora" else "Descargar y jugar",
                                    leadingVector = if (hasLocal) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                                    primary = patchedRom == null,
                                    compact = true,
                                    onClick = { triggerDownloadOrPlay(false) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            GameSecondaryActionsRow(
                                hasLocal = hasLocal,
                                isFavorite = isFavorite,
                                activeShaderShortLabel = remember(currentGame.id, currentGame.systemId, videoProfileRev) {
                                    viewModel.preferences.resolveVideoProfile(currentGame.id, currentGame.systemId).shader.shortLabel
                                },
                                onOpenVideoPreset = { showVideoPresetDialog = true },
                                onDownloadOnly = { triggerDownloadOrPlay(true) },
                                onSearchTranslation = { showTranslateDialog = true },
                                onOpenFtp = {
                                    usePatchedForFtp = patchedRom != null
                                    showFtpDialog = true
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(currentGame.id) },
                                onDeleteLocal = { showDeleteConfirmDialog = true },
                            )
                        }
                    }
                    item {
                        GameHookSynopsisSection(
                            game = currentGame,
                            displayTitle = displayTitle,
                            synopsis = synopsis,
                        )
                    }
                    item {
                        RetroAchievementsShowcase(
                            data = achievementsUi,
                            compact = true,
                        )
                    }
                    if (sagaRef != null) {
                        item { SagaLinkBanner(sagaRef = sagaRef, onClick = { onOpenSaga(sagaRef.id) }) }
                    }
                }
            }
        } else {
            // Portrait Phone layout
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzBackPill(onClick = onBack)
                        OzHudTag(text = consoleVisual.shortLabel, accent = consoleVisual.accent)
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (naturalCoverRatio >= 1.15f) 144.dp else 118.dp)
                                .aspectRatio(naturalCoverRatio)
                                .clip(RoundedCornerShape(12.dp)),
                        ) {
                            OzCoverImage(
                                candidates = artworkCandidates,
                                title = displayTitle,
                                systemId = currentGame.systemId,
                                contentScale = ContentScale.Crop,
                                adaptiveBlur = false,
                                showTitleOnFallback = true,
                                onLoadedUrl = { url ->
                                    loadedCoverUrl = url
                                    ArtworkResolver.recordLoadedUrl(currentGame.id, url)
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            GameHeaderMetaBlock(
                                displayTitle = displayTitle,
                                logoCandidates = logoCandidates,
                                game = currentGame,
                                accent = consoleVisual.accent,
                                patchedRom = patchedRom,
                                romSizeLabel = romSizeLabel,
                                playersLabel = playersLabel,
                            )
                        }
                    }
                }
                if (patchedRom != null) {
                    item {
                        OzHudButton(
                            text = "Jugar versión [ES] en RetroArch",
                            leadingVector = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { launchGame(false, patchedRom?.path) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item {
                    if (activeDownload != null && (activeDownload.active || activeDownload.error != null)) {
                        InlineDownloadProgressCard(
                            state = activeDownload,
                            onRetry = { triggerDownloadOrPlay(false) },
                            onCancel = { viewModel.cancelInlineDownload(currentGame.id) },
                            onSwitchSource = { viewModel.switchInlineDownloadSource(currentGame.id) },
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SourceAvailabilityBadge(
                                systemId = currentGame.systemId,
                                hasLocalRom = hasLocal,
                                torrentsEnabled = viewModel.preferences.romgiTorrentsEnabled,
                                autoDownloadEnabled = viewModel.preferences.romgiAutoEnabled,
                            )
                            OzHudButton(
                                text = if (hasLocal) "Jugar ahora en RetroArch" else "Descargar y jugar",
                                leadingVector = if (hasLocal) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                                primary = patchedRom == null,
                                onClick = { triggerDownloadOrPlay(false) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    GameSecondaryActionsRow(
                        hasLocal = hasLocal,
                        isFavorite = isFavorite,
                        activeShaderShortLabel = remember(currentGame.id, currentGame.systemId, videoProfileRev) {
                            viewModel.preferences.resolveVideoProfile(currentGame.id, currentGame.systemId).shader.shortLabel
                        },
                        onOpenVideoPreset = { showVideoPresetDialog = true },
                        onDownloadOnly = { triggerDownloadOrPlay(true) },
                        onSearchTranslation = { showTranslateDialog = true },
                        onOpenFtp = {
                            usePatchedForFtp = patchedRom != null
                            showFtpDialog = true
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(currentGame.id) },
                        onDeleteLocal = { showDeleteConfirmDialog = true },
                    )
                }
                item {
                    GameHookSynopsisSection(
                        game = currentGame,
                        displayTitle = displayTitle,
                        synopsis = synopsis,
                    )
                }
                item {
                    RetroAchievementsShowcase(
                        data = achievementsUi,
                        compact = false,
                    )
                }
                if (sagaRef != null) {
                    item { SagaLinkBanner(sagaRef = sagaRef, onClick = { onOpenSaga(sagaRef.id) }) }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun OzBackPill(onClick: () -> Unit) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.86f))
            .then(if (focused) Modifier.border(1.2.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
            tint = OzColors.AccentPrimary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "VOLVER",
            style = OzTypography.meta.copy(fontSize = 10.5.sp),
            color = OzColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameHeaderMetaBlock(
    displayTitle: String,
    logoCandidates: List<String>,
    game: GameEntity,
    accent: Color,
    patchedRom: AppPreferences.PatchedRomMeta?,
    romSizeLabel: String,
    playersLabel: String,
) {
    val context = LocalContext.current
    var logoIndex by remember(logoCandidates) { mutableStateOf(0) }
    var logoLoaded by remember(logoCandidates) { mutableStateOf(false) }
    val activeLogoUrl = logoCandidates.getOrNull(logoIndex)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!logoLoaded) {
                Text(
                    text = displayTitle.uppercase(),
                    style = OzTypography.hero.copy(fontSize = 21.sp, lineHeight = 26.sp),
                    color = OzColors.TextPrimary,
                )
            }
            if (!activeLogoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(activeLogoUrl).crossfade(180).build(),
                    contentDescription = displayTitle,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    onSuccess = { logoLoaded = true },
                    onError = {
                        logoLoaded = false
                        logoIndex += 1
                    },
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .heightIn(max = 58.dp),
                )
            }
        }

        // Player-facing facts: Release Year · ROM Size · Player Count
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlayerFactItem(
                icon = Icons.Rounded.CalendarToday,
                text = game.year?.toString() ?: "Clásico",
            )
            PlayerFactItem(
                icon = Icons.Rounded.Storage,
                text = romSizeLabel,
            )
            PlayerFactItem(
                icon = Icons.Rounded.Group,
                text = playersLabel,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzHudTag(text = game.platform, accent = accent)
            if (game.genre.isNotBlank() && !game.genre.equals("Sin clasificar", true)) {
                OzHudTag(text = game.genre, accent = OzColors.AccentSecondary)
            }
            OzHudTag(
                text = if (!game.contentUri.isNullOrBlank()) "LISTA PARA JUGAR" else "EN CATÁLOGO",
                accent = if (!game.contentUri.isNullOrBlank()) OzColors.Positive else OzColors.AccentPrimary,
            )
            if (patchedRom != null) {
                OzHudTag(text = "VERSIÓN [ES]", accent = OzColors.Warning)
            }
        }
    }
}

@Composable
private fun PlayerFactItem(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OzColors.AccentPrimary,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text,
            style = OzTypography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = OzColors.TextPrimary,
        )
    }
}

@Composable
private fun GameHookSynopsisSection(
    game: GameEntity,
    displayTitle: String,
    synopsis: GameSynopsis?,
) {
    val hookText = remember(game.id, displayTitle, synopsis?.description) {
        val raw = synopsis?.description?.trim().orEmpty()
        if (raw.isNotBlank()) {
            raw
        } else {
            val genreHint = game.genre.takeIf { it.isNotBlank() && !it.equals("Sin clasificar", true) } ?: "clásico"
            "Sumérgete en $displayTitle, un imprescindible $genreHint de ${game.platform} listo para revivir al instante en tu pantalla."
        }
    }
    var expanded by remember(game.id, hookText) { mutableStateOf(false) }
    var isOverflowing by remember(game.id, hookText) { mutableStateOf(false) }
    val showToggle = expanded || isOverflowing || hookText.length > 160

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = hookText,
            style = OzTypography.body.copy(fontSize = 14.sp, lineHeight = 21.sp),
            color = OzColors.TextPrimary.copy(alpha = 0.92f),
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                if (!expanded) {
                    isOverflowing = layoutResult.hasVisualOverflow
                }
            },
        )
        if (showToggle) {
            var toggleFocused by remember { mutableStateOf(false) }
            val toggleShape = remember { RoundedCornerShape(999.dp) }
            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(toggleShape)
                    .background(
                        if (toggleFocused) OzColors.AccentPrimary.copy(alpha = 0.22f)
                        else OzColors.AccentPrimary.copy(alpha = 0.12f),
                    )
                    .then(
                        if (toggleFocused) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), toggleShape) else Modifier,
                    )
                    .onFocusChanged { toggleFocused = it.isFocused }
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = if (expanded) "Ver menos" else "Ver más",
                    style = OzTypography.bodyMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = OzColors.AccentPrimary,
                )
            }
        }
    }
}

@Immutable
private data class FeaturedAchievementUi(
    val title: String,
    val description: String = "",
    val points: Int,
    val unlocked: Boolean,
    val badgeUrl: String? = null,
)

@Immutable
private data class RetroAchievementsUi(
    val gameTitle: String,
    val unlockedCount: Int,
    val totalCount: Int,
    val earnedPoints: Int,
    val totalPoints: Int,
    val masteryPercent: Int,
    val featured: List<FeaturedAchievementUi>,
    val allAchievements: List<FeaturedAchievementUi> = featured,
)

/**
 * OZ-styled `?` placeholder icon in grayscale and reduced opacity for locked
 * or unavailable RetroAchievements without any third-party game assets.
 */
@Composable
private fun OzLockedAchievementIcon(
    modifier: Modifier = Modifier,
    grayscaleLocked: Boolean = true,
) {
    val bgFill = if (grayscaleLocked) Color(0xFF2B2F3A) else Color(0xFF3E355C)
    val rimColor = if (grayscaleLocked) Color(0xFF5A6170) else Color(0xFF8B72D6)
    val glyphColor = if (grayscaleLocked) Color(0xFFD5DAE4) else Color.White

    Canvas(
        modifier = modifier.alpha(if (grayscaleLocked) 0.58f else 1f),
    ) {
        val w = size.width
        val h = size.height
        val corner = w * 0.24f
        val strokeW = (w * 0.065f).coerceAtLeast(1.5f)

        drawRoundRect(
            color = bgFill,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            color = rimColor,
            topLeft = Offset(strokeW * 0.5f, strokeW * 0.5f),
            size = Size(w - strokeW, h - strokeW),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokeW),
        )

        val qStroke = (w * 0.11f).coerceAtLeast(2f)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.36f, h * 0.36f)
            lineTo(w * 0.36f, h * 0.28f)
            lineTo(w * 0.64f, h * 0.28f)
            lineTo(w * 0.64f, h * 0.47f)
            lineTo(w * 0.50f, h * 0.47f)
            lineTo(w * 0.50f, h * 0.57f)
        }
        drawPath(
            path = path,
            color = glyphColor,
            style = Stroke(width = qStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = glyphColor,
            radius = qStroke * 0.58f,
            center = Offset(w * 0.50f, h * 0.72f),
        )
    }
}

@Composable
private fun RetroAchievementsShowcase(
    data: RetroAchievementsUi,
    compact: Boolean,
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    var showHowToDialog by remember { mutableStateOf(false) }
    var showListDialog by remember { mutableStateOf(false) }
    var listFilter by remember { mutableStateOf(0) } // 0=Todos, 1=Desbloqueados, 2=Bloqueados
    val showcaseShape = remember { RoundedCornerShape(16.dp) }
    val bgBrush = if (isLight) {
        Brush.linearGradient(
            listOf(
                OzColors.LightLilacWash.copy(alpha = 0.72f),
                OzColors.SurfaceElevated.copy(alpha = 0.92f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                OzColors.AccentSecondary.copy(alpha = 0.22f),
                OzColors.Surface.copy(alpha = 0.88f),
            ),
        )
    }
    val progressRatio = (data.masteryPercent / 100f).coerceIn(0f, 1f)
    val goldAccent = if (isLight) Color(0xFFB45309) else Color(0xFFF5B700)

    if (showListDialog) {
        val filteredList = remember(data.allAchievements, listFilter) {
            when (listFilter) {
                1 -> data.allAchievements.filter { it.unlocked }
                2 -> data.allAchievements.filterNot { it.unlocked }
                else -> data.allAchievements.sortedByDescending { it.unlocked }
            }
        }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showListDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(OzColors.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(OzColors.AccentPrimary, if (isLight) OzColors.LightOrchid else OzColors.AccentSecondary),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Column {
                            Text("RETROACHIEVEMENTS", style = OzTypography.section.copy(fontSize = 13.sp), color = OzColors.TextPrimary)
                            Text(
                                text = data.gameTitle,
                                style = OzTypography.meta,
                                color = OzColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = "${data.masteryPercent}%",
                        style = OzTypography.hero.copy(fontSize = 20.sp),
                        color = OzColors.AccentPrimary,
                    )
                }

                // Progress bar + totals
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${data.unlockedCount} de ${data.totalCount} logros obtenidos",
                            style = OzTypography.bodyMedium.copy(fontSize = 11.5.sp),
                            color = OzColors.TextPrimary,
                        )
                        Text(
                            text = "${data.earnedPoints} / ${data.totalPoints} PTS",
                            style = OzTypography.hudTag.copy(fontSize = 10.sp),
                            color = goldAccent,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(OzColors.SurfaceElevated),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressRatio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(OzColors.AccentPrimary, if (isLight) OzColors.LightOrchid else OzColors.AccentSecondary),
                                    ),
                                ),
                        )
                    }
                }

                // Filter pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        0 to "Todos (${data.allAchievements.size})",
                        1 to "Obtenidos (${data.allAchievements.count { it.unlocked }})",
                        2 to "Bloqueados (${data.allAchievements.count { !it.unlocked }})",
                    ).forEach { (idx, label) ->
                        OzHudChip(
                            label = label,
                            selected = listFilter == idx,
                            compact = true,
                            onClick = { listFilter = idx },
                        )
                    }
                }

                // Scrollable achievements list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (filteredList.isEmpty()) {
                        item {
                            Text(
                                text = "Aún no hay logros en esta categoría. Inicia el juego con tu cuenta de RetroAchievements para empezar a coleccionarlos.",
                                style = OzTypography.body.copy(fontSize = 12.5.sp),
                                color = OzColors.TextSecondary,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    } else {
                        items(filteredList) { ach ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (ach.unlocked) {
                                            if (isLight) OzColors.LightLilacWash.copy(alpha = 0.65f)
                                            else OzColors.SurfaceElevated.copy(alpha = 0.92f)
                                        } else {
                                            OzColors.SurfaceElevated.copy(alpha = 0.45f)
                                        },
                                    )
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (ach.unlocked) goldAccent.copy(alpha = 0.22f)
                                            else Color.Transparent,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (ach.unlocked) {
                                        if (!ach.badgeUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(ach.badgeUrl)
                                                    .crossfade(120)
                                                    .build(),
                                                contentDescription = ach.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.EmojiEvents,
                                                contentDescription = null,
                                                tint = goldAccent,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    } else {
                                        OzLockedAchievementIcon(
                                            modifier = Modifier.fillMaxSize(),
                                            grayscaleLocked = true,
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .alpha(if (ach.unlocked) 1f else 0.58f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = ach.title,
                                        style = OzTypography.cardTitle.copy(fontSize = 12.5.sp),
                                        color = if (ach.unlocked) OzColors.TextPrimary else OzColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (ach.description.isNotBlank()) {
                                        Text(
                                            text = ach.description,
                                            style = OzTypography.meta.copy(fontSize = 11.sp),
                                            color = OzColors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.alpha(if (ach.unlocked) 1f else 0.55f),
                                ) {
                                    Text(
                                        text = "${ach.points} PTS",
                                        style = OzTypography.hudTag.copy(fontSize = 10.sp),
                                        color = if (ach.unlocked) OzColors.AccentPrimary else OzColors.TextSecondary,
                                    )
                                    Text(
                                        text = if (ach.unlocked) "OBTENIDO" else "BLOQUEADO",
                                        style = OzTypography.hudTag.copy(fontSize = 8.5.sp),
                                        color = if (ach.unlocked) OzColors.Positive else OzColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OzHudButton(
                        text = "¿Cómo conectar?",
                        primary = false,
                        compact = true,
                        onClick = {
                            showListDialog = false
                            showHowToDialog = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = "Cerrar",
                        primary = true,
                        compact = true,
                        onClick = { showListDialog = false },
                        modifier = Modifier.weight(0.8f),
                    )
                }
            }
        }
    }

    if (showHowToDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showHowToDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OzColors.Surface)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(OzColors.AccentPrimary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text("¿Cómo gano logros?", style = OzTypography.section, color = OzColors.TextPrimary)
                        Text("Guía rápida de RetroAchievements", style = OzTypography.meta, color = OzColors.TextSecondary)
                    }
                }
                listOf(
                    "1. Crea tu cuenta gratis" to "Entra a retroachievements.org y regístrate en 1 minuto.",
                    "2. Inicia sesión en RetroArch" to "Abre RetroArch → Ajustes → Logros → inicia sesión con tu usuario y clave.",
                    "3. ¡Juega y desbloquea!" to "Al iniciar cualquier clásico desde OZ, tus trofeos saltarán en pantalla automáticamente.",
                ).forEach { (stepTitle, stepBody) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OzColors.SurfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(stepTitle, style = OzTypography.cardTitle, color = OzColors.AccentPrimary)
                        Text(stepBody, style = OzTypography.body.copy(fontSize = 12.5.sp), color = OzColors.TextPrimary)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OzHudButton(
                        text = "Abrir RetroAchievements",
                        primary = true,
                        compact = true,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://retroachievements.org/createaccount.php"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = "Entendido",
                        primary = false,
                        compact = true,
                        onClick = { showHowToDialog = false },
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(showcaseShape)
            .background(bgBrush)
            .clickable { showListDialog = true }
            .padding(if (compact) 14.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(OzColors.AccentPrimary, if (isLight) OzColors.LightOrchid else OzColors.AccentSecondary),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "RetroAchievements",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RETROACHIEVEMENTS",
                        style = OzTypography.section.copy(fontSize = 13.sp),
                        color = OzColors.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = if (data.totalCount > 0) {
                            "${data.unlockedCount} de ${data.totalCount} logros · ${data.earnedPoints} / ${data.totalPoints} pts"
                        } else {
                            "Sin datos de logros"
                        },
                        style = OzTypography.bodyMedium.copy(fontSize = 11.5.sp),
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (data.totalCount > 0) "${data.masteryPercent}%" else "—",
                    style = OzTypography.hero.copy(fontSize = 20.sp),
                    color = if (data.totalCount > 0) OzColors.AccentPrimary else OzColors.TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (data.allAchievements.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(OzColors.AccentPrimary.copy(alpha = if (isLight) 0.14f else 0.18f))
                                .clickable { showListDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Ver logros ›",
                                style = OzTypography.hudTag.copy(fontSize = 9.5.sp),
                                color = OzColors.AccentPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(OzColors.SurfaceElevated.copy(alpha = if (isLight) 0.9f else 0.7f))
                            .clickable { showHowToDialog = true }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "?",
                            style = OzTypography.hudTag.copy(fontSize = 9.5.sp),
                            color = OzColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (data.featured.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isLight) Color.White.copy(alpha = 0.65f)
                        else OzColors.Bg.copy(alpha = 0.42f),
                    )
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OzLockedAchievementIcon(
                    modifier = Modifier.size(34.dp),
                    grayscaleLocked = true,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sin datos de logros",
                        style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                        color = OzColors.TextPrimary,
                    )
                    Text(
                        text = "RetroAchievements disponible próximamente.",
                        style = OzTypography.bodyMedium.copy(fontSize = 11.sp),
                        color = OzColors.TextSecondary,
                    )
                }
            }
        } else {
            // Mastery progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isLight) Color.White.copy(alpha = 0.72f) else OzColors.Bg.copy(alpha = 0.65f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressRatio)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(OzColors.AccentPrimary, if (isLight) OzColors.LightOrchid else OzColors.AccentSecondary),
                            ),
                        ),
                )
            }

            // Featured achievements row: unlocked show badge artwork; locked show OZ grayscale '?' icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.featured.forEach { ach ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isLight) Color.White.copy(alpha = if (ach.unlocked) 0.92f else 0.48f)
                                else OzColors.Bg.copy(alpha = if (ach.unlocked) 0.56f else 0.28f),
                            )
                            .clickable { showListDialog = true }
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (ach.unlocked) goldAccent.copy(alpha = 0.22f)
                                        else Color.Transparent,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ach.unlocked) {
                                    if (!ach.badgeUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(ach.badgeUrl)
                                                .crossfade(120)
                                                .build(),
                                            contentDescription = ach.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = goldAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    OzLockedAchievementIcon(
                                        modifier = Modifier.fillMaxSize(),
                                        grayscaleLocked = true,
                                    )
                                }
                            }
                            Text(
                                text = "${ach.points} PTS",
                                style = OzTypography.hudTag.copy(fontSize = 9.5.sp),
                                color = if (ach.unlocked) OzColors.AccentPrimary else OzColors.TextSecondary.copy(alpha = 0.6f),
                            )
                        }
                        Text(
                            text = ach.title,
                            style = OzTypography.cardTitle.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = if (ach.unlocked) OzColors.TextPrimary else OzColors.TextSecondary.copy(alpha = 0.62f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceAvailabilityBadge(
    systemId: String,
    hasLocalRom: Boolean,
    torrentsEnabled: Boolean,
    autoDownloadEnabled: Boolean,
) {
    val availability = remember(systemId, hasLocalRom, torrentsEnabled, autoDownloadEnabled) {
        cl.gakuto.kizuna.catalog.SourceAvailabilityPolicy.evaluate(
            systemId = systemId,
            hasLocalRom = hasLocalRom,
            torrentsEnabled = torrentsEnabled,
            autoDownloadEnabled = autoDownloadEnabled,
        )
    }
    if (availability.tier == cl.gakuto.kizuna.catalog.SourceAvailabilityTier.LOCAL_READY) return
    val accent = when (availability.tier) {
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.DIRECT_HTTPS,
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.DIRECT_AND_TORRENT,
        -> OzColors.AccentPrimary
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.TORRENT_ONLY -> OzColors.Warning
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.TORRENT_REQUIRED_OFF,
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.AUTO_DISABLED,
        -> OzColors.Warning
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.LOCAL_ROM_ONLY -> OzColors.TextSecondary
        cl.gakuto.kizuna.catalog.SourceAvailabilityTier.LOCAL_READY -> OzColors.AccentPrimary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OzHudTag(text = availability.badgeLabel, accent = accent)
        Text(
            text = availability.detailHint,
            style = OzTypography.meta.copy(fontSize = 11.sp),
            color = OzColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DownloadSpeedSparkline(
    samples: List<Long>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    if (samples.size < 2) return
    val maxVal = samples.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val stepX = w / (samples.size - 1).coerceAtLeast(1)
        val linePath = androidx.compose.ui.graphics.Path()
        val fillPath = androidx.compose.ui.graphics.Path()
        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val y = h - (normalized * (h - 4f)) - 2f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.02f)),
            ),
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun formatEtaLabel(seconds: Long): String = when {
    seconds < 60L -> "~${seconds}s"
    seconds < 3600L -> "~${seconds / 60L}m ${seconds % 60L}s"
    else -> "~${seconds / 3600L}h ${(seconds % 3600L) / 60L}m"
}

@Composable
private fun InlineDownloadProgressCard(
    state: cl.gakuto.kizuna.ui.compose.InlineDownloadUi,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onSwitchSource: (() -> Unit)? = null,
) {
    val pct = if (state.total > 0L) ((state.downloaded * 100L) / state.total).toInt().coerceIn(0, 100) else null
    val speedLabel = if (state.bytesPerSecond > 0L) {
        val kb = state.bytesPerSecond / 1024.0
        if (kb >= 1024.0) String.format(Locale.US, "%.1f MB/s", kb / 1024.0) else "${kb.toInt()} KB/s"
    } else ""
    val sparkAccent = if (state.isTorrent) OzColors.Warning else OzColors.AccentPrimary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.85f)
                else OzColors.SurfaceElevated,
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                OzHudTag(
                    text = state.sourceLabel.ifBlank { if (state.isTorrent) "TORRENT" else "DIRECTA" },
                    accent = sparkAccent,
                )
                Text(
                    text = state.error ?: state.stage.ifBlank { if (state.isTorrent) "Obteniendo metadatos del torrent…" else "Descargando ROM…" },
                    style = OzTypography.cardTitle.copy(fontSize = 12.5.sp),
                    color = if (state.error != null) Color(0xFFEF4444) else OzColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.error == null) {
                val dlMb = state.downloaded / (1024.0 * 1024.0)
                val progressBadge = when {
                    pct != null && state.total > 0L -> {
                        val totalMb = state.total / (1024.0 * 1024.0)
                        String.format(Locale.US, "%.1f / %.0f MB · %d%%", dlMb, totalMb, pct)
                    }
                    state.downloaded > 0L -> String.format(Locale.US, "%.1f MB", dlMb)
                    pct != null -> "$pct%"
                    else -> null
                }
                if (progressBadge != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = progressBadge,
                        style = OzTypography.section.copy(fontSize = 12.5.sp),
                        color = OzColors.AccentPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
        if (state.error == null) {
            if (pct != null) {
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = sparkAccent,
                    trackColor = OzColors.Surface,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = sparkAccent,
                    trackColor = OzColors.Surface,
                )
            }
            if (state.speedHistory.size >= 2 && state.speedHistory.any { it > 0L }) {
                DownloadSpeedSparkline(
                    samples = state.speedHistory,
                    accent = sparkAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(OzColors.Surface.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            val metaLine = buildList {
                if (state.isTorrent) {
                    val inMetadata = state.stage.contains("metadatos", ignoreCase = true) || (state.total <= 0L && state.downloaded <= 0L)
                    if (inMetadata) add("Fase: Metadatos")
                    add("${state.peers} pares")
                    if (speedLabel.isNotBlank()) add(speedLabel) else add("0 KB/s")
                } else {
                    add(state.sourceLabel.ifBlank { "Descarga Directa HTTPS" })
                    if (speedLabel.isNotBlank()) add(speedLabel)
                }
                state.etaSeconds?.let { add(formatEtaLabel(it)) }
                if (state.candidateCount > 1) {
                    add("Fuente ${state.candidateIndex + 1}/${state.candidateCount}")
                }
            }.joinToString(" · ")
            Text(
                text = metaLine,
                style = OzTypography.meta.copy(fontSize = 11.sp),
                color = OzColors.TextSecondary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.error != null) {
                OzHudButton(
                    text = "Reintentar",
                    primary = true,
                    compact = true,
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                )
            } else if (state.canSwitchSource && onSwitchSource != null) {
                OzHudButton(
                    text = "Cambiar fuente",
                    primary = false,
                    compact = true,
                    onClick = onSwitchSource,
                    modifier = Modifier.weight(1f),
                )
            }
            OzHudButton(
                text = if (state.error != null) "Cerrar" else "Cancelar descarga",
                primary = false,
                compact = true,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameSecondaryActionsRow(
    hasLocal: Boolean,
    isFavorite: Boolean,
    activeShaderShortLabel: String = "Pixel nítido",
    onOpenVideoPreset: () -> Unit = {},
    onDownloadOnly: () -> Unit,
    onSearchTranslation: () -> Unit,
    onOpenFtp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteLocal: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DetailActionChip(
            icon = androidx.compose.material.icons.Icons.Rounded.Tune,
            label = "Shader: $activeShaderShortLabel",
            tint = OzColors.AccentPrimary,
            onClick = onOpenVideoPreset,
        )
        if (!hasLocal) {
            DetailActionChip(
                icon = Icons.Rounded.Download,
                label = "Solo descargar",
                tint = OzColors.AccentPrimary,
                onClick = onDownloadOnly,
            )
        }
        DetailActionChip(
            icon = Icons.Rounded.Translate,
            label = LocalOzStrings.current.playInYourLanguage,
            tint = OzColors.AccentPrimary,
            onClick = onSearchTranslation,
        )
        DetailActionChip(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            label = if (isFavorite) "Favorito" else "Añadir a fav",
            tint = if (isFavorite) OzColors.AccentSecondary else OzColors.TextSecondary,
            onClick = onToggleFavorite,
        )
        DetailActionChip(
            icon = Icons.Rounded.CloudUpload,
            label = "Enviar FTP",
            tint = OzColors.AccentPrimary,
            onClick = onOpenFtp,
        )
        if (hasLocal) {
            DetailActionChip(
                icon = Icons.Rounded.DeleteOutline,
                label = "Borrar ROM",
                tint = OzColors.Error,
                onClick = onDeleteLocal,
            )
        }
    }
}

@Composable
private fun DetailActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val shape = remember { RoundedCornerShape(9.dp) }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.86f))
            .then(if (focused) Modifier.border(1.2.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label.uppercase(),
            style = OzTypography.meta.copy(fontSize = 10.sp),
            color = if (tint == OzColors.Error) OzColors.Error else OzColors.TextPrimary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SagaLinkBanner(sagaRef: SagaSummaryRef, onClick: () -> Unit) {
    val accent = if (OzColors.isLightTheme) OzColors.AccentPrimary else ConsolePalette.parseHexColor(sagaRef.accentHex, OzColors.AccentPrimary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OzColors.SurfaceElevated.copy(alpha = if (OzColors.isLightTheme) 0.78f else 0.52f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("PARTE DE LA SAGA", style = OzTypography.hudTag, color = accent)
            Text(sagaRef.name, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
            Text(
                "${sagaRef.localOwnedCount} de ${sagaRef.totalCount} entregas en tu bóveda",
                style = OzTypography.body.copy(fontSize = 12.sp),
                color = OzColors.TextSecondary,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CRONOLOGÍA", style = OzTypography.meta.copy(fontSize = 10.sp), color = accent)
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OzTranslateGameDialog(
    game: GameEntity,
    initialLanguage: AppLanguage,
    patchedRom: AppPreferences.PatchedRomMeta?,
    isApplying: Boolean,
    onPickLocalPatch: () -> Unit,
    onApplyCandidate: (SpanishPatchCandidate) -> Unit,
    onPlayPatched: () -> Unit,
    onClearPatch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalOzStrings.current
    var selectedLang by remember(initialLanguage) { mutableStateOf(initialLanguage) }
    var searching by remember { mutableStateOf(false) }
    var searchedOnce by remember { mutableStateOf(false) }
    var candidates by remember { mutableStateOf<List<SpanishPatchCandidate>>(emptyList()) }
    val hasLocalRom = !game.contentUri.isNullOrBlank()

    // Automatically search in the user's active language on open (and whenever they switch target language)
    LaunchedEffect(game.id, selectedLang) {
        searching = true
        searchedOnce = false
        candidates = runCatching {
            PatchSearchClient.searchTranslationPatches(game.title, selectedLang)
        }.getOrDefault(emptyList())
        searching = false
        searchedOnce = true
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(OzColors.Surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = OzColors.AccentPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = strings.playInYourLanguage,
                        style = OzTypography.section,
                        color = OzColors.TextPrimary,
                    )
                }
                OzHudTag(text = selectedLang.shortBadge, accent = OzColors.AccentPrimary)
            }

            // Language selector chips (ES, EN, ZH, JA, DE, FR)
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(AppLanguage.entries.size) { idx ->
                    val lang = AppLanguage.entries[idx]
                    OzHudChip(
                        label = lang.nativeName,
                        selected = selectedLang == lang,
                        compact = true,
                        onClick = { selectedLang = lang },
                    )
                }
            }

            if (patchedRom != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OzHudButton(
                        text = strings.playTranslatedVersion,
                        leadingVector = Icons.Rounded.PlayArrow,
                        primary = true,
                        compact = true,
                        onClick = onPlayPatched,
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = "Quitar",
                        primary = false,
                        compact = true,
                        onClick = onClearPatch,
                    )
                }
            }

            when {
                searching -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OzColors.SurfaceElevated)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Buscando traducción en ${selectedLang.nativeName}…",
                            style = OzTypography.bodyMedium,
                            color = OzColors.TextPrimary,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = OzColors.AccentPrimary,
                            trackColor = OzColors.Bg,
                        )
                    }
                }
                candidates.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.take(4).forEach { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OzColors.SurfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        candidate.filename,
                                        style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                                        color = OzColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${candidate.format} · ${candidate.title}",
                                        style = OzTypography.body.copy(fontSize = 11.sp),
                                        color = OzColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OzHudButton(
                                    text = if (isApplying) "…" else "Aplicar",
                                    primary = true,
                                    compact = true,
                                    enabled = hasLocalRom && !isApplying,
                                    onClick = { onApplyCandidate(candidate) },
                                )
                            }
                        }
                    }
                }
                searchedOnce -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OzColors.SurfaceElevated)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No disponible automáticamente en ${selectedLang.nativeName}",
                            style = OzTypography.cardTitle.copy(fontSize = 13.sp),
                            color = OzColors.TextPrimary,
                        )
                        Text(
                            text = "Puedes probar otro idioma arriba o elegir un parche .ips / .bps / .zip desde tu dispositivo.",
                            style = OzTypography.body.copy(fontSize = 12.sp),
                            color = OzColors.TextSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OzHudButton(
                    text = strings.pickPatchFileBtn,
                    leadingVector = Icons.Rounded.FolderOpen,
                    primary = candidates.isEmpty(),
                    compact = true,
                    onClick = onPickLocalPatch,
                    modifier = Modifier.weight(1f),
                )
                OzHudButton(
                    text = "Cerrar",
                    primary = false,
                    compact = true,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun TranslationPatcherStrip(
    game: GameEntity,
    patchedRom: AppPreferences.PatchedRomMeta?,
    candidates: List<SpanishPatchCandidate>,
    isSearching: Boolean,
    isApplying: Boolean,
    onPickLocalPatch: () -> Unit,
    onSearchOnline: () -> Unit,
    onApplyCandidate: (SpanishPatchCandidate) -> Unit,
    onPlayPatched: () -> Unit,
    onClearPatch: () -> Unit,
) {
    val hasLocalRom = !game.contentUri.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(OzColors.TextSecondary.copy(alpha = 0.14f)),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = OzColors.AccentPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                "TRADUCCIÓN AL ESPAÑOL",
                style = OzTypography.meta.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = OzColors.AccentPrimary,
            )
        }
        Text(
            "Aplica parches .ips / .bps / .zip directo en tu dispositivo y ejecuta la versión [ES] en RetroArch.",
            style = OzTypography.body.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = OzColors.TextSecondary,
        )

        if (patchedRom != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OzColors.Positive.copy(alpha = 0.14f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = OzColors.Positive,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            "Parche aplicado: ${patchedRom.label}",
                            style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                            color = OzColors.Positive,
                        )
                        Text(
                            "Formato ${patchedRom.format} · Listo para RetroArch o FTP",
                            style = OzTypography.body.copy(fontSize = 11.sp),
                            color = OzColors.TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailActionChip(
                        icon = Icons.Rounded.PlayArrow,
                        label = "[ES]",
                        tint = OzColors.Positive,
                        onClick = onPlayPatched,
                    )
                    DetailActionChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Quitar",
                        tint = OzColors.Error,
                        onClick = onClearPatch,
                    )
                }
            }
        }

        if (isSearching || isApplying) {
            LinearProgressIndicator(
                color = OzColors.AccentPrimary,
                trackColor = OzColors.SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Text(
                if (isApplying) "Parcheando ROM en memoria…" else "Buscando traducciones [ES] en Internet Archive…",
                style = OzTypography.meta.copy(fontSize = 10.5.sp),
                color = OzColors.AccentPrimary,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DetailActionChip(
                icon = Icons.Rounded.Search,
                label = "Buscar traducción [ES]",
                tint = OzColors.AccentPrimary,
                onClick = { if (!isSearching && !isApplying) onSearchOnline() },
            )
            DetailActionChip(
                icon = Icons.Rounded.FolderOpen,
                label = "Elegir .ips / .bps / .zip",
                tint = OzColors.AccentSecondary,
                onClick = { if (!isApplying) onPickLocalPatch() },
            )
        }

        if (!hasLocalRom) {
            Text(
                "Descarga o inicia la ROM una vez para poder aplicar el parche sobre el archivo base.",
                style = OzTypography.body.copy(fontSize = 11.5.sp),
                color = OzColors.Warning,
            )
        }

        if (candidates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                candidates.forEach { candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(OzColors.SurfaceElevated.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                candidate.filename,
                                style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                                color = OzColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${candidate.format} · ${candidate.title}",
                                style = OzTypography.body.copy(fontSize = 11.sp),
                                color = OzColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OzHudButton(
                            text = "Aplicar",
                            primary = true,
                            compact = true,
                            enabled = hasLocalRom && !isApplying,
                            onClick = { onApplyCandidate(candidate) },
                        )
                    }
                }
            }
        }
    }
}

private fun naturalCoverAspectRatio(systemId: String): Float = when (systemId.lowercase(Locale.ROOT)) {
    "snes", "n64" -> 1.36f
    "psx", "ps1", "dreamcast", "saturn", "nds", "gba", "gb", "gbc", "ngp", "ngpc" -> 1.0f
    else -> 0.76f
}

private data class CachedSteamGridAssets(
    val logoUrl: String?,
    val heroUrls: List<String>,
)

private object GameDetailSteamGridCache {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, CachedSteamGridAssets>()

    private fun key(gameId: String, apiKey: String): String = "$gameId|${apiKey.hashCode()}"

    fun get(gameId: String, apiKey: String): CachedSteamGridAssets? = cache[key(gameId, apiKey)]

    fun put(gameId: String, apiKey: String, logoUrl: String?, heroUrls: List<String>) {
        cache[key(gameId, apiKey)] = CachedSteamGridAssets(logoUrl = logoUrl, heroUrls = heroUrls)
    }
}

private fun estimateRomSizeLabel(game: GameEntity): String {
    val ext = game.virtualExtension.uppercase(Locale.ROOT).takeIf { it.isNotBlank() } ?: "ROM"
    val estimate = when (game.systemId.lowercase(Locale.ROOT)) {
        "nes", "gb", "gbc" -> "512 KB"
        "snes", "genesis" -> "4.0 MB"
        "gba" -> "8.0 MB"
        "n64" -> "32 MB"
        "nds" -> "64 MB"
        "psx", "ps1", "saturn" -> "420 MB"
        "dreamcast", "psp", "gc" -> "780 MB"
        "ps2", "wii" -> "1.8 GB"
        else -> "16 MB"
    }
    return "$estimate · $ext"
}

private fun resolveRomSizeLabel(context: Context, game: GameEntity): String {
    val uriStr = game.contentUri
    if (!uriStr.isNullOrBlank()) {
        val bytes = runCatching {
            val uri = Uri.parse(uriStr)
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst()) c.getLong(idx) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
        if (bytes > 0L) {
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024L} KB"
        }
    }
    return estimateRomSizeLabel(game)
}

private fun resolvePlayersLabel(game: GameEntity): String {
    val g = game.genre.lowercase(Locale.ROOT)
    val t = game.title.lowercase(Locale.ROOT)
    return when {
        g.contains("fighting") || g.contains("sports") || g.contains("racing") || t.contains("kart") || t.contains("smash") -> "1–4 jugadores"
        g.contains("beat") || g.contains("arcade") || g.contains("platform") || g.contains("shoot") -> "1–2 jugadores"
        else -> "1 jugador"
    }
}

private fun resolveDisplayName(resolver: android.content.ContentResolver, uri: Uri): String {
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "patch"
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "patch"
}
