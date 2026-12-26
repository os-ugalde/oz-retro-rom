package cl.gakuto.kizuna.ui.compose.overlay

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.launch.LiveShaderOption
import cl.gakuto.kizuna.ui.compose.components.ozNeonGlow
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/** Sub-panels reached from the main grid. Null = the grid itself. */
enum class OzOverlayPanel(val title: String) {
    SAVE("Guardar partida"),
    LOAD("Cargar partida"),
    SHADERS("Shaders"),
    SESSION("Ajustes del menú"),
    CONTROLS("Mando y botón OZ"),
}

/** Actions whose result is shown on their own button. */
enum class OzOverlayAction { SAVE, LOAD, SHADER, SCREENSHOT, FAST_FORWARD, MUTE }

enum class OzFeedbackKind { SENDING, DONE, SENT, FAILED }

/**
 * Result shown on a button after pressing it. DONE only when OZ could confirm it (e.g. RetroArch
 * still answered after SET_SHADER); SENT when the command left but RetroArch gives no receipt.
 */
@Immutable
data class OzActionFeedback(val kind: OzFeedbackKind, val text: String)

@Immutable
data class OzSaveSlotUi(
    val slot: Int,
    val label: String,
    val timestampLabel: String,
    val occupied: Boolean,
    val thumbnailPath: String? = null,
)

@Immutable
data class OzInGameOverlayState(
    val gameId: String = "",
    val gameTitle: String = "Chrono Trigger",
    val systemId: String = "snes",
    val coreName: String = "snes9x",
    val activeSlot: Int = 0,
    val openPanel: OzOverlayPanel? = null,
    /** General message that doesn't belong to one button (e.g. RetroArch not answering). */
    val statusBanner: String? = null,
    val backdropOpacity: Float = 0.80f,
    val autoPauseOnMenu: Boolean = true,
    val fastForwardEnabled: Boolean = false,
    val audioMuted: Boolean = false,
    /** The panel slides in from the side where the OZ button rests. */
    val buttonOnLeft: Boolean = false,
    val feedback: Map<OzOverlayAction, OzActionFeedback> = emptyMap(),
    /** Shaders that can be switched live with SET_SHADER (built by the service from real paths). */
    val liveShaders: List<LiveShaderOption> = emptyList(),
    /** Id of the live shader OZ last loaded successfully this session; null = launch profile. */
    val activeLiveShaderId: String? = null,
    val activeShaderLabel: String = "",
    /** Honest result of sending the launch shader ("enviado", or why not). Empty = nothing to report. */
    val shaderApplyMessage: String = "",
    val activeAspectLabel: String = "",
    val saveSlots: List<OzSaveSlotUi> = defaultSaveSlots(),
) {
    companion object {
        fun defaultSaveSlots(): List<OzSaveSlotUi> = (0..3).map { slot ->
            OzSaveSlotUi(slot = slot, label = "Slot ${slot + 1}", timestampLabel = "Vacío", occupied = false)
        }
    }
}

/**
 * OZ's pause menu over RetroArch. Landscape: a panel that slides in from the side of the OZ
 * button, leaving the game visible. Portrait: a sheet that rises from the bottom. The main view
 * is "Reanudar" plus a grid of action tiles; each tile opens its sub-panel or acts directly and
 * shows its own result. Gamepad: D-pad + A, B goes back one level and closes from the top.
 */
