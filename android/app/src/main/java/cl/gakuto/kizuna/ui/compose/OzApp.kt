@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package cl.gakuto.kizuna.ui.compose

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import cl.gakuto.kizuna.ui.compose.components.OzHudSearchField
import cl.gakuto.kizuna.ui.compose.components.OzHudTrigger
import cl.gakuto.kizuna.ui.compose.components.OzLandscapeHudPolicy
import cl.gakuto.kizuna.ui.compose.components.OzNavItem
import cl.gakuto.kizuna.ui.compose.components.OzNavStrip
import cl.gakuto.kizuna.ui.compose.components.OzSystemStatusCluster
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import cl.gakuto.kizuna.ui.InternetArchiveLoginActivity
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.SessionActivity
import cl.gakuto.kizuna.ui.compose.components.HylianSplashOverlay
import cl.gakuto.kizuna.ui.compose.components.OzActivityFloatingSheet
import cl.gakuto.kizuna.ui.compose.components.OzArtworkPicker
import cl.gakuto.kizuna.ui.compose.components.OzBrandEmblem
import cl.gakuto.kizuna.ui.compose.components.OzChamferShape
import cl.gakuto.kizuna.ui.compose.components.OzCollectionPicker
import cl.gakuto.kizuna.ui.compose.components.OzQuickLauncherModal
import cl.gakuto.kizuna.ui.compose.screens.OzCollectionScreen
import cl.gakuto.kizuna.ui.compose.components.OzOnboardingTutorial
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.components.ozNeonGlow
import cl.gakuto.kizuna.ui.compose.screens.CatalogHubScreen
import cl.gakuto.kizuna.ui.compose.screens.FtpConfigModal
import cl.gakuto.kizuna.ui.compose.screens.HylianExploreScreen
import cl.gakuto.kizuna.ui.compose.screens.HylianSettingsScreen
import cl.gakuto.kizuna.ui.compose.screens.MoodPickerDialog
import cl.gakuto.kizuna.ui.compose.screens.OzRetroArchSetupScreen
import cl.gakuto.kizuna.ui.compose.screens.OzHomeScreen
import cl.gakuto.kizuna.ui.compose.screens.OzLibraryScreen
import cl.gakuto.kizuna.ui.compose.screens.OzSearchAddScreen
import cl.gakuto.kizuna.ui.compose.screens.PcHubModal
import cl.gakuto.kizuna.ui.compose.screens.SagaDetailScreen
import cl.gakuto.kizuna.ui.compose.screens.SmartListDetailScreen
import cl.gakuto.kizuna.ui.compose.components.OzGameMenu
import cl.gakuto.kizuna.ui.compose.components.ozGameMenuActions
import cl.gakuto.kizuna.ui.compose.screens.FtpSendDialog
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.LocalOzStrings
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.ui.compose.theme.ozStringsFor
import cl.gakuto.kizuna.ui.compose.screens.GameDetailScreen as VaultGameDetailScreen

private sealed class TopDestination(val route: String, val label: String, val shortLabel: String) {
    object Home : TopDestination("home", "Inicio", "Inicio")
    object Library : TopDestination("library", "Bóveda", "Bóveda")
    object Collections : TopDestination("collections", "Colecciones", "Sagas")
    object Search : TopDestination("search", "Buscar", "Buscar")
}

private val dockDestinations = listOf(
    TopDestination.Home,
    TopDestination.Library,
    TopDestination.Collections,
    TopDestination.Search,
)

/** Shell layout dimensions (Spec §1.1 / §2.3). */
internal val OZ_LANDSCAPE_RAIL_WIDTH: Dp = 64.dp
internal val OZ_MOBILE_HEADER_HEIGHT: Dp = 48.dp
internal val OZ_CENTER_DOCK_HEIGHT: Dp = 58.dp
internal val OZ_CENTER_DOCK_EMBLEM: Dp = 50.dp
internal val OZ_DESKTOP_TOP_BAR_HEIGHT: Dp = 52.dp

/**
 * Responsive shell matrix (Spec §1.1):
 * - LANDSCAPE_HANDHELD: phone held horizontally → left rail only (no header, no bottom dock).
 * - DESKTOP_WIDE: tablets/desktop → console top bar, no dock.
 * - PORTRAIT_PHONE: thin header + bottom dock.
 */
internal fun resolveOzShellLayout(maxWidth: Dp, maxHeight: Dp): OzShellLayout = when {
    maxWidth > maxHeight && maxHeight < 540.dp -> OzShellLayout.LANDSCAPE_HANDHELD
    maxWidth >= 960.dp && maxHeight >= 540.dp -> OzShellLayout.DESKTOP_WIDE
    else -> OzShellLayout.PORTRAIT_PHONE
}

