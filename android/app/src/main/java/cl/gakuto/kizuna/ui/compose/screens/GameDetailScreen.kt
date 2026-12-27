package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.ui.compose.components.OzDownloadCopy
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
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
import cl.gakuto.kizuna.launch.RaAchievement
import cl.gakuto.kizuna.launch.RaGameProgress
import cl.gakuto.kizuna.launch.RetroAchievementsClient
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
                    text = "Activo: ${resolvedProfile.shaderShortLabel} (${resolvedProfile.shaderSource}) · ${resolvedProfile.aspect.shortLabel} (${resolvedProfile.aspectSource})",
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

    val isLight = OzColors.isLightTheme
    val consoleVisual = remember(currentGame.systemId, isLight) { ConsolePalette.forSystem(currentGame.systemId, isLightTheme = isLight) }
    val displayTitle = remember(currentGame.title) { CatalogFilters.displayTitle(currentGame.title).ifBlank { currentGame.title } }
    val isFavorite = remember(currentGame.id, favorites) { favorites.any { it.id == currentGame.id } }
    val sagaRef = remember(currentGame.id, currentGame.title) { viewModel.sagaForGame(currentGame) }
    val allSagas by viewModel.sagas.collectAsState()
    val sagaSnapshot = remember(allSagas, sagaRef?.id) { sagaRef?.let { ref -> allSagas.firstOrNull { it.id == ref.id } } }
    val localArtVersion by ArtworkResolver.localIndexVersion.collectAsState()
    val artworkCandidates = remember(currentGame.id, currentGame.title, currentGame.thumbnailRepo, localArtVersion) {
        ArtworkResolver.candidates(context, viewModel.preferences, currentGame)
    }
    var loadedCoverUrl by remember(currentGame.id) {
        mutableStateOf(ArtworkResolver.cachedLoadedUrl(currentGame.id))
    }
    val naturalCoverRatio = remember(currentGame.systemId) { naturalCoverAspectRatio(currentGame.systemId) }
    var romSizeLabel by remember(currentGame.id, currentGame.contentUri, currentGame.systemId) {
        mutableStateOf(romFormatLabel(currentGame))
    }
    LaunchedEffect(currentGame.id, currentGame.contentUri, currentGame.systemId) {
        val resolved = withContext(Dispatchers.IO) {
            val rememberedSource = if (currentGame.contentUri.isNullOrBlank()) {
                viewModel.preferences.authorizedSource(currentGame.id)
                    ?.copy(expectedSize = viewModel.preferences.authorizedSourceSize(currentGame.id))
            } else {
                null
            }
            resolveRomSizeLabel(context, currentGame, rememberedSource)
        }
        romSizeLabel = resolved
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
    val raUser = remember(currentGame.id) { viewModel.preferences.retroAchievementsUser }
    val raKey = remember(currentGame.id) { viewModel.preferences.retroAchievementsApiKey }
    var raProgress by remember(currentGame.id, raUser, raKey) {
        mutableStateOf<RaGameProgress?>(
            if (raUser.isBlank() || raKey.isBlank()) RaGameProgress.NotConfigured else null,
        )
    }
    LaunchedEffect(currentGame.id, raUser, raKey) {
        if (raUser.isBlank() || raKey.isBlank()) {
            raProgress = RaGameProgress.NotConfigured
            return@LaunchedEffect
        }
        raProgress = RetroAchievementsClient.fetchGameProgress(
            username = raUser,
            apiKey = raKey,
            gameTitle = displayTitle,
            systemId = currentGame.systemId,
        )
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

        val ambientPalette = cl.gakuto.kizuna.ui.compose.theme.rememberOzAmbientPalette(
            cacheKey = "detail-${currentGame.id}",
            imageUrl = loadedCoverUrl ?: artworkCandidates.firstOrNull(),
            fallbackPrimary = consoleVisual.accent,
            fallbackSecondary = OzColors.AccentPrimary,
        )

        // Prominent panoramic fanart backdrop + Antigravity Paleta Viva live radial lighting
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isWide) 300.dp else 400.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ambientPalette.primaryGlow.copy(alpha = if (OzColors.isLightTheme) 0.16f else 0.32f),
                            ambientPalette.secondaryGlow.copy(alpha = if (OzColors.isLightTheme) 0.06f else 0.12f),
                            Color.Transparent,
                        ),
                    ),
                ),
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
                        OzBackPill(onClick = onBack, focusable = false)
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
                            showTitleOnFallback = false,
                            consoleCardOnFallback = true,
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

                // Right column (68%): header + tabs (Jugar · Info · Opciones). One window per tab;
                // L2/R2 switch tabs because L1/R1 are the app-wide section switches.
                var detailTab by androidx.compose.runtime.saveable.rememberSaveable(currentGame.id) { mutableStateOf(0) }
                val detailTabs = listOf("Jugar", "Info", "Logros", "Opciones")
                val playCtaFocus = remember { FocusRequester() }
                val infoFocus = remember { FocusRequester() }
                val achievementsFocus = remember { FocusRequester() }
                val optionsFocus = remember { FocusRequester() }
                val inputMode = androidx.compose.ui.platform.LocalInputModeManager.current.inputMode
                LaunchedEffect(detailTab, inputMode) {
                    if (inputMode == androidx.compose.ui.input.InputMode.Keyboard) {
                        kotlinx.coroutines.delay(90)
                        when (detailTab) {
                            0 -> runCatching { playCtaFocus.requestFocus() }
                            1 -> runCatching { infoFocus.requestFocus() }
                            2 -> runCatching { achievementsFocus.requestFocus() }
                            else -> runCatching { optionsFocus.requestFocus() }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(0.68f)
                        .fillMaxHeight()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.ButtonL2 -> { detailTab = (detailTab - 1 + detailTabs.size) % detailTabs.size; true }
                                Key.ButtonR2 -> { detailTab = (detailTab + 1) % detailTabs.size; true }
                                else -> false
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameHeaderMetaBlock(
                        displayTitle = displayTitle,
                        logoCandidates = logoCandidates,
                        game = currentGame,
                        accent = consoleVisual.accent,
                        patchedRom = patchedRom,
                        romSizeLabel = romSizeLabel,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        detailTabs.forEachIndexed { idx, label ->
                            OzHudChip(
                                label = label,
                                selected = detailTab == idx,
                                compact = true,
                                onClick = { detailTab = idx },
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
                        when (detailTab) {
                            0 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (patchedRom != null) {
                                    OzHudButton(
                                        text = "Jugar versión [ES]",
                                        leadingVector = Icons.Rounded.PlayArrow,
                                        primary = true,
                                        onClick = { launchGame(false, patchedRom?.path) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(playCtaFocus),
                                    )
                                }
                                if (activeDownload != null && (activeDownload.active || activeDownload.error != null)) {
                                    InlineDownloadProgressCard(
                                        state = activeDownload,
                                        onRetry = { triggerDownloadOrPlay(false) },
                                        onCancel = { viewModel.cancelInlineDownload(currentGame.id) },
                                    )
                                } else if (hasLocal) {
                                    OzHudButton(
                                        text = "Jugar ahora",
                                        leadingVector = Icons.Rounded.PlayArrow,
                                        primary = patchedRom == null,
                                        onClick = { triggerDownloadOrPlay(false) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (patchedRom == null) Modifier.focusRequester(playCtaFocus) else Modifier),
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OzHudButton(
                                            text = "Descargar y jugar",
                                            leadingVector = Icons.Rounded.PlayArrow,
                                            primary = true,
                                            onClick = { triggerDownloadOrPlay(false) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .then(if (patchedRom == null) Modifier.focusRequester(playCtaFocus) else Modifier),
                                        )
                                        OzHudButton(
                                            text = "Solo descargar",
                                            leadingVector = Icons.Rounded.Download,
                                            primary = false,
                                            onClick = { triggerDownloadOrPlay(true) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                DetailActionChip(
                                    icon = Icons.Rounded.Tune,
                                    label = "Shader: ${remember(currentGame.id, currentGame.systemId, videoProfileRev) { viewModel.preferences.resolveVideoProfile(currentGame.id, currentGame.systemId).shaderShortLabel }}",
                                    tint = OzColors.AccentPrimary,
                                    onClick = { showVideoPresetDialog = true },
                                )
                                if (sagaRef != null) {
                                    SagaLinkBanner(sagaRef = sagaRef, saga = sagaSnapshot, gameId = currentGame.id, onClick = { onOpenSaga(sagaRef.id) })
                                }
                            }
                            // Long text may exceed one screen: this tab scrolls inside itself, never the whole screen.
                            1 -> Column(
                                Modifier
                                    .fillMaxSize()
                                    .focusRequester(infoFocus)
                                    .focusable()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                GameHookSynopsisSection(
                                    game = currentGame,
                                    displayTitle = displayTitle,
                                    synopsis = synopsis,
                                )
                            }
                            2 -> RetroAchievementsPanel(
                                progress = raProgress,
                                accent = consoleVisual.accent,
                                scrollable = true,
                                firstItemFocus = achievementsFocus,
                            )
                            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (hasLocal) "ROM en tu bóveda${if (romSizeLabel.isNotBlank()) " · $romSizeLabel" else ""}" else "Este juego aún no está descargado.",
                                    style = OzTypography.bodyMedium.copy(fontSize = 12.sp),
                                    color = OzColors.TextSecondary,
                                )
                                GameSecondaryActionsRow(
                                    hasLocal = hasLocal,
                                    isFavorite = isFavorite,
                                    group = DetailActionGroup.MANAGE,
                                    includeFavoriteAndLanguageInManage = true,
                                    firstItemFocus = optionsFocus,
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
                        OzBackPill(onClick = onBack, focusable = false)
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
                                showTitleOnFallback = false,
                                consoleCardOnFallback = true,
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
                        )
                    } else if (hasLocal) {
                        OzHudButton(
                            text = "Jugar ahora en RetroArch",
                            leadingVector = Icons.Rounded.PlayArrow,
                            primary = patchedRom == null,
                            onClick = { triggerDownloadOrPlay(false) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OzHudButton(
                                text = "Descargar y jugar",
                                leadingVector = Icons.Rounded.PlayArrow,
                                primary = true,
                                onClick = { triggerDownloadOrPlay(false) },
                                modifier = Modifier.weight(1f),
                            )
                            OzHudButton(
                                text = "Solo descargar",
                                leadingVector = Icons.Rounded.Download,
                                primary = false,
                                onClick = { triggerDownloadOrPlay(true) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                item {
                    GameSecondaryActionsRow(
                        hasLocal = hasLocal,
                        isFavorite = isFavorite,
                        activeShaderShortLabel = remember(currentGame.id, currentGame.systemId, videoProfileRev) {
                            viewModel.preferences.resolveVideoProfile(currentGame.id, currentGame.systemId).shaderShortLabel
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
                    RetroAchievementsPanel(
                        progress = raProgress,
                        accent = consoleVisual.accent,
                        scrollable = false,
                    )
                }
                if (sagaRef != null) {
                    item { SagaLinkBanner(sagaRef = sagaRef, saga = sagaSnapshot, gameId = currentGame.id, onClick = { onOpenSaga(sagaRef.id) }) }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun RetroAchievementsPanel(
    progress: RaGameProgress?,
    accent: Color,
    scrollable: Boolean,
    firstItemFocus: FocusRequester? = null,
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    var selectedAchievementId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier)
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.25f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "RetroAchievements",
                    style = OzTypography.cardTitle,
                    color = OzColors.TextPrimary,
                )
            }
            if (progress is RaGameProgress.Loaded) {
                OzHudTag(
                    text = "${progress.unlockedCount}/${progress.totalAchievements} · ${progress.earnedPoints} pts",
                    accent = if (progress.unlockedCount > 0) OzColors.Positive else accent,
                )
            }
        }

        when (progress) {
            null -> Text(
                text = "Consultando insignias reales en RetroAchievements…",
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
            )
            RaGameProgress.NotConfigured -> Text(
                text = "Conecta tu usuario y Web API Key en Ajustes → APIs para ver tus insignias reales desbloqueadas.",
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
            )
            RaGameProgress.UnsupportedSystem -> Text(
                text = "Esta consola no tiene catálogo activo en RetroAchievements.",
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
            )
            is RaGameProgress.NotFound -> Text(
                text = "No se encontró un set oficial de RetroAchievements para este título.",
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
            )
            is RaGameProgress.Error -> Text(
                text = "No se pudieron cargar los logros reales: ${progress.message}",
                style = OzTypography.meta,
                color = OzColors.Warning,
            )
            is RaGameProgress.Loaded -> {
                val context = LocalContext.current
                val unlocked = remember(progress) { progress.achievements.filter { it.isUnlocked } }
                val locked = remember(progress) { progress.achievements.filterNot { it.isUnlocked } }
                if (unlocked.isEmpty()) {
                    Text(
                        text = "Aún no tienes insignias desbloqueadas en \"${progress.raTitle}\". Set de ${progress.totalAchievements} logros (${progress.totalPoints} pts).",
                        style = OzTypography.meta,
                        color = OzColors.TextSecondary,
                    )
                } else {
                    Text(
                        text = "Insignias obtenidas (${unlocked.size})",
                        style = OzTypography.meta,
                        color = OzColors.Positive,
                    )
                }
                val visibleList = remember(unlocked, locked) {
                    if (scrollable) unlocked + locked else (unlocked + locked).take(12)
                }
                visibleList.forEachIndexed { idx, ach ->
                    RaAchievementInteractiveCard(
                        achievement = ach,
                        accent = accent,
                        expanded = selectedAchievementId == ach.id,
                        context = context,
                        modifier = if (idx == 0 && firstItemFocus != null) Modifier.focusRequester(firstItemFocus) else Modifier,
                        onClick = {
                            selectedAchievementId = if (selectedAchievementId == ach.id) null else ach.id
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RaAchievementInteractiveCard(
    achievement: RaAchievement,
    accent: Color,
    expanded: Boolean,
    context: Context,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cardShape = remember { RoundedCornerShape(11.dp) }
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        focused -> accent.copy(alpha = 0.95f)
        expanded -> accent.copy(alpha = 0.85f)
        achievement.isUnlocked -> OzColors.Positive.copy(alpha = 0.45f)
        else -> OzColors.TextSecondary.copy(alpha = 0.2f)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .ozFocusHalo(ozFocusProgress(focused), corner = 11.dp, scale = 1.02f, lift = 1.dp, glow = 8.dp)
            .clip(cardShape)
            .background(
                if (achievement.isUnlocked) OzColors.Surface.copy(alpha = 0.85f)
                else OzColors.Surface.copy(alpha = 0.45f),
            )
            .then(
                if (expanded || focused) Modifier.border(if (focused) 1.5.dp else 1.2.dp, borderColor, cardShape) else Modifier,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .animateContentSize()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0E18)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(achievement.badgeUrl).crossfade(true).build(),
                contentDescription = achievement.title,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (achievement.isUnlocked) 1f else 0.32f),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = achievement.title,
                    style = OzTypography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = if (achievement.isUnlocked) OzColors.TextPrimary else OzColors.TextSecondary,
                    maxLines = if (expanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${achievement.points} pts",
                    style = OzTypography.meta.copy(fontSize = 10.5.sp),
                    color = if (achievement.isUnlocked) accent else OzColors.TextSecondary,
                )
            }
            Text(
                text = achievement.description,
                style = OzTypography.meta.copy(fontSize = 11.sp),
                color = OzColors.TextSecondary,
                maxLines = if (expanded) 4 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (expanded && achievement.unlockedAt != null) {
                Text(
                    text = "Desbloqueado: ${achievement.unlockedAt}",
                    style = OzTypography.meta.copy(fontSize = 10.sp),
                    color = OzColors.Positive,
                )
            }
        }
    }
}

@Composable
private fun OzBackPill(onClick: () -> Unit, focusable: Boolean = true) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.86f))
            .then(if (focused) Modifier.border(1.2.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .focusProperties { canFocus = focusable }
            .onFocusChanged { focused = it.isFocused }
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
            text = "Volver",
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
) {
    val context = LocalContext.current
    var logoIndex by remember(logoCandidates) { mutableStateOf(0) }
    var logoLoaded by remember(logoCandidates) { mutableStateOf(false) }
    val activeLogoUrl = logoCandidates.getOrNull(logoIndex)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!logoLoaded) {
                Text(
                    text = displayTitle,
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

        // Only facts OZ actually knows: release year (if catalogued) and the real file size/format.
        // No guessed player count and no per-console size estimates.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            game.year?.let { year ->
                PlayerFactItem(icon = Icons.Rounded.CalendarToday, text = year.toString())
            }
            PlayerFactItem(icon = Icons.Rounded.Storage, text = romSizeLabel)
            cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(game.playtimeSeconds, game.sessionCount)?.let { played ->
                PlayerFactItem(icon = Icons.Rounded.PlayArrow, text = played)
            }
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
                text = if (!game.contentUri.isNullOrBlank()) "Lista para jugar" else "En catálogo",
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
            // No invented marketing blurb: say plainly that there is no synopsis yet.
            "Sin sinopsis todavía para este juego."
        }
    }
    var expanded by remember(game.id, hookText) { mutableStateOf(false) }
    var isOverflowing by remember(game.id, hookText) { mutableStateOf(false) }
    val showToggle = expanded || isOverflowing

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
        if (expanded && synopsis != null && synopsis.source != "local") {
            Text(
                text = "Fuente: ${synopsis.source}",
                style = OzTypography.meta.copy(fontSize = 11.sp),
                color = OzColors.TextSecondary,
            )
        }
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

@Composable
private fun InlineDownloadProgressCard(
    state: cl.gakuto.kizuna.ui.compose.InlineDownloadUi,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    val pct = if (state.total > 0L) ((state.downloaded * 100L) / state.total).toInt().coerceIn(0, 100) else null
    val speedLabel = if (state.bytesPerSecond > 0L) {
        val kb = state.bytesPerSecond / 1024.0
        if (kb >= 1024.0) String.format(Locale.US, "%.1f MB/s", kb / 1024.0) else "${kb.toInt()} KB/s"
    } else ""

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
                Text(
                    text = state.error ?: OzDownloadCopy.friendlyStage(state.stage),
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
                    color = OzColors.AccentPrimary,
                    trackColor = OzColors.Surface,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = OzColors.AccentPrimary,
                    trackColor = OzColors.Surface,
                )
            }
            val metaLine = buildList {
                if (state.total <= 0L && state.downloaded <= 0L) {
                    add("Preparando descarga")
                } else if (speedLabel.isNotBlank()) {
                    add(speedLabel)
                }
                add("Notificación activa")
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
    group: DetailActionGroup = DetailActionGroup.ALL,
    activeShaderShortLabel: String = "Pixel nítido",
    onOpenVideoPreset: () -> Unit = {},
    onDownloadOnly: () -> Unit,
    onSearchTranslation: () -> Unit,
    onOpenFtp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteLocal: () -> Unit,
    includeFavoriteAndLanguageInManage: Boolean = false,
    firstItemFocus: FocusRequester? = null,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val showPlay = group != DetailActionGroup.MANAGE
        val showManage = group != DetailActionGroup.PLAY
        val showFavAndLang = showPlay || (showManage && includeFavoriteAndLanguageInManage)
        var usedFirstFocus = false
        fun nextFocusMod(): Modifier {
            if (!usedFirstFocus && firstItemFocus != null) {
                usedFirstFocus = true
                return Modifier.focusRequester(firstItemFocus)
            }
            return Modifier
        }
        if (showPlay) DetailActionChip(
            icon = androidx.compose.material.icons.Icons.Rounded.Tune,
            label = "Shader: $activeShaderShortLabel",
            tint = OzColors.AccentPrimary,
            modifier = nextFocusMod(),
            onClick = onOpenVideoPreset,
        )
        if (showManage && !hasLocal) {
            DetailActionChip(
                icon = Icons.Rounded.Download,
                label = "Solo descargar",
                tint = OzColors.AccentPrimary,
                modifier = nextFocusMod(),
                onClick = onDownloadOnly,
            )
        }
        if (showFavAndLang) DetailActionChip(
            icon = Icons.Rounded.Translate,
            label = LocalOzStrings.current.playInYourLanguage,
            tint = OzColors.AccentPrimary,
            modifier = nextFocusMod(),
            onClick = onSearchTranslation,
        )
        if (showFavAndLang) DetailActionChip(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            label = if (isFavorite) "Favorito" else "Añadir a fav",
            tint = if (isFavorite) OzColors.AccentSecondary else OzColors.TextSecondary,
            modifier = nextFocusMod(),
            onClick = onToggleFavorite,
        )
        if (showManage) DetailActionChip(
            icon = Icons.Rounded.CloudUpload,
            label = "Enviar FTP",
            tint = OzColors.AccentPrimary,
            modifier = nextFocusMod(),
            onClick = onOpenFtp,
        )
        if (showManage && hasLocal) {
            DetailActionChip(
                icon = Icons.Rounded.DeleteOutline,
                label = "Borrar ROM",
                tint = OzColors.Error,
                modifier = nextFocusMod(),
                onClick = onDeleteLocal,
            )
        }
    }
}

/** Which detail actions a row shows: everything (portrait), play-time choices, or file management. */
private enum class DetailActionGroup { ALL, PLAY, MANAGE }

@Composable
private fun DetailActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = remember { RoundedCornerShape(9.dp) }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .clip(shape)
            .background(OzColors.SurfaceElevated.copy(alpha = 0.86f))
            .then(if (focused) Modifier.border(1.2.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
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
            text = label,
            style = OzTypography.meta.copy(fontSize = 10.sp),
            color = if (tint == OzColors.Error) OzColors.Error else OzColors.TextPrimary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SagaLinkBanner(
    sagaRef: SagaSummaryRef,
    saga: cl.gakuto.kizuna.sagas.SagaSnapshot?,
    gameId: String,
    onClick: () -> Unit,
) {
    val sagaAccent = ConsolePalette.parseHexColor(sagaRef.accentHex, OzColors.AccentPrimary)
    val accent = if (OzColors.isLightTheme) OzColors.AccentPrimary else sagaAccent
    val chronology = remember(saga) { saga?.let { SagaChronology.of(it.entries) } }
    // Only when the catalog links this exact game to an entry: never guessed from the title.
    val entry = remember(saga, gameId) { saga?.entries?.firstOrNull { it.gameId == gameId } }
    val position = remember(chronology, entry) {
        if (chronology == null || entry == null || entry.isExtra) null
        else chronology.dots.indexOfFirst { it.order == entry.order }.takeIf { it >= 0 }?.plus(1)
    }
    var focused by remember { mutableStateOf(false) }
    val focusProgress = ozFocusProgress(focused, "saga-link-focus")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ozFocusHalo(focusProgress, corner = 10.dp, accent = sagaAccent, scale = 1.02f, lift = 2.dp, glow = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(OzColors.SurfaceElevated.copy(alpha = if (OzColors.isLightTheme) 0.78f else 0.52f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Parte de la saga", style = OzTypography.hudTag, color = accent)
                Text(sagaRef.name, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
                val countLine = buildList {
                    if (position != null && chronology != null) add("${position}.º de ${chronology.dots.size} en la cronología")
                    add("${sagaRef.localOwnedCount} de ${sagaRef.totalCount} en tu bóveda")
                }.joinToString(" · ")
                Text(
                    countLine,
                    style = OzTypography.body.copy(fontSize = 12.sp),
                    color = OzColors.TextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cronología", style = OzTypography.meta.copy(fontSize = 10.sp), color = accent)
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (chronology != null && chronology.dots.isNotEmpty()) {
            SagaChronologyStrip(
                chronology = chronology,
                accent = accent,
                maxDots = 30,
                markerOrder = entry?.takeIf { !it.isExtra }?.order,
                markerColor = OzColors.TextPrimary,
                labelColor = OzColors.TextSecondary,
                hollowFill = OzColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth(),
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
                "Traducción al español",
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

/** Format only (e.g. "SFC"): what OZ knows before it can read the real file size. */
private fun romFormatLabel(game: GameEntity): String =
    game.virtualExtension.uppercase(Locale.ROOT).takeIf { it.isNotBlank() } ?: "Tamaño sin datos"

private fun resolveRomSizeLabel(
    context: Context,
    game: GameEntity,
    rememberedSource: cl.gakuto.kizuna.data.AuthorizedSource? = null,
): String {
    if (game.contentUri.isNullOrBlank()) {
        return cl.gakuto.kizuna.launch.StoredGameSize.beforeDownload(
            game.virtualExtension,
            rememberedSource,
            cl.gakuto.kizuna.launch.StoredGameSize::formatBytesCompact,
        )
    }
    val uriStr = game.contentUri
    if (!uriStr.isNullOrBlank()) {
        val stored = cl.gakuto.kizuna.launch.StoredGameSize.read(context.contentResolver, Uri.parse(uriStr))
        val effectiveSize = stored?.sizeBytes?.takeIf { it > 0L }
            ?: androidx.documentfile.provider.DocumentFile.fromSingleUri(context, Uri.parse(uriStr))?.length()
            ?: -1L
        if (effectiveSize > 0L) {
            val size = cl.gakuto.kizuna.launch.StoredGameSize.formatBytesCompact(effectiveSize)
            val ext = game.virtualExtension.uppercase(Locale.ROOT)
            return if (ext.isBlank()) size else "$size · $ext"
        }
    }
    return "Tamaño sin datos"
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
