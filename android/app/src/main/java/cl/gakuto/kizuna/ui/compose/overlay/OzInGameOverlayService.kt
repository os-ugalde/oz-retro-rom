package cl.gakuto.kizuna.ui.compose.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import cl.gakuto.kizuna.OzApplication
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.hub.HubSyncRepository
import cl.gakuto.kizuna.launch.LiveShaderOption
import cl.gakuto.kizuna.launch.RetroArchConfigBuilder
import cl.gakuto.kizuna.launch.RetroArchManager
import cl.gakuto.kizuna.launch.RetroShaderPreset
import cl.gakuto.kizuna.ui.MainActivity
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Native Android floating `TYPE_APPLICATION_OVERLAY` Compose HUD service that sits
 * cleanly on top of RetroArch during gameplay without killing the emulator process.
 *
 * Gamepad & focus contract:
 * - Collapsed: uses `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL` so RetroArch retains
 *   full gamepad/touch input and window transparency is never disrupted.
 * - Expanded: acquires window focus so D-Pad, `A`, `L1`/`R1` (tab cycle), and `B`/`Mode`
 *   (resume) work immediately on GameSir X5 Lite and standard Android gamepads.
 * - Toggling via shortcut/notification uses [ACTION_TOGGLE] ([toggle]).
 */
class OzInGameOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var rootView: OverlayDragFrame? = null
    private var composeView: ComposeView? = null
    private var expanded = MutableStateFlow(false)
    private val touchTick = MutableStateFlow(0L)
    private val dragging = MutableStateFlow(false)
    private var buttonX = 0
    private var buttonY = 0
    private var snapAnimator: android.animation.ValueAnimator? = null
    private var activeRomBaseName: String = ""
    private val lastUdpDispatchMs = mutableMapOf<OzOverlayAction, Long>()
    private val uiState = MutableStateFlow(OzInGameOverlayState())
    private val activeAchievementToast = MutableStateFlow<OzAchievementToastUi?>(null)
    private var achievementToastJob: kotlinx.coroutines.Job? = null
    private val udpClient = DefaultRetroArchUdpClient()
    private val coordinator = OverlayCommandCoordinator(udpClient)
    private var shaderApplyJob: kotlinx.coroutines.Job? = null
    private val prefs: AppPreferences by lazy { AppPreferences(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        restorePersistedSettings()
    }

    private fun restorePersistedSettings() {
        uiState.update {
            it.copy(
                backdropOpacity = prefs.overlayBackdropOpacity,
                autoPauseOnMenu = prefs.overlayAutoPause,
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null intent means Android restarted a killed service: there is no session to show,
        // so don't bring back a "ghost" button with made-up data.
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                if (composeView != null) {
                    setExpanded(!expanded.value)
                } else {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_SHOW_ACHIEVEMENT -> {
                val title = intent.getStringExtra(EXTRA_ACH_TITLE)?.trim().orEmpty()
                if (title.isNotBlank()) {
                    showAchievementToast(
                        OzAchievementToastUi(
                            title = title,
                            points = intent.getIntExtra(EXTRA_ACH_POINTS, 0),
                            gameTitle = intent.getStringExtra(EXTRA_GAME_TITLE)?.takeIf { it.isNotBlank() }
                                ?: uiState.value.gameTitle,
                            badgeUrl = intent.getStringExtra(EXTRA_ACH_BADGE_URL)?.takeIf { it.isNotBlank() },
                            hardcore = intent.getBooleanExtra(EXTRA_ACH_HARDCORE, true),
                        ),
                    )
                }
                return START_NOT_STICKY
            }
        }

        if (!canDrawOverlays(this)) {
            Log.w(TAG, "overlay permission missing; stopping")
            stopSelf()
            return START_NOT_STICKY
        }

        val gameId = intent?.getStringExtra(EXTRA_GAME_ID).orEmpty()
        val gameTitle = intent?.getStringExtra(EXTRA_GAME_TITLE)?.takeIf { it.isNotBlank() } ?: "Sesión RetroArch"
        val systemId = intent?.getStringExtra(EXTRA_SYSTEM_ID).orEmpty().ifBlank { "snes" }
        val coreName = intent?.getStringExtra(EXTRA_CORE_NAME).orEmpty().ifBlank { "libretro" }
        intent?.getStringExtra(EXTRA_ROM_BASE_NAME)?.takeIf { it.isNotBlank() }?.let { activeRomBaseName = it }
        val resolvedVideo = prefs.resolveVideoProfile(gameId, systemId)
        val shaderLabel = intent?.getStringExtra(EXTRA_SHADER_LABEL)?.takeIf { it.isNotBlank() }
            ?: resolvedVideo.shaderLabel
        val aspectLabel = intent?.getStringExtra(EXTRA_ASPECT_LABEL)?.takeIf { it.isNotBlank() }
            ?: resolvedVideo.aspect.label

        val dataDir = intent?.getStringExtra(EXTRA_RETROARCH_DATA_DIR).orEmpty()
        val extRoot = Environment.getExternalStorageDirectory().absolutePath
        val fileExists: (String) -> Boolean = { path -> runCatching { File(path).isFile }.getOrDefault(false) }
        val corePreset = RetroArchConfigBuilder.corePresetPath(
            extRoot,
            coreName,
        ).takeIf(fileExists)
        val liveShaders = if (dataDir.isBlank() && corePreset == null) {
            emptyList()
        } else {
            RetroArchConfigBuilder.liveShaderOptions(
                dataDir = dataDir,
                corePresetPath = corePreset,
                externalStorageRoot = extRoot,
                fileExists = fileExists,
            )
        }
        val (sw, sh) = screenSize()

        uiState.update {
            val sameSession = gameId.isNotBlank() && it.gameId == gameId
            it.copy(
                liveShaders = liveShaders,
                activeLiveShaderId = if (sameSession) it.activeLiveShaderId else null,
                buttonOnLeft = prefs.overlayButtonOnLeftFor(sw > sh),
                gameId = gameId,
                gameTitle = gameTitle,
                systemId = systemId,
                coreName = coreName,
                activeShaderLabel = shaderLabel,
                activeAspectLabel = aspectLabel,
                shaderApplyMessage = "",
                statusBanner = null,
            )
        }
        refreshSaveSlotsFromDisk(coreName)

        // Per-game override files are only read if RetroArch's config dir is the one OZ writes to,
        // so the reliable path is the official SET_SHADER network command once the game runs.
        val shaderPath = intent?.getStringExtra(EXTRA_SHADER_PATH)
        if (intent?.action == ACTION_START && !shaderPath.isNullOrBlank()) {
            shaderApplyJob?.cancel()
            shaderApplyJob = serviceScope.launch {
                val result = LaunchShaderApplier.applyWhenReady(udpClient, shaderPath)
                recordCommandEvidence(result)
                uiState.update { it.copy(shaderApplyMessage = LaunchShaderApplier.userMessage(result)) }
            }
        }

        promoteToForeground(gameTitle)
        attachOverlayIfNeeded()
        return START_NOT_STICKY
    }

    /** Keeps the RetroArch setup assistant honest: it shows what really happened in the last game. */
    private fun recordCommandEvidence(result: ShaderApplyResult) {
        when (result) {
            ShaderApplyResult.SENT, ShaderApplyResult.SEND_FAILED ->
                runCatching { prefs.recordRetroArchCommands(answered = true) }
            ShaderApplyResult.NOT_LISTENING ->
                runCatching { prefs.recordRetroArchCommands(answered = false) }
            ShaderApplyResult.NOTHING_TO_SEND -> Unit
        }
    }

    private fun promoteToForeground(gameTitle: String) {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Oz In-Game HUD",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Capa flotante interactiva de Oz sobre RetroArch"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(channel)
        }

        val toggleIntent = Intent(this, OzInGameOverlayService::class.java).apply { action = ACTION_TOGGLE }
        val togglePi = PendingIntent.getService(
            this,
            101,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, OzInGameOverlayService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Oz HUD · $gameTitle")
            .setContentText("Toca para abrir el menú flotante sobre RetroArch")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(togglePi)
            .addAction(0, "Menú Oz", togglePi)
            .addAction(0, "Ocultar", stopPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlayIfNeeded() {
        if (composeView != null) return
        val wm = windowManager ?: return

        restoreButtonPosition()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OzInGameOverlayService)
            setViewTreeViewModelStoreOwner(this@OzInGameOverlayService)
            setViewTreeSavedStateRegistryOwner(this@OzInGameOverlayService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val isExpanded by expanded.collectAsState()
                val state by uiState.collectAsState()
                val toast by activeAchievementToast.collectAsState()
                OzTheme(
                    themeMode = prefs.appThemeMode,
                    themePreset = prefs.appThemePreset,
                ) {
                    Box(modifier = if (isExpanded) Modifier.fillMaxSize() else Modifier) {
                        if (isExpanded) {
                            OzInGameMenuContent(
                                state = state,
                                onResume = { setExpanded(false) },
                                onOpenPanel = { panel -> uiState.update { it.copy(openPanel = panel) } },
                                onQuickSave = { slot -> handleQuickSave(slot) },
                                onQuickLoad = { slot -> handleQuickLoad(slot) },
                                onScreenshot = { handleScreenshot() },
                                onExitToOz = { handleExitToOz() },
                                onBackdropOpacityChange = { alpha ->
                                    prefs.overlayBackdropOpacity = alpha
                                    uiState.update { it.copy(backdropOpacity = alpha) }
                                },
                                onToggleAutoPause = { enabled ->
                                    prefs.overlayAutoPause = enabled
                                    uiState.update { it.copy(autoPauseOnMenu = enabled) }
                                },
                                onToggleFastForward = { enabled ->
                                    sendWithFeedback(OzOverlayAction.FAST_FORWARD, RetroArchNetworkCommands.FAST_FORWARD) {
                                        it.copy(fastForwardEnabled = enabled)
                                    }
                                },
                                onToggleMute = { muted ->
                                    sendWithFeedback(OzOverlayAction.MUTE, RetroArchNetworkCommands.MUTE) {
                                        it.copy(audioMuted = muted)
                                    }
                                },
                                onSelectLiveShader = { option -> handleLiveShader(option) },
                            )
                        } else {
                            val tick by touchTick.collectAsState()
                            val isDragging by dragging.collectAsState()
                            OzOverlayLauncherButton(
                                onOpen = { setExpanded(true) },
                                idleAlpha = prefs.overlayButtonIdleAlpha,
                                touchTick = tick,
                                dragging = isDragging,
                            )
                        }
                        if (toast != null) {
                            val currentToast = toast!!
                            OzAchievementToast(
                                title = currentToast.title,
                                points = currentToast.points,
                                gameTitle = currentToast.gameTitle,
                                badgeUrl = currentToast.badgeUrl,
                                hardcore = currentToast.hardcore,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 18.dp, start = 16.dp, end = 16.dp)
                                    .widthIn(max = 420.dp),
                            )
                        }
                    }
                }
            }
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val frame = OverlayDragFrame(this).apply {
            // Compose looks up the lifecycle owners from the window's root view.
            setViewTreeLifecycleOwner(this@OzInGameOverlayService)
            setViewTreeViewModelStoreOwner(this@OzInGameOverlayService)
            setViewTreeSavedStateRegistryOwner(this@OzInGameOverlayService)
            addView(view)
            onTouchDown = { touchTick.value = System.nanoTime() }
            onDragStart = {
                snapAnimator?.cancel()
                dragging.value = true
            }
            onDragBy = { dx, dy -> moveButtonBy(dx, dy) }
            onDragEnd = {
                dragging.value = false
                snapButton()
            }
        }

        runCatching {
            wm.addView(frame, buildLayoutParams(isExpanded = false))
            rootView = frame
            composeView = view
        }.onFailure { error ->
            Log.e(TAG, "addView failed", error)
            Toast.makeText(applicationContext, "OZ no pudo mostrar su botón sobre RetroArch: ${error.message ?: error.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        val wm = windowManager
        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            return bounds.width() to bounds.height()
        }
        val dm = resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    private fun buttonWindowSizePx(): Int {
        val density = resources.displayMetrics.density
        return ((OZ_OVERLAY_BUTTON_SIZE.value + OZ_OVERLAY_BUTTON_WINDOW_PADDING.value * 2) * density).toInt()
    }

    private fun sideMarginPx(): Int = (BUTTON_SIDE_MARGIN_DP * resources.displayMetrics.density).toInt()
    private fun verticalMarginPx(): Int = (BUTTON_VERTICAL_MARGIN_DP * resources.displayMetrics.density).toInt()

    private fun restoreButtonPosition() {
        val (w, h) = screenSize()
        val landscape = w > h
        val placement = OverlayButtonGeometry.place(
            onLeft = prefs.overlayButtonOnLeftFor(landscape),
            yFraction = prefs.overlayButtonYFor(landscape),
            screenWidth = w,
            screenHeight = h,
            buttonSize = buttonWindowSizePx(),
            sideMarginPx = sideMarginPx(),
            verticalMarginPx = verticalMarginPx(),
        )
        buttonX = placement.x
        buttonY = placement.y
    }

    private fun applyButtonPosition() {
        if (expanded.value) return
        val view = rootView ?: return
        runCatching { windowManager?.updateViewLayout(view, buildLayoutParams(isExpanded = false)) }
    }

    private fun moveButtonBy(dx: Int, dy: Int) {
        val (w, h) = screenSize()
        val (x, y) = OverlayButtonGeometry.clampDrag(buttonX + dx, buttonY + dy, w, h, buttonWindowSizePx())
        buttonX = x
        buttonY = y
        applyButtonPosition()
    }

    private fun snapButton() {
        val (w, h) = screenSize()
        val target = OverlayButtonGeometry.snap(
            x = buttonX,
            y = buttonY,
            screenWidth = w,
            screenHeight = h,
            buttonSize = buttonWindowSizePx(),
            sideMarginPx = sideMarginPx(),
            verticalMarginPx = verticalMarginPx(),
        )
        prefs.saveOverlayButtonPositionFor(w > h, target.onLeft, target.yFraction)
        val startX = buttonX
        val startY = buttonY
        snapAnimator?.cancel()
        snapAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = android.view.animation.OvershootInterpolator(1.2f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                buttonX = (startX + (target.x - startX) * f).toInt()
                buttonY = (startY + (target.y - startY) * f).toInt()
                applyButtonPosition()
            }
            start()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation changes the screen size: put the button back on its saved side and height.
        snapAnimator?.cancel()
        restoreButtonPosition()
        applyButtonPosition()
    }

    /** Switches the window between the small button and the full-screen menu (UI only). */
    private fun applyWindowMode(expand: Boolean): Boolean {
        expanded.value = expand
        val frame = rootView ?: return false
        val view = composeView ?: return false
        val wm = windowManager ?: return false
        frame.draggable = !expand
        if (!expand) {
            snapAnimator?.cancel()
            restoreButtonPosition()
        }
        return runCatching {
            wm.updateViewLayout(frame, buildLayoutParams(isExpanded = expand))
            if (expand) {
                view.isFocusableInTouchMode = true
                view.requestFocus()
            } else {
                view.clearFocus()
                view.isFocusableInTouchMode = false
            }
        }.onFailure { Log.e(TAG, "updateViewLayout failed", it) }.isSuccess
    }

    private fun setExpanded(expand: Boolean) {
        if (expanded.value == expand) return
        val (sw, sh) = screenSize()
        if (expand) {
            uiState.update { it.copy(openPanel = null, buttonOnLeft = prefs.overlayButtonOnLeftFor(sw > sh)) }
            refreshSaveSlotsFromDisk(uiState.value.coreName)
        }
        if (!applyWindowMode(expand)) return
        run {
            if (expand) {
                val autoPause = uiState.value.autoPauseOnMenu
                serviceScope.launch {
                    val status = coordinator.onMenuOpened(autoPause)
                    if (status?.content != null) {
                        uiState.update { cur ->
                            cur.copy(
                                gameTitle = status.content,
                                coreName = status.core ?: cur.coreName,
                            )
                        }
                    }
                }
            } else {
                serviceScope.launch {
                    coordinator.onMenuClosed()
                }
            }
        }
    }

    private fun buildLayoutParams(isExpanded: Boolean): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val flags = if (isExpanded) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        return WindowManager.LayoutParams(
            if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = if (isExpanded) Gravity.CENTER else (Gravity.TOP or Gravity.START)
            if (!isExpanded) {
                x = buttonX
                y = buttonY
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun canDispatchUdpAction(action: OzOverlayAction): Boolean {
        val now = System.currentTimeMillis()
        val last = lastUdpDispatchMs[action] ?: 0L
        if (now - last < UDP_DEBOUNCE_MS) return false
        lastUdpDispatchMs[action] = now
        return true
    }

    private fun refreshSaveSlotsFromDisk(coreName: String) {
        val base = activeRomBaseName
        if (base.isBlank()) return
        serviceScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val scanned = RetroArchSaveStateScanner.scanForGame(coreName, base, maxSlots = 4)
            if (scanned.any { it.occupied || it.thumbnailPath != null }) {
                uiState.update { cur ->
                    cur.copy(
                        saveSlots = scanned.mapIndexed { idx, summary ->
                            val existing = cur.saveSlots.getOrNull(idx)
                            summary.copy(
                                label = existing?.label ?: "Slot ${summary.slot + 1}",
                            )
                        },
                    )
                }
            }
        }
    }

    private fun handleQuickSave(slot: Int) {
        if (!canDispatchUdpAction(OzOverlayAction.SAVE)) return
        val stamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        uiState.update { it.copy(activeSlot = slot) }
        setFeedback(OzOverlayAction.SAVE, OzFeedbackKind.SENDING, "Guardando…")
        serviceScope.launch {
            val sent = coordinator.quickSave(slot)
            if (sent) {
                // RetroArch gives no receipt for SAVE_STATE_SLOT: say "enviado", not "guardado".
                uiState.update { cur ->
                    cur.copy(saveSlots = cur.saveSlots.map { s -> if (s.slot == slot) s.copy(occupied = true, timestampLabel = "Hoy $stamp") else s })
                }
                setFeedback(OzOverlayAction.SAVE, OzFeedbackKind.SENT, "Enviado $stamp")
                kotlinx.coroutines.delay(500L)
                refreshSaveSlotsFromDisk(uiState.value.coreName)
            } else {
                setFeedback(OzOverlayAction.SAVE, OzFeedbackKind.FAILED, "No se pudo enviar")
            }
        }

        val current = uiState.value
        if (current.gameId.isNotBlank()) {
            serviceScope.launch(Dispatchers.IO) {
                runCatching {
                    val app = application as? OzApplication ?: return@runCatching
                    val syncRepo = HubSyncRepository(app.database, AppPreferences(app))
                    syncRepo.recordQuickResume(
                        gameId = current.gameId,
                        slot = slot,
                        statePath = "retroarch://slot/$slot",
                        coreId = current.coreName,
                    )
                }
            }
        }
    }

    private fun handleQuickLoad(slot: Int) {
        if (!canDispatchUdpAction(OzOverlayAction.LOAD)) return
        uiState.update { it.copy(activeSlot = slot, openPanel = null) }
        setFeedback(OzOverlayAction.LOAD, OzFeedbackKind.SENT, "Slot $slot enviado")
        applyWindowMode(expand = false)
        serviceScope.launch {
            // Load first, then let the coordinator know the menu is closed (it unpauses only
            // if it still owns a pause), so the next tap on the button opens the menu again.
            coordinator.quickLoadAndResume(slot)
            coordinator.onMenuClosed()
        }
    }

    private fun handleLiveShader(option: LiveShaderOption) {
        if (!canDispatchUdpAction(OzOverlayAction.SHADER)) return
        setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.SENDING, "Enviando ${option.label}…")
        serviceScope.launch {
            when (val result = coordinator.applyShader(option.path)) {
                LiveShaderResult.Loaded -> {
                    runCatching { prefs.recordRetroArchCommands(answered = true) }
                    uiState.update { it.copy(activeLiveShaderId = option.id, activeShaderLabel = option.label) }
                    persistLiveShaderOverride(option)
                    setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.DONE, option.label)
                }
                LiveShaderResult.SentUnconfirmed -> {
                    runCatching { prefs.recordRetroArchCommands(answered = true) }
                    uiState.update { it.copy(activeLiveShaderId = option.id, activeShaderLabel = option.label) }
                    persistLiveShaderOverride(option)
                    setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.SENT, "Enviado (sin confirmar)")
                }
                is LiveShaderResult.Rejected ->
                    setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.FAILED, "RetroArch no lo cargó: ${result.reason}")
                LiveShaderResult.NotListening -> {
                    runCatching { prefs.recordRetroArchCommands(answered = false) }
                    setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.FAILED, "RetroArch no responde")
                    uiState.update { it.copy(statusBanner = NOT_LISTENING_HELP) }
                }
                LiveShaderResult.SendFailed ->
                    setFeedback(OzOverlayAction.SHADER, OzFeedbackKind.FAILED, "No se pudo enviar")
            }
        }
    }

    private fun persistLiveShaderOverride(option: LiveShaderOption) {
        val romBase = activeRomBaseName.trim()
        if (romBase.isBlank()) return
        val preset = RetroShaderPreset.fromIdOrNull(option.id) ?: return
        val current = uiState.value
        val manager = RetroArchManager(applicationContext)
        val packageName = manager.preferredInstalledPackage(prefs.retroArchPackage) ?: return
        val aspect = prefs.resolveVideoProfile(current.gameId, current.systemId).aspect
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                manager.writeNativeGameOverride(
                    packageName = packageName,
                    coreName = current.coreName,
                    romPath = "$romBase.oz",
                    shader = preset,
                    aspect = aspect,
                    includeShader = true,
                )
            }
        }
    }

    private fun handleScreenshot() {
        if (!canDispatchUdpAction(OzOverlayAction.SCREENSHOT)) return
        sendWithFeedback(OzOverlayAction.SCREENSHOT, RetroArchNetworkCommands.SCREENSHOT)
    }

    private val feedbackClearJobs = mutableMapOf<OzOverlayAction, kotlinx.coroutines.Job>()

    /** Shows a result on the action's own button; finished results fade back after a moment. */
    private fun setFeedback(action: OzOverlayAction, kind: OzFeedbackKind, text: String) {
        feedbackClearJobs.remove(action)?.cancel()
        uiState.update { it.copy(feedback = it.feedback + (action to OzActionFeedback(kind, text))) }
        if (kind != OzFeedbackKind.SENDING) {
            feedbackClearJobs[action] = serviceScope.launch {
                kotlinx.coroutines.delay(if (kind == OzFeedbackKind.FAILED) 4_000L else 2_200L)
                uiState.update { it.copy(feedback = it.feedback - action) }
            }
        }
    }

    private fun sendWithFeedback(
        action: OzOverlayAction,
        command: String,
        transformState: (OzInGameOverlayState) -> OzInGameOverlayState = { it },
    ) {
        uiState.update(transformState)
        setFeedback(action, OzFeedbackKind.SENDING, "Enviando…")
        serviceScope.launch {
            val sent = coordinator.sendAction(command)
            if (sent) {
                setFeedback(action, OzFeedbackKind.SENT, "Enviado")
            } else {
                setFeedback(action, OzFeedbackKind.FAILED, "No se pudo enviar")
            }
        }
    }

    private fun handleExitToOz() {
        serviceScope.launch {
            coordinator.sendAction(RetroArchNetworkCommands.QUIT)
            val returnIntent = Intent(this@OzInGameOverlayService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            runCatching { startActivity(returnIntent) }
            stopSelf()
        }
    }

    private fun showAchievementToast(toast: OzAchievementToastUi) {
        achievementToastJob?.cancel()
        activeAchievementToast.value = toast
        achievementToastJob = serviceScope.launch {
            kotlinx.coroutines.delay(ACHIEVEMENT_TOAST_MS)
            activeAchievementToast.value = null
        }
    }

    override fun onDestroy() {
        achievementToastJob?.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        snapAnimator?.cancel()
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
        composeView = null
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "OzOverlay"
        private const val NOT_LISTENING_HELP =
            "RetroArch no responde a OZ. Abre OZ › Ajustes › Emuladores › Preparar RetroArch para revisarlo."
        private const val BUTTON_SIDE_MARGIN_DP = 20f
        private const val BUTTON_VERTICAL_MARGIN_DP = 24f
        private const val CHANNEL_ID = "oz_ingame_overlay_hud"
        private const val NOTIFICATION_ID = 4407
        const val ACTION_START = "cl.gakuto.kizuna.overlay.ACTION_START"
        const val ACTION_TOGGLE = "cl.gakuto.kizuna.overlay.ACTION_TOGGLE"
        const val ACTION_STOP = "cl.gakuto.kizuna.overlay.ACTION_STOP"
        const val ACTION_SHOW_ACHIEVEMENT = "cl.gakuto.kizuna.overlay.ACTION_SHOW_ACHIEVEMENT"
        const val EXTRA_ACH_TITLE = "extra_ach_title"
        const val EXTRA_ACH_POINTS = "extra_ach_points"
        const val EXTRA_ACH_BADGE_URL = "extra_ach_badge_url"
        const val EXTRA_ACH_HARDCORE = "extra_ach_hardcore"
        private const val ACHIEVEMENT_TOAST_MS = 4_500L
        const val EXTRA_GAME_ID = "extra_game_id"
        const val EXTRA_GAME_TITLE = "extra_game_title"
        const val EXTRA_SYSTEM_ID = "extra_system_id"
        const val EXTRA_CORE_NAME = "extra_core_name"
        const val EXTRA_SHADER_LABEL = "extra_shader_label"
        const val EXTRA_SHADER_PATH = "extra_shader_path"
        const val EXTRA_ASPECT_LABEL = "extra_aspect_label"
        const val EXTRA_RETROARCH_DATA_DIR = "extra_retroarch_data_dir"
        const val EXTRA_ROM_BASE_NAME = "extra_rom_base_name"
        private const val UDP_DEBOUNCE_MS = 300L

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun startForSession(
            context: Context,
            gameId: String,
            gameTitle: String,
            systemId: String,
            coreName: String,
            shaderLabel: String = "",
            aspectLabel: String = "",
            shaderPath: String? = null,
            retroArchDataDir: String = "",
            romBaseName: String = "",
        ) {
            val prefs = AppPreferences(context)
            if (!prefs.inGameOverlayEnabled) return
            if (!canDrawOverlays(context)) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        context.applicationContext,
                        "Falta el permiso 'Mostrar sobre otras apps'. Ábrelo en OZ › Ajustes › Emuladores › Preparar RetroArch.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                return
            }
            val intent = Intent(context, OzInGameOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GAME_ID, gameId)
                putExtra(EXTRA_GAME_TITLE, gameTitle)
                putExtra(EXTRA_SYSTEM_ID, systemId)
                putExtra(EXTRA_CORE_NAME, coreName)
                if (shaderLabel.isNotBlank()) putExtra(EXTRA_SHADER_LABEL, shaderLabel)
                if (aspectLabel.isNotBlank()) putExtra(EXTRA_ASPECT_LABEL, aspectLabel)
                shaderPath?.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_SHADER_PATH, it) }
                if (retroArchDataDir.isNotBlank()) putExtra(EXTRA_RETROARCH_DATA_DIR, retroArchDataDir)
                if (romBaseName.isNotBlank()) putExtra(EXTRA_ROM_BASE_NAME, romBaseName)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }.onFailure { error ->
                Log.e(TAG, "startForegroundService failed", error)
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        context.applicationContext,
                        "OZ no pudo abrir su menú flotante: ${error.message ?: error.javaClass.simpleName}",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }

        fun toggle(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, OzInGameOverlayService::class.java).apply {
                action = ACTION_TOGGLE
            }
            runCatching { context.startService(intent) }
        }

        fun showAchievement(
            context: Context,
            title: String,
            points: Int,
            gameTitle: String,
            badgeUrl: String? = null,
            hardcore: Boolean = true,
        ) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, OzInGameOverlayService::class.java).apply {
                action = ACTION_SHOW_ACHIEVEMENT
                putExtra(EXTRA_ACH_TITLE, title)
                putExtra(EXTRA_ACH_POINTS, points)
                putExtra(EXTRA_GAME_TITLE, gameTitle)
                badgeUrl?.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_ACH_BADGE_URL, it) }
                putExtra(EXTRA_ACH_HARDCORE, hardcore)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, OzInGameOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