@Composable
fun OzApp(
    viewModel: OzViewModel,
    requestedRoute: String? = null,
    onRequestedRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showOnboarding by rememberSaveable { mutableStateOf(!viewModel.preferences.onboardingCompleted) }
    var searchFocusCommand by remember { mutableStateOf(0) }
    var activitySheetExpanded by remember { mutableStateOf(false) }

    // Global UI State for Overlays
    var quickMenuGame by remember { mutableStateOf<GameEntity?>(null) }
    var ftpSendGame by remember { mutableStateOf<GameEntity?>(null) }
    var artworkPickerGame by remember { mutableStateOf<GameEntity?>(null) }
    var collectionPickerGame by remember { mutableStateOf<GameEntity?>(null) }
    var showMoodPicker by remember { mutableStateOf(false) }
    var showFtpConfig by remember { mutableStateOf(false) }
    var showPcHub by remember { mutableStateOf(false) }
    var showQuickLauncher by remember { mutableStateOf(false) }

    val ftpJobs by viewModel.ftpJobs.collectAsStateWithLifecycle()
    val downloadUi by viewModel.downloadUi.collectAsStateWithLifecycle()
    val artworkSyncUi by viewModel.artworkSyncUi.collectAsStateWithLifecycle()
    val isApplyingPatch by viewModel.isApplyingPatch.collectAsStateWithLifecycle()
    val catalogPreparation by viewModel.catalogPreparation.collectAsStateWithLifecycle()
    val pcHubSseConnected by viewModel.pcHubSseConnected.collectAsStateWithLifecycle()
    val latestHubEvent by viewModel.latestHubEvent.collectAsStateWithLifecycle()
    val quickResumeHero by viewModel.quickResumeHero.collectAsStateWithLifecycle()
    val inlineDownloads by viewModel.inlineDownloads.collectAsStateWithLifecycle()
    val themeMode by viewModel.appThemeMode.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val ozStrings = remember(appLanguage) { ozStringsFor(appLanguage) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(requestedRoute) {
        if (!requestedRoute.isNullOrBlank()) {
            showSplash = false
            navController.navigateTop(requestedRoute)
            onRequestedRouteConsumed()
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    // NavHost is movable so rotating between portrait shell and landscape rail keeps screen state.
    val navHostContent = remember(navController, viewModel) {
        movableContentOf { hostModifier: Modifier ->
            OzNavHost(
                navController = navController,
                viewModel = viewModel,
                searchFocusCommand = searchFocusCommand,
                onStartGame = { quickMenuGame = it },
                onOpenFtpConfig = { showFtpConfig = true },
                modifier = hostModifier,
            )
        }
    }

    val onCenterOzAction: () -> Unit = {
        val hero = quickResumeHero
        if (hero != null) {
            startPlay(context, viewModel, hero.game)
        } else {
            showMoodPicker = true
        }
    }
    val openSettings: () -> Unit = { navController.navigateTop("settings") }
    val openPcHub: () -> Unit = { showPcHub = true }

    val activitySheet: @Composable () -> Unit = {
        OzActivityFloatingSheet(
            downloadUi = downloadUi,
            artworkSyncUi = artworkSyncUi,
            ftpJobs = ftpJobs,
            isApplyingPatch = isApplyingPatch,
            catalogPreparation = catalogPreparation,
            pcHubSseConnected = pcHubSseConnected,
            latestHubEvent = latestHubEvent,
            expanded = activitySheetExpanded,
            onToggleExpanded = { activitySheetExpanded = !activitySheetExpanded },
            onOpenFtpModal = { showFtpConfig = true },
            inlineDownloads = inlineDownloads,
            onOpenGame = { gameId ->
                activitySheetExpanded = false
                viewModel.openGame(gameId)
                navController.navigate("game/$gameId")
            },
            onCancelInlineDownload = { gameId -> viewModel.cancelInlineDownload(gameId) },
        )
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val rootKeyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val rootFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var handheldSearchExpanded by remember { mutableStateOf(false) }
    var handheldHudVisible by remember { mutableStateOf(false) }
    var leftShoulderTick by remember { mutableStateOf(0) }
    var rightShoulderTick by remember { mutableStateOf(0) }
    var hudTrigger by remember { mutableStateOf(OzHudTrigger.TOUCH) }
    var hudTriggerCount by remember { mutableStateOf(0) }
    var isLandscapeHandheld by remember { mutableStateOf(false) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(OzColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (showSplash) {
                    if (event.key in setOf(
                            Key.ButtonA,
                            Key.ButtonStart,
                            Key.Enter,
                            Key.DirectionCenter,
                            Key.Spacebar,
                            Key.ButtonB,
                            Key.Back,
                            Key.Escape,
                        )
                    ) {
                        showSplash = false
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.key == Key.ButtonSelect) {
                    showQuickLauncher = !showQuickLauncher
                    return@onPreviewKeyEvent true
                }
                if (OzLandscapeHudPolicy.isHudToggleKey(event.key)) {
                    if (isLandscapeHandheld) {
                        val next = !handheldHudVisible
                        hudTrigger = OzHudTrigger.TOUCH
                        hudTriggerCount += 1
                        handheldHudVisible = next
                        if (!next) handheldSearchExpanded = false
                        return@onPreviewKeyEvent true
                    }
                }
                when (event.key) {
                    Key.ButtonL1, Key.ButtonR1 -> {
                        val forward = event.key == Key.ButtonR1
                        val currentIndex = dockDestinations.indexOfFirst { it.route == currentRoute }.let { if (it >= 0) it else 0 }
                        val step = if (forward) 1 else -1
                        val targetIndex = (currentIndex + step + dockDestinations.size) % dockDestinations.size
                        navController.navigateTop(dockDestinations[targetIndex].route)
                        if (forward) rightShoulderTick += 1 else leftShoulderTick += 1
                        if (isLandscapeHandheld && !handheldSearchExpanded) {
                            hudTrigger = OzHudTrigger.SHOULDER
                            hudTriggerCount += 1
                            handheldHudVisible = true
                        }
                        true
                    }
                    Key.ButtonY -> {
                        navController.navigateTop(TopDestination.Search.route)
                        searchFocusCommand += 1
                        true
                    }
                    Key.ButtonB, Key.Back -> {
                        val backDecision = cl.gakuto.kizuna.ui.compose.components.SearchInputBackPolicy.decide(
                            isFieldFocused = cl.gakuto.kizuna.ui.compose.components.GamepadImeGuard.searchFieldFocused,
                            isImeVisible = isImeVisible,
                        )
                        when {
                            backDecision == cl.gakuto.kizuna.ui.compose.components.BackNavigationAction.DISMISS_IME_AND_CLEAR_FOCUS -> {
                                val customDismiss = cl.gakuto.kizuna.ui.compose.components.GamepadImeGuard.onDismissSearchInput
                                if (customDismiss != null) {
                                    customDismiss.invoke()
                                } else {
                                    rootKeyboardController?.hide()
                                    rootFocusManager.clearFocus(force = true)
                                }
                                true
                            }
                            handheldSearchExpanded -> { handheldSearchExpanded = false; true }
                            handheldHudVisible -> { handheldHudVisible = false; true }
                            quickMenuGame != null -> { quickMenuGame = null; true }
                            artworkPickerGame != null -> { artworkPickerGame = null; true }
                            collectionPickerGame != null -> { collectionPickerGame = null; true }
                            showMoodPicker -> { showMoodPicker = false; true }
                            showFtpConfig -> { showFtpConfig = false; true }
                            showPcHub -> { showPcHub = false; true }
                            showQuickLauncher -> { showQuickLauncher = false; true }
                            activitySheetExpanded -> { activitySheetExpanded = false; true }
                            else -> navController.popBackStack()
                        }
                    }
                    else -> false
                }
            },
    ) {
        // Dedicated landscape branch: fullscreen console content with auto-hidden HUD top bar.
        val shellLayout = resolveOzShellLayout(maxWidth, maxHeight)
        androidx.compose.runtime.SideEffect {
            isLandscapeHandheld = shellLayout == OzShellLayout.LANDSCAPE_HANDHELD
        }

        CompositionLocalProvider(
            LocalOzShellLayout provides shellLayout,
            LocalOzStrings provides ozStrings,
        ) {
            when (shellLayout) {
                OzShellLayout.LANDSCAPE_HANDHELD -> {
                    val catalogQuery by viewModel.catalogQuery.collectAsStateWithLifecycle()
                    LaunchedEffect(handheldHudVisible, handheldSearchExpanded, isImeVisible, themeMode, hudTriggerCount) {
                        if (handheldHudVisible && !handheldSearchExpanded && !isImeVisible) {
                            kotlinx.coroutines.delay(OzLandscapeHudPolicy.autoHideDelayMs(hudTrigger))
                            if (!handheldSearchExpanded && !isImeVisible) {
                                handheldHudVisible = false
                            }
                        }
                    }
                    LaunchedEffect(handheldHudVisible, handheldSearchExpanded, isImeVisible, currentRoute, themeMode) {
                        if (handheldHudVisible && !handheldSearchExpanded && !isImeVisible) {
                            kotlinx.coroutines.delay(4_000L)
                            if (!handheldSearchExpanded && !isImeVisible) {
                                handheldHudVisible = false
                            }
                        }
                    }
                    // Scroll-aware floating status pill (Context7 NestedScrollConnection + AnimatedVisibility pattern):
                    // retracts softly when scrolling down so covers and headers stay unobstructed.
                    var statusPillVisible by remember { mutableStateOf(true) }
                    LaunchedEffect(currentRoute) { statusPillVisible = true }
                    val statusPillScrollConnection = remember {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                when {
                                    available.y < -12f -> statusPillVisible = false
                                    available.y > 12f -> statusPillVisible = true
                                }
                                return Offset.Zero
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .nestedScroll(statusPillScrollConnection),
                    ) {
                        // Fullscreen 100% content layer
                        Column(Modifier.fillMaxSize()) {
                            navHostContent(Modifier.weight(1f).fillMaxWidth())
                            if (!isImeVisible) {
                                activitySheet()
                            }
                        }

                        // Tap outside the HUD top bar to retract immediately without swiping up
                        if (handheldHudVisible && !handheldSearchExpanded && !isImeVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 56.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        handheldHudVisible = false
                                    },
                            )
                        }

                        val routeHasOwnBack = currentRoute?.let { r ->
                            r.startsWith("game/") || r.startsWith("saga/") ||
                                r.startsWith("smart-list/") || r.startsWith("collection/") ||
                                r == "setup-retroarch"
                        } == true
                        AnimatedVisibility(
                            visible = !handheldHudVisible && !routeHasOwnBack && statusPillVisible,
                            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 },
                            exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 2 },
                            modifier = Modifier.align(Alignment.TopStart),
                        ) {
                            val stripShape = remember { RoundedCornerShape(999.dp) }
                            Row(
                                modifier = Modifier
                                    .padding(top = 10.dp, start = 10.dp)
                                    .clip(stripShape)
                                    .background(
                                        if (OzColors.isLightTheme) OzColors.Surface.copy(alpha = 0.72f)
                                        else OzColors.SurfaceElevated.copy(alpha = 0.58f),
                                    )
                                    .border(
                                        width = 0.5.dp,
                                        color = OzColors.Outline.copy(alpha = if (OzColors.isLightTheme) 0.25f else 0.18f),
                                        shape = stripShape,
                                    )
                                    .semantics { contentDescription = "Abrir menú superior de OZ" }
                                    .clickable {
                                        hudTrigger = OzHudTrigger.TOUCH
                                        hudTriggerCount += 1
                                        handheldHudVisible = true
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                OzBrandEmblem(size = 16.dp, circular = true, glow = false)
                                OzSystemStatusCluster()
                            }
                        }

                        // Discrete top-left tap target to pull the HUD back when the status pill is masked.
                        if (!handheldHudVisible && !routeHasOwnBack && !statusPillVisible) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(width = 140.dp, height = 22.dp)
                                    .semantics { contentDescription = "Mostrar barra superior de OZ" }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        statusPillVisible = true
                                        hudTrigger = OzHudTrigger.TOUCH
                                        hudTriggerCount += 1
                                        handheldHudVisible = true
                                    },
                            )
                        }

                        // Auto-hidden console top HUD overlay
                        AnimatedVisibility(
                            visible = handheldHudVisible,
                            enter = slideInVertically(tween(180)) { -it } + fadeIn(tween(180)),
                            exit = slideOutVertically(tween(150)) { -it } + fadeOut(tween(150)),
                            modifier = Modifier.align(Alignment.TopCenter),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        var dragSum = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { dragSum = 0f },
                                            onVerticalDrag = { _, dragAmount ->
                                                dragSum += dragAmount
                                                if (dragSum < -20.dp.toPx()) {
                                                    handheldSearchExpanded = false
                                                    handheldHudVisible = false
                                                }
                                            },
                                        )
                                    },
                            ) {
                                OzHandheldTopBar(
                                    navController = navController,
                                    leftShoulderTick = leftShoulderTick,
                                    rightShoulderTick = rightShoulderTick,
                                    sseConnected = pcHubSseConnected,
                                    themeMode = themeMode,
                                    searchExpanded = handheldSearchExpanded,
                                    searchQuery = catalogQuery,
                                    onToggleSearch = { next ->
                                        handheldSearchExpanded = next
                                    },
                                    onSearchQueryChange = { q ->
                                        viewModel.setCatalogQuery(q)
                                        if (q.isNotBlank() && currentRoute != TopDestination.Search.route) {
                                            navController.navigateTop(TopDestination.Search.route)
                                        }
                                    },
                                    onClearSearch = { viewModel.clearCatalogSearch() },
                                    onToggleTheme = {
                                        viewModel.setAppThemeMode(
                                            if (themeMode == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT,
                                        )
                                    },
                                    onOpenPcHub = {
                                        handheldSearchExpanded = false
                                        handheldHudVisible = false
                                        openPcHub()
                                    },
                                    onOpenSettings = {
                                        handheldSearchExpanded = false
                                        handheldHudVisible = false
                                        openSettings()
                                    },
                                    onDismissHud = {
                                        handheldSearchExpanded = false
                                        handheldHudVisible = false
                                    },
                                )
                            }
                        }
                    }
                }

                OzShellLayout.DESKTOP_WIDE -> {
                    Column(Modifier.fillMaxSize()) {
                        OzDesktopTopBar(
                            navController = navController,
                            sseConnected = pcHubSseConnected,
                            themeMode = themeMode,
                            onToggleTheme = {
                                viewModel.setAppThemeMode(
                                    if (themeMode == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT,
                                )
                            },
                            onOpenPcHub = openPcHub,
                            onOpenSettings = openSettings,
                        )
                        navHostContent(Modifier.weight(1f).fillMaxWidth())
                        activitySheet()
                    }
                }

                OzShellLayout.PORTRAIT_PHONE -> {
                    Column(Modifier.fillMaxSize()) {
                        val activeInlineDl = inlineDownloads.values.firstOrNull { it.active }
                        val activeInlinePct = activeInlineDl?.let {
                            if (it.total > 0L) ((it.downloaded * 100L) / it.total).toInt().coerceIn(0, 100) else null
                        }
                        OzMobileHeader(
                            sseConnected = pcHubSseConnected,
                            isSyncing = artworkSyncUi.running,
                            activeDownloadPercent = activeInlinePct,
                            hasActiveDownload = activeInlineDl != null,
                            onHome = { navController.navigateTop(TopDestination.Home.route) },
                            onOpenQuickLauncher = { showQuickLauncher = true },
                            onSync = { viewModel.syncAllArtwork(includePcHub = true) },
                            onOpenPcHub = openPcHub,
                            onOpenSettings = openSettings,
                        )
                        val swipeModifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(currentRoute) {
                                val currentIdx = dockDestinations.indexOfFirst { it.route == currentRoute }
                                if (currentIdx < 0) return@pointerInput
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                    onDragEnd = {
                                        val thresholdPx = 72.dp.toPx()
                                        if (totalDrag < -thresholdPx && currentIdx < dockDestinations.lastIndex) {
                                            navController.navigateTop(dockDestinations[currentIdx + 1].route)
                                        } else if (totalDrag > thresholdPx && currentIdx > 0) {
                                            navController.navigateTop(dockDestinations[currentIdx - 1].route)
                                        }
                                        totalDrag = 0f
                                    },
                                )
                            }
                        navHostContent(swipeModifier)
                        activitySheet()
                        OzCenterDock(
                            navController = navController,
                            leftShoulderTick = leftShoulderTick,
                            rightShoulderTick = rightShoulderTick,
                            onCenterOzAction = onCenterOzAction,
                        )
                    }
                }
            }

            // Game menu: START on a card or the hero, "⋮" or a long press on touch.
            quickMenuGame?.let { game ->
                val favorites by viewModel.favorites.collectAsStateWithLifecycle()
                val isFavorite = favorites.any { it.id == game.id }
                val close = { quickMenuGame = null }
                OzGameMenu(
                    game = game,
                    preferences = viewModel.preferences,
                    actions = ozGameMenuActions(
                        game = game,
                        isFavorite = isFavorite,
                        onPlay = {
                            close()
                            startPlay(context, viewModel, game)
                        },
                        onDownloadOnly = {
                            close()
                            viewModel.startInlineDownload(
                                game = game,
                                autoLaunchWhenReady = false,
                                onNeedsFolderFallback = {
                                    context.startActivity(
                                        Intent(context, cl.gakuto.kizuna.launch.SessionActivity::class.java)
                                            .putExtra(cl.gakuto.kizuna.launch.SessionActivity.EXTRA_GAME_ID, game.id),
                                    )
                                },
                                onAutoLaunch = {},
                            )
                        },
                        onOpenDetails = { close(); viewModel.openGame(game.id); navController.navigate("game/${game.id}") },
                        onToggleFavorite = { viewModel.toggleFavorite(game.id) },
                        onCollection = { close(); collectionPickerGame = game },
                        onArtwork = { close(); artworkPickerGame = game },
                        onSendFtp = { close(); ftpSendGame = game },
                    ),
                    onDismiss = close,
                )
            }
            ftpSendGame?.let { game ->
                FtpSendDialog(
                    game = game,
                    viewModel = viewModel,
                    usePatched = false,
                    onDismiss = { ftpSendGame = null },
                    onOpenConfig = { ftpSendGame = null; showFtpConfig = true },
                )
            }

            if (artworkPickerGame != null) {
                OzArtworkPicker(game = artworkPickerGame!!, viewModel = viewModel, visible = true, onDismiss = { artworkPickerGame = null })
            }
            if (collectionPickerGame != null) {
                OzCollectionPicker(game = collectionPickerGame!!, viewModel = viewModel, visible = true, onDismiss = { collectionPickerGame = null })
            }
            MoodPickerDialog(
                visible = showMoodPicker,
                viewModel = viewModel,
                onDismiss = { showMoodPicker = false },
                onPlayGame = { g -> startPlay(context, viewModel, g) },
                onOpenGameDetail = { id ->
                    viewModel.openGame(id)
                    navController.navigate("game/$id")
                },
            )
            if (showFtpConfig) {
                FtpConfigModal(viewModel = viewModel, onDismiss = { showFtpConfig = false })
            }
            if (showPcHub) {
                PcHubModal(
                    viewModel = viewModel,
                    onDismiss = { showPcHub = false },
                    onOpenCatalogQuery = { query ->
                        viewModel.setCatalogQuery(query)
                        navController.navigateTop(TopDestination.Search.route)
                    },
                )
            }
            OzQuickLauncherModal(
                visible = showQuickLauncher,
                viewModel = viewModel,
                onDismiss = { showQuickLauncher = false },
                onPlayGame = { g -> startPlay(context, viewModel, g) },
                onOpenGameDetail = { id ->
                    viewModel.openGame(id)
                    navController.navigate("game/$id")
                },
            )

            if (!showSplash && showOnboarding) {
                OzOnboardingTutorial(
                    onFinish = {
                        viewModel.preferences.onboardingCompleted = true
                        viewModel.preferences.onboardingStep = 0
                        showOnboarding = false
                    },
                    initialStep = remember { viewModel.preferences.onboardingStep },
                    onStepChange = { viewModel.preferences.onboardingStep = it },
                    initialSteamGridKey = viewModel.preferences.steamGridDbApiKey,
                    onSaveSteamGridKey = { key -> viewModel.preferences.steamGridDbApiKey = key },
                    onOpenInternetArchiveLogin = {
                        runCatching {
                            context.startActivity(
                                Intent(context, InternetArchiveLoginActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }

            HylianSplashOverlay(
                visible = showSplash,
                onDismiss = { showSplash = false },
            )
        }
    }
}

@Composable
private fun OzNavHost(
    navController: NavHostController,
    viewModel: OzViewModel,
    searchFocusCommand: Int,
    onStartGame: (GameEntity) -> Unit,
    onOpenFtpConfig: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launchRetroArch: (GameEntity) -> Unit = { g -> startPlay(context, viewModel, g) }
    NavHost(
        navController = navController,
        startDestination = TopDestination.Home.route,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(170))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200))
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(160)) + scaleOut(targetScale = 0.97f, animationSpec = tween(160))
        },
    ) {
        composable(TopDestination.Home.route) {
            OzHomeScreen(
                viewModel = viewModel,
                onLaunchGame = launchRetroArch,
                onOpenGame = { id -> viewModel.openGame(id); navController.navigate("game/$id") },
                onStartGameMenu = onStartGame,
                onOpenLibraryPlatform = { sysId ->
                    viewModel.setLibraryPlatform(sysId.takeIf { it.isNotBlank() })
                    navController.navigateTop(TopDestination.Library.route)
                },
                onOpenExplore = { navController.navigateTop(TopDestination.Collections.route) },
                onOpenSearch = { navController.navigateTop(TopDestination.Search.route) },
            )
        }
        composable(TopDestination.Library.route) {
            OzLibraryScreen(
                viewModel = viewModel,
                onOpenGame = { id -> viewModel.openGame(id); navController.navigate("game/$id") },
                onStartGameMenu = onStartGame,
                onOpenSettings = { navController.navigateTop("settings") },
            )
        }
        composable(TopDestination.Collections.route) {
            HylianExploreScreen(
                viewModel = viewModel,
                onOpenSaga = { sagaId -> navController.navigate("saga/$sagaId") },
                onOpenSystemCollection = { colId ->
                    viewModel.openCollection(colId)
                    navController.navigate("collection/$colId")
                },
                onOpenFullCatalog = { navController.navigate("catalog") },
                onOpenFullLibrary = { navController.navigateTop(TopDestination.Library.route) },
            )
        }
        composable(TopDestination.Search.route) {
            OzSearchAddScreen(
                viewModel = viewModel,
                focusCommand = searchFocusCommand,
                onOpenGame = { id -> viewModel.openGame(id); navController.navigate("game/$id") },
                onStartGameMenu = onStartGame,
                onOpenFullCatalog = { navController.navigate("catalog") },
            )
        }
        composable("settings") {
            HylianSettingsScreen(
                viewModel = viewModel,
                onOpenFtpConfig = onOpenFtpConfig,
                onOpenRetroArchSetup = { navController.navigate("setup-retroarch") },
            )
        }
        composable("setup-retroarch") {
            OzRetroArchSetupScreen(onBack = navController::popBackStack)
        }
        composable("saga/{id}") { entry ->
            val sagaId = entry.arguments?.getString("id").orEmpty()
            SagaDetailScreen(
                viewModel = viewModel,
                sagaId = sagaId,
                onBack = navController::popBackStack,
                onOpenGame = { gameId -> viewModel.openGame(gameId); navController.navigate("game/$gameId") },
                onPlayGame = launchRetroArch,
                onOpenCatalogSearch = { query ->
                    viewModel.setCatalogPlatformFilter("")
                    viewModel.setCatalogQuery(query)
                    navController.navigateTop(TopDestination.Search.route)
                },
            )
        }
        composable("catalog") {
            CatalogHubScreen(
                viewModel = viewModel,
                onOpenGame = { id -> viewModel.openGame(id); navController.navigate("game/$id") },
                onPlayGame = launchRetroArch,
                onOpenCollection = { id -> viewModel.openCollection(id); navController.navigate("collection/$id") },
                onOpenSmartList = { listId -> navController.navigate("smart-list/$listId") },
            )
        }
        composable("smart-list/{id}") { entry ->
            val listId = entry.arguments?.getString("id").orEmpty()
            SmartListDetailScreen(
                viewModel = viewModel,
                listId = listId,
                onBack = navController::popBackStack,
                onGame = { id -> viewModel.openGame(id); navController.navigate("game/$id") },
                onStartGame = onStartGame,
            )
        }
        composable("collection/{id}") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            LaunchedEffect(id) { viewModel.openCollection(id) }
            OzCollectionScreen(
                viewModel = viewModel,
                onBack = navController::popBackStack,
                onOpenGame = { gid -> viewModel.openGame(gid); navController.navigate("game/$gid") },
                onStartGameMenu = onStartGame,
            )
        }
        composable("game/{id}") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            VaultGameDetailScreen(
                viewModel = viewModel,
                gameId = id,
                onBack = navController::popBackStack,
                onOpenSaga = { sagaId -> navController.navigate("saga/$sagaId") },
            )
        }
    }
}

