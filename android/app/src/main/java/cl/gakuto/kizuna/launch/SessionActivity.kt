package cl.gakuto.kizuna.launch

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import cl.gakuto.kizuna.OzApplication
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
import cl.gakuto.kizuna.catalog.CatalogProgress
import cl.gakuto.kizuna.catalog.ResolvedSource
import cl.gakuto.kizuna.catalog.RomgiCatalog
import cl.gakuto.kizuna.catalog.RomgiDownloadPlan
import cl.gakuto.kizuna.catalog.RomgiEditionResolution
import cl.gakuto.kizuna.catalog.sourceindex.SourceIndexCatalogs
import cl.gakuto.kizuna.catalog.sourceindex.UnresolvedGameSourceRoute
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.data.GameDescriptor
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.EngineMode
import cl.gakuto.kizuna.ui.MainActivity
import cl.gakuto.kizuna.ui.compose.RetroPreparationPanel
import cl.gakuto.kizuna.ui.compose.RetroPreparationViewModel
import cl.gakuto.kizuna.ui.compose.RomgiEditionPicker
import cl.gakuto.kizuna.ui.compose.overlay.OzInGameOverlayService
import cl.gakuto.kizuna.ui.compose.screens.OzSessionScreen
import cl.gakuto.kizuna.ui.compose.screens.SessionDialogBuilder
import cl.gakuto.kizuna.ui.compose.screens.SessionScreenActions
import cl.gakuto.kizuna.ui.compose.screens.SessionScreenState
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import androidx.activity.compose.setContent
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.util.CatalogFilters
import cl.gakuto.kizuna.util.DiagnosticLogger
import cl.gakuto.kizuna.util.TextNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume

