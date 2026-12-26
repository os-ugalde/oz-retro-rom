package cl.gakuto.kizuna.ui.compose.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.EngineMode
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.launch.EmulatorProfiles
import cl.gakuto.kizuna.launch.RetroArchManager
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.flow.first

/** Full-screen "Preparar RetroArch" assistant (route `setup-retroarch`). */
@Composable
fun OzRetroArchSetupScreen(onBack: () -> Unit) {
    RetroArchSetupScreenLayout(onBack = onBack) { RetroArchSetupChecklist() }
}

/** Screen chrome around the checklist; captures pass a fixed checklist. */
@Composable
fun RetroArchSetupScreenLayout(onBack: () -> Unit, checklist: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(OzColors.Bg), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SetupBackChip(onBack) }
            item {
                Text("Preparar RetroArch", style = OzTypography.section, color = OzColors.TextPrimary)
                Text(
                    "OZ revisa cada paso por ti. Si algo falta, toca el botón del paso y vuelve: se revisa solo.",
                    style = OzTypography.body,
                    color = OzColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item { checklist() }
        }
    }
}

/**
 * Live checklist: gathers the real state of this device, refreshes on every return to OZ
 * (ON_RESUME), and wires each step's button to the matching Android screen. Used by the
 * assistant screen and by the welcome tutorial.
 */
@Composable
fun RetroArchSetupChecklist(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeRev by remember { mutableIntStateOf(0) }
    var coreRev by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeRev += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val manager = remember { RetroArchManager(context.applicationContext) }
    val prefs = remember { AppPreferences(context.applicationContext) }

    val installed = remember(resumeRev) {
        runCatching {
            manager.installedVariants().map { InstalledRetroArch(it.packageName, it.label, manager.versionName(it.packageName)) }
        }.getOrDefault(emptyList())
    }
    var cores by remember { mutableStateOf<CoreCheckInput?>(null) }
    var coresChecking by remember { mutableStateOf(false) }
    val packageName = installed.firstOrNull()?.packageName
    LaunchedEffect(packageName, coreRev) {
        cores = null
        if (packageName == null) return@LaunchedEffect
        coresChecking = true
        cores = runCatching { checkCores(context, manager, packageName) }.getOrNull()
        coresChecking = false
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Android stops showing the dialog after repeated denials: send the user to the app's settings.
        if (!granted) openNotificationSettings(context)
        resumeRev += 1
    }

    val allFilesGranted = remember(resumeRev) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    }
    val shaderDiskCheck = remember(resumeRev, installed, allFilesGranted) {
        val activePreset = prefs.retroShaderPreset.takeIf { prefs.hasGlobalShaderChoice }
        if (activePreset == null || !activePreset.shaderEnabled) {
            null
        } else if (packageName == null || !allFilesGranted) {
            ShaderDiskCheckInput(
                presetLabel = activePreset.shortLabel,
                expectedPath = activePreset.slangRelativePath.orEmpty(),
                existsOnDisk = null,
            )
        } else {
            val resolvedPath = cl.gakuto.kizuna.launch.RetroArchConfigBuilder.resolveShaderPath(
                manager.retroArchDataDir(packageName),
                activePreset,
            ).orEmpty()
            ShaderDiskCheckInput(
                presetLabel = activePreset.shortLabel,
                expectedPath = resolvedPath,
                existsOnDisk = runCatching { java.io.File(resolvedPath).isFile }.getOrNull(),
            )
        }
    }

    val checks = remember(resumeRev, installed, cores, coresChecking, shaderDiskCheck) {
        RetroArchSetupChecks.evaluate(
            RetroArchSetupInputs(
                installed = installed,
                allFilesAccess = allFilesGranted,
                overlayPermission = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false),
                notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                } else {
                    null
                },
                commandsLastResult = prefs.retroArchCommandsLastResult,
                commandsLastCheckedAt = prefs.retroArchCommandsLastCheckedAt,
                cores = cores,
                coresChecking = coresChecking,
                shaderDisk = shaderDiskCheck,
            ),
        )
    }

    RetroArchSetupChecklistContent(
        checks = checks,
        modifier = modifier,
        onFix = { fix ->
            when (fix) {
                SetupFix.INSTALL_RETROARCH, SetupFix.DOWNLOAD_NIGHTLY -> openUrl(context, RetroArchSetupChecks.NIGHTLY_URL)
                SetupFix.OPEN_RETROARCH -> packageName?.let(manager::openRetroArch)
                SetupFix.ALL_FILES_ACCESS -> openAllFilesAccess(context)
                SetupFix.OVERLAY_PERMISSION -> startSafely(
                    context,
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
                SetupFix.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openNotificationSettings(context)
                }
                SetupFix.RECHECK_CORES -> coreRev += 1
            }
        },
    )
}

/** Stateless list: what captures render. */
@Composable
fun RetroArchSetupChecklistContent(
    checks: List<SetupCheck>,
    onFix: (SetupFix) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SetupProgressHeader(checks)
        checks.forEachIndexed { index, check ->
            SetupStepCard(number = index + 1, check = check, onFix = onFix)
        }
    }
}