private fun NavHostController.navigateTop(route: String) {
    navigate(route) { popUpTo(graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
}

/**
 * Landscape handheld rail (64dp): Quick Resume emblem on top, 4 sections centered,
 * PC Hub + Settings at the bottom. No top header, no bottom dock → full height for content.
 */
@Composable
private fun OzLandscapeRail(
    navController: NavHostController,
    sseConnected: Boolean,
    onCenterOzAction: () -> Unit,
    onOpenPcHub: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination

    Column(
        modifier = Modifier
            .width(OZ_LANDSCAPE_RAIL_WIDTH)
            .fillMaxHeight()
            .background(OzColors.Surface.copy(alpha = 0.96f))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OzBrandEmblem(
            size = 40.dp,
            circular = true,
            glow = true,
            onClick = onCenterOzAction,
            contentDescription = "Quick Resume",
        )
        Spacer(Modifier.weight(1f))
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            dockDestinations.forEach { destination ->
                val selected = current?.hierarchy?.any { it.route == destination.route } == true
                OzRailItem(
                    destination = destination,
                    selected = selected,
                    onClick = { navController.navigateTop(destination.route) },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        OzPcHubButton(sseConnected = sseConnected, onClick = onOpenPcHub, size = 36.dp)
        Spacer(Modifier.height(4.dp))
        OzSettingsButton(onClick = onOpenSettings, size = 36.dp)
    }
}

@Composable
private fun OzRailItem(
    destination: TopDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused
    val shadowTone = if (OzColors.isLightTheme) OzColors.AccentPrimary else OzColors.AccentSecondary
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(OZ_LANDSCAPE_RAIL_WIDTH)
            .height(44.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = 24.dp)
                    .then(
                        if (active) Modifier.ozNeonGlow(shadowTone, radius = 14.dp, alpha = if (selected) 0.50f else 0.30f)
                        else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OzNavGlyph(destination.route, active, glyphSize = 18.dp)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = destination.shortLabel.uppercase(),
                style = OzTypography.hudTag.copy(
                    fontSize = 8.5.sp,
                    letterSpacing = 0.6.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (active) OzColors.AccentPrimary else OzColors.TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Vector PC Hub button: clean Canvas monitor + SSE status dot (zero idle wireframe border). */
@Composable
private fun OzPcHubButton(
    sseConnected: Boolean,
    onClick: () -> Unit,
    size: Dp,
    bordered: Boolean = true,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> OzColors.AccentPrimary.copy(alpha = 0.16f)
        bordered -> if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.72f) else OzColors.SurfaceElevated.copy(alpha = 0.88f)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = maxOf(size, 48.dp), minHeight = maxOf(size, 48.dp))
            .semantics {
                contentDescription = if (sseConnected) "PC Hub conectado" else "PC Hub desconectado"
            }
            .clip(shape)
            .background(bg)
            .then(if (focused) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        OzMonitorGlyph(
            tint = if (sseConnected) OzColors.AccentPrimary else OzColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .size(6.5.dp)
                .clip(CircleShape)
                .background(if (sseConnected) OzColors.Positive else OzColors.TextSecondary.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun OzSettingsButton(
    onClick: () -> Unit,
    size: Dp,
    bordered: Boolean = true,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> OzColors.AccentPrimary.copy(alpha = 0.16f)
        bordered -> if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.72f) else OzColors.SurfaceElevated.copy(alpha = 0.88f)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = maxOf(size, 48.dp), minHeight = maxOf(size, 48.dp))
            .clip(shape)
            .background(bg)
            .then(if (focused) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "Ajustes",
            tint = OzColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun OzMonitorGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sw = 1.7.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.08f, size.height * 0.14f),
            size = Size(size.width * 0.84f, size.height * 0.56f),
            cornerRadius = CornerRadius(1.6.dp.toPx()),
            style = stroke,
        )
        drawLine(tint, Offset(size.width * 0.5f, size.height * 0.70f), Offset(size.width * 0.5f, size.height * 0.84f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.30f, size.height * 0.88f), Offset(size.width * 0.70f, size.height * 0.88f), sw, StrokeCap.Round)
    }
}

/** Clean Canvas sun / moon glyph for the desktop theme toggle (zero emojis). */
@Composable
private fun OzThemeGlyph(light: Boolean, tint: Color, background: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        if (light) {
            val sw = 1.6.dp.toPx()
            drawCircle(tint, radius = size.minDimension * 0.2f, center = c, style = Stroke(width = sw))
            repeat(8) { i ->
                val angle = Math.toRadians(i * 45.0)
                val inner = size.minDimension * 0.32f
                val outer = size.minDimension * 0.46f
                val cos = kotlin.math.cos(angle).toFloat()
                val sin = kotlin.math.sin(angle).toFloat()
                drawLine(tint, Offset(c.x + cos * inner, c.y + sin * inner), Offset(c.x + cos * outer, c.y + sin * outer), sw, StrokeCap.Round)
            }
        } else {
            val r = size.minDimension * 0.36f
            drawCircle(tint, radius = r, center = c)
            drawCircle(background, radius = r * 0.86f, center = Offset(c.x + r * 0.45f, c.y - r * 0.32f))
        }
    }
}

/**
 * Portrait mobile header (~48dp) per docs/mockups/:
 * Left: OzBrandEmblem + "R E T R O R O M" / "PLAY. PRESERVE. REMEMBER."
 * Right: chamfered 34dp module with vector PC Hub monitor (+ SSE dot) and Settings.
 */
@Composable
private fun OzSyncButton(
    isSyncing: Boolean,
    onClick: () -> Unit,
    size: Dp,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused || isSyncing -> OzColors.AccentPrimary.copy(alpha = 0.16f)
        else -> if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.72f) else OzColors.SurfaceElevated.copy(alpha = 0.88f)
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = maxOf(size, 48.dp), minHeight = maxOf(size, 48.dp))
            .clip(shape)
            .background(bg)
            .then(if (focused) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Sincronizar carátulas",
            tint = if (isSyncing) OzColors.AccentPrimary else OzColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun OzMobileHeader(
    sseConnected: Boolean,
    isSyncing: Boolean,
    activeDownloadPercent: Int? = null,
    hasActiveDownload: Boolean = false,
    onHome: () -> Unit,
    onOpenQuickLauncher: () -> Unit = {},
    onSync: () -> Unit,
    onOpenPcHub: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val capsuleShape = remember { RoundedCornerShape(18.dp) }
    val brandShape = remember { RoundedCornerShape(12.dp) }
    val isLight = OzColors.isLightTheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(OzColors.Bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = OZ_MOBILE_HEADER_HEIGHT)
                .clip(capsuleShape)
                .background(
                    if (isLight) OzColors.Surface.copy(alpha = 0.94f)
                    else OzColors.PanelRaised.copy(alpha = 0.88f),
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isLight) 0.45f else 0.18f),
                            OzColors.AccentPrimary.copy(alpha = 0.28f),
                        ),
                    ),
                    capsuleShape,
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(brandShape)
                    .clickable(onClick = onHome)
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(brandShape)
                        .background(
                            if (isLight) OzColors.LightLilacWash.copy(alpha = 0.72f)
                            else OzColors.SurfaceElevated.copy(alpha = 0.92f),
                        )
                        .border(0.8.dp, OzColors.AccentPrimary.copy(alpha = 0.35f), brandShape),
                    contentAlignment = Alignment.Center,
                ) {
                    OzBrandEmblem(size = 24.dp, circular = true, glow = true)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OZ RETROROM",
                        style = OzTypography.tileTitle.copy(letterSpacing = 1.4.sp, fontSize = 12.5.sp),
                        color = OzColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = if (hasActiveDownload) {
                            "DESCARGANDO${activeDownloadPercent?.let { " · $it%" }.orEmpty()}"
                        } else {
                            "PLAY. PRESERVE. REMEMBER."
                        },
                        style = OzTypography.hudTag.copy(fontSize = 9.5.sp, letterSpacing = 0.25.sp),
                        color = if (hasActiveDownload) OzColors.Positive else OzColors.AccentPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OzSyncButton(isSyncing = isSyncing, onClick = onSync, size = 34.dp)
                OzPcHubButton(sseConnected = sseConnected, onClick = onOpenPcHub, size = 34.dp, bordered = true)
                OzSettingsButton(onClick = onOpenSettings, size = 34.dp, bordered = true)
            }
        }
    }
}