class SessionActivity : AppCompatActivity() {
    private val ui = SessionScreenState()
    private lateinit var preferences: AppPreferences
    private lateinit var diagnostics: DiagnosticLogger.Session
    private lateinit var store: SessionFileStore
    private lateinit var publicStore: PublicSessionStore
    private lateinit var retroArchManager: RetroArchManager
    private lateinit var externalEmulatorManager: ExternalEmulatorManager
    private lateinit var persistentLibrary: PersistentRomLibrary
    private val retroPreparationViewModel: RetroPreparationViewModel by viewModels()
    private var game: GameEntity? = null
    private var job: Job? = null
    private var emulatorLaunched = false
    private var emulatorCoveredActivity = false
    private var emulatorOpenWatchdog: Job? = null
    private var finishingSession = false
    private var waitingForRetroArchInstall = false
    private var pendingRetroArchGame: GameEntity? = null
    private var pendingRetroArchEntry: PublicSessionStore.Entry? = null
    private var pendingCoreSideload: PendingCoreSideload? = null
    private var coreSideloadCoveredActivity = false
    private var retryAction: (() -> Unit)? = null
    private var currentSourceLabel: String = "Preparando"
    private var lastLoggedPhase: AuthorizedSourceDownloader.Phase? = null
    private var pendingPersistentDownload: PendingPersistentDownload? = null
    private var pendingBackgroundSchedule: PendingBackgroundSchedule? = null
    private var backgroundMonitorJob: Job? = null
    private var activityVisible = false
    private var lastBackgroundTaskHandled: String? = null
    private var returnToExternalLauncher = false
    private var emulationStartedAtMs: Long = 0L
    private var activePlayedGameId: String? = null
    private lateinit var sessionId: String

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pending = pendingBackgroundSchedule
        pendingBackgroundSchedule = null
        if (!granted) {
            Toast.makeText(
                this,
                "La descarga continuará, pero Android puede ocultar su progreso del panel de notificaciones.",
                Toast.LENGTH_LONG,
            ).show()
        }
        pending?.let { scheduleBackgroundDownload(it.game, it.source, it.biosSources, it.resolvedRegion, it.downloadSet, it.sourcePlan) }
    }

    private val sourcePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        val current = game ?: return@registerForActivityResult
        persist(uri)
        val name = queryName(uri)
        val source = AuthorizedSource(uri.toString(), name, sourceLabel = "Archivo propio")
        preferences.setAuthorizedSource(current.id, source)
        replaceCurrentAttempt { begin(current, source) }
    }

    private val romLibraryPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pending = pendingPersistentDownload
        pendingPersistentDownload = null
        if (uri == null) {
            ui.statusText.text = "Descarga cancelada"
            ui.helperText.text = "Oz necesita una carpeta ROMs persistente para guardar las descargas. Puedes configurarla después en Configuración."
            ui.pickRomButton.visibility = View.VISIBLE
            return@registerForActivityResult
        }
        persistTree(uri)
        preferences.globalRomTreeUri = uri
        Toast.makeText(this, "Biblioteca ROMs guardada. Las descargas nuevas se conservarán aquí.", Toast.LENGTH_LONG).show()
        if (pending != null) begin(pending.game, pending.source, pending.biosSources, pending.resolvedRegion, pending.downloadSet, pending.sourcePlan)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveSessionBars()
        }
    }

    private fun applyImmersiveSessionBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        preferences = AppPreferences(this)
        returnToExternalLauncher = isExternalBridgeLaunch(intent)
        applySessionOrientation()
        applyImmersiveSessionBars()
        setContent {
            OzTheme {
                OzSessionScreen(
                    state = ui,
                    actions = SessionScreenActions(
                        onCancel = { cancelAndFinish() },
                        onPause = { pauseBackgroundDownload() },
                        onRetry = { retryCurrentAttempt() },
                        onPickRom = { sourcePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        onDeletePartial = { deleteCurrentPartialDownload() },
                    ),
                    preparation = {
                        val preparation by retroPreparationViewModel.uiState.collectAsStateWithLifecycle()
                        RetroPreparationPanel(preparation)
                    },
                )
            }
        }
        retroArchManager = RetroArchManager(this)
        externalEmulatorManager = ExternalEmulatorManager(this)
        persistentLibrary = PersistentRomLibrary(this, preferences, (application as OzApplication).database)
        // Reuse the session id after process death so cleanup targets the files this session created.
        sessionId = state?.getString(STATE_SESSION_ID) ?: UUID.randomUUID().toString()
        diagnostics = DiagnosticLogger.startSession(this, sessionId)
        store = SessionFileStore(this, sessionId)
        publicStore = PublicSessionStore(this, sessionId)
        diagnostics.info(
            "SESSION_ORIGIN",
            if (returnToExternalLauncher) "iiSU bridge" else "Oz",
        )
        // B / Back cancels a launch in progress (replaces the bottom button while preparing).
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!emulatorLaunched) cancelAndFinish() else finishSessionToOrigin()
            }
        })
        resetProgressUi("Preparando")

        if (state?.getBoolean(STATE_EMULATOR_LAUNCHED, false) == true) {
            // Android killed Oz while the game was running in the emulator. Never relaunch the game
            // automatically on return; let onResume() close this session cleanly back to Oz.
            diagnostics.info("SESSION_RESTORED_AFTER_EMULATOR", "relaunch skipped")
            returnToExternalLauncher = state.getBoolean(STATE_RETURN_TO_EXTERNAL, returnToExternalLauncher)
            emulatorLaunched = true
            emulatorCoveredActivity = true
            return
        }

        lifecycleScope.launch {
            val request = runCatching { resolveLaunchRequest() }
                .getOrElse { error ->
                    diagnostics.error("SESSION_REQUEST_REJECTED", error)
                    showFatal("Solicitud rechazada", error.message ?: "La solicitud de juego no es válida.")
                    return@launch
                }
            val loaded = request?.gameId?.let { (application as OzApplication).database.gameDao().byId(it) }
            if (loaded == null) {
                showFatal("Descriptor inválido", "No se encontró el juego solicitado en la base local.")
                return@launch
            }
            game = loaded
            render(
                runCatching {
                    cl.gakuto.kizuna.data.LibraryRepository((application as OzApplication).database)
                        .artworkVariantFor(loaded)
                }.getOrDefault(loaded),
            )
            val patchedPath = intent.getStringExtra(EXTRA_PATCHED_ROM_PATH)?.trim().orEmpty()
            if (patchedPath.isNotBlank()) {
                val safeRoot = File(filesDir, "patched_roms").canonicalFile
                val candidateFile = File(patchedPath).canonicalFile
                if (candidateFile.path.startsWith(safeRoot.path + File.separator) && candidateFile.isFile && candidateFile.canRead()) {
                    showSimpleStage("Preparando versión traducida [ES]…", "Parche local [ES]", candidateFile.name)
                    runCatching {
                        val mirrored = publicStore.publish(candidateFile)
                        launchEmulator(loaded, mirrored)
                    }.onFailure { error ->
                        diagnostics.error("PATCHED_ROM_LAUNCH_FAILED", error)
                        showFatal("No pude abrir la ROM parcheada", error.message ?: error.javaClass.simpleName)
                    }
                    return@launch
                }
            }
            val background = RomDownloadTaskStore(this@SessionActivity).get(loaded.id)
            if (background?.isActive == true) {
                retryAction = { begin(loaded, background.source, background.biosSources, background.resolvedRegion, background.downloadSet, background.sourcePlan) }
                attachBackgroundDownload(loaded, background)
                return@launch
            }
            if (background?.status == RomDownloadStatus.FAILED) {
                retryAction = { begin(loaded, background.source, background.biosSources, background.resolvedRegion, background.downloadSet, background.sourcePlan) }
                showBackgroundFailure(loaded, background)
                return@launch
            }
            if (background?.status == RomDownloadStatus.CANCELLED && RomDownloadTaskStore(this@SessionActivity).hasPartial(loaded.id)) {
                retryAction = { begin(loaded, background.source, background.biosSources, background.resolvedRegion, background.downloadSet, background.sourcePlan) }
                restoreBackgroundDownloadUi(loaded)
                return@launch
            }
            // Start sleek disc/cartridge launch loader immediately instead of legacy XML "Buscando biblioteca local o ROMgi..."
            startRetroPreparation()
            val incoming = request.source?.takeIf { candidate ->
                !candidate.isFilePath || File(Uri.decode(candidate.value).trim('\"', '\'')).canRead()
            }
            // A real ROM persisted by Oz is the source of truth. Older iiSU bridge revisions could
            // accidentally save a tiny virtual descriptor as an authorized ROM source; if that
            // stale preference survives an update, RetroArch may receive JSON bytes with a .sfc,
            // .gba, etc. extension and the native core can crash inside core_load_game().
            val downloaded = persistentLibrary.resolve(loaded)
            val remembered = preferences.authorizedSource(loaded.id)?.let { saved ->
                if (isOzVirtualDescriptorReference(saved.value)) {
                    preferences.setAuthorizedSource(loaded.id, null)
                    diagnostics.info(
                        "IISU_STALE_DESCRIPTOR_SOURCE_CLEARED",
                        "game_id=${loaded.id} source=${saved.expectedFileName.orEmpty()}",
                    )
                    null
                } else {
                    saved
                }
            }
            if (incoming == null && downloaded?.isMultiDisc == true) {
                runCatching { launchStoredMultiDisc(loaded, downloaded, fresh = false) }
                    .onFailure { error ->
                        diagnostics.error("MULTIDISC_LIBRARY_LAUNCH_FAILED", error)
                        showFatal("No pude abrir el juego multidisco", error.message ?: error.javaClass.simpleName)
                    }
                return@launch
            }
            val legacyLibrarySource = if (LocalRomIdentityPolicy.allowsLegacyLibraryScan(loaded)) {
                RomLibraryResolver(this@SessionActivity, preferences).resolve(loaded)
            } else {
                diagnostics.info(
                    "LOCAL_LIBRARY_LEGACY_FALLBACK_SKIPPED",
                    "projection_id=${loaded.id} source_index_game_id=${SourceIndexCatalogs.forProjection(loaded)?.sourceGameId(loaded.id).orEmpty()} " +
                        "mechanism=STRONG_GAME_ID_REQUIRED",
                )
                null
            }
            val source = incoming
                ?: downloaded?.asSource()
                ?: remembered
                ?: legacyLibrarySource
            when {
                source != null -> {
                    if (incoming != null && !isOzVirtualDescriptorReference(incoming.value)) {
                        preferences.setAuthorizedSource(loaded.id, incoming)
                    }
                    val savedDiscs = if (downloaded == null) preferences.multiDiscSources(loaded.id) else emptyList()
                    val multiDiscSet = if (savedDiscs.size >= 2) {
                        RomDownloadSet(
                            parentTitle = loaded.canonicalTitle ?: loaded.title,
                            editionTitle = loaded.title,
                            region = loaded.region,
                            format = loaded.virtualExtension.uppercase(),
                            artworkUrl = null,
                            items = savedDiscs.mapIndexed { idx, discSrc ->
                                RomDownloadSet.singleSourceItem(
                                    parentTitle = loaded.canonicalTitle ?: loaded.title,
                                    editionTitle = loaded.title,
                                    region = loaded.region,
                                    format = loaded.virtualExtension.uppercase(),
                                    discIndex = idx + 1,
                                    discLabel = "Disco ${idx + 1}",
                                    source = discSrc,
                                )
                            },
                        )
                    } else {
                        null
                    }
                    begin(loaded, source, downloadSet = multiDiscSet)
                }
                else -> when (SourceIndexCatalogs.unresolvedSourceRoute(
                    loaded,
                    // Internet Archive and MiNERVA cover consoles ROMgi doesn't know, so the
                    // automatic search no longer depends on GameDescriptor.supports.
                    preferences.romgiAutoEnabled,
                )) {
                    UnresolvedGameSourceRoute.SOURCE_INDEX -> beginSourceIndexGame(loaded)
                    UnresolvedGameSourceRoute.AUTOMATIC -> beginRomgi(loaded)
                    UnresolvedGameSourceRoute.SOURCE_REQUIRED -> showSourceRequired()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SESSION_ID, sessionId)
        outState.putBoolean(STATE_EMULATOR_LAUNCHED, emulatorLaunched)
        outState.putBoolean(STATE_RETURN_TO_EXTERNAL, returnToExternalLauncher)
    }

    override fun onStart() {
        super.onStart()
        activityVisible = true
        game?.let(::restoreBackgroundDownloadUi)
    }

    override fun onStop() {
        activityVisible = false
        if (!finishingSession) {
            if (pendingCoreSideload != null) coreSideloadCoveredActivity = true
            else if (emulatorLaunched) {
                emulatorCoveredActivity = true
                // Only now is there evidence RetroArch took the screen.
                if (emulatorOpenWatchdog?.isActive == true) {
                    emulatorOpenWatchdog?.cancel()
                    markRetroPreparation("open", true, "RetroArch abierto")
                }
            }
        }
        super.onStop()
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        setIntent(newIntent)
        returnToExternalLauncher = isExternalBridgeLaunch(newIntent)
        applySessionOrientation()
        val requestedGameId = SessionLaunchValidator.validatedGameId(newIntent.getStringExtra(EXTRA_GAME_ID))
        val current = game
        if (current != null && requestedGameId == current.id) {
            restoreBackgroundDownloadUi(current)
        } else if (requestedGameId != null) {
            recreate()
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingCoreSideload != null && coreSideloadCoveredActivity && !finishingSession) {
            coreSideloadCoveredActivity = false
            verifyPendingCoreSideload()
            return
        }
        if (emulatorLaunched && emulatorCoveredActivity && !finishingSession) {
            finishingSession = true
            OzInGameOverlayService.stop(this)
            lifecycleScope.launch {
                recordSessionPlaytimeIfNeeded()
                if (preferences.deleteAfterPlay) withContext(Dispatchers.IO) { store.deleteAll(); publicStore.deleteAll() }
                finishSessionToOrigin()
            }
            return
        }
        resumePendingRetroArchInstallIfReady()
    }

    private fun resumePendingRetroArchInstallIfReady() {
        if (!waitingForRetroArchInstall || emulatorLaunched || finishingSession) return
        val current = pendingRetroArchGame ?: return
        val entry = pendingRetroArchEntry ?: return
        val packageName = retroArchManager.preferredInstalledPackage(preferences.retroArchPackage)
        if (packageName == null) {
            ui.statusText.text = "Esperando instalación de RetroArch…"
            ui.fileInfoText.text = "Instálalo desde la página oficial y vuelve a Oz RetroRom."
            return
        }
        waitingForRetroArchInstall = false
        pendingRetroArchGame = null
        pendingRetroArchEntry = null
        preferences.retroArchPackage = packageName
        lifecycleScope.launch {
            runCatching { launchEmulator(current, entry) }
                .onFailure { error ->
                    diagnostics.error("RETROARCH_RESUME_AFTER_INSTALL_FAILED", error)
                    showFatal("No pude continuar con RetroArch", error.message ?: error.javaClass.simpleName)
                }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // B always means back here: close the open dialog first, otherwise cancel or close the session.
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            if (event.action == KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        job?.cancel()
        if (isFinishing && !emulatorLaunched) { store.deleteAll(); publicStore.deleteAll() }
        super.onDestroy()
    }

    private fun render(current: GameEntity) {
        ui.sessionTitle.text = CatalogFilters.displayTitle(current.title)
        ui.platformBadge.text = current.platform
        ui.systemId = current.systemId
        ui.artworkCandidates = ArtworkResolver.candidates(this, preferences, current)
    }

    private fun showSourceRequired(miss: GameSourceMiss = GameSourceMiss.NOT_FOUND) {
        ui.preparationCompose.visibility = View.GONE
        ui.sessionIdentityColumn.visibility = View.VISIBLE
        showSimpleStage("No encontré una fuente automática", "Biblioteca local")
        ui.helperText.text = when {
            !preferences.romgiAutoEnabled ->
                "La descarga automática está desactivada en Configuración."
            miss == GameSourceMiss.TORRENTS_DISABLED ->
                "Internet Archive no tiene este juego y MiNERVA necesita torrents, que están desactivados en Configuración. Puedes activarlos o usar una ROM propia."
            else ->
                "Internet Archive y MiNERVA no encontraron este juego. Puedes usar una ROM propia."
        }
        ui.progressBar.isIndeterminate = false
        ui.progressBar.progress = 0
        ui.progressPercentText.text = "0%"
        ui.pickRomButton.visibility = View.VISIBLE
    }

    private fun beginRomgi(current: GameEntity) {
        if (job?.isActive == true) return
        retryAction = { beginRomgi(current) }
        currentSourceLabel = "MiNERVA"
        resetProgressUi(currentSourceLabel)
        ui.pickRomButton.visibility = View.GONE
        ui.cancelButton.text = "Cancelar"
        ui.cancelButton.visibility = View.VISIBLE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        job = lifecycleScope.launch {
            try {
                if (preferences.romgiWifiOnly && !isUnmeteredWifi()) {
                    error("La descarga automática está configurada solo para Wi-Fi. Conéctate a una red Wi-Fi o cambia la opción en Configuración.")
                }

                // 1-3. The shared automatic chain: own index, Internet Archive (HTTPS), MiNERVA.
                // Same order as the inline download and the collection batch.
                val chain = GameSourceChain.standard(this@SessionActivity, preferences).resolve(
                    game = current,
                    torrentsEnabled = preferences.romgiTorrentsEnabled,
                ) { provider ->
                    showSimpleStage("Buscando en $provider…", provider, current.title)
                }
                chain.first?.let { found ->
                    diagnostics.info(
                        "AUTO_SOURCE_RESOLVED",
                        "game=${current.id} provider=${found.provider} file=${found.source.expectedFileName} " +
                            "bytes=${found.source.expectedSize} torrent=${found.source.isMagnet}",
                    )
                    showSimpleStage(
                        "Fuente encontrada · iniciando descarga…",
                        listOfNotNull(found.provider, found.region).joinToString(" · "),
                        found.title ?: current.title,
                    )
                    job = null
                    begin(
                        current = current,
                        source = found.source,
                        resolvedRegion = found.region,
                        sourcePlan = found.sourcePlan,
                    )
                    return@launch
                }

                // 4. ROMgi is the last resort, and only exists for the consoles it knows.
                if (!GameSourceChain.romgiApplies(current.systemId)) {
                    diagnostics.info("AUTO_SOURCE_NOT_FOUND", "game=${current.id} system=${current.systemId} miss=${chain.miss}")
                    job = null
                    ui.cancelButton.visibility = View.GONE
                    showSourceRequired(chain.miss)
                    return@launch
                }

                // 3. Silent secondary fallback catalog if neither Internet Archive nor MiNERVA Expansion had a match
                val catalog = RomgiCatalog(
                    context = this@SessionActivity,
                    allowTorrents = preferences.romgiTorrentsEnabled,
                    preferredRegion = preferences.preferredRegion,
                    internetArchiveAuthenticated = InternetArchiveAuthManager(this@SessionActivity).isLoggedIn(),
                )
                diagnostics.info(
                    "CATALOG_FALLBACK_BEGIN",
                    "game_id=${current.id} torrents=${preferences.romgiTorrentsEnabled} region=${preferences.preferredRegion}",
                )
                catalog.ensureReady(::updateCatalogProgress)
                showSimpleStage("Buscando edición alternativa en el catálogo…", "MiNERVA", current.title)
                val resolved = catalog.resolveEditions(GameDescriptor.fromEntity(current))
                val plan = if (resolved.requiresConfirmation) {
                    chooseRomgiEdition(resolved) ?: run {
                        diagnostics.info("CATALOG_SELECTION_CANCELLED", "game_id=${current.id}")
                        showSimpleStage("Descarga cancelada", "MiNERVA", current.title)
                        ui.helperText.text = "No se descargó ninguna versión. Puedes volver a intentarlo o elegir un archivo propio."
                        ui.pickRomButton.visibility = View.VISIBLE
                        job = null
                        return@launch
                    }
                } else {
                    resolved.recommended.also { selected ->
                        showSimpleStage(
                            if (selected.isMultiDisc) "Edición completa seleccionada · iniciando ${selected.discCount} discos…"
                            else "Versión compatible seleccionada · iniciando descarga…",
                            "MiNERVA · ${selected.region}",
                            selected.editionTitle,
                        )
                    }
                }
                (application as OzApplication).database.gameDao().markRomgiAvailability(current.id, true)
                val dependencies = mutableListOf<Pair<String, ResolvedSource>>()
                if (current.systemId == "arcade-fbneo") {
                    current.biosSets.forEach { setName ->
                        try {
                            dependencies += setName to catalog.resolve(GameDescriptor.bios(setName))
                        } catch (error: Throwable) {
                            diagnostics.info("CATALOG_BIOS_NOT_RESOLVED", "bios=$setName error=${error.message}")
                        }
                    }
                }
                diagnostics.info(
                    "CATALOG_SOURCE_RESOLVED",
                    "edition=${plan.editionTitle} region=${plan.region} format=${plan.format} " +
                        "discs=${plan.discCount} files=${plan.discs.joinToString(",") { it.source.fileName }} " +
                        "torrent=${plan.usesTorrent} dependencies=${dependencies.size}",
                )
                val mainSource = plan.discs.first().source.toAuthorizedSource()
                val downloadSet = plan.toDownloadSet()
                val biosSources = dependencies.map { (name, resolved) -> name to resolved.toAuthorizedSource() }
                job = null
                begin(current, mainSource, biosSources, plan.region, downloadSet)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                diagnostics.error("MINERVA_CATALOG_FAILED", error)
                showFatal("No pude descargar el juego", error.message ?: error.javaClass.simpleName)
            } finally {
                if (job?.isActive != true) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    private fun beginSourceIndexGame(current: GameEntity) {
        if (job?.isActive == true) return
        retryAction = { beginSourceIndexGame(current) }
        showSimpleStage("Resolviendo versión autorizada…", "Oz Source Index", current.title)
        job = lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    requireNotNull(SourceIndexCatalogs.forProjection(current)).resolve(
                        context = this@SessionActivity,
                        selectedGame = current,
                        preferredRegion = preferences.preferredRegion,
                        releaseId = intent.getStringExtra(EXTRA_SOURCE_INDEX_RELEASE_ID),
                        candidateId = intent.getStringExtra(EXTRA_SOURCE_INDEX_CANDIDATE_ID),
                    )
                }
            }.onSuccess { selection ->
                diagnostics.info(
                    "SOURCE_INDEX_CANDIDATE_SELECTED",
                    "game=${selection.game.gameId} release=${selection.release.releaseId} " +
                        "candidate=${selection.candidate.candidateId} provider=${selection.candidate.provider} " +
                        "transport=torrent infohash=${selection.candidate.infoHash} " +
                        "file_index=${selection.candidate.fileIndex} path=${selection.candidate.exactFullPath}",
                )
                job = null
                begin(
                    current = current,
                    source = selection.sourcePlan.selectedSource,
                    resolvedRegion = selection.release.region,
                    sourcePlan = selection.sourcePlan,
                )
            }.onFailure { error ->
                diagnostics.error("SOURCE_INDEX_RESOLUTION_FAILED", error)
                showFatal("No pude resolver la fuente ${current.platform}", error.message ?: error.javaClass.simpleName)
            }
        }
    }

    private suspend fun chooseRomgiEdition(resolution: RomgiEditionResolution): RomgiDownloadPlan? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                var completed = false
                val dialog = ComponentDialog(this@SessionActivity)

                fun finish(value: RomgiDownloadPlan?) {
                    if (completed) return
                    completed = true
                    if (continuation.isActive) continuation.resume(value)
                    if (dialog.isShowing) dialog.dismiss()
                }
                dialog.setContentView(
                    ComposeView(this@SessionActivity).apply {
                        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                        setContent {
                            OzTheme {
                                RomgiEditionPicker(
                                    resolution = resolution,
                                    onConfirm = { finish(it) },
                                    onCancel = { finish(null) },
                                )
                            }
                        }
                    },
                )
                dialog.setOnCancelListener { finish(null) }
                dialog.setOnDismissListener { finish(null) }
                continuation.invokeOnCancellation {
                    runOnUiThread {
                        if (dialog.isShowing) dialog.dismiss()
                    }
                }
                dialog.show()
                dialog.window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setDimAmount(.86f)
                }
            }
        }

    private fun RomgiDownloadPlan.toDownloadSet(): RomDownloadSet? = takeIf { it.isMultiDisc }?.let { plan ->
        RomDownloadSet(
            parentTitle = plan.parentTitle,
            editionTitle = plan.editionTitle,
            region = plan.region,
            format = plan.format,
            artworkUrl = plan.artworkUrl,
            items = plan.discs.map { disc ->
                RomDownloadSet.singleSourceItem(
                    parentTitle = plan.parentTitle,
                    editionTitle = plan.editionTitle,
                    region = plan.region,
                    format = plan.format,
                    discIndex = disc.index,
                    discLabel = disc.label,
                    source = disc.source.toAuthorizedSource(),
                )
            },
        )
    }

    private suspend fun updateCatalogProgress(progress: CatalogProgress) = withContext(Dispatchers.Main) {
        currentSourceLabel = "MiNERVA · Catálogo"
        ui.sourceText.text = "Fuente: $currentSourceLabel"
        ui.statusText.text = progress.stage
        ui.helperText.text = "El catálogo se guarda localmente para acelerar las próximas búsquedas."
        val hasTotal = progress.total > 0L
        ui.progressBar.isIndeterminate = !hasTotal
        val percent = if (hasTotal) ((progress.downloaded * 100L) / progress.total).toInt().coerceIn(0, 100) else null
        if (percent != null) ui.progressBar.progress = percent
        ui.progressPercentText.text = percent?.let { "$it%" } ?: "Preparando…"
        ui.downloadedText.text = when {
            progress.downloaded > 0L && progress.total > 0L -> "${formatBytes(progress.downloaded)} de ${formatBytes(progress.total)}"
            progress.downloaded > 0L -> formatBytes(progress.downloaded)
            else -> "Tamaño pendiente"
        }
        ui.fileInfoText.text = "Base local de MiNERVA"
        ui.speedText.text = "Preparando índice"
        ui.peersText.text = "No aplica"
        ui.etaText.text = "Calculando…"
    }

    private fun ResolvedSource.toAuthorizedSource(): AuthorizedSource {
        val selected = when {
            isTorrent && preferences.romgiTorrentsEnabled -> magnetUri ?: url.takeIf { it.startsWith("https://", true) }
            url.startsWith("https://", true) -> url
            !magnetUri.isNullOrBlank() && preferences.romgiTorrentsEnabled -> magnetUri
            url.startsWith("http://", true) -> error("La fuente disponible usa HTTP sin cifrar y fue bloqueada por seguridad.")
            else -> error("La fuente seleccionada no ofrece un transporte seguro habilitado.")
        } ?: error("La fuente torrent no incluye magnet ni descarga HTTPS segura.")
        return AuthorizedSource(
            value = selected,
            expectedFileName = fileName,
            torrentFileIndex = torrentFileIndex,
            torrentFilePath = torrentFilePath,
            expectedSize = size,
            sourceLabel = "MiNERVA · ${host.ifBlank { sourceId.orEmpty() }}",
            requiresInternetArchiveAuth = requiresAuth,
        )
    }

    private fun isUnmeteredWifi(): Boolean {
        val manager = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun begin(
        current: GameEntity,
        source: AuthorizedSource,
        romgiBiosSources: List<Pair<String, AuthorizedSource>> = emptyList(),
        resolvedRegion: String? = null,
        downloadSet: RomDownloadSet? = null,
        sourcePlan: DownloadSourcePlan? = null,
    ) {
        if (source.isHttp || source.isMagnet) {
            if (!persistentLibrary.hasDestination(current.systemId)) {
                requestPersistentRomFolder(current, source, romgiBiosSources, resolvedRegion, downloadSet, sourcePlan)
                return
            }
            startOrAttachBackgroundDownload(current, source, romgiBiosSources, resolvedRegion, downloadSet, sourcePlan)
            return
        }
        if (job?.isActive == true) return
        retryAction = { begin(current, source, romgiBiosSources, resolvedRegion, downloadSet, sourcePlan) }
        currentSourceLabel = sourceLabelFor(source)
        lastLoggedPhase = null
        resetProgressUi(currentSourceLabel)
        ui.pickRomButton.visibility = View.GONE
        ui.cancelButton.text = "Cancelar"
        ui.cancelButton.visibility = View.VISIBLE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        job = lifecycleScope.launch {
            try {
                diagnostics.info("SESSION_BEGIN", "game_id=${current.id} system=${current.systemId}")
                val directPath = source.takeUnless { it.isHttp || it.isMagnet }
                    ?.let { ExternalPathResolver.resolve(it.value) }
                val configuredEngine = preferences.engineMode(current.systemId)
                val profile = EmulatorProfiles.forSystem(current.systemId)
                val externalMayBeUsed = configuredEngine == EngineMode.EXTERNAL ||
                    configuredEngine == EngineMode.ASK ||
                    (configuredEngine == EngineMode.AUTO && profile?.recommendedEngine != EngineMode.RETROARCH)
                val shareableContentUri = source.value.startsWith("content://", true)
                val directDisplayName = source.expectedFileName
                    ?.takeIf(String::isNotBlank)
                    ?: directPath?.substringAfterLast('/')?.ifBlank { "game.rom" }
                    ?: "game.rom"
                val directNeedsExtraction = RomArchivePreparer.needsNativeExtraction(
                    current.systemId,
                    directDisplayName.substringAfterLast('.', ""),
                )
                if (
                    directPath != null &&
                    current.systemId != "arcade-fbneo" &&
                    !directNeedsExtraction &&
                    (!externalMayBeUsed || shareableContentUri)
                ) {
                    val displayName = directDisplayName
                    showSimpleStage("ROM localizada · abriendo emulador…", currentSourceLabel, displayName, completed = true)
                    diagnostics.info("DIRECT_ROM_READY", "file=$displayName path=$directPath")
                    launchEmulator(
                        current,
                        PublicSessionStore.Entry(
                            displayName = displayName,
                            absolutePath = directPath,
                            mediaUri = source.value.takeIf { it.startsWith("content://", true) }?.let(Uri::parse),
                        ),
                    )
                    return@launch
                }

                val downloader = AuthorizedSourceDownloader(this@SessionActivity, store, diagnostics)
                val mainSourceLabel = currentSourceLabel
                var prepared = downloader.prepare(current, source) { progress ->
                    withContext(Dispatchers.Main) { updateProgress(progress) }
                }
                if (current.systemId == "arcade-fbneo" && romgiBiosSources.isNotEmpty()) {
                    val downloadedBios = linkedMapOf<String, File>()
                    romgiBiosSources.forEachIndexed { index, (setName, biosSource) ->
                        showSimpleStage(
                            "Descargando BIOS ${index + 1}/${romgiBiosSources.size} desde ROMgi…",
                            "MiNERVA · BIOS FBNeo",
                            setName,
                        )
                        val biosGame = current.copy(
                            id = "romgi-bios-$setName",
                            title = "$setName BIOS",
                            systemId = "romgi-bios",
                            romSet = null,
                            biosSetsCsv = "",
                            virtualExtension = "zip",
                        )
                        downloadedBios[setName] = downloader.prepare(biosGame, biosSource) { progress ->
                            withContext(Dispatchers.Main) { updateProgress(progress) }
                        }
                    }
                    prepared = FbneoBiosMerger.mergeDownloadedBios(prepared, downloadedBios, diagnostics).file
                }
                if (current.systemId == "arcade-fbneo" && current.biosSets.isNotEmpty()) {
                    showSimpleStage("Completando dependencias de FBNeo…", "BIOS configuradas", prepared.name)
                    val biosResult = FbneoBiosMerger.mergeConfiguredBios(
                        context = this@SessionActivity,
                        biosTreeUri = preferences.fbneoBiosTreeUri,
                        gameArchive = prepared,
                        requestedSets = current.biosSets,
                        diagnostics = diagnostics,
                    )
                    prepared = biosResult.file
                    if (biosResult.missingSets.isNotEmpty()) {
                        diagnostics.info(
                            "FBNEO_BIOS_NOT_CONFIGURED",
                            "missing=${biosResult.missingSets.joinToString(",")} target=${prepared.name}",
                        )
                    }
                }
                prepared = RomArchivePreparer.prepare(current, prepared, store, diagnostics)
                RomPreparedFileValidator.validate(current, prepared, diagnostics)
                currentSourceLabel = mainSourceLabel
                showSimpleStage(
                    "ROM lista · preparando acceso del emulador…",
                    mainSourceLabel,
                    if (current.systemId == "arcade-fbneo") {
                        "${prepared.name} · ${formatBytes(prepared.length())} · romset exacto; si FBNeo informa archivos faltantes, actualiza el set según el DAT de la versión del core"
                    } else {
                        "${prepared.name} · ${formatBytes(prepared.length())}"
                    },
                    completed = true,
                )
                val published = if (source.isHttp || source.isMagnet) {
                    showSimpleStage("Guardando ROM en tu biblioteca…", "Biblioteca ROMs", prepared.name)
                    val stored = withContext(Dispatchers.IO) {
                        persistentLibrary.persist(current, prepared, resolvedRegion)
                    }
                    val directPath = ExternalPathResolver.resolve(stored.uri.toString())
                    diagnostics.info(
                        "PERSISTENT_ROM_SAVED",
                        "game_id=${current.id} system=${current.systemId} region=${stored.region} bytes=${stored.bytes} sha256=${stored.sha256} direct_path=${directPath != null}",
                    )
                    showSimpleStage(
                        "ROM guardada · lista para jugar",
                        "Biblioteca ROMs",
                        "${stored.displayName} · ${formatBytes(stored.bytes)}",
                        completed = true,
                    )
                    if (directPath != null) {
                        PublicSessionStore.Entry(stored.displayName, directPath, stored.uri)
                    } else {
                        // Current stable RetroArch launch contracts still commonly expect a
                        // filesystem path. Keep the persistent SAF copy as source of truth and
                        // create only a local compatibility mirror when a path cannot be derived.
                        withContext(Dispatchers.IO) { publicStore.publish(prepared) }.copy(mediaUri = stored.uri)
                    }
                } else {
                    withContext(Dispatchers.IO) { publicStore.publish(prepared) }
                }
                launchEmulator(current, published)
            } catch (cancelled: CancellationException) {
                diagnostics.info("SESSION_CANCELLED", "game_id=${current.id}")
                throw cancelled
            } catch (error: Throwable) {
                diagnostics.error("SESSION_FAILED", error)
                showFatal("No pude preparar el juego", error.message ?: error.javaClass.simpleName)
            } finally {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    private fun updateProgress(progress: AuthorizedSourceDownloader.Progress) {
        val state = SessionProgressFormatter.build(progress)
        ui.sourceText.text = "Fuente: $currentSourceLabel"
        ui.statusText.text = progress.stage
        ui.helperText.text = state.helperText
        ui.elapsedText.text = "Tiempo: ${state.elapsedText}"
        ui.progressPercentText.text = state.percentageText
        ui.progressBar.isIndeterminate = state.percentage == null
        state.percentage?.let { ui.progressBar.progress = it }
        ui.fileInfoText.text = progress.fileName.ifBlank { "Esperando nombre del archivo" }
        ui.downloadedText.text = state.transferredText
        ui.speedText.text = state.speedText
        ui.peersText.text = state.peersText
        ui.etaText.text = state.etaText

        ui.stallWarningText.visibility = if (progress.stalled) View.VISIBLE else View.GONE
        ui.stallWarningText.text = progress.stallMessage.orEmpty()
        ui.retryButton.visibility = if (progress.stalled && retryAction != null) View.VISIBLE else View.GONE
        ui.pickRomButton.visibility = if (progress.stalled) View.VISIBLE else View.GONE

        if (lastLoggedPhase != progress.phase) {
            lastLoggedPhase = progress.phase
            diagnostics.info(
                "SESSION_PHASE",
                "phase=${progress.phase} source=$currentSourceLabel file=${progress.fileName} total=${progress.total}",
            )
        }
    }

    private fun sourceLabelFor(source: AuthorizedSource): String = source.sourceLabel?.takeIf { it.isNotBlank() } ?: when {
        source.isMagnet -> "MiNERVA · Torrent"
        source.isHttp -> "Internet Archive · HTTPS"
        source.isFilePath -> "Biblioteca local"
        source.isContent -> "Archivo propio"
        else -> "Fuente autorizada"
    }

    private fun resetProgressUi(sourceLabel: String) {
        ui.preparationCompose.visibility = View.GONE
        ui.sessionIdentityColumn.visibility = View.VISIBLE
        ui.downloadProgressContainer.visibility = View.VISIBLE
        currentSourceLabel = sourceLabel
        ui.sourceText.text = "Fuente: $sourceLabel"
        ui.statusText.text = "Preparando sesión…"
        ui.helperText.text = "Oz está preparando la sesión de juego."
        ui.progressBar.isIndeterminate = true
        ui.progressPercentText.text = "Calculando…"
        ui.elapsedText.text = "Tiempo: 00:00"
        ui.fileInfoText.text = "Esperando nombre del archivo"
        ui.downloadedText.text = "Tamaño pendiente"
        ui.speedText.text = "Esperando datos"
        ui.peersText.text = "Sin pares conectados"
        ui.etaText.text = "Calculando…"
        ui.stallWarningText.visibility = View.GONE
        ui.retryButton.visibility = View.GONE
        ui.pickRomButton.visibility = View.GONE
        ui.pauseDownloadButton.visibility = View.GONE
        ui.deletePartialButton.visibility = View.GONE
    }

    private fun showSimpleStage(
        stage: String,
        sourceLabel: String,
        fileName: String = "",
        completed: Boolean = false,
    ) {
        currentSourceLabel = sourceLabel
        ui.sourceText.text = "Fuente: $sourceLabel"
        ui.statusText.text = stage
        ui.helperText.text = if (completed) {
            "La preparación terminó; Oz está transfiriendo el control al emulador."
        } else {
            "Oz continúa trabajando. Esta etapa no tiene un porcentaje de descarga propio."
        }
        ui.fileInfoText.text = fileName.ifBlank { "Preparando archivo" }
        ui.progressBar.isIndeterminate = !completed
        if (completed) ui.progressBar.progress = 100
        ui.progressPercentText.text = if (completed) "100%" else "Preparando…"
        ui.downloadedText.text = if (completed) "Completado" else "Tamaño pendiente"
        ui.speedText.text = "No aplica"
        ui.peersText.text = "No aplica"
        ui.etaText.text = if (completed) "Completado" else "Calculando…"
        ui.stallWarningText.visibility = View.GONE
        ui.retryButton.visibility = View.GONE
        ui.pauseDownloadButton.visibility = View.GONE
        ui.deletePartialButton.visibility = View.GONE
    }

    private fun startOrAttachBackgroundDownload(
        current: GameEntity,
        source: AuthorizedSource,
        biosSources: List<Pair<String, AuthorizedSource>>,
        resolvedRegion: String?,
        downloadSet: RomDownloadSet? = null,
        sourcePlan: DownloadSourcePlan? = null,
    ) {
        retryAction = { startOrAttachBackgroundDownload(current, source, biosSources, resolvedRegion, downloadSet, sourcePlan) }
        val taskStore = RomDownloadTaskStore(this)
        val existing = taskStore.get(current.id)
        if (
            existing?.isActive == true && existing.source == source &&
            (sourcePlan == null || existing.sourcePlan.selectedCandidate.identity == sourcePlan.selectedCandidate.identity) &&
            existing.downloadSet?.signature == downloadSet?.signature &&
            !RomDownloadTaskStore.isOrphaned(existing)
        ) {
            attachBackgroundDownload(current, existing)
            return
        }
        val pending = PendingBackgroundSchedule(current, source, biosSources, resolvedRegion, downloadSet, sourcePlan)
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingBackgroundSchedule = pending
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        scheduleBackgroundDownload(current, source, biosSources, resolvedRegion, downloadSet, sourcePlan)
    }

    private fun scheduleBackgroundDownload(
        current: GameEntity,
        source: AuthorizedSource,
        biosSources: List<Pair<String, AuthorizedSource>>,
        resolvedRegion: String?,
        downloadSet: RomDownloadSet? = null,
        sourcePlan: DownloadSourcePlan? = null,
    ) {
        // Same decision as the game page: say it before queuing when the phone cannot hold the game.
        val spaceCheck = RomPayloadPolicy.spacePreflight(this, current.id, source, downloadSet)
        diagnostics.info("SPACE_PREFLIGHT", RomPayloadPolicy.describe(spaceCheck))
        when (spaceCheck) {
            is RomPayloadPolicy.SpaceCheck.NotEnough -> {
                showFatal("No hay espacio suficiente", RomPayloadPolicy.noSpaceMessage(spaceCheck.neededBytes, spaceCheck.freeBytes))
                return
            }
            is RomPayloadPolicy.SpaceCheck.MayRunShort ->
                Toast.makeText(
                    this,
                    RomPayloadPolicy.mayRunShortMessage(spaceCheck.expectedBytes, spaceCheck.neededBytes, spaceCheck.freeBytes),
                    Toast.LENGTH_LONG,
                ).show()
            else -> Unit
        }
        val result = runCatching {
            RomDownloadScheduler.schedule(
                this,
                current,
                source,
                biosSources,
                resolvedRegion,
                externalLauncher = returnToExternalLauncher,
                downloadSet = downloadSet,
                sourcePlan = sourcePlan,
            )
        }.getOrElse { error ->
            showFatal("No pude iniciar la descarga", error.message ?: error.javaClass.simpleName)
            return
        }
        diagnostics.info(
            "BACKGROUND_DOWNLOAD_SCHEDULED",
            "game_id=${current.id} task=${result.snapshot.taskId} mode=${result.mode.name}",
        )
        Toast.makeText(
            this,
            if (result.mode == RomDownloadScheduler.Mode.USER_INITIATED_JOB) {
                "Descarga iniciada. Puedes minimizar Oz; Android la mantendrá en segundo plano."
            } else {
                "Descarga iniciada en segundo plano con servicio visible."
            },
            Toast.LENGTH_LONG,
        ).show()
        attachBackgroundDownload(current, result.snapshot)
    }

    private fun attachBackgroundDownload(current: GameEntity, initial: RomDownloadTaskSnapshot) {
        if (RomDownloadTaskStore.isOrphaned(initial)) {
            resumeOrphanedDownload(current, initial)
            return
        }
        currentSourceLabel = sourceLabelFor(initial.source)
        renderBackgroundSnapshot(initial)
        backgroundMonitorJob?.cancel()
        backgroundMonitorJob = lifecycleScope.launch {
            while (true) {
                val snapshot = RomDownloadTaskStore(this@SessionActivity).get(current.id) ?: return@launch
                if (activityVisible) renderBackgroundSnapshot(snapshot)
                if (RomDownloadTaskStore.isOrphaned(snapshot)) {
                    resumeOrphanedDownload(current, snapshot)
                    return@launch
                }
                when (snapshot.status) {
                    RomDownloadStatus.QUEUED, RomDownloadStatus.RUNNING -> delay(500L)
                    RomDownloadStatus.SUCCESS -> {
                        if (activityVisible && lastBackgroundTaskHandled != snapshot.taskId) {
                            lastBackgroundTaskHandled = snapshot.taskId
                            val shouldAutoLaunch = returnToExternalLauncher ||
                                (!intent.getBooleanExtra(EXTRA_DOWNLOAD_ONLY, false) && preferences.autoLaunchAfterDownload)
                            resumeCompletedBackgroundDownload(current, autoLaunch = shouldAutoLaunch)
                        }
                        return@launch
                    }
                    RomDownloadStatus.FAILED -> {
                        if (activityVisible) showBackgroundFailure(current, snapshot)
                        return@launch
                    }
                    RomDownloadStatus.CANCELLED -> {
                        if (activityVisible) showBackgroundPaused(current, snapshot)
                        return@launch
                    }
                }
            }
        }
    }

    /** The task says "downloading" but its worker died with the process: start it again from its bytes. */
    private fun resumeOrphanedDownload(current: GameEntity, snapshot: RomDownloadTaskSnapshot) {
        diagnostics.info(
            "DOWNLOAD_ORPHAN_RESUMED",
            "game_id=${current.id} downloaded=${snapshot.downloaded} silent_ms=${System.currentTimeMillis() - snapshot.updatedAt}",
        )
        scheduleBackgroundDownload(
            current,
            snapshot.source,
            snapshot.biosSources,
            snapshot.resolvedRegion,
            snapshot.downloadSet,
            snapshot.sourcePlan,
        )
    }

    private fun restoreBackgroundDownloadUi(current: GameEntity) {
        val snapshot = RomDownloadTaskStore(this).get(current.id) ?: return
        when (snapshot.status) {
            RomDownloadStatus.QUEUED, RomDownloadStatus.RUNNING -> attachBackgroundDownload(current, snapshot)
            RomDownloadStatus.SUCCESS -> {
                if (intent.getBooleanExtra(EXTRA_BACKGROUND_DOWNLOAD, false)) {
                    intent.removeExtra(EXTRA_BACKGROUND_DOWNLOAD)
                    if (lastBackgroundTaskHandled != snapshot.taskId) {
                        lastBackgroundTaskHandled = snapshot.taskId
                        resumeCompletedBackgroundDownload(current, autoLaunch = true)
                    }
                } else {
                    resumeCompletedBackgroundDownload(current, autoLaunch = false)
                }
            }
            RomDownloadStatus.FAILED -> showBackgroundFailure(current, snapshot)
            RomDownloadStatus.CANCELLED -> showBackgroundPaused(current, snapshot)
        }
    }

    private fun pauseBackgroundDownload() {
        val current = game ?: return
        val taskStore = RomDownloadTaskStore(this)
        val snapshot = taskStore.get(current.id) ?: return
        if (!snapshot.isActive) return

        ui.pauseDownloadButton.isEnabled = false
        RomDownloadScheduler.cancel(
            context = this,
            gameId = current.id,
            keepPartial = true,
        )

        val paused = taskStore.get(current.id) ?: snapshot
        showBackgroundPaused(current, paused)
    }

    private fun showBackgroundPaused(current: GameEntity, snapshot: RomDownloadTaskSnapshot) {
        val taskStore = RomDownloadTaskStore(this)
        val hasPartial = taskStore.hasPartial(current.id)

        // Preserve the last real download snapshot while paused.
        // A paused download must never fall back to the generic preparation UI.
        renderBackgroundSnapshot(snapshot)
        ui.statusText.text = "Descarga pausada"
        ui.stallWarningText.visibility = View.GONE
        ui.speedText.text = "Pausada"
        ui.etaText.text = "Se recalculará al reanudar"

        if (snapshot.total <= 0L) {
            // There is no truthful percentage when the complete size is unknown.
            // Stop the indeterminate animation: the transfer is paused.
            ui.progressBar.isIndeterminate = false
            ui.progressPercentText.text = "Progreso conservado"
        }
        ui.helperText.text = if (hasPartial) {
            "La parte descargada se conserva. Puedes reanudar desde los datos guardados o borrar el parcial."
        } else {
            "La descarga se pausó antes de guardar datos. Puedes iniciarla nuevamente cuando quieras."
        }
        retryAction = {
            begin(
                current,
                snapshot.source,
                snapshot.biosSources,
                snapshot.resolvedRegion,
                snapshot.downloadSet,
            )
        }
    }

    private fun renderBackgroundSnapshot(snapshot: RomDownloadTaskSnapshot) {
        val progress = AuthorizedSourceDownloader.Progress(
            stage = snapshot.stage.ifBlank { "Descargando en segundo plano…" },
            downloaded = snapshot.downloaded,
            total = snapshot.total,
            bytesPerSecond = snapshot.bytesPerSecond,
            peers = snapshot.peers,
            fileName = snapshot.fileName,
            phase = AuthorizedSourceDownloader.Phase.DOWNLOADING,
            elapsedMillis = (System.currentTimeMillis() - snapshot.startedAt).coerceAtLeast(0L),
            etaSeconds = if (snapshot.total > snapshot.downloaded && snapshot.bytesPerSecond > 0L) {
                (snapshot.total - snapshot.downloaded) / snapshot.bytesPerSecond
            } else null,
        )
        updateProgress(progress)
        ui.helperText.text = "La descarga es independiente de esta pantalla. Puedes minimizar o cerrar esta vista y seguirá en segundo plano."
        renderBackgroundActions(snapshot)
    }

    private fun renderBackgroundActions(snapshot: RomDownloadTaskSnapshot) {
        ui.pauseDownloadButton.isEnabled = true

        when (snapshot.status) {
            RomDownloadStatus.QUEUED,
            RomDownloadStatus.RUNNING -> {
                ui.pauseDownloadButton.text = "Pausar descarga"
                ui.pauseDownloadButton.visibility = View.VISIBLE
                ui.retryButton.visibility = View.GONE
                ui.pickRomButton.visibility = View.GONE
                ui.deletePartialButton.visibility = View.GONE
                ui.cancelButton.text = "Cerrar pantalla"
                ui.cancelButton.visibility = View.VISIBLE
            }

            RomDownloadStatus.CANCELLED -> {
                val hasPartial = RomDownloadTaskStore(this).hasPartial(snapshot.gameId)
                ui.pauseDownloadButton.visibility = View.GONE
                ui.retryButton.text = "Reanudar descarga"
                ui.retryButton.visibility = View.VISIBLE
                ui.pickRomButton.visibility = View.GONE
                ui.deletePartialButton.visibility =
                    if (hasPartial) View.VISIBLE else View.GONE
                ui.cancelButton.text = "Cerrar"
                ui.cancelButton.visibility = View.VISIBLE
            }

            RomDownloadStatus.FAILED -> {
                val hasPartial = RomDownloadTaskStore(this).hasPartial(snapshot.gameId)
                ui.pauseDownloadButton.visibility = View.GONE
                ui.retryButton.text = "Reanudar descarga"
                ui.retryButton.visibility = View.VISIBLE
                ui.pickRomButton.visibility = View.VISIBLE
                ui.deletePartialButton.visibility =
                    if (hasPartial) View.VISIBLE else View.GONE
                ui.cancelButton.text = "Cerrar"
                ui.cancelButton.visibility = View.VISIBLE
            }

            RomDownloadStatus.SUCCESS -> {
                ui.pauseDownloadButton.visibility = View.GONE
                ui.retryButton.visibility = View.GONE
                ui.pickRomButton.visibility = View.GONE
                ui.deletePartialButton.visibility = View.GONE
                ui.cancelButton.text = "Cerrar"
                ui.cancelButton.visibility = View.VISIBLE
            }
        }
    }

    private fun showBackgroundFailure(current: GameEntity, snapshot: RomDownloadTaskSnapshot) {
        currentSourceLabel = sourceLabelFor(snapshot.source)
        retryAction = { begin(current, snapshot.source, snapshot.biosSources, snapshot.resolvedRegion, snapshot.downloadSet) }
        renderBackgroundSnapshot(snapshot)
        ui.statusText.text = "Descarga interrumpida"
        ui.fileInfoText.text = snapshot.error ?: "La conexión se interrumpió."
        ui.helperText.text = "Puedes reanudar desde los bytes conservados o borrar la descarga parcial."
    }

    private fun resumeCompletedBackgroundDownload(current: GameEntity, autoLaunch: Boolean) {
        backgroundMonitorJob?.cancel()
        backgroundMonitorJob = null
        lifecycleScope.launch {
            val stored = persistentLibrary.resolve(current)
            if (stored == null) {
                showFatal("ROM no disponible", "La descarga terminó, pero Android ya no puede abrir el archivo guardado.")
                return@launch
            }
            if (autoLaunch) {
                showSimpleStage("Descarga completa · finalizando acceso…", "Biblioteca ROMs", stored.displayName, completed = true)
                if (stored.isMultiDisc) {
                    try {
                        launchStoredMultiDisc(current, stored, fresh = true)
                    } catch (error: Throwable) {
                        diagnostics.error("MULTIDISC_FRESH_LAUNCH_FAILED", error)
                        showFatal(
                            "Juego guardado, pero no pude abrir la lista multidisco",
                            error.message ?: "Android no terminó de publicar todos los discos para RetroArch.",
                        )
                    }
                } else if (current.systemId == "ps1") {
                    try {
                        val entry = prepareFreshPs1LaunchEntry(current, stored)
                        launchEmulator(current, entry)
                    } catch (error: Throwable) {
                        diagnostics.error("PS1_FRESH_LAUNCH_BARRIER_FAILED", error)
                        showFatal(
                            "PS1 guardado, pero no pude abrirlo todavía",
                            error.message ?: "Android no terminó de publicar el archivo para RetroArch.",
                        )
                    }
                } else {
                    begin(current, stored.asSource())
                }
            } else {
                showSimpleStage("Descarga completa", "Biblioteca ROMs", stored.displayName, completed = true)
                ui.helperText.text = if (stored.isMultiDisc) {
                    "Los ${stored.members.size} discos y su lista M3U quedaron guardados. Pulsa Jugar ahora."
                } else {
                    "La ROM quedó guardada. Pulsa Jugar ahora o continúa desde la notificación."
                }
                retryAction = {
                    if (stored.isMultiDisc) {
                        lifecycleScope.launch {
                            runCatching { launchStoredMultiDisc(current, stored, fresh = false) }
                                .onFailure { showFatal("No pude abrir el juego multidisco", it.message ?: it.javaClass.simpleName) }
                        }
                    } else {
                        begin(current, stored.asSource())
                    }
                }
                ui.retryButton.text = "Jugar ahora"
                ui.retryButton.visibility = View.VISIBLE
                ui.deletePartialButton.visibility = View.GONE
                ui.cancelButton.text = "Cerrar"
                ui.cancelButton.visibility = View.VISIBLE
            }
        }
    }

    private suspend fun launchStoredMultiDisc(
        current: GameEntity,
        stored: PersistentRomLibrary.StoredRom,
        fresh: Boolean,
    ) {
        require(stored.isMultiDisc) { "El registro persistente no contiene un conjunto multidisco válido." }
        showSimpleStage(
            if (fresh) "Finalizando acceso a todos los discos…" else "Lista multidisco localizada · abriendo emulador…",
            "Biblioteca ROMs · ${stored.members.size} discos",
            stored.displayName,
            completed = !fresh,
        )
        val entry = prepareMultiDiscLaunchEntry(stored, fresh)
        diagnostics.info(
            "MULTIDISC_LAUNCH_READY",
            "game_id=${current.id} discs=${stored.members.size} playlist=${entry.displayName} mirrored=${entry.mediaUri != stored.uri}",
        )
        launchEmulator(current, entry)
    }

    private suspend fun prepareMultiDiscLaunchEntry(
        stored: PersistentRomLibrary.StoredRom,
        fresh: Boolean,
    ): PublicSessionStore.Entry = withContext(Dispatchers.IO) {
        val playlistPath = ExternalPathResolver.resolve(stored.uri.toString())
        val memberPaths = stored.members.sortedBy { it.discIndex }
            .map { member -> member to ExternalPathResolver.resolve(member.uri.toString()) }
        val playlistFile = playlistPath?.let(::File)
        val sameFolder = playlistFile != null && memberPaths.all { (_, path) ->
            val file = path?.let(::File)
            file != null && file.isFile && file.canRead() && file.parentFile == playlistFile.parentFile
        }
        val directReady = !fresh && playlistFile?.isFile == true && playlistFile.canRead() && sameFolder
        if (directReady) {
            return@withContext PublicSessionStore.Entry(stored.displayName, playlistFile.absolutePath, stored.uri)
        }
        // A fresh multi-disc save is mirrored as one unit. Copying only the M3U would leave its
        // relative rows pointing at files RetroArch cannot see through the SAF URI boundary.
        publicStore.publishSet(stored)
    }

    /**
     * A freshly persisted PS1 disc can become visible through SAF a fraction of a second before
     * the corresponding shared-storage path is fully stable for another app. The normal second
     * launch naturally happens after that propagation window, which is why the same game can work
     * immediately when opened again. This barrier keeps the first auto-launch from racing Android
     * storage propagation.
     *
     * We prefer the persistent direct path once it has stayed readable with the expected size for
     * several consecutive probes. If it does not stabilize quickly, Oz uses its existing public
     * compatibility mirror from the authoritative SAF URI instead of handing RetroArch a dubious
     * path. No ROM is downloaded again.
     */
    private suspend fun prepareFreshPs1LaunchEntry(
        current: GameEntity,
        stored: PersistentRomLibrary.StoredRom,
    ): PublicSessionStore.Entry {
        val directPath = ExternalPathResolver.resolve(stored.uri.toString())
        diagnostics.info(
            "PS1_FRESH_LAUNCH_BARRIER_BEGIN",
            "game_id=${current.id} file=${stored.displayName} bytes=${stored.bytes} direct_path=${directPath != null}",
        )

        val readyPath = awaitStableFreshRomPath(stored, directPath)
        if (readyPath != null) {
            diagnostics.info(
                "PS1_FRESH_LAUNCH_BARRIER_READY",
                "game_id=${current.id} file=${stored.displayName} path=${readyPath.substringAfterLast('/')} bytes=${stored.bytes}",
            )
            showSimpleStage(
                "ROM verificada · abriendo PlayStation…",
                "Biblioteca ROMs",
                stored.displayName,
                completed = true,
            )
            return PublicSessionStore.Entry(stored.displayName, readyPath, stored.uri)
        }

        showSimpleStage(
            "Finalizando acceso compatible con RetroArch…",
            "Biblioteca ROMs",
            stored.displayName,
            completed = true,
        )
        val mirrored = withContext(Dispatchers.IO) {
            publicStore.publish(stored.uri, stored.displayName)
        }
        val mirrorFile = File(mirrored.absolutePath)
        require(mirrorFile.isFile && mirrorFile.canRead() && mirrorFile.length() > 0L) {
            "La ROM de PS1 se guardó correctamente, pero Android aún no permite preparar una copia legible para RetroArch."
        }
        if (stored.bytes > 0L) {
            require(mirrorFile.length() == stored.bytes) {
                "La copia temporal de PS1 quedó incompleta (${mirrorFile.length()} de ${stored.bytes} bytes)."
            }
        }
        diagnostics.info(
            "PS1_FRESH_LAUNCH_BARRIER_MIRROR",
            "game_id=${current.id} file=${stored.displayName} mirror_bytes=${mirrorFile.length()}",
        )
        return mirrored.copy(mediaUri = stored.uri)
    }

    private suspend fun awaitStableFreshRomPath(
        stored: PersistentRomLibrary.StoredRom,
        directPath: String?,
    ): String? = withContext(Dispatchers.IO) {
        if (directPath.isNullOrBlank()) return@withContext null
        val file = File(directPath)
        var stableSamples = 0
        repeat(PS1_FRESH_PATH_MAX_PROBES) { probe ->
            val uriReadable = runCatching {
                contentResolver.openInputStream(stored.uri)?.use { input ->
                    input.read(ByteArray(PS1_FRESH_PROBE_BYTES)) > 0
                } == true
            }.getOrDefault(false)
            val length = runCatching { file.length() }.getOrDefault(0L)
            val expectedMatches = stored.bytes <= 0L || length == stored.bytes
            val pathReady = file.isFile && file.canRead() && length > 0L && expectedMatches

            if (uriReadable && pathReady) {
                stableSamples += 1
                if (stableSamples >= PS1_FRESH_PATH_STABLE_SAMPLES) {
                    // Give FUSE/DocumentsProvider one last short propagation window, then verify
                    // again immediately before RetroArch receives the path.
                    delay(PS1_FRESH_PATH_SETTLE_MS)
                    val finalLength = runCatching { file.length() }.getOrDefault(0L)
                    val finalExpectedMatches = stored.bytes <= 0L || finalLength == stored.bytes
                    if (file.isFile && file.canRead() && finalLength > 0L && finalExpectedMatches) {
                        return@withContext directPath
                    }
                    stableSamples = 0
                }
            } else {
                stableSamples = 0
            }

            diagnostics.info(
                "PS1_FRESH_LAUNCH_BARRIER_WAIT",
                "probe=${probe + 1}/$PS1_FRESH_PATH_MAX_PROBES uri=$uriReadable path=$pathReady bytes=$length expected=${stored.bytes}",
            )
            delay(PS1_FRESH_PATH_POLL_MS)
        }
        null
    }

    private fun deleteCurrentPartialDownload() {
        val current = game ?: return
        val store = RomDownloadTaskStore(this)
        val snapshot = store.get(current.id) ?: return
        SessionDialogBuilder(ui)
            .setTitle("Borrar descarga parcial")
            .setMessage("Se eliminarán los bytes incompletos de ${snapshot.fileName.ifBlank { current.title }}. La ROM guardada en tu biblioteca, si existe, no se tocará.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar") { _, _ ->
                RomDownloadScheduler.cancel(this, current.id, keepPartial = false)
                ui.deletePartialButton.visibility = View.GONE
                showSimpleStage("Descarga parcial eliminada", "Biblioteca ROMs", current.title)
                ui.helperText.text = "Puedes volver a iniciar la descarga cuando quieras."
            }
            .show()
    }

    private fun requestPersistentRomFolder(
        current: GameEntity,
        source: AuthorizedSource,
        biosSources: List<Pair<String, AuthorizedSource>>,
        resolvedRegion: String?,
        downloadSet: RomDownloadSet? = null,
        sourcePlan: DownloadSourcePlan? = null,
    ) {
        pendingPersistentDownload = PendingPersistentDownload(current, source, biosSources, resolvedRegion, downloadSet, sourcePlan)
        showSimpleStage("Elige dónde conservar tus ROMs", "Biblioteca ROMs", current.title)
        SessionDialogBuilder(ui)
            .setTitle("Biblioteca ROMs persistente")
            .setMessage(
                "Oz descargará este juego una sola vez y lo conservará. Selecciona la carpeta compartida de ROMs que también usas con RetroArch. " +
                    "Android recordará el permiso; Oz no escribirá en carpetas privadas de RetroArch.",
            )
            .setPositiveButton("Elegir carpeta ROMs") { _, _ ->
                romLibraryPicker.launch(preferences.globalRomTreeUri)
            }
            .setNegativeButton("Cancelar") { _, _ ->
                pendingPersistentDownload = null
                showSimpleStage("Descarga cancelada", "MiNERVA", current.title)
            }
            .show()
    }

    private fun persistTree(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    private fun retryCurrentAttempt() {
        val action = retryAction ?: return
        replaceCurrentAttempt(action)
    }

    private fun replaceCurrentAttempt(action: () -> Unit) {
        val previous = job
        job = null
        previous?.cancel()
        lifecycleScope.launch {
            previous?.join()
            withContext(Dispatchers.IO) {
                store.deleteAll()
                publicStore.deleteAll()
            }
            action()
        }
    }


    private suspend fun launchEmulator(current: GameEntity, entry: PublicSessionStore.Entry) {
        val profile = EmulatorProfiles.forSystem(current.systemId)
        val mode = preferences.engineMode(current.systemId)
        val selectedApp = profile?.let {
            externalEmulatorManager.selectedOrRecommended(
                it,
                preferences.externalEmulatorPackage(current.systemId),
            )
        }
        val mediaUri = entry.mediaUri
        val extension = entry.displayName.substringAfterLast('.', "").lowercase()
        val externalReady = profile != null && selectedApp != null && mediaUri != null &&
            extension in selectedApp.acceptedExtensions &&
            externalEmulatorManager.canLaunch(selectedApp, mediaUri, entry.displayName)

        val prefersExternal = profile?.recommendedEngine == EngineMode.EXTERNAL ||
            profile?.recommendedEngine == EngineMode.AUTO
        if (ExternalEntryChooser.retroArchFormatBlock(
                fileName = entry.displayName,
                mode = mode,
                externalReady = externalReady,
                prefersExternal = prefersExternal,
                retroArchExtensions = profile?.acceptedExtensions,
            )
        ) {
            val extLabel = extension.ifBlank { "sin extensión" }
            diagnostics.info(
                "RETROARCH_FORMAT_BLOCKED_EARLY",
                "system=${current.systemId} ext=$extLabel mode=${mode.name}",
            )
            showFatal(
                "No puedo abrir este juego",
                "RetroArch no abre el formato .$extLabel para ${current.platform}.",
            )
            return
        }

        when (mode) {
            EngineMode.RETROARCH -> launchRetroArch(current, entry)
            EngineMode.EXTERNAL -> {
                if (externalReady) launchExternal(current, entry, selectedApp!!, mediaUri!!)
                else showExternalUnavailable(current, entry, profile, selectedApp, extension)
            }
            EngineMode.ASK -> showEngineChooser(current, entry, profile, selectedApp, mediaUri, externalReady)
            EngineMode.AUTO -> {
                if (prefersExternal && externalReady) {
                    launchExternal(current, entry, selectedApp!!, mediaUri!!)
                } else {
                    ui.statusText.text = "Motor automático: RetroArch"
                    ui.fileInfoText.text = "${entry.displayName} · ${profile?.retroArchCore ?: current.coreId.orEmpty()}"
                    diagnostics.info(
                        "ENGINE_AUTO_SELECTED",
                        "system=${current.systemId} engine=retroarch external_ready=$externalReady",
                    )
                    launchRetroArch(current, entry)
                }
            }
        }
    }

    private fun launchExternal(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        app: ExternalEmulatorApp,
        uri: Uri,
    ) {
        ui.statusText.text = "Abriendo ${app.name}…"
        ui.fileInfoText.text = "${entry.displayName} · ${app.packageName}"
        diagnostics.info(
            "EXTERNAL_EMULATOR_SELECTED",
            "system=${current.systemId} package=${app.packageName} uri_scheme=${uri.scheme}",
        )
        emulatorLaunched = true
        if (externalEmulatorManager.launch(app, uri, entry.displayName)) {
            markPlayed(current.id)
            lifecycleScope.launch { showBiosNotice(current, app.name) }
            diagnostics.info("EMULATOR_LAUNCHED", "package=${app.packageName} file=${entry.displayName}")
        } else {
            emulatorLaunched = false
            showExternalUnavailable(current, entry, EmulatorProfiles.forSystem(current.systemId), app, entry.displayName.substringAfterLast('.', ""))
        }
    }

    private fun showEngineChooser(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        profile: EmulatorProfile?,
        app: ExternalEmulatorApp?,
        uri: Uri?,
        externalReady: Boolean,
    ) {
        val options = mutableListOf<Pair<String, () -> Unit>>()
        if (externalReady && app != null && uri != null) {
            options += "${app.name} · ${app.packageName}" to {
                launchExternal(current, entry, app, uri)
            }
        }
        options += "RetroArch · ${profile?.retroArchCore ?: current.coreId.orEmpty()}" to {
            lifecycleScope.launch {
                runCatching { launchRetroArch(current, entry) }
                    .onFailure { showFatal("No pude abrir RetroArch", it.message ?: it.javaClass.simpleName) }
            }
        }
        SessionDialogBuilder(ui)
            .setTitle("Elegir motor para ${current.platform}")
            .setMessage("Archivo: ${entry.displayName}\nOz solo muestra motores que puede validar en este dispositivo.")
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options.getOrNull(which)?.second?.invoke() }
            .setNeutralButton("Configurar") { _, _ -> openComposeSettings() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun openComposeSettings() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_ROUTE, "settings")
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
        )
    }

    private fun showExternalUnavailable(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        profile: EmulatorProfile?,
        app: ExternalEmulatorApp?,
        extension: String,
    ) {
        val reason = when {
            app == null -> "No existe una integración externa documentada para ${current.platform}."
            !externalEmulatorManager.isInstalled(app.packageName) -> "${app.name} no está instalado."
            app.launchKind == ExternalLaunchKind.APP_ONLY -> "${app.name} está instalado, pero su actividad de emulación no es exportada por el manifiesto actual."
            entry.mediaUri == null -> "El archivo no dispone de un content URI compartible."
            extension !in app.acceptedExtensions -> "El formato .$extension no está declarado para ${app.name}."
            else -> "Android no confirmó una actividad exportada compatible para ${app.name}."
        }
        diagnostics.info(
            "EXTERNAL_EMULATOR_UNAVAILABLE",
            "system=${current.systemId} package=${app?.packageName.orEmpty()} extension=$extension",
        )
        val dialog = SessionDialogBuilder(ui)
            .setTitle("Emulador externo no disponible")
            .setMessage("$reason\n\nOz permanecerá abierto. Puedes usar RetroArch o revisar la configuración por sistema.")
            .setPositiveButton("Usar RetroArch") { _, _ ->
                lifecycleScope.launch {
                    runCatching { launchRetroArch(current, entry) }
                        .onFailure { showFatal("No pude abrir RetroArch", it.message ?: it.javaClass.simpleName) }
                }
            }
            .setNeutralButton("Configurar") { _, _ -> openComposeSettings() }
        if (app != null && externalEmulatorManager.isInstalled(app.packageName) && app.launchKind == ExternalLaunchKind.APP_ONLY) {
            dialog.setNegativeButton("Abrir ${app.name}") { _, _ ->
                if (!externalEmulatorManager.openApp(app)) {
                    Toast.makeText(this, "Android no permitió abrir ${app.name}.", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            dialog.setNegativeButton("Cancelar", null)
        }
        dialog.show()
    }

    private suspend fun launchRetroArch(current: GameEntity, entry: PublicSessionStore.Entry) {
        startRetroPreparation()
        val retroEntry = try {
            ensureRetroArchAccessibleEntry(entry)
        } catch (error: Throwable) {
            markRetroPreparation("file", false, error.message ?: "archivo inaccesible")
            throw error
        }
        try {
            val fileStatus = verifyRetroFileAccess(current, retroEntry)
            markRetroPreparation("file", true, fileStatus)
        } catch (error: Throwable) {
            markRetroPreparation("file", false, error.message ?: "archivo inaccesible")
            throw error
        }

        retroPreparationViewModel.processing("core")
        val profile = EmulatorProfiles.forSystem(current.systemId)
        // The system profile is Oz's maintained recommendation. Catalog/game metadata may
        // contain an older compatible core (for example PCSX ReARMed on PS1), so it is a
        // fallback rather than the first choice. installedCompatibleCore() can still select
        // a documented compatible alternative when the preferred core is not installed.
        val requestedCore = profile?.retroArchCore?.takeIf(String::isNotBlank)
            ?: current.coreId?.takeIf(String::isNotBlank)
            ?: error("${current.platform} no tiene un core RetroArch configurado.")
        runCatching { validateDeclaredRetroCore(current, profile, requestedCore) }
            .onFailure {
                markRetroPreparation("core", false, it.message ?: "core incompatible con el sistema")
                throw it
            }

        val packageName = retroArchManager.preferredInstalledPackage(preferences.retroArchPackage)
        if (packageName == null) {
            markRetroPreparation("core", false, "RetroArch no está instalado")
            diagnostics.info("RETROARCH_NOT_INSTALLED", "system=${current.systemId}")
            pendingRetroArchGame = current
            pendingRetroArchEntry = retroEntry
            showRetroArchInstallRequired()
            return
        }
        if (preferences.retroArchPackage != packageName) preferences.retroArchPackage = packageName

        ui.statusText.text = "Preparando juego"
        val query = runCatching { retroArchManager.queryInstalledCores(packageName) }
            .onFailure { diagnostics.error("RETROARCH_CORE_QUERY_FAILED", it) }
            .getOrNull()
        if (query?.supported != true) {
            val candidates = buildList {
                profile?.retroArchCore?.takeIf(String::isNotBlank)?.let {
                    addAll(retroArchManager.coreCandidatesFor(it))
                }
                addAll(retroArchManager.coreCandidatesFor(requestedCore))
            }.distinct()
            val fallbackCore = candidates.firstOrNull {
                preferences.isRetroArchCoreConfirmed(packageName, it)
            } ?: candidates.firstOrNull()
            if (fallbackCore == null) {
                markRetroPreparation("core", false, "No existe un core configurado para ${current.platform}")
                showFatal(
                    "No pude preparar el core",
                    "Oz no encontró un core compatible configurado para ${current.platform}.",
                )
                return
            }
            if (!retroArchManager.directLaunchActivityAvailable(packageName)) {
                markRetroPreparation("core", false, "RetroArch no expone su actividad de lanzamiento")
                showFatal(
                    "No pude abrir RetroArch",
                    "La variante instalada no expone RetroActivityFuture para lanzamiento externo.",
                )
                return
            }
            val previouslyConfirmed = preferences.isRetroArchCoreConfirmed(packageName, fallbackCore)
            val detail = if (previouslyConfirmed) {
                "$fallbackCore · confirmado anteriormente"
            } else {
                "$fallbackCore · ruta estándar RetroArch"
            }
            markRetroPreparation("core", true, detail)
            diagnostics.info(
                "RETROARCH_CORE_QUERY_FALLBACK",
                "package=$packageName core=$fallbackCore previous=$previouslyConfirmed receiver=${retroArchManager.installedCoresReceiver(packageName) != null}",
            )
            validateRetroStagesAfterCore(current, retroEntry, fallbackCore)
            val corePath = retroArchManager.directCorePath(packageName, fallbackCore)
            launchRetroArchDirect(current, packageName, corePath, retroEntry, fallbackCore)
            return
        }
        val installedCore = retroArchManager.installedCompatibleCore(query, requestedCore)
        if (installedCore == null) {
            retroArchManager.coreCandidatesFor(requestedCore).forEach {
                preferences.setRetroArchCoreConfirmed(packageName, it, false)
            }
            markRetroPreparation("core", false, "Falta ${retroArchManager.normalizeCoreId(requestedCore)}")
            if (!preferences.retroArchAutoInstallCores) {
                showCoreInstallRequired(current, retroEntry, packageName, requestedCore)
                return
            }
            installCoreAndLaunch(current, retroEntry, packageName, requestedCore)
            return
        }

        preferences.setRetroArchCoreConfirmed(packageName, installedCore, true)
        markRetroPreparation("core", true, installedCore)
        validateRetroStagesAfterCore(current, retroEntry, installedCore)
        val corePath = retroArchManager.directCorePath(packageName, installedCore)
        launchRetroArchDirect(current, packageName, corePath, retroEntry, installedCore)
    }

    private fun launchRetroArchDirect(
        current: GameEntity,
        packageName: String,
        corePath: String,
        entry: PublicSessionStore.Entry,
        coreName: String,
    ) {
        if (!retroArchManager.directLaunchActivityAvailable(packageName)) {
            markRetroPreparation("open", false, "Activity de RetroArch no disponible para lanzamiento externo")
            error("La variante de RetroArch seleccionada no expone una actividad de lanzamiento válida.")
        }
        retroPreparationViewModel.processing("open", "${current.platform} · $coreName")
        val videoProfile = preferences.resolveVideoProfile(current.id, current.systemId)
        val overrideWritten = retroArchManager.writeNativeGameOverride(
            packageName = packageName,
            coreName = coreName,
            romPath = entry.absolutePath,
            shader = videoProfile.shader,
            aspect = videoProfile.aspect,
            includeShader = videoProfile.shaderFromOz,
        )
        val launch = retroArchManager.buildDirectLaunchIntent(
            packageName = packageName,
            corePath = corePath,
            romPath = entry.absolutePath,
        )
        try {
            emulatorLaunched = true
            startActivity(launch)
            val externalRoot = android.os.Environment.getExternalStorageDirectory().absolutePath
            val romBaseName = File(entry.absolutePath).nameWithoutExtension.trim()
            val raDataDir = retroArchManager.retroArchDataDir(packageName)
            OzInGameOverlayService.startForSession(
                context = this,
                gameId = current.id,
                gameTitle = CatalogFilters.displayTitle(current.title).ifBlank { current.title },
                systemId = current.systemId,
                coreName = coreName,
                shaderLabel = videoProfile.shaderLabel,
                aspectLabel = videoProfile.aspect.label,
                // No OZ choice: don't push SET_SHADER over RetroArch's per-core preset.
                shaderPath = if (videoProfile.shaderFromOz) RetroArchConfigBuilder.resolveAccessibleShaderPath(
                    externalStorageRoot = externalRoot,
                    dataDir = raDataDir,
                    preset = videoProfile.shader,
                    fileExists = { path -> runCatching { File(path).isFile }.getOrDefault(false) },
                ) else null,
                retroArchDataDir = raDataDir,
                romBaseName = romBaseName,
            )
            retroPreparationViewModel.processing("open", "Esperando a que RetroArch muestre el juego…")
            watchRetroArchOpened(packageName, coreName, launch)
            markPlayed(current.id)
            diagnostics.info(
                "RETROARCH_NATIVE_LAUNCHED",
                "package=$packageName core=$coreName file=${entry.displayName} shader=${videoProfile.shader.id} aspect=${videoProfile.aspect.id} nativeOverride=$overrideWritten",
            )
        } catch (error: ActivityNotFoundException) {
            emulatorLaunched = false
            preferences.setRetroArchCoreConfirmed(packageName, coreName, false)
            markRetroPreparation("open", false, "Android rechazó la actividad de lanzamiento")
            throw IllegalStateException(
                "La variante de RetroArch seleccionada no admite el lanzamiento externo. Selecciona otra variante en Configuración.",
                error,
            )
        }
    }

    private suspend fun installCoreAndLaunch(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        packageName: String,
        requestedCore: String,
    ) {
        retroPreparationViewModel.processing("core", "Preparando ${retroArchManager.normalizeCoreId(requestedCore)}")
        ui.statusText.text = "Preparando core de ${current.platform}…"
        ui.progressBar.isIndeterminate = true
        ui.fileInfoText.text = retroArchManager.normalizeCoreId(requestedCore)
        val artifact = retroArchManager.downloadAndStageCore(
            requestedCore,
            preferences.retroArchCoreTreeUri,
        ) { progress ->
            lifecycleScope.launch(Dispatchers.Main) {
                ui.statusText.text = progress.stage
                val hasTotal = progress.total > 0L
                ui.progressBar.isIndeterminate = !hasTotal
                if (hasTotal) {
                    ui.progressBar.progress = ((progress.downloaded * 100L) / progress.total).toInt().coerceIn(0, 100)
                }
                ui.fileInfoText.text = if (hasTotal) {
                    "${artifactSafeName(requestedCore)} · ${formatBytes(progress.downloaded)} / ${formatBytes(progress.total)}"
                } else artifactSafeName(requestedCore)
            }
        }
        preferences.setRetroArchCoreConfirmed(packageName, artifact.coreName, false)
        ui.progressBar.isIndeterminate = false
        ui.progressBar.progress = 100

        if (artifact.directExternalCore) {
            markRetroPreparation("core", true, "${artifact.coreName} · carpeta externa verificada")
            validateRetroStagesAfterCore(current, entry, artifact.coreName)
            diagnostics.info(
                "RETROARCH_CORE_READY_EXTERNAL",
                "package=$packageName core=${artifact.coreName}",
            )
            launchRetroArchDirect(current, packageName, artifact.absolutePath, entry, artifact.coreName)
            return
        }

        // Fix5 separated core installation from game launch: the ROM is never sent to the sideload Activity.
        val sideload = retroArchManager.buildCoreSideloadIntent(packageName, artifact)
        pendingCoreSideload = PendingCoreSideload(current, entry, packageName, requestedCore)
        coreSideloadCoveredActivity = false
        try {
            emulatorLaunched = false
            retroPreparationViewModel.processing("core", "Instalando ${artifact.coreName} en RetroArch")
            ui.statusText.text = "Instalando core en RetroArch…"
            ui.helperText.text = "Cuando vuelvas a Oz, se verificará que RetroArch reconozca el core antes de abrir el juego."
            ui.fileInfoText.text = artifact.coreName
            startActivity(sideload)
            diagnostics.info(
                "RETROARCH_CORE_SIDELOAD_STARTED",
                "package=$packageName core=${artifact.coreName}",
            )
        } catch (error: ActivityNotFoundException) {
            pendingCoreSideload = null
            coreSideloadCoveredActivity = false
            preferences.setRetroArchCoreConfirmed(packageName, artifact.coreName, false)
            markRetroPreparation("core", false, "La instalación de RetroArch no admite el sideload de cores")
            throw IllegalStateException(
                "Esta instalación de RetroArch no permite agregar cores desde Oz. Instala la versión oficial actual o elige una carpeta externa de cores en Configuración.",
                error,
            )
        }
    }

    private fun artifactSafeName(requestedCore: String): String = retroArchManager.normalizeCoreId(requestedCore)

    private fun verifyPendingCoreSideload() {
        val pending = pendingCoreSideload ?: return
        ui.statusText.text = "Verificando core instalado…"
        ui.helperText.text = "Oz confirmará que RetroArch reconoce el core antes de transferirle la ROM."
        retroPreparationViewModel.processing("core", "Verificando instalación")
        lifecycleScope.launch {
            val query = runCatching { retroArchManager.queryInstalledCores(pending.packageName) }
                .onFailure { diagnostics.error("RETROARCH_CORE_RECHECK_FAILED", it) }
                .getOrNull()
            val installedCore = query
                ?.takeIf { it.supported }
                ?.let { retroArchManager.installedCompatibleCore(it, pending.requestedCore) }
            if (installedCore != null) {
                preferences.setRetroArchCoreConfirmed(pending.packageName, installedCore, true)
                pendingCoreSideload = null
                markRetroPreparation("core", true, "$installedCore · confirmado después de instalar")
                diagnostics.info(
                    "RETROARCH_CORE_SIDELOAD_CONFIRMED",
                    "package=${pending.packageName} core=$installedCore",
                )
                runCatching {
                    validateRetroStagesAfterCore(pending.game, pending.entry, installedCore)
                    val corePath = retroArchManager.directCorePath(pending.packageName, installedCore)
                    launchRetroArchDirect(pending.game, pending.packageName, corePath, pending.entry, installedCore)
                }.onFailure { error ->
                    diagnostics.error("RETROARCH_AFTER_CORE_PREFLIGHT_FAILED", error)
                    showFatal("No pude abrir RetroArch", error.message ?: error.javaClass.simpleName)
                }
            } else {
                pendingCoreSideload = null
                markRetroPreparation("core", false, "RetroArch todavía no reporta el core instalado")
                showFatal(
                    "Core no confirmado",
                    "RetroArch no reportó el core solicitado después de instalarlo. Oz no abrirá el juego hasta poder verificarlo.",
                )
            }
        }
    }

    private fun startRetroPreparation() {
        ui.downloadProgressContainer.visibility = View.GONE
        ui.preparationCompose.visibility = View.VISIBLE
        // Landscape: one window only. The launch panel already shows cover, console and title.
        ui.sessionIdentityColumn.visibility = View.GONE
        ui.statusText.text = "Cargando juego…"
        ui.cancelButton.visibility = View.GONE
        val current = game
        val coverUrl = intent.getStringExtra(EXTRA_COVER_URL)?.takeIf { it.isNotBlank() }
            ?: current?.let { ArtworkResolver.cachedLoadedUrl(it.id) }
            ?: current?.let { ArtworkResolver.candidates(this, preferences, it).firstOrNull() }
        retroPreparationViewModel.begin(
            gameTitle = current?.let { CatalogFilters.displayTitle(it.title) }.orEmpty(),
            systemId = current?.systemId.orEmpty(),
            coverUrl = coverUrl,
            releaseYear = current?.year,
            platformName = current?.platform.orEmpty(),
            cachedSynopsis = current?.let { preferences.cachedDescription(it.id) },
            genre = current?.genre,
            region = current?.region,
            lastPlayedAt = current?.lastPlayedAt,
            sessionCount = current?.sessionCount ?: 0,
            playtimeSeconds = current?.playtimeSeconds ?: 0L,
            activeShaderLabel = current?.let {
                preferences.resolveVideoProfile(it.id, it.systemId).shader.label.takeIf { l -> l != "Sin shader" }
            },
        )
        if (current != null) {
            lifecycleScope.launch {
                val logo = ArtworkResolver.resolveFirstImage(ArtworkResolver.logoCandidates(preferences, current))
                if (logo != null) retroPreparationViewModel.updateLogoUrls(listOf(logo))
            }
        }
        if (current != null && preferences.cachedDescription(current.id).isNullOrBlank()) {
            // Same real sources as the game page (OZ list, Wikipedia). Runs beside the launch and
            // never delays it; "local" is a generated sentence, not a synopsis, so it is skipped.
            lifecycleScope.launch {
                val found = runCatching { cl.gakuto.kizuna.catalog.GameDescriptions.resolve(current, preferences) }.getOrNull()
                if (found != null && found.source != "local") {
                    retroPreparationViewModel.updateSynopsis(found.description)
                }
            }
        }
    }

    /**
     * startActivity() returning is not proof RetroArch is showing the game: an already-running
     * RetroArch can receive the intent and exit at once (seen on device, 2026-12-04). If this
     * screen is never covered, stop claiming success and let the user retry.
     */
    private fun watchRetroArchOpened(packageName: String, coreName: String, launch: Intent, attempt: Int = 1) {
        emulatorOpenWatchdog?.cancel()
        emulatorOpenWatchdog = lifecycleScope.launch {
            delay(RETROARCH_OPEN_TIMEOUT_MS)
            if (!emulatorLaunched || emulatorCoveredActivity || finishingSession || !activityVisible) return@launch
            if (attempt == 1) {
                // On device, a RetroArch already running in the background exits when it receives a
                // new game; a second start then finds it closed and cold-starts normally.
                diagnostics.info("RETROARCH_NOT_SHOWN_RELAUNCH", "package=$packageName core=$coreName")
                retroPreparationViewModel.processing("open", "RetroArch se cerró; abriéndolo de nuevo…")
                val relaunched = runCatching { startActivity(launch) }.isSuccess
                if (relaunched) {
                    watchRetroArchOpened(packageName, coreName, launch, attempt = 2)
                    return@launch
                }
            }
            emulatorLaunched = false
            OzInGameOverlayService.stop(this@SessionActivity)
            markRetroPreparation("open", false, "RetroArch no mostró el juego")
            diagnostics.info("RETROARCH_NOT_SHOWN", "package=$packageName core=$coreName timeoutMs=$RETROARCH_OPEN_TIMEOUT_MS")
            // Re-run the whole session from the same intent; RetroArch has exited by now.
            retryAction = { recreate() }
            ui.retryButton.text = "Reintentar"
            showFatal(
                "RetroArch no abrió el juego",
                "RetroArch recibió el juego pero no llegó a mostrarlo. Vuelve a intentarlo.",
            )
        }
    }

    private fun markRetroPreparation(id: String, success: Boolean, detail: String) {
        if (success) retroPreparationViewModel.complete(id, detail)
        else retroPreparationViewModel.error(id, detail)
    }

    /**
     * RetroArch's verified direct-launch contract consumes a filesystem path. A ROM stored through
     * SAF can remain perfectly readable through content:// while its derived /storage path is not
     * readable under scoped storage. In that case create a short-lived public mirror strictly for
     * RetroArch; the persistent SAF URI remains the library source of truth.
     */
    private suspend fun ensureRetroArchAccessibleEntry(entry: PublicSessionStore.Entry): PublicSessionStore.Entry =
        withContext(Dispatchers.IO) {
            val direct = entry.absolutePath.takeIf(String::isNotBlank)?.let(::File)
            if (direct != null && direct.isFile && direct.canRead() && direct.length() > 0L) {
                return@withContext entry
            }

            val sourceUri = entry.mediaUri
                ?: error("La ROM local no ofrece una ruta legible ni una URI SAF que Oz pueda compartir con RetroArch.")
            val readable = runCatching {
                contentResolver.openFileDescriptor(sourceUri, "r")?.use { descriptor -> descriptor.statSize != 0L } == true
            }.getOrDefault(false)
            require(readable) { "Android ya no permite leer la ROM guardada en tu biblioteca." }

            if (entry.displayName.endsWith(".cue", ignoreCase = true)) {
                mirrorCueCompanionTracks(sourceUri, entry.displayName)
            }
            val mirrored = publicStore.publish(sourceUri, entry.displayName)
            diagnostics.info(
                "RETROARCH_SAF_COMPAT_MIRROR",
                "file=${entry.displayName} source_scheme=${sourceUri.scheme} mirror=${mirrored.absolutePath.substringAfterLast('/')}"
            )
            mirrored.copy(mediaUri = sourceUri)
        }

    private fun mirrorCueCompanionTracks(sourceUri: Uri, cueDisplayName: String) {
        val currentGame = game ?: return
        val cueText = runCatching {
            contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull() ?: return
        val referencedTracks = RomArchivePreparer.parseCueReferencedFiles(cueText)
        if (referencedTracks.isEmpty()) return

        val treeUri = preferences.romTreeUriFor(currentGame.systemId) ?: return
        val selectedRoot = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, treeUri) ?: return
        val hasSystemTree = preferences.systemRomTreeUri(currentGame.systemId) != null
        val platformFolder = safeCueFolderName(currentGame.platform.ifBlank { currentGame.systemId })
        val baseDestination = if (hasSystemTree) {
            selectedRoot
        } else {
            selectedRoot.findFile(platformFolder)?.takeIf { it.isDirectory } ?: selectedRoot
        }
        // The cue's real folder first: a cue saved as "Game (Oz 2).cue" keeps its tracks in "Game/".
        val candidateDirs = CueBundleLocator.bundleFolders(
            context = this,
            treeUri = treeUri,
            cueUri = sourceUri,
            cueDisplayName = cueDisplayName,
            gameTitle = currentGame.title,
            baseDirs = listOfNotNull(baseDestination, selectedRoot.takeIf { it.uri != baseDestination.uri }),
        )

        var mirroredCount = 0
        referencedTracks.forEach { binName ->
            val binDoc = candidateDirs.firstNotNullOfOrNull { dir ->
                dir.findFile(binName)?.takeIf { it.isFile }
                    ?: dir.listFiles().firstOrNull { it.isFile && it.name.equals(binName, ignoreCase = true) }
            }
            if (binDoc != null) {
                publicStore.publish(binDoc.uri, binName)
                mirroredCount += 1
            }
        }
        diagnostics.info(
            "RETROARCH_CUE_TRACKS_MIRRORED",
            "cue=$cueDisplayName expected=${referencedTracks.size} mirrored=$mirroredCount"
        )
    }

    private fun safeCueFolderName(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .take(80)
        .ifBlank { "Sistema" }

    private suspend fun verifyRetroFileAccess(current: GameEntity, entry: PublicSessionStore.Entry): String = withContext(Dispatchers.IO) {
        val file = File(entry.absolutePath)
        require(file.exists() && file.isFile) { "La copia compatible con RetroArch no está disponible." }
        require(file.length() > 0L) { "El archivo de juego está vacío." }
        // Final safety gate before entering native emulator code. A virtual iiSU descriptor is a
        // launcher token, never emulation content, even when its filename intentionally mimics the
        // platform extension so iiSU can classify it under the correct console.
        RomPreparedFileValidator.validate(current, file, diagnostics)
        entry.mediaUri?.let { uri ->
            val readable = runCatching {
                contentResolver.openFileDescriptor(uri, "r")?.use { descriptor -> descriptor.statSize != 0L } == true
            }.getOrDefault(false)
            require(readable) { "Android ya no permite acceder a la URI persistente del juego." }
        }
        "${entry.displayName} · ${formatBytes(file.length())}"
    }

    private fun validateDeclaredRetroCore(current: GameEntity, profile: EmulatorProfile?, requestedCore: String) {
        val expected = profile?.retroArchCore ?: return
        val normalizedRequested = retroArchManager.normalizeCoreId(requestedCore)
        require(normalizedRequested in retroArchManager.coreCandidatesFor(expected)) {
            "El core $normalizedRequested no corresponde al perfil RetroArch de ${current.platform}."
        }
    }

    private suspend fun validateRetroStagesAfterCore(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        coreName: String,
    ) {
        retroPreparationViewModel.processing("compatibility")
        try {
            validateRetroCompatibility(current, entry, coreName)
            val extension = entry.displayName.substringAfterLast('.', "").lowercase()
            markRetroPreparation("compatibility", true, ".$extension · ${current.platform}")
        } catch (error: Throwable) {
            markRetroPreparation("compatibility", false, error.message ?: "formato o core incompatible")
            throw error
        }

        retroPreparationViewModel.processing("bios")
        val profile = EmulatorProfiles.forSystem(current.systemId)
        try {
            val biosStatus = validateRetroBios(current, profile, entry)
            markRetroPreparation("bios", true, biosStatus)
        } catch (error: Throwable) {
            markRetroPreparation("bios", false, error.message ?: "BIOS incompleta")
            throw error
        }
    }

    private fun validateRetroCompatibility(current: GameEntity, entry: PublicSessionStore.Entry, coreName: String) {
        val profile = EmulatorProfiles.forSystem(current.systemId)
            ?: error("No existe un perfil de emulación verificado para ${current.platform}.")
        val extension = entry.displayName.substringAfterLast('.', "").lowercase()
        require(extension.isNotBlank() && extension in profile.acceptedExtensions) {
            "El formato .${extension.ifBlank { "sin extensión" }} no está declarado como compatible para ${current.platform}."
        }
        val expectedCore = current.coreId?.takeIf(String::isNotBlank) ?: profile.retroArchCore
        require(retroArchManager.normalizeCoreId(coreName) in retroArchManager.coreCandidatesFor(expectedCore)) {
            "El core $coreName no coincide con el core requerido para ${current.platform}."
        }
    }

    private suspend fun validateRetroBios(
        current: GameEntity,
        profile: EmulatorProfile?,
        entry: PublicSessionStore.Entry,
    ): String {
        if (current.systemId == "arcade-fbneo") {
            val file = File(entry.absolutePath)
            FbneoSupport.expectedArchiveName(current)?.let { expected ->
                require(file.name.equals(expected, ignoreCase = true)) {
                    "El romset ${file.name} no coincide con $expected. Oz no abrirá RetroArch hasta corregir el set."
                }
            }
            require(file.isFile && file.length() > 0L) { "El romset FBNeo no está disponible o está vacío." }
        }
        if (RetroBiosValidator.isNoticeOnly(current.systemId)) {
            // D-08: the BIOS notice never blocks. validate() throws without a folder or with files
            // missing, so notice-only consoles skip it and are only classified.
            val result = withContext(Dispatchers.IO) { classifyNoticeOnly(current, entry.displayName) }
            diagnostics.info("RETROARCH_BIOS_NOTICE_ONLY", "system=${current.systemId} result=$result")
            showBiosNotice(current, "RetroArch")
            return when (result) {
                RetroBiosValidator.Ps1Bios.FOUND -> "archivos de ${current.platform} encontrados"
                RetroBiosValidator.Ps1Bios.MISSING -> "faltan archivos de ${current.platform} (aviso)"
                RetroBiosValidator.Ps1Bios.UNVERIFIABLE -> "requisito sin comprobar"
            }
        }
        val requirements = RetroBiosValidator.requirements(current, entry.displayName)
        if (requirements.isNotEmpty()) {
            val verified = RetroBiosValidator.validate(this, preferences.retroArchSystemTreeUri, requirements)
            diagnostics.info(
                "RETROARCH_BIOS_VERIFIED",
                "system=${current.systemId} files=${verified.matched.joinToString(",")}",
            )
            return "${verified.required} requisito(s) verificado(s) · ${verified.matched.joinToString()}"
        }
        if (current.systemId == "ps1" || current.systemId == "gamecube" || current.systemId == "wii") {
            showBiosNotice(current, "RetroArch")
        }
        if (profile != null && profile.bios.contains("requer", ignoreCase = true)) {
            diagnostics.info(
                "RETROARCH_BIOS_REQUIREMENT_UNMAPPED",
                "system=${current.systemId} requirement=${profile.bios}",
            )
            return "requisito reconocido · ${profile.bios}"
        }
        return when {
            current.systemId == "arcade-fbneo" && current.biosSets.isNotEmpty() -> "dependencias FBNeo preparadas"
            profile == null -> "sin requisito declarado"
            else -> profile.bios
        }
    }

    /** One BIOS notice per console and emulator. Never waits, never blocks, never throws. */
    private suspend fun showBiosNotice(current: GameEntity, emulatorName: String) {
        runCatching {
            // Only RetroArch keeps its files in a folder OZ was given; external apps are never probed.
            val ps1 = when {
                current.systemId == "ps1" ->
                    withContext(Dispatchers.IO) { RetroBiosValidator.probePs1(this@SessionActivity, preferences.retroArchSystemTreeUri) }
                emulatorName == "RetroArch" && (current.systemId == "gamecube" || current.systemId == "wii") ->
                    withContext(Dispatchers.IO) {
                        RetroBiosValidator.classifyDolphinSys(
                            RetroBiosValidator.probeNames(this@SessionActivity, preferences.retroArchSystemTreeUri),
                        )
                    }
                emulatorName == "RetroArch" && RetroBiosValidator.isNoticeOnly(current.systemId) ->
                    withContext(Dispatchers.IO) { classifyNoticeOnly(current, "") }
                else -> RetroBiosValidator.Ps1Bios.UNVERIFIABLE
            }
            val text = BiosNotice.decide(current.systemId, emulatorName, ps1, preferences::markBiosNoticeIfFirst)
                ?: return
            diagnostics.info("BIOS_NOTICE_SHOWN", "system=${current.systemId} emulator=$emulatorName")
            Toast.makeText(this@SessionActivity, text, Toast.LENGTH_LONG).show()
        }
    }

    /** Reads the System folder (blocking) and checks the console's known requirement files against it. */
    private fun classifyNoticeOnly(current: GameEntity, displayName: String): RetroBiosValidator.Ps1Bios =
        RetroBiosValidator.classifyRequired(
            RetroBiosValidator.probeNames(this, preferences.retroArchSystemTreeUri),
            RetroBiosValidator.requirements(current, displayName),
        )

    private data class PendingCoreSideload(
        val game: GameEntity,
        val entry: PublicSessionStore.Entry,
        val packageName: String,
        val requestedCore: String,
    )

    private fun showRetroArchInstallRequired() {
        ui.statusText.text = "RetroArch no está instalado"
        ui.fileInfoText.text = "Instala RetroArch y vuelve a Oz. La sesión continuará y iiSU seguirá disponible como integración avanzada."
        ui.progressBar.isIndeterminate = false
        SessionDialogBuilder(ui)
            .setTitle("Instalar RetroArch")
            .setMessage(
                "Oz RetroRom necesita RetroArch para emular este sistema. Android solicitará tu confirmación durante la instalación. " +
                    "Cuando vuelvas a Oz, la sesión continuará y se preparará automáticamente el core necesario.",
            )
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("Configuración") { _, _ ->
                openComposeSettings()
            }
            .setPositiveButton("Instalar") { _, _ ->
                waitingForRetroArchInstall = true
                runCatching { retroArchManager.openOfficialInstallPage() }
                    .onFailure {
                        waitingForRetroArchInstall = false
                        showFatal("No se pudo abrir el instalador", it.message ?: "Sin navegador disponible")
                    }
            }
            .show()
    }

    private fun showCoreInstallRequired(
        current: GameEntity,
        entry: PublicSessionStore.Entry,
        packageName: String,
        requestedCore: String,
    ) {
        val coreName = retroArchManager.normalizeCoreId(requestedCore)
        val canInstall = retroArchManager.canAutomaticallyInstall(requestedCore)
        ui.statusText.text = "Falta el core de ${current.platform}"
        ui.fileInfoText.text = coreName
        val builder = SessionDialogBuilder(ui)
            .setTitle("Core requerido")
            .setMessage(
                if (canInstall) {
                    "RetroArch está instalado, pero falta $coreName. Oz descargará únicamente la copia aprobada por SHA-256 y la entregará a RetroArch."
                } else {
                    "RetroArch está instalado, pero falta $coreName. Este core no está incluido en el catálogo SHA-256 de esta APK; instálalo desde el actualizador de cores de RetroArch y vuelve a Oz."
                },
            )
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("Configuración") { _, _ ->
                openComposeSettings()
            }

        if (canInstall) {
            builder.setPositiveButton("Instalar y jugar") { _, _ ->
                lifecycleScope.launch {
                    runCatching { installCoreAndLaunch(current, entry, packageName, requestedCore) }
                        .onFailure { error ->
                            diagnostics.error("RETROARCH_CORE_INSTALL_FAILED", error)
                            showFatal("No se pudo instalar el core", error.message ?: error.javaClass.simpleName)
                        }
                }
            }
        } else {
            builder.setPositiveButton("Abrir RetroArch") { _, _ ->
                if (!retroArchManager.openRetroArch(packageName)) {
                    showFatal("No se pudo abrir RetroArch", "Abre RetroArch manualmente e instala $coreName desde su actualizador de cores.")
                }
            }
        }
        builder.show()
    }

    private fun cancelAndFinish() {
        job?.cancel()
        backgroundMonitorJob?.cancel()
        store.deleteAll()
        publicStore.deleteAll()
        finishSessionToOrigin()
    }

    private fun isExternalBridgeLaunch(value: Intent): Boolean =
        value.getBooleanExtra(EXTRA_EXTERNAL_LAUNCHER, false) ||
            (!value.getStringExtra(EXTRA_IIISU_ROM).isNullOrBlank() &&
                value.getStringExtra(EXTRA_GAME_ID).isNullOrBlank())

    /**
     * iiSU is a landscape-first launcher on the handheld flow we support. SessionActivity used
     * to be hard-locked to portrait in the manifest, which rotated the device exactly while a
     * virtual game was being resolved/downloaded. Remove that manifest lock and choose the
     * orientation from the launch origin instead. sensorLandscape keeps either landscape side
     * available; internal Oz sessions retain the portrait UX used by the app itself.
     *
     * Android can ignore orientation requests on some large-screen configurations. That is fine:
     * SessionActivity now has fixed adaptive portrait/landscape layouts and the request is only a
     * phone/handheld hint; the progress screen never depends on an internal ScrollView.
     */
    private fun applySessionOrientation() {
        requestedOrientation = when (preferences.appOrientationMode) {
            cl.gakuto.kizuna.data.AppOrientationMode.AUTOMATIC ->
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            cl.gakuto.kizuna.data.AppOrientationMode.PORTRAIT ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            cl.gakuto.kizuna.data.AppOrientationMode.LANDSCAPE ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    /**
     * When iiSU is the launcher, SessionActivity is a transient bridge. Finishing only this
     * activity can reveal Oz's existing MainActivity because Android preserves the task back
     * stack. finishAffinity() removes Oz activities with the same affinity from that foreground
     * task, allowing the previously active launcher task (iiSU) to resume. Internal Oz launches
     * keep normal finish() semantics.
     */
    private fun finishSessionToOrigin() {
        diagnostics.info(
            "SESSION_RETURN_TARGET",
            if (returnToExternalLauncher) "external launcher" else "Oz",
        )
        if (returnToExternalLauncher) {
            runCatching { finishAffinity() }.onFailure { finish() }
        } else {
            finish()
        }
    }

    private fun showFatal(title: String, message: String) {
        ui.preparationCompose.visibility = View.GONE
        ui.sessionIdentityColumn.visibility = View.VISIBLE
        ui.downloadProgressContainer.visibility = View.VISIBLE
        ui.statusText.text = title
        ui.fileInfoText.text = message
        ui.progressBar.isIndeterminate = false
        ui.cancelButton.text = "Cerrar"
        ui.cancelButton.visibility = View.VISIBLE
        ui.helperText.text = "La sesión se detuvo. Puedes reintentar o usar un archivo propio."
        ui.retryButton.visibility = if (retryAction != null) View.VISIBLE else View.GONE
        ui.pickRomButton.visibility = if (game != null) View.VISIBLE else View.GONE
        ui.deletePartialButton.visibility = game?.let { if (RomDownloadTaskStore(this).hasPartial(it.id)) View.VISIBLE else View.GONE } ?: View.GONE
        SessionDialogBuilder(ui)
            .setTitle(title)
            .setMessage("$message\n\nPuedes reintentar la fuente o elegir un archivo propio.")
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private data class LaunchRequest(val gameId: String, val source: AuthorizedSource? = null)

    private suspend fun resolveLaunchRequest(): LaunchRequest? {
        SessionLaunchValidator.requireAllowedAction(intent)

        SessionLaunchValidator.validatedGameId(intent.getStringExtra(EXTRA_GAME_ID))?.let {
            return LaunchRequest(it)
        }

        val rawReference = intent.getStringExtra(EXTRA_IIISU_ROM)?.takeIf { it.isNotBlank() }
            ?: intent.data?.toString()?.takeIf { it.isNotBlank() }
            ?: return null
        val dao = (application as OzApplication).database.gameDao()

        // iiSU normally supplies a raw filesystem path. With scoped storage Oz may not be allowed
        // to open that raw path even though iiSU can. Bridge descriptors use the stable game ID as
        // their filename, so resolve that identity BEFORE requiring filesystem readability.
        val rawCleaned = Uri.decode(rawReference).substringBefore('?').substringBefore('#').trim('\"', '\'')
        val rawFileName = rawCleaned.substringAfterLast('/').substringAfterLast('\\')
        val rawBaseName = rawFileName.substringBeforeLast('.')
        val rawExtension = rawFileName.substringAfterLast('.', missingDelimiterValue = "")
        if (rawBaseName.isNotBlank() && rawExtension.isNotBlank()) {
            dao.byId(rawBaseName)?.let { bridgeGame ->
                val expectedExtension = bridgeGame.virtualExtension.ifBlank { "ozr" }
                if (rawExtension.equals(expectedExtension, ignoreCase = true)) {
                    diagnostics.info("IISU_BRIDGE_ID_RESOLVED", "game_id=${bridgeGame.id} file=$rawFileName")
                    return LaunchRequest(bridgeGame.id)
                }
            }
        }

        val reference = SessionLaunchValidator.validatedReference(this, intent, rawReference)

        descriptorFromReference(reference)
            ?.optString("gameId")
            ?.let(SessionLaunchValidator::validatedGameId)
            ?.let { return LaunchRequest(it) }

        val cleaned = Uri.decode(reference).substringBefore('?').substringBefore('#').trim('\"', '\'')
        val fileName = cleaned.substringAfterLast('/').substringAfterLast('\\')
        val baseName = fileName.substringBeforeLast('.')
        if (baseName.isBlank()) return null
        val loaded = dao.byId(baseName)
            ?: dao.byRomSet(baseName)
            ?: dao.bestLegacyReference(TextNormalizer.slug(baseName))
        return loaded?.let { game ->
            val virtualDescriptor = baseName.equals(game.id, ignoreCase = true)
            LaunchRequest(
                gameId = game.id,
                source = if (virtualDescriptor) null else AuthorizedSource(reference, fileName, sourceLabel = "iiSU"),
            )
        }
    }

    private fun descriptorFromReference(reference: String): JSONObject? {
        val uri = when {
            reference.startsWith("content://", true) -> Uri.parse(reference)
            reference.startsWith("file://", true) -> Uri.parse(reference)
            else -> Uri.fromFile(File(reference))
        }
        return descriptorFromUri(uri)
    }

    private fun isOzVirtualDescriptorReference(reference: String): Boolean {
        val descriptor = descriptorFromReference(reference) ?: return false
        return descriptor.optString("brand").equals("Oz RetroRom", ignoreCase = true) &&
            descriptor.optString("contentMode").equals("oz-virtual-on-demand", ignoreCase = true) &&
            descriptor.optString("gameId").isNotBlank()
    }

    private fun descriptorFromUri(uri: Uri): JSONObject? = runCatching {
        val input = when (uri.scheme?.lowercase()) {
            "content" -> contentResolver.openInputStream(uri)
            "file" -> uri.path?.let(::File)?.takeIf { it.isFile }?.inputStream()
            else -> null
        } ?: return@runCatching null
        input.use { stream ->
            val buffered = BufferedInputStream(stream).apply { mark(4) }
            val signature = ByteArray(4)
            val signatureBytes = buffered.read(signature)
            buffered.reset()
            val isZip = signatureBytes == 4 &&
                signature[0] == 0x50.toByte() && signature[1] == 0x4b.toByte()
            if (isZip) {
                ZipInputStream(buffered).use { zip ->
                    var scannedEntries = 0
                    while (scannedEntries++ < MAX_DESCRIPTOR_ZIP_ENTRIES) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory && entry.name.substringAfterLast('/').equals("oz-retrorom.json", true)) {
                            return@runCatching JSONObject(zip.readUtf8Limited(MAX_DESCRIPTOR_BYTES))
                        }
                    }
                    null
                }
            } else {
                JSONObject(buffered.readUtf8Limited(MAX_DESCRIPTOR_BYTES))
            }
        }
    }.getOrNull()

    private fun InputStream.readUtf8Limited(maxBytes: Int): String {
        val output = ByteArrayOutputStream(minOf(maxBytes, DEFAULT_BUFFER_SIZE))
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "El descriptor excede el tamaño permitido." }
            output.write(buffer, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun queryName(uri: Uri): String? = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
    }

    private fun persist(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    private fun markPlayed(gameId: String) {
        emulationStartedAtMs = System.currentTimeMillis()
        activePlayedGameId = gameId
        lifecycleScope.launch(Dispatchers.IO) {
            val playedAt = System.currentTimeMillis()
            runCatching { (application as OzApplication).database.gameDao().markPlayed(gameId, playedAt) }
                .onFailure { diagnostics.error("PLAY_HISTORY_WRITE_FAILED", it) }
            runCatching {
                cl.gakuto.kizuna.hub.HubSyncRepository((application as OzApplication).database, preferences)
                    .recordLocalPlayed(gameId, playedAt)
            }.onFailure { diagnostics.error("PLAY_SYNC_RECORD_FAILED", it) }
        }
    }

    private suspend fun recordSessionPlaytimeIfNeeded() {
        val startedAt = emulationStartedAtMs
        val gameId = activePlayedGameId ?: return
        if (startedAt <= 0L) return
        emulationStartedAtMs = 0L
        val elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceIn(1L, 12L * 3600L)
        withContext(Dispatchers.IO) {
            runCatching {
                (application as OzApplication).database.gameDao().addPlaytime(gameId, elapsedSeconds)
            }.onFailure { diagnostics.error("PLAYTIME_WRITE_FAILED", it) }
        }
    }

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "zip" -> "application/zip"
        "iso" -> "application/x-iso9660-image"
        else -> "application/octet-stream"
    }

    private fun formatBytes(value: Long): String = when {
        value >= 1024L * 1024L * 1024L -> "%.2f GB".format(value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024L * 1024L -> "%.1f MB".format(value / (1024.0 * 1024.0))
        value >= 1024L -> "%.0f KB".format(value / 1024.0)
        else -> "$value B"
    }

    private data class PendingPersistentDownload(
        val game: GameEntity,
        val source: AuthorizedSource,
        val biosSources: List<Pair<String, AuthorizedSource>>,
        val resolvedRegion: String?,
        val downloadSet: RomDownloadSet?,
        val sourcePlan: DownloadSourcePlan?,
    )

    private data class PendingBackgroundSchedule(
        val game: GameEntity,
        val source: AuthorizedSource,
        val biosSources: List<Pair<String, AuthorizedSource>>,
        val resolvedRegion: String?,
        val downloadSet: RomDownloadSet?,
        val sourcePlan: DownloadSourcePlan?,
    )

    companion object {
        internal const val STATE_SESSION_ID = "oz.session.id"
        internal const val STATE_EMULATOR_LAUNCHED = "oz.session.emulator_launched"
        internal const val STATE_RETURN_TO_EXTERNAL = "oz.session.return_to_external"
        private const val PS1_FRESH_PATH_MAX_PROBES = 12
        private const val PS1_FRESH_PATH_STABLE_SAMPLES = 3
        private const val PS1_FRESH_PATH_POLL_MS = 250L
        private const val PS1_FRESH_PATH_SETTLE_MS = 450L
        private const val PS1_FRESH_PROBE_BYTES = 64
        const val ACTION_PLAY = "cl.gakuto.kizuna.action.PLAY"
        private const val RETROARCH_OPEN_TIMEOUT_MS = 8_000L
        const val EXTRA_GAME_ID = "oz.gameId"
        const val EXTRA_SOURCE_INDEX_RELEASE_ID = "oz.sourceIndexReleaseId"
        const val EXTRA_SOURCE_INDEX_CANDIDATE_ID = "oz.sourceIndexCandidateId"
        const val EXTRA_BACKGROUND_DOWNLOAD = "oz.backgroundDownload"
        const val EXTRA_DOWNLOAD_ONLY = "oz.downloadOnly"
        const val EXTRA_PATCHED_ROM_PATH = "oz.patchedRomPath"
        const val EXTRA_COVER_URL = "oz.coverUrl"
        const val EXTRA_EXTERNAL_LAUNCHER = "oz.externalLauncher"
        const val EXTRA_IIISU_ROM = "ROM"
        private const val MAX_DESCRIPTOR_BYTES = 128 * 1024
        private const val MAX_DESCRIPTOR_ZIP_ENTRIES = 256
    }
}