@Composable
private fun SetupProgressHeader(checks: List<SetupCheck>) {
    val done = checks.count { it.state == SetupCheckState.OK }
    val ready = RetroArchSetupChecks.readyToPlay(checks)
    val fraction by animateFloatAsState(
        if (checks.isEmpty()) 0f else done.toFloat() / checks.size,
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "oz-setup-progress",
    )
    val accent = if (ready) OzColors.Positive else OzColors.Warning
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (ready) "Listo para jugar" else "Falta algo para jugar",
                style = OzTypography.cardTitle,
                color = accent,
                modifier = Modifier.weight(1f),
            )
            Text("$done de ${checks.size} listos", style = OzTypography.meta, color = OzColors.TextSecondary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(OzColors.SurfaceElevated),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accent),
            )
        }
    }
}

@Composable
private fun SetupStepCard(number: Int, check: SetupCheck, onFix: (SetupFix) -> Unit) {
    val accent by animateColorAsState(stateColor(check.state), label = "oz-setup-accent")
    val shape = RoundedCornerShape(14.dp)
    val isOk = check.state == SetupCheckState.OK
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OzColors.Surface)
            .then(
                if (check.state == SetupCheckState.MISSING) Modifier.border(1.2.dp, accent.copy(alpha = 0.65f), shape) else Modifier,
            )
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(if (isOk) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (isOk) 4.dp else 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SetupStateBadge(check.state, accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$number. ${check.title}",
                        style = OzTypography.cardTitle,
                        color = OzColors.TextPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (check.optional) {
                        Text(
                            "  opcional",
                            style = OzTypography.meta.copy(fontSize = 11.sp),
                            color = OzColors.TextSecondary,
                        )
                    }
                }
                if (!isOk) {
                    Text(check.why, style = OzTypography.body.copy(fontSize = 13.sp), color = OzColors.TextSecondary)
                }
                Text(
                    text = stateLabel(check.state) + " · " + check.detail,
                    style = OzTypography.body.copy(fontSize = if (isOk) 12.sp else 13.sp, fontWeight = FontWeight.SemiBold),
                    color = accent,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            val fix = check.fix
            val label = check.fixLabel
            if (isOk && fix != null && label != null) {
                OzHudButton(
                    text = label,
                    primary = false,
                    compact = true,
                    onClick = { onFix(fix) },
                )
            }
        }
        if (!isOk && check.howTo.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OzColors.SurfaceElevated.copy(alpha = 0.6f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                check.howTo.forEachIndexed { i, line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}", style = OzTypography.hudTag, color = accent, modifier = Modifier.widthIn(min = 14.dp))
                        Text(line, style = OzTypography.body.copy(fontSize = 13.sp), color = OzColors.TextPrimary)
                    }
                }
            }
        }
        val fix = check.fix
        val label = check.fixLabel
        if (!isOk && fix != null && label != null) {
            OzHudButton(
                text = label,
                primary = true,
                compact = true,
                onClick = { onFix(fix) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            )
        }
    }
}

@Composable
private fun SetupStateBadge(state: SetupCheckState, accent: Color) {
    // Pops when the state changes (e.g. coming back from Android settings with the permission on).
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(state) {
        pop.snapTo(0.6f)
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = when (state) {
                SetupCheckState.OK -> Icons.Rounded.Check
                SetupCheckState.MISSING -> Icons.Rounded.PriorityHigh
                SetupCheckState.UNKNOWN -> Icons.Rounded.QuestionMark
            },
            contentDescription = stateLabel(state),
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SetupBackChip(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(OzColors.SurfaceElevated.copy(alpha = 0.88f))
            .clickable(onClick = onBack)
            .heightIn(min = 40.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = OzColors.AccentPrimary, modifier = Modifier.size(16.dp))
        Text("Volver", style = OzTypography.meta, color = OzColors.TextPrimary)
    }
}

private fun stateLabel(state: SetupCheckState) = when (state) {
    SetupCheckState.OK -> "Listo"
    SetupCheckState.MISSING -> "Falta"
    SetupCheckState.UNKNOWN -> "Sin comprobar"
}

@Composable
private fun stateColor(state: SetupCheckState): Color = when (state) {
    SetupCheckState.OK -> OzColors.Positive
    SetupCheckState.MISSING -> OzColors.Warning
    SetupCheckState.UNKNOWN -> OzColors.TextSecondary
}

/** Asks RetroArch for its cores and compares them with the consoles the user has downloaded games for. */
private suspend fun checkCores(context: Context, manager: RetroArchManager, packageName: String): CoreCheckInput? {
    val systems = OzDatabase.get(context.applicationContext).gameDao().downloadedOnce().map { it.systemId }.distinct()
    val wanted = systems.mapNotNull(EmulatorProfiles::forSystem)
        .filter { it.recommendedEngine != EngineMode.EXTERNAL }
    if (wanted.isEmpty()) return null
    val query = manager.queryInstalledCores(packageName)
    if (!query.supported) return CoreCheckInput(answered = false, present = emptyList(), missing = emptyList())
    val (present, missing) = wanted.partition { manager.coreIsPresent(query, it.retroArchCore) }
    return CoreCheckInput(
        answered = true,
        present = present.map { it.systemName }.distinct(),
        missing = missing.map { it.systemName }.distinct(),
    )
}

private fun startSafely(context: Context, intent: Intent): Boolean =
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)

private fun openUrl(context: Context, url: String) {
    startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private fun openAllFilesAccess(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val ok = startSafely(
        context,
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
    )
    if (!ok) startSafely(context, Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    startSafely(context, intent)
}