/**
 * Wide/Desktop console top bar (52dp) — no bottom dock on desktop viewports.
 */
@Composable
private fun OzHandheldTopBar(
    navController: NavHostController,
    leftShoulderTick: Int,
    rightShoulderTick: Int,
    sseConnected: Boolean,
    themeMode: AppThemeMode,
    searchExpanded: Boolean,
    searchQuery: String,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenPcHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissHud: () -> Unit = {},
) {
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination
    val navDests = remember { dockDestinations.filter { it.route != TopDestination.Search.route } }
    val navItems = remember(navDests) {
        navDests.map { dest ->
            val icon = when (dest.route) {
                TopDestination.Home.route -> Icons.Rounded.Home
                TopDestination.Library.route -> Icons.Rounded.LocalLibrary
                TopDestination.Collections.route -> Icons.Rounded.AutoStories
                else -> Icons.Rounded.Search
            }
            OzNavItem(key = dest.route, label = dest.shortLabel, icon = icon)
        }
    }
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val searchFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(OzColors.Surface.copy(alpha = 0.96f))
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        // Left zone: compact OZ brand emblem + Switch/Steam Deck system status cluster (HH:mm · Wi-Fi · Battery)
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = "Inicio OZ Retro ROM" }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        navController.navigateTop(TopDestination.Home.route)
                        onDismissHud()
                    },
                contentAlignment = Alignment.Center,
            ) {
                OzBrandEmblem(size = 26.dp)
            }
            if (!searchExpanded) {
                OzSystemStatusCluster()
            }
        }

        // Center zone: balanced console navigation pill (or expanded search field)
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(pillShape)
                .background(
                    if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.78f)
                    else OzColors.SurfaceElevated.copy(alpha = 0.90f),
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (searchExpanded) {
                OzHudSearchField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Buscar juegos o consolas…",
                    height = 40.dp,
                    focusRequester = searchFocusRequester,
                    onClear = {
                        onClearSearch()
                        onToggleSearch(false)
                    },
                    modifier = Modifier.widthIn(min = 240.dp, max = 380.dp),
                )
            } else {
                OzNavStrip(
                    items = navItems,
                    selectedIndex = navDests.indexOfFirst { dest -> current?.hierarchy?.any { it.route == dest.route } == true },
                    onSelect = { index -> navController.navigateTop(navDests[index].route) },
                    leftShoulderTick = leftShoulderTick,
                    rightShoulderTick = rightShoulderTick,
                )
            }

            // Expandable Search (magnifying glass) icon inside the centered pill
            var searchBtnFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = if (searchExpanded) "Cerrar buscador" else "Buscar" }
                    .clip(pillShape)
                    .background(
                        when {
                            searchExpanded -> OzColors.AccentPrimary.copy(alpha = if (OzColors.isLightTheme) 0.18f else 0.24f)
                            searchBtnFocused -> OzColors.Surface.copy(alpha = 0.85f)
                            else -> Color.Transparent
                        },
                    )
                    .then(
                        if (searchBtnFocused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), pillShape) else Modifier,
                    )
                    .onFocusChanged { searchBtnFocused = it.isFocused }
                    .clickable { onToggleSearch(!searchExpanded) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (searchExpanded || searchBtnFocused) OzColors.AccentPrimary else OzColors.TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Right zone: system actions (PC Hub, Theme, Settings) anchored cleanly
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OzPcHubButton(sseConnected = sseConnected, onClick = onOpenPcHub, size = 48.dp)
            var themeFocused by remember { mutableStateOf(false) }
            val toggleShape = remember { RoundedCornerShape(10.dp) }
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = "Cambiar tema" }
                    .clip(toggleShape)
                    .background(if (themeFocused) OzColors.SurfaceElevated else Color.Transparent)
                    .then(if (themeFocused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), toggleShape) else Modifier)
                    .onFocusChanged { themeFocused = it.isFocused }
                    .clickable(onClick = onToggleTheme),
                contentAlignment = Alignment.Center,
            ) {
                OzThemeGlyph(
                    light = themeMode == AppThemeMode.LIGHT,
                    tint = OzColors.AccentPrimary,
                    background = OzColors.Bg,
                    modifier = Modifier.size(18.dp),
                )
            }
            OzSettingsButton(onClick = onOpenSettings, size = 48.dp)
        }
    }
}

