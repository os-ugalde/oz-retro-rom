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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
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
import cl.gakuto.kizuna.ui.MainActivity
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    private var composeView: ComposeView? = null
    private var expanded = MutableStateFlow(false)
    private val uiState = MutableStateFlow(OzInGameOverlayState())
    private val udpClient = DefaultRetroArchUdpClient()
    private val coordinator = OverlayCommandCoordinator(udpClient)
    private val prefs: AppPreferences by lazy { AppPreferences(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        restorePersistedSettings()
    }

    private fun restorePersistedSettings() {
        val signal = runCatching { OzVideoSignalPreset.valueOf(prefs.overlayVideoSignal) }
            .getOrDefault(OzVideoSignalPreset.RGB)
        val shader = runCatching { OzShaderPreset.valueOf(prefs.overlayShaderPreset) }
            .getOrDefault(OzShaderPreset.CRT_GEOM)
        val aspect = runCatching { OzAspectRatioPreset.valueOf(prefs.overlayAspectRatio) }
            .getOrDefault(OzAspectRatioPreset.RATIO_4_3)
        val pillMode = runCatching { OzOverlayPillMode.valueOf(prefs.overlayPillMode) }
            .getOrDefault(OzOverlayPillMode.DISCREET)
        uiState.update {
            it.copy(
                videoSignalPreset = signal,
                shaderPreset = shader,
                aspectRatioPreset = aspect,
                backdropOpacity = prefs.overlayBackdropOpacity,
                autoPauseOnMenu = prefs.overlayAutoPause,
                touchPillVisible = prefs.overlayTouchPillVisible,
                pillMode = pillMode,
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                if (composeView != null) {
                    setExpanded(!expanded.value)
                    return START_STICKY
                }
            }
        }

        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val gameId = intent?.getStringExtra(EXTRA_GAME_ID).orEmpty()
        val gameTitle = intent?.getStringExtra(EXTRA_GAME_TITLE)?.takeIf { it.isNotBlank() } ?: "Sesión RetroArch"
        val systemId = intent?.getStringExtra(EXTRA_SYSTEM_ID).orEmpty().ifBlank { "snes" }
        val coreName = intent?.getStringExtra(EXTRA_CORE_NAME).orEmpty().ifBlank { "libretro" }
        val resolvedVideo = prefs.resolveVideoProfile(gameId, systemId)
        val shaderLabel = intent?.getStringExtra(EXTRA_SHADER_LABEL)?.takeIf { it.isNotBlank() }
            ?: resolvedVideo.shader.label
        val aspectLabel = intent?.getStringExtra(EXTRA_ASPECT_LABEL)?.takeIf { it.isNotBlank() }
            ?: resolvedVideo.aspect.label

        uiState.update {
            it.copy(
                gameId = gameId,
                gameTitle = gameTitle,
                systemId = systemId,
                coreName = coreName,
                activeShaderLabel = shaderLabel,
                activeAspectLabel = aspectLabel,
                statusBanner = null,
            )
        }

        promoteToForeground(gameTitle)
        attachOverlayIfNeeded()
        return START_STICKY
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

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OzInGameOverlayService)
            setViewTreeViewModelStoreOwner(this@OzInGameOverlayService)
            setViewTreeSavedStateRegistryOwner(this@OzInGameOverlayService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val isExpanded by expanded.collectAsState()
                val state by uiState.collectAsState()
                OzTheme(
                    themeMode = prefs.appThemeMode,
                    themePreset = prefs.appThemePreset,
                ) {
                    if (isExpanded) {
                        OzInGameMenuContent(
                            state = state,
                            onResume = { setExpanded(false) },
                            onSelectSlot = { slot ->
                                uiState.update { it.copy(activeSlot = slot, statusBanner = "Slot $slot seleccionado") }
                            },
                            onQuickSave = { slot -> handleQuickSave(slot) },
                            onQuickLoad = { slot -> handleQuickLoad(slot) },
                            onScreenshot = { handleScreenshot() },
                            onSelectTab = { tab -> uiState.update { it.copy(activeTab = tab) } },
                            onExitToOz = { handleExitToOz() },
                            onBackdropOpacityChange = { alpha ->
                                prefs.overlayBackdropOpacity = alpha
                                uiState.update { it.copy(backdropOpacity = alpha, statusBanner = "Opacidad HUD: ${(alpha * 100).toInt()}%") }
                            },
                            onToggleAutoPause = { enabled ->
                                prefs.overlayAutoPause = enabled
                                uiState.update { it.copy(autoPauseOnMenu = enabled) }
                            },
                            onToggleFastForward = { enabled ->
                                dispatchActionWithFeedback(
                                    command = RetroArchNetworkCommands.FAST_FORWARD,
                                    sentLabel = if (enabled) "Enviado: Fast-Forward" else "Enviado: Velocidad normal",
                                    confirmedLabel = if (enabled) "Confirmado: Fast-Forward" else "Confirmado: Velocidad normal",
                                ) {
                                    it.copy(fastForwardEnabled = enabled)
                                }
                            },
                            onToggleMute = { muted ->
                                dispatchActionWithFeedback(
                                    command = RetroArchNetworkCommands.MUTE,
                                    sentLabel = if (muted) "Enviado: Silenciar" else "Enviado: Audio",
                                    confirmedLabel = if (muted) "Confirmado: Silenciado" else "Confirmado: Audio",
                                ) {
                                    it.copy(audioMuted = muted)
                                }
                            },
                            onToggleTouchPill = { visible ->
                                prefs.overlayTouchPillVisible = visible
                                val nextMode = if (visible) OzOverlayPillMode.DISCREET else OzOverlayPillMode.HIDDEN
                                prefs.overlayPillMode = nextMode.name
                                uiState.update {
                                    it.copy(
                                        touchPillVisible = visible,
                                        pillMode = nextMode,
                                        statusBanner = if (visible) "Píldora discreta en borde" else "Píldora oculta (usa Notificación)",
                                    )
                                }
                            },
                            onPrevShader = {
                                dispatchActionWithFeedback(
                                    command = RetroArchNetworkCommands.SHADER_PREV,
                                    sentLabel = "Enviado: Shader anterior",
                                    confirmedLabel = "Confirmado: Shader anterior",
                                )
                            },
                            onNextShader = {
                                dispatchActionWithFeedback(
                                    command = RetroArchNetworkCommands.SHADER_NEXT,
                                    sentLabel = "Enviado: Siguiente shader",
                                    confirmedLabel = "Confirmado: Siguiente shader",
                                )
                            },
                            onSelectScreenScale = { scale ->
                                uiState.update { it.copy(screenScalePreset = scale, statusBanner = "Pantalla: ${scale.label}") }
                            },
                        )
                    } else {
                        OzOverlayFloatingPill(
                            onExpand = { setExpanded(true) },
                            pillMode = state.pillMode,
                        )
                    }
                }
            }
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        runCatching {
            wm.addView(view, buildLayoutParams(isExpanded = false))
            composeView = view
        }.onFailure {
            stopSelf()
        }
    }

    private fun setExpanded(expand: Boolean) {
        if (expanded.value == expand) return
        expanded.value = expand
        val view = composeView ?: return
        val wm = windowManager ?: return
        runCatching {
            wm.updateViewLayout(view, buildLayoutParams(isExpanded = expand))
            if (expand) {
                view.isFocusableInTouchMode = true
                view.requestFocus()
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
                view.clearFocus()
                view.isFocusableInTouchMode = false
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
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        return WindowManager.LayoutParams(
            if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = if (isExpanded) Gravity.CENTER else (Gravity.TOP or Gravity.END)
            if (!isExpanded) {
                y = (resources.displayMetrics.heightPixels * 0.16f).toInt()
            } else {
                dimAmount = 0.35f
            }
        }
    }

    private fun handleQuickSave(slot: Int) {
        val stamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        uiState.update { cur ->
            cur.copy(
                activeSlot = slot,
                statusBanner = "Enviado · Guardando Slot $slot ($stamp)",
                saveSlots = cur.saveSlots.map { s ->
                    if (s.slot == slot) s.copy(occupied = true, timestampLabel = "Enviado · $stamp") else s
                },
            )
        }

        serviceScope.launch {
            val sent = coordinator.quickSave(slot)
            val confirmed = sent && udpClient.queryStatus() != null
            val stateLabel = if (confirmed) "Confirmado" else "Enviado"
            uiState.update { cur ->
                cur.copy(
                    statusBanner = if (sent) "$stateLabel · Slot $slot ($stamp)" else "Error al enviar comando UDP",
                    saveSlots = cur.saveSlots.map { s ->
                        if (s.slot == slot && sent) s.copy(occupied = true, timestampLabel = "$stateLabel · $stamp") else s
                    },
                )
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
        uiState.update { it.copy(activeSlot = slot, statusBanner = "Enviado · Cargando Slot $slot…") }
        expanded.value = false
        composeView?.let { view ->
            runCatching {
                view.clearFocus()
                view.isFocusableInTouchMode = false
                windowManager?.updateViewLayout(view, buildLayoutParams(isExpanded = false))
            }
        }
        serviceScope.launch {
            coordinator.quickLoadAndResume(slot)
        }
    }

    private fun handleScreenshot() {
        dispatchActionWithFeedback(
            command = RetroArchNetworkCommands.SCREENSHOT,
            sentLabel = "Enviado: Captura de pantalla",
            confirmedLabel = "Confirmado: Captura de pantalla",
        )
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

    private fun dispatchActionWithFeedback(
        command: String,
        sentLabel: String,
        confirmedLabel: String,
        transformState: (OzInGameOverlayState) -> OzInGameOverlayState = { it },
    ) {
        uiState.update { cur -> transformState(cur).copy(statusBanner = sentLabel) }
        serviceScope.launch {
            val sent = coordinator.sendAction(command)
            val confirmed = sent && udpClient.queryStatus() != null
            uiState.update { cur ->
                cur.copy(
                    statusBanner = when {
                        !sent -> "Error al enviar comando UDP"
                        confirmed -> confirmedLabel
                        else -> sentLabel
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        composeView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        composeView = null
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "oz_ingame_overlay_hud"
        private const val NOTIFICATION_ID = 4407
        const val ACTION_START = "cl.gakuto.kizuna.overlay.ACTION_START"
        const val ACTION_TOGGLE = "cl.gakuto.kizuna.overlay.ACTION_TOGGLE"
        const val ACTION_STOP = "cl.gakuto.kizuna.overlay.ACTION_STOP"
        const val EXTRA_GAME_ID = "extra_game_id"
        const val EXTRA_GAME_TITLE = "extra_game_title"
        const val EXTRA_SYSTEM_ID = "extra_system_id"
        const val EXTRA_CORE_NAME = "extra_core_name"
        const val EXTRA_SHADER_LABEL = "extra_shader_label"
        const val EXTRA_ASPECT_LABEL = "extra_aspect_label"

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun startForSession(
            context: Context,
            gameId: String,
            gameTitle: String,
            systemId: String,
            coreName: String,
            shaderLabel: String = "",
            aspectLabel: String = "",
        ) {
            val prefs = AppPreferences(context)
            if (!prefs.inGameOverlayEnabled) return
            if (!canDrawOverlays(context)) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        context.applicationContext,
                        "Activa el permiso 'Mostrar sobre otras apps' en Ajustes para usar el menú flotante OZ.",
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
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun toggle(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, OzInGameOverlayService::class.java).apply {
                action = ACTION_TOGGLE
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