@Composable
fun OzInGameMenuContent(
    state: OzInGameOverlayState,
    onResume: () -> Unit,
    onOpenPanel: (OzOverlayPanel?) -> Unit,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    onScreenshot: () -> Unit,
    onExitToOz: () -> Unit,
    onBackdropOpacityChange: (Float) -> Unit = {},
    onToggleAutoPause: (Boolean) -> Unit = {},
    onToggleFastForward: (Boolean) -> Unit = {},
    onToggleMute: (Boolean) -> Unit = {},
    onSelectLiveShader: (LiveShaderOption) -> Unit = {},
    animateEntry: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val visibility = remember { MutableTransitionState(!animateEntry).apply { targetState = true } }
    val currentOnResume by rememberUpdatedState(onResume)
    var closing by remember { mutableStateOf(false) }
    val requestClose = {
        if (!closing) {
            closing = true
            visibility.targetState = false
        }
    }
    // Fix GEN-B1: include `closing` in keys and never stall if AnimatedVisibility hasn't started.
    LaunchedEffect(visibility.isIdle, visibility.currentState, closing) {
        if (!closing) return@LaunchedEffect
        if (visibility.isIdle && !visibility.currentState) {
            currentOnResume()
        } else {
            kotlinx.coroutines.delay(85L)
            currentOnResume()
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (visibility.targetState) (state.backdropOpacity * 0.70f).coerceIn(0.35f, 0.70f) else 0f,
        animationSpec = tween(200),
        label = "oz-menu-scrim",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = requestClose,
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Escape, Key.ButtonB, Key.Back -> {
                        if (state.openPanel != null) onOpenPanel(null) else requestClose()
                        true
                    }
                    Key.ButtonMode -> {
                        requestClose()
                        true
                    }
                    Key.ButtonL1, Key.ButtonR1 -> {
                        val cur = state.openPanel
                        if (cur != null) {
                            val cycle = listOf(
                                OzOverlayPanel.SAVE,
                                OzOverlayPanel.LOAD,
                                OzOverlayPanel.SHADERS,
                                OzOverlayPanel.SESSION,
                            )
                            val idx = cycle.indexOf(cur).takeIf { it >= 0 } ?: 0
                            val delta = if (event.key == Key.ButtonR1) 1 else -1
                            val next = cycle[(idx + delta + cycle.size) % cycle.size]
                            onOpenPanel(next)
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        val landscape = maxWidth > maxHeight
        val fromLeft = state.buttonOnLeft
        val panelShape = when {
            !landscape -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            fromLeft -> RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
            else -> RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
        }
        val panelWidth = if (landscape) (maxWidth * 0.46f).coerceIn(340.dp, 500.dp) else maxWidth
        val columns = if (panelWidth >= 380.dp) 4 else 3

        AnimatedVisibility(
            visibleState = visibility,
            enter = if (landscape) {
                slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { if (fromLeft) -it else it } + fadeIn(tween(140))
            } else {
                slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(140))
            },
            exit = if (landscape) {
                slideOutHorizontally(tween(80)) { if (fromLeft) -it else it } + fadeOut(tween(80))
            } else {
                slideOutVertically(tween(80)) { it } + fadeOut(tween(80))
            },
            modifier = Modifier.align(
                when {
                    !landscape -> Alignment.BottomCenter
                    fromLeft -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                },
            ),
        ) {
            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .then(if (landscape) Modifier.fillMaxHeight() else Modifier.heightIn(max = maxHeight * 0.88f))
                    .clip(panelShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(OzColors.SurfaceElevated.copy(alpha = 0.98f), OzColors.Bg.copy(alpha = 0.98f)),
                        ),
                    )
                    .border(1.dp, OzColors.AccentPrimary.copy(alpha = 0.28f), panelShape)
                    // Swallow taps so only the dimmed game area closes the menu.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OzMenuHeader(state = state, onClose = requestClose)
                OzMenuBanner(state.statusBanner)
                AnimatedContent(
                    targetState = state.openPanel,
                    transitionSpec = {
                        val forward = targetState != null
                        (slideInHorizontally(tween(200)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(160)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(160)))
                    },
                    label = "oz-menu-panel",
                    modifier = Modifier.weight(1f, fill = false),
                ) { panel ->
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (panel == null) {
                            OzMenuHome(
                                state = state,
                                columns = columns,
                                onResume = requestClose,
                                onOpenPanel = onOpenPanel,
                                onScreenshot = onScreenshot,
                                onToggleFastForward = onToggleFastForward,
                                onToggleMute = onToggleMute,
                                onExitToOz = onExitToOz,
                            )
                        } else {
                            OzPanelHeader(panel = panel, onBack = { onOpenPanel(null) })
                            when (panel) {
                                OzOverlayPanel.SAVE -> OzSlotsPanel(state, saving = true, onPick = onQuickSave)
                                OzOverlayPanel.LOAD -> OzSlotsPanel(state, saving = false, onPick = onQuickLoad)
                                OzOverlayPanel.SHADERS -> OzShadersPanel(state, onSelectLiveShader)
                                OzOverlayPanel.SESSION -> {
                                    OzSessionPanel(state, onToggleAutoPause, onBackdropOpacityChange)
                                    OzControlsPanel()
                                }
                                OzOverlayPanel.CONTROLS -> OzControlsPanel()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OzMenuHeader(state: OzInGameOverlayState, onClose: () -> Unit) {
    val isLight = OzColors.isLightTheme
    val console = remember(state.systemId, isLight) { ConsolePalette.forSystem(state.systemId, isLightTheme = isLight) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = console.shortLabel.uppercase(),
                style = OzTypography.hudTag.copy(fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
                color = console.accent,
            )
            Text(
                text = state.gameTitle,
                style = OzTypography.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp),
                color = OzColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .focusProperties { canFocus = false }
                .clip(CircleShape)
                .background(OzColors.Surface.copy(alpha = 0.7f))
                .clickable(onClickLabel = "Cerrar menú", onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Cerrar menú", tint = OzColors.TextSecondary)
        }
    }
}

@Composable
private fun OzMenuBanner(text: String?) {
    AnimatedVisibility(visible = !text.isNullOrBlank(), enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut()) {
        Text(
            text = text.orEmpty(),
            style = OzTypography.meta.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = OzColors.TextPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OzColors.AccentPrimary.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun OzMenuHome(
    state: OzInGameOverlayState,
    columns: Int,
    onResume: () -> Unit,
    onOpenPanel: (OzOverlayPanel?) -> Unit,
    onScreenshot: () -> Unit,
    onToggleFastForward: (Boolean) -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onExitToOz: () -> Unit,
) {
    val resumeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { resumeFocus.requestFocus() } }

    OzResumeButton(onClick = onResume, modifier = Modifier.focusRequester(resumeFocus))

    val activeShader = state.liveShaders.firstOrNull { it.id == state.activeLiveShaderId }?.label
        ?: state.activeShaderLabel.ifBlank { null }
    val lastSaved = state.saveSlots.firstOrNull { it.slot == state.activeSlot && it.occupied }
    val tiles = listOf(
        OzTileSpec("Guardar", Icons.Rounded.Save, "Slot ${state.activeSlot + 1}", feedback = state.feedback[OzOverlayAction.SAVE]) {
            onOpenPanel(OzOverlayPanel.SAVE)
        },
        OzTileSpec("Cargar", Icons.Rounded.Restore, lastSaved?.timestampLabel ?: "Elegir slot", feedback = state.feedback[OzOverlayAction.LOAD]) {
            onOpenPanel(OzOverlayPanel.LOAD)
        },
        OzTileSpec("Shaders", Icons.Rounded.Grain, activeShader ?: "Sin datos", feedback = state.feedback[OzOverlayAction.SHADER]) {
            onOpenPanel(OzOverlayPanel.SHADERS)
        },
        OzTileSpec("Captura", Icons.Rounded.CameraAlt, "Foto del juego", feedback = state.feedback[OzOverlayAction.SCREENSHOT], onClick = onScreenshot),
        OzTileSpec(
            "Rápido",
            Icons.Rounded.FastForward,
            if (state.fastForwardEnabled) "Activado" else "Normal",
            lit = state.fastForwardEnabled,
            feedback = state.feedback[OzOverlayAction.FAST_FORWARD],
        ) { onToggleFastForward(!state.fastForwardEnabled) },
        OzTileSpec(
            "Audio",
            if (state.audioMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            if (state.audioMuted) "Silenciado" else "Sonando",
            lit = state.audioMuted,
            feedback = state.feedback[OzOverlayAction.MUTE],
        ) { onToggleMute(!state.audioMuted) },
        OzTileSpec(
            "Ajustes",
            Icons.Rounded.Tune,
            if (state.autoPauseOnMenu) "Menú y mando" else "Sin pausa",
        ) { onOpenPanel(OzOverlayPanel.SESSION) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { spec -> OzOverlayTile(spec, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    OzExitRow(onClick = onExitToOz)
}

@Immutable
private data class OzTileSpec(
    val label: String,
    val icon: ImageVector,
    val detail: String,
    val lit: Boolean = false,
    val feedback: OzActionFeedback? = null,
    val onClick: () -> Unit,
)

private class TileMotion(
    val interaction: MutableInteractionSource,
    val focused: Boolean,
    val scale: Float,
    val setFocused: (Boolean) -> Unit,
)

/** Shared focus/press motion for every menu control: spring grow on focus, squash on press. */
@Composable
private fun rememberTileMotion(): TileMotion {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            focused -> 1.05f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "oz-tile-scale",
    )
    return TileMotion(interaction, focused, scale) { focused = it }
}

private fun Modifier.tileMotion(motion: TileMotion): Modifier = this
    .graphicsLayer {
        scaleX = motion.scale
        scaleY = motion.scale
    }

@Composable
private fun OzOverlayTile(spec: OzTileSpec, modifier: Modifier = Modifier) {
    val motion = rememberTileMotion()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val iconLift by animateDpAsState(if (motion.focused) (-3).dp else 0.dp, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "oz-tile-lift")
    val bg by animateColorAsState(
        when {
            spec.lit -> OzColors.AccentPrimary.copy(alpha = 0.26f)
            motion.focused -> OzColors.AccentPrimary.copy(alpha = 0.16f)
            else -> OzColors.Surface.copy(alpha = 0.78f)
        },
        label = "oz-tile-bg",
    )
    Column(
        modifier = modifier
            .tileMotion(motion)
            .then(if (motion.focused) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 14.dp, alpha = 0.45f) else Modifier)
            .clip(shape)
            .background(bg)
            .then(
                if (motion.focused) Modifier.border(2.dp, OzColors.AccentPrimary, shape) else Modifier,
            )
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                spec.onClick()
            }
            .heightIn(min = 92.dp)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = if (spec.lit || motion.focused) OzColors.AccentPrimary else OzColors.TextPrimary,
            modifier = Modifier.size(28.dp).offset(y = iconLift),
        )
        Text(
            text = spec.label,
            style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = OzColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        OzTileDetail(detail = spec.detail, feedback = spec.feedback)
    }
}

/** Second line of a tile: its normal detail, or the live result of the last press. */
@Composable
private fun OzTileDetail(detail: String, feedback: OzActionFeedback?) {
    AnimatedContent(
        targetState = feedback,
        transitionSpec = { (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(100)) },
        label = "oz-tile-feedback",
    ) { fb ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            when (fb?.kind) {
                OzFeedbackKind.SENDING -> CircularProgressIndicator(
                    strokeWidth = 1.5.dp,
                    color = OzColors.AccentPrimary,
                    modifier = Modifier.size(11.dp),
                )
                OzFeedbackKind.DONE -> Icon(Icons.Rounded.CheckCircle, null, tint = OzColors.Positive, modifier = Modifier.size(12.dp))
                OzFeedbackKind.FAILED -> Icon(Icons.Rounded.WarningAmber, null, tint = OzColors.Warning, modifier = Modifier.size(12.dp))
                else -> Unit
            }
            Text(
                text = fb?.text ?: detail,
                style = OzTypography.meta.copy(fontSize = 10.5.sp),
                color = when (fb?.kind) {
                    OzFeedbackKind.DONE -> OzColors.Positive
                    OzFeedbackKind.FAILED -> OzColors.Warning
                    else -> OzColors.TextSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OzResumeButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val motion = rememberTileMotion()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(14.dp)
    val topTone = androidx.compose.ui.graphics.Color(
        androidx.core.graphics.ColorUtils.blendARGB(
            OzColors.AccentPrimary.toArgb(),
            androidx.compose.ui.graphics.Color.White.toArgb(),
            if (OzColors.isLightTheme) 0.08f else 0.16f,
        ),
    )
    val bottomTone = androidx.compose.ui.graphics.Color(
        androidx.core.graphics.ColorUtils.blendARGB(
            OzColors.AccentPrimary.toArgb(),
            OzColors.AccentSecondary.toArgb(),
            0.28f,
        ),
    )
    val fg = if (OzColors.isLightTheme) androidx.compose.ui.graphics.Color.White else OzColors.Bg
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tileMotion(motion)
            .then(if (motion.focused) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 14.dp, alpha = 0.42f) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topTone, bottomTone)))
            .then(if (motion.focused) Modifier.border(2.dp, OzColors.TextPrimary.copy(alpha = 0.85f), shape) else Modifier)
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .height(54.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = fg, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Reanudar",
            style = OzTypography.cardTitle.copy(fontSize = 16.5.sp, fontWeight = FontWeight.Bold),
            color = fg,
        )
    }
}

@Composable
private fun OzExitRow(onClick: () -> Unit) {
    val motion = rememberTileMotion()
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tileMotion(motion)
            .clip(shape)
            .background(OzColors.Warning.copy(alpha = if (motion.focused) 0.22f else 0.12f))
            .then(if (motion.focused) Modifier.border(2.dp, OzColors.Warning, shape) else Modifier)
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.Button, onClick = onClick)
            .height(50.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, tint = OzColors.Warning)
        Text(
            text = "Salir a OZ",
            style = OzTypography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = OzColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "Cierra RetroArch",
            style = OzTypography.meta.copy(fontSize = 11.sp),
            color = OzColors.TextSecondary,
        )
    }
}

@Composable
private fun OzPanelHeader(panel: OzOverlayPanel, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(panel) { runCatching { focus.requestFocus() } }
    val motion = rememberTileMotion()
    val pill = RoundedCornerShape(999.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .focusRequester(focus)
                .tileMotion(motion)
                .clip(pill)
                .background(if (motion.focused) OzColors.AccentPrimary.copy(alpha = 0.22f) else OzColors.Surface.copy(alpha = 0.8f))
                .border(if (motion.focused) 2.dp else 0.dp, OzColors.AccentPrimary, pill)
                .onFocusChanged { motion.setFocused(it.isFocused) }
                .clickable(interactionSource = motion.interaction, indication = null, role = Role.Button, onClick = onBack)
                .height(40.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = OzColors.TextPrimary, modifier = Modifier.size(18.dp))
            Text("Volver", style = OzTypography.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = OzColors.TextPrimary)
        }
        Text(
            text = panel.title,
            style = OzTypography.section.copy(fontSize = 15.sp),
            color = OzColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OzSlotsPanel(state: OzInGameOverlayState, saving: Boolean, onPick: (Int) -> Unit) {
    var confirmOverwriteSlot by remember(saving) { mutableStateOf<OzSaveSlotUi?>(null) }
    Text(
        text = if (saving) {
            "Elige dónde guardar. Si el slot ya tiene una partida, te pediremos confirmación."
        } else {
            "Elige qué partida cargar. El juego sigue solo después de cargar."
        },
        style = OzTypography.meta.copy(fontSize = 12.sp, lineHeight = 16.sp),
        color = OzColors.TextSecondary,
    )
    confirmOverwriteSlot?.let { pending ->
        val cancelFocus = remember(pending.slot) { FocusRequester() }
        LaunchedEffect(pending.slot) { runCatching { cancelFocus.requestFocus() } }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OzColors.Warning.copy(alpha = 0.14f))
                .border(1.dp, OzColors.Warning.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "¿Sobrescribir ${pending.label} (${pending.timestampLabel})?",
                style = OzTypography.meta.copy(fontSize = 12.sp),
                color = OzColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            OzOverlaySmallButton(
                label = "Sobrescribir",
                primary = true,
                onClick = {
                    confirmOverwriteSlot = null
                    onPick(pending.slot)
                },
            )
            OzOverlaySmallButton(
                label = "Cancelar",
                primary = false,
                modifier = Modifier.focusRequester(cancelFocus),
                onClick = { confirmOverwriteSlot = null },
            )
        }
    }
    val action = if (saving) OzOverlayAction.SAVE else OzOverlayAction.LOAD
    state.saveSlots.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { slot ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val thumbBitmap by produceState<ImageBitmap?>(initialValue = null, slot.thumbnailPath) {
                        value = slot.thumbnailPath?.let { path ->
                            withContext(Dispatchers.IO) {
                                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
                            }
                        }
                    }
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap!!,
                            contentDescription = slot.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, OzColors.AccentPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        )
                    }
                    OzOverlayTile(
                        OzTileSpec(
                            label = slot.label,
                            icon = if (saving) Icons.Rounded.Save else Icons.Rounded.Restore,
                            detail = if (slot.occupied) slot.timestampLabel else if (saving) "Vacío" else "Sin estado",
                            lit = slot.slot == state.activeSlot,
                            feedback = state.feedback[action]?.takeIf { slot.slot == state.activeSlot },
                            onClick = {
                                if (saving && slot.occupied) {
                                    confirmOverwriteSlot = slot
                                } else {
                                    confirmOverwriteSlot = null
                                    onPick(slot.slot)
                                }
                            },
                        ),
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun OzOverlaySmallButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberTileMotion()
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .tileMotion(motion)
            .then(if (motion.focused) Modifier.ozNeonGlow(if (primary) OzColors.Warning else OzColors.AccentPrimary, radius = 8.dp, alpha = 0.4f) else Modifier)
            .clip(shape)
            .background(if (primary) OzColors.Warning else OzColors.SurfaceElevated)
            .then(
                if (motion.focused) Modifier.border(2.dp, if (primary) OzColors.TextPrimary else OzColors.AccentPrimary, shape) else Modifier,
            )
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = OzTypography.meta.copy(fontSize = 11.sp, fontWeight = if (motion.focused) FontWeight.SemiBold else FontWeight.Normal),
            color = if (primary) {
                if (OzColors.isLightTheme) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color(0xFF0A0B14)
            } else {
                OzColors.TextPrimary
            },
        )
    }
}

@Composable
private fun OzShadersPanel(state: OzInGameOverlayState, onSelect: (LiveShaderOption) -> Unit) {
    Text(
        text = "Al iniciar: ${state.activeShaderLabel.ifBlank { "Sin datos" }} · Aspecto ${state.activeAspectLabel.ifBlank { "Original del núcleo" }}",
        style = OzTypography.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
        color = OzColors.TextSecondary,
    )
    if (state.shaderApplyMessage.isNotBlank()) {
        Text(state.shaderApplyMessage, style = OzTypography.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp), color = OzColors.TextSecondary)
    }
    state.feedback[OzOverlayAction.SHADER]?.let { fb -> OzTileDetail(detail = "", feedback = fb) }
    if (state.liveShaders.isEmpty()) {
        Text("Sin datos de shaders para esta sesión.", style = OzTypography.bodyMedium.copy(fontSize = 13.sp), color = OzColors.TextSecondary)
    }
    state.liveShaders.forEach { option ->
        OzChoiceRow(
            label = option.label,
            selected = option.id == state.activeLiveShaderId,
            onClick = { onSelect(option) },
        )
    }
    Text(
        text = "El cambio dura esta partida. Para dejarlo fijo, elígelo en Ajustes de OZ.",
        style = OzTypography.meta.copy(fontSize = 11.sp, lineHeight = 14.sp),
        color = OzColors.TextSecondary,
    )
}

@Composable
private fun OzChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val motion = rememberTileMotion()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)
    val dot by animateDpAsState(if (selected) 10.dp else 0.dp, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "oz-choice-dot")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tileMotion(motion)
            .clip(shape)
            .background(
                when {
                    selected -> OzColors.AccentPrimary.copy(alpha = 0.20f)
                    motion.focused -> OzColors.AccentPrimary.copy(alpha = 0.12f)
                    else -> OzColors.Surface.copy(alpha = 0.72f)
                },
            )
            .then(
                if (motion.focused) Modifier.border(2.dp, OzColors.AccentPrimary, shape) else Modifier,
            )
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(2.dp, if (selected) OzColors.AccentPrimary else OzColors.TextSecondary.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(dot).clip(CircleShape).background(OzColors.AccentPrimary))
        }
        Text(
            text = label,
            style = OzTypography.bodyMedium.copy(fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = OzColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OzSessionPanel(
    state: OzInGameOverlayState,
    onToggleAutoPause: (Boolean) -> Unit,
    onBackdropOpacityChange: (Float) -> Unit,
) {
    OzSwitchRow(
        label = "Pausar el juego al abrir este menú",
        checked = state.autoPauseOnMenu,
        onToggle = { onToggleAutoPause(!state.autoPauseOnMenu) },
    )
    Text("Oscurecer el juego detrás del menú", style = OzTypography.meta.copy(fontSize = 12.sp), color = OzColors.TextSecondary)
    listOf(0.65f to "Poco", 0.80f to "Medio", 0.92f to "Mucho").forEach { (alpha, label) ->
        OzChoiceRow(
            label = label,
            selected = kotlin.math.abs(state.backdropOpacity - alpha) < 0.04f,
            onClick = { onBackdropOpacityChange(alpha) },
        )
    }
}

@Composable
private fun OzSwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val motion = rememberTileMotion()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)
    val knob by animateDpAsState(if (checked) 20.dp else 0.dp, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "oz-switch-knob")
    val track by animateColorAsState(if (checked) OzColors.AccentPrimary else OzColors.TextSecondary.copy(alpha = 0.35f), label = "oz-switch-track")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tileMotion(motion)
            .clip(shape)
            .background(if (motion.focused) OzColors.AccentPrimary.copy(alpha = 0.12f) else OzColors.Surface.copy(alpha = 0.72f))
            .then(if (motion.focused) Modifier.border(2.dp, OzColors.AccentPrimary, shape) else Modifier)
            .onFocusChanged { motion.setFocused(it.isFocused) }
            .clickable(interactionSource = motion.interaction, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onToggle()
            }
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = OzTypography.bodyMedium.copy(fontSize = 14.sp), color = OzColors.TextPrimary, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(track)
                .padding(2.dp),
        ) {
            Box(Modifier.offset(x = knob).size(20.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
private fun OzControlsPanel() {
    val rows = listOf(
        "Botón OZ" to "Tócalo para abrir este menú. Arrástralo a cualquier lado de la pantalla.",
        "Notificación" to "Si no ves el botón, baja la cortina de Android y toca \"Menú Oz\".",
        "D-pad + A" to "Moverse por el menú y elegir.",
        "B" to "Volver un paso; desde el inicio del menú, seguir jugando.",
        "Atajos de RetroArch" to "Los atajos propios de RetroArch se configuran dentro de RetroArch.",
    )
    rows.forEach { (title, body) ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OzColors.Surface.copy(alpha = 0.72f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = OzColors.AccentPrimary)
            Text(body, style = OzTypography.meta.copy(fontSize = 12.sp, lineHeight = 16.sp), color = OzColors.TextPrimary)
        }
    }
}