@Composable
private fun OzDesktopTopBar(
    navController: NavHostController,
    sseConnected: Boolean,
    themeMode: AppThemeMode,
    onToggleTheme: () -> Unit,
    onOpenPcHub: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(OZ_DESKTOP_TOP_BAR_HEIGHT)
                .background(OzColors.Surface.copy(alpha = 0.96f))
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.clickable { navController.navigateTop(TopDestination.Home.route) },
            ) {
                OzBrandEmblem(size = 32.dp)
                Column {
                    Text("R E T R O R O M", style = OzTypography.tileTitle.copy(letterSpacing = 2.sp), color = OzColors.TextPrimary)
                    Text("PLAY. PRESERVE. REMEMBER.", style = OzTypography.hudTag.copy(fontSize = 8.5.sp), color = OzColors.AccentPrimary)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                dockDestinations.forEach { dest ->
                    val selected = current?.hierarchy?.any { it.route == dest.route } == true
                    val shape = remember { OzChamferShape(6.dp) }
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .then(if (selected) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 8.dp, alpha = 0.24f) else Modifier)
                            .clip(shape)
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(
                                        listOf(OzColors.AccentPrimary.copy(alpha = 0.08f), OzColors.AccentSecondary.copy(alpha = 0.24f)),
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(OzColors.Bg.copy(alpha = 0.5f), OzColors.Bg.copy(alpha = 0.5f)))
                                },
                            )
                            .border(1.dp, ozHudBorderBrush(if (selected) 0.95f else 0.32f), shape)
                            .clickable { navController.navigateTop(dest.route) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OzNavGlyph(dest.route, selected, glyphSize = 16.dp)
                            Text(
                                text = dest.label.uppercase(),
                                style = OzTypography.hudTag.copy(fontSize = 11.sp),
                                color = if (selected) OzColors.TextPrimary else OzColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OzPcHubButton(sseConnected = sseConnected, onClick = onOpenPcHub, size = 36.dp)
                val toggleShape = remember { OzChamferShape(6.dp) }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(toggleShape)
                        .background(OzColors.Bg.copy(alpha = 0.6f))
                        .border(1.dp, ozHudBorderBrush(0.32f), toggleShape)
                        .clickable(onClick = onToggleTheme),
                    contentAlignment = Alignment.Center,
                ) {
                    OzThemeGlyph(
                        light = themeMode == AppThemeMode.LIGHT,
                        tint = OzColors.AccentPrimary,
                        background = OzColors.Bg,
                        modifier = Modifier.size(18.dp),
                    )
                }
                OzSettingsButton(onClick = onOpenSettings, size = 36.dp)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ozHudBorderBrush(0.45f)),
        )
    }
}

/**
 * Compact portrait bottom dock (58dp): 1dp gradient top line, 4 compact chamfered tabs
 * and an elevated 50dp glowing OzBrandEmblem at the center (Quick Resume).
 */
@Composable
private fun OzCenterDock(
    navController: NavHostController,
    leftShoulderTick: Int,
    rightShoulderTick: Int,
    onCenterOzAction: () -> Unit,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination
    val items = remember(dockDestinations) {
        dockDestinations.map { dest ->
            val icon = when (dest.route) {
                TopDestination.Home.route -> Icons.Rounded.Home
                TopDestination.Library.route -> Icons.Rounded.LocalLibrary
                TopDestination.Collections.route -> Icons.Rounded.AutoStories
                else -> Icons.Rounded.Search
            }
            OzNavItem(key = dest.route, label = dest.shortLabel, icon = icon)
        }
    }
    val selectedIndex = dockDestinations.indexOfFirst { dest -> current?.hierarchy?.any { it.route == dest.route } == true }

    val dockShape = remember { RoundedCornerShape(24.dp) }
    val isLight = OzColors.isLightTheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(OzColors.Bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(OZ_CENTER_DOCK_HEIGHT)
                .then(
                    if (!isLight) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 14.dp, alpha = 0.16f)
                    else Modifier,
                )
                .clip(dockShape)
                .background(
                    if (isLight) OzColors.Surface.copy(alpha = 0.95f)
                    else OzColors.PanelRaised.copy(alpha = 0.90f),
                )
                .border(
                    1.1.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isLight) 0.50f else 0.20f),
                            OzColors.AccentPrimary.copy(alpha = 0.36f),
                        ),
                    ),
                    dockShape,
                ),
        ) {
            OzNavStrip(
                items = items,
                selectedIndex = selectedIndex,
                onSelect = { index -> navController.navigateTop(dockDestinations[index].route) },
                labelsBelow = true,
                leftShoulderTick = leftShoulderTick,
                rightShoulderTick = rightShoulderTick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun OzDockTabItem(
    destination: TopDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "oz-dock-focus")
    val active = selected || focused
    // Pure purple drop-shadow selection (zero enclosing box, zero grey square press ripple)
    val shadowTone = if (OzColors.isLightTheme) OzColors.AccentPrimary else OzColors.AccentSecondary
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.then(
                if (active) Modifier.ozNeonGlow(shadowTone, radius = 16.dp, alpha = if (selected) 0.48f else 0.30f)
                else Modifier,
            ),
        ) {
            OzNavGlyph(destination.route, active, glyphSize = 19.dp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = destination.shortLabel.uppercase(),
                style = OzTypography.hudTag.copy(
                    fontSize = 9.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (active) OzColors.AccentPrimary else OzColors.TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun OzNavGlyph(route: String, active: Boolean, glyphSize: Dp = 20.dp) {
    val tint = if (active) OzColors.AccentPrimary else OzColors.TextSecondary
    val icon = when (route) {
        TopDestination.Home.route -> Icons.Rounded.Home
        TopDestination.Library.route -> Icons.Rounded.LocalLibrary
        TopDestination.Collections.route -> Icons.Rounded.AutoStories
        else -> Icons.Rounded.Search
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(glyphSize + 2.dp),
    )
}
