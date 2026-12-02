package cl.gakuto.kizuna.ui.compose.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.components.OzBrandEmblem
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.components.OzHudToggle
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.components.ozNeonGlow
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

enum class OzOverlayTab { SAVE_STATES, VIDEO_DISPLAY, SESSION_TUNING, CONTROLS }

enum class OzVideoSignalPreset(val label: String) {
    RF("RF"),
    COMPOSITE("Compuesto"),
    S_VIDEO("S-Video"),
    RGB("RGB"),
}

enum class OzShaderPreset(val label: String) {
    ZFAST_CRT("Zfast-CRT"),
    CRT_EASYMODE("CRT-Easymode"),
    CRT_GEOM("CRT-Geom"),
    CRT_ROYALE("CRT-Royale"),
    CRT_HYLLIAN("CRT-HyLLian"),
    NONE("Sin Shader"),
}

enum class OzAspectRatioPreset(val label: String) {
    CORE_PROVIDED("Original"),
    RATIO_4_3("4:3"),
    INTEGER_PIXEL("Entero (Pixel)"),
    FULL_SCREEN("Pantalla completa"),
}

enum class OzOverlayPillMode(val label: String) {
    DISCREET("Discreta"),
    HIDDEN("Oculta"),
    PILL("Píldora OZ"),
}

enum class OzScreenScalePreset(val label: String) {
    COMPACT_90("90%"),
    STANDARD_100("100%"),
    FULL_EDGE("Completa"),
}

@Immutable
data class OzSaveSlotUi(
    val slot: Int,
    val label: String,
    val timestampLabel: String,
    val occupied: Boolean,
)

@Immutable
data class OzInGameOverlayState(
    val gameId: String = "",
    val gameTitle: String = "Chrono Trigger",
    val systemId: String = "snes",
    val coreName: String = "snes9x",
    val activeSlot: Int = 1,
    val activeTab: OzOverlayTab = OzOverlayTab.SAVE_STATES,
    val statusBanner: String? = null,
    val backdropOpacity: Float = 0.80f,
    val autoPauseOnMenu: Boolean = true,
    val fastForwardEnabled: Boolean = false,
    val audioMuted: Boolean = false,
    val touchPillVisible: Boolean = true,
    val pillMode: OzOverlayPillMode = OzOverlayPillMode.DISCREET,
    val videoSignalPreset: OzVideoSignalPreset = OzVideoSignalPreset.RGB,
    val shaderPreset: OzShaderPreset = OzShaderPreset.CRT_GEOM,
    val aspectRatioPreset: OzAspectRatioPreset = OzAspectRatioPreset.RATIO_4_3,
    val screenScalePreset: OzScreenScalePreset = OzScreenScalePreset.STANDARD_100,
    val saveSlots: List<OzSaveSlotUi> = defaultSaveSlots(),
) {
    companion object {
        fun defaultSaveSlots(): List<OzSaveSlotUi> = listOf(
            OzSaveSlotUi(slot = 1, label = "Slot 1", timestampLabel = "Hace 4 min", occupied = true),
            OzSaveSlotUi(slot = 2, label = "Slot 2", timestampLabel = "Ayer · 22:14", occupied = true),
            OzSaveSlotUi(slot = 3, label = "Slot 3", timestampLabel = "Vacío", occupied = false),
            OzSaveSlotUi(slot = 4, label = "Slot 4", timestampLabel = "Vacío", occupied = false),
        )
    }
}

/**
 * Discreet translucent Oz emblem edge-pill floating over RetroArch when the command deck is collapsed.
 */
@Composable
fun OzOverlayFloatingPill(
    onExpand: () -> Unit,
    pillMode: OzOverlayPillMode = OzOverlayPillMode.DISCREET,
    minimalHandle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val effectiveMode = if (minimalHandle) OzOverlayPillMode.DISCREET else pillMode
    when (effectiveMode) {
        OzOverlayPillMode.HIDDEN -> {
            // Zero visual distraction over gameplay; still accessible via notification or shortcut
            Spacer(modifier = modifier.size(1.dp))
            return
        }
        OzOverlayPillMode.DISCREET -> {
            // Ultra-slim translucent edge handle that never blocks game HUD
            Box(
                modifier = modifier
                    .size(width = 10.dp, height = 42.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                    .background(OzColors.AccentPrimary.copy(alpha = 0.34f))
                    .clickable(onClick = onExpand),
            )
            return
        }
        OzOverlayPillMode.PILL -> {
            val pillShape = remember { RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp) }
            Row(
                modifier = modifier
                    .clip(pillShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                OzColors.SurfaceElevated.copy(alpha = 0.82f),
                                OzColors.Bg.copy(alpha = 0.72f),
                            ),
                        ),
                    )
                    .clickable(onClick = onExpand)
                    .padding(start = 5.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                OzBrandEmblem(
                    size = 24.dp,
                    circular = true,
                    glow = false,
                    contentDescription = "Abrir menú Oz",
                )
                Text(
                    text = "OZ",
                    style = OzTypography.hudTag.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = OzColors.TextPrimary.copy(alpha = 0.90f),
                )
            }
        }
    }
}

/**
 * Interactive Oz In-Game Command Deck rendered over RetroArch.
 * Uses clean dark glassmorphic layering with specular 1dp hairline rim (works identically on API < 33 and headless Roborazzi).
 */
@Composable
fun OzInGameMenuContent(
    state: OzInGameOverlayState,
    onResume: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    onScreenshot: () -> Unit,
    onSelectTab: (OzOverlayTab) -> Unit,
    onExitToOz: () -> Unit,
    onBackdropOpacityChange: (Float) -> Unit = {},
    onToggleAutoPause: (Boolean) -> Unit = {},
    onToggleFastForward: (Boolean) -> Unit = {},
    onToggleMute: (Boolean) -> Unit = {},
    onToggleTouchPill: (Boolean) -> Unit = {},
    onSelectVideoSignal: (OzVideoSignalPreset) -> Unit = {},
    onSelectShader: (OzShaderPreset) -> Unit = {},
    onSelectAspectRatio: (OzAspectRatioPreset) -> Unit = {},
    onSelectScreenScale: (OzScreenScalePreset) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val consoleVisual = remember(state.systemId) { ConsolePalette.forSystem(state.systemId) }
    val scrimAlpha = state.backdropOpacity.coerceIn(0.55f, 0.96f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        OzColors.Bg.copy(alpha = (scrimAlpha - 0.08f).coerceAtLeast(0.45f)),
                        OzColors.Bg.copy(alpha = scrimAlpha),
                    ),
                ),
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Escape || event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.ButtonMode)
                ) {
                    onResume()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val isLandscape = maxWidth > maxHeight
        val deckShape = remember { RoundedCornerShape(18.dp) }
        val deckModifier = Modifier
            .then(
                if (isLandscape) {
                    Modifier
                        .fillMaxWidth(0.90f)
                        .fillMaxHeight(0.88f)
                } else {
                    Modifier
                        .fillMaxWidth(0.92f)
                        .padding(vertical = 24.dp)
                },
            )
            .clip(deckShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF171E2B).copy(alpha = 0.96f),
                        Color(0xFF0E131D).copy(alpha = 0.98f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFF22D3EE).copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.12f),
                        Color(0xFF22D3EE).copy(alpha = 0.10f),
                    ),
                ),
                shape = deckShape,
            )

        if (isLandscape) {
            Row(
                modifier = deckModifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Left column: Game identity + 5 primary console actions
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    OzOverlayHeader(
                        gameTitle = state.gameTitle,
                        consoleLabel = consoleVisual.shortLabel,
                        consoleAccent = consoleVisual.accent,
                        coreName = state.coreName,
                        onClose = onResume,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF22D3EE), Color(0xFF0284C7)),
                                    ),
                                )
                                .clickable(onClick = onResume)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF06101B),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "REANUDAR JUEGO",
                                    style = OzTypography.hudTag.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                                    color = Color(0xFF06101B),
                                )
                            }
                        }
                        OzOverlayActionRow(
                            icon = Icons.Rounded.Save,
                            label = "Save States",
                            subtitle = "Slot ${state.activeSlot} activo",
                            selected = state.activeTab == OzOverlayTab.SAVE_STATES,
                            onClick = { onSelectTab(OzOverlayTab.SAVE_STATES) },
                        )
                        OzOverlayActionRow(
                            icon = Icons.Rounded.DisplaySettings,
                            label = "Video y Shaders",
                            subtitle = "${state.videoSignalPreset.label} · ${state.shaderPreset.label}",
                            selected = state.activeTab == OzOverlayTab.VIDEO_DISPLAY,
                            onClick = { onSelectTab(OzOverlayTab.VIDEO_DISPLAY) },
                        )
                        OzOverlayActionRow(
                            icon = Icons.Rounded.Tune,
                            label = "Sesión y HUD",
                            subtitle = "Opacidad ${(scrimAlpha * 100).toInt()}% · Captura",
                            selected = state.activeTab == OzOverlayTab.SESSION_TUNING,
                            onClick = { onSelectTab(OzOverlayTab.SESSION_TUNING) },
                        )
                        OzOverlayActionRow(
                            icon = Icons.Rounded.SportsEsports,
                            label = "Controles y atajos",
                            subtitle = "Píldora OZ · D-Pad / B",
                            selected = state.activeTab == OzOverlayTab.CONTROLS,
                            onClick = { onSelectTab(OzOverlayTab.CONTROLS) },
                        )
                        OzOverlayActionRow(
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            label = "Salir a Oz",
                            subtitle = "Cerrar sesión actual",
                            selected = false,
                            accent = OzColors.Error,
                            onClick = onExitToOz,
                        )
                    }
                }

                // Right column: Visual Save States, Video/Shaders, Session Tuning, or Controls Reference
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OzColors.Bg.copy(alpha = 0.56f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!state.statusBanner.isNullOrBlank()) {
                        OzOverlayStatusToast(text = state.statusBanner)
                    }
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "oz-overlay-panel",
                        modifier = Modifier.weight(1f),
                    ) { tab ->
                        when (tab) {
                            OzOverlayTab.SAVE_STATES -> OzSaveStatesDeck(
                                slots = state.saveSlots,
                                activeSlot = state.activeSlot,
                                consoleAccent = consoleVisual.accent,
                                onSelectSlot = onSelectSlot,
                                onQuickSave = onQuickSave,
                                onQuickLoad = onQuickLoad,
                                compact = true,
                            )
                            OzOverlayTab.VIDEO_DISPLAY -> OzVideoShadersDeck(
                                state = state,
                                onSelectVideoSignal = onSelectVideoSignal,
                                onSelectShader = onSelectShader,
                                onSelectAspectRatio = onSelectAspectRatio,
                            )
                            OzOverlayTab.SESSION_TUNING -> OzSessionTuningDeck(
                                state = state,
                                onBackdropOpacityChange = onBackdropOpacityChange,
                                onToggleAutoPause = onToggleAutoPause,
                                onToggleFastForward = onToggleFastForward,
                                onToggleMute = onToggleMute,
                                onToggleTouchPill = onToggleTouchPill,
                                onScreenshot = onScreenshot,
                            )
                            OzOverlayTab.CONTROLS -> OzControlsReferenceDeck()
                        }
                    }
                }
            }
        } else {
            // Portrait Phone layout
            Column(
                modifier = deckModifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OzOverlayHeader(
                    gameTitle = state.gameTitle,
                    consoleLabel = consoleVisual.shortLabel,
                    consoleAccent = consoleVisual.accent,
                    coreName = state.coreName,
                    onClose = onResume,
                )

                if (!state.statusBanner.isNullOrBlank()) {
                    OzOverlayStatusToast(text = state.statusBanner)
                }

                OzHudButton(
                    text = "Reanudar juego",
                    leadingVector = Icons.Rounded.PlayArrow,
                    primary = true,
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OzOverlayQuickTile(
                        icon = Icons.Rounded.Save,
                        label = "States",
                        selected = state.activeTab == OzOverlayTab.SAVE_STATES,
                        onClick = { onSelectTab(OzOverlayTab.SAVE_STATES) },
                        modifier = Modifier.weight(1f),
                    )
                    OzOverlayQuickTile(
                        icon = Icons.Rounded.DisplaySettings,
                        label = "Video",
                        selected = state.activeTab == OzOverlayTab.VIDEO_DISPLAY,
                        onClick = { onSelectTab(OzOverlayTab.VIDEO_DISPLAY) },
                        modifier = Modifier.weight(1f),
                    )
                    OzOverlayQuickTile(
                        icon = Icons.Rounded.Tune,
                        label = "HUD",
                        selected = state.activeTab == OzOverlayTab.SESSION_TUNING,
                        onClick = { onSelectTab(OzOverlayTab.SESSION_TUNING) },
                        modifier = Modifier.weight(1f),
                    )
                    OzOverlayQuickTile(
                        icon = Icons.Rounded.SportsEsports,
                        label = "Mando",
                        selected = state.activeTab == OzOverlayTab.CONTROLS,
                        onClick = { onSelectTab(OzOverlayTab.CONTROLS) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OzColors.Bg.copy(alpha = 0.54f))
                        .padding(12.dp),
                ) {
                    when (state.activeTab) {
                        OzOverlayTab.SAVE_STATES -> OzSaveStatesDeck(
                            slots = state.saveSlots,
                            activeSlot = state.activeSlot,
                            consoleAccent = consoleVisual.accent,
                            onSelectSlot = onSelectSlot,
                            onQuickSave = onQuickSave,
                            onQuickLoad = onQuickLoad,
                            compact = false,
                        )
                        OzOverlayTab.VIDEO_DISPLAY -> OzVideoShadersDeck(
                            state = state,
                            onSelectVideoSignal = onSelectVideoSignal,
                            onSelectShader = onSelectShader,
                            onSelectAspectRatio = onSelectAspectRatio,
                        )
                        OzOverlayTab.SESSION_TUNING -> OzSessionTuningDeck(
                            state = state,
                            onBackdropOpacityChange = onBackdropOpacityChange,
                            onToggleAutoPause = onToggleAutoPause,
                            onToggleFastForward = onToggleFastForward,
                            onToggleMute = onToggleMute,
                            onToggleTouchPill = onToggleTouchPill,
                            onScreenshot = onScreenshot,
                        )
                        OzOverlayTab.CONTROLS -> OzControlsReferenceDeck()
                    }
                }

                OzOverlayActionRow(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    label = "Cerrar sesión y volver a Oz",
                    subtitle = "Guarda antes si deseas conservar progreso",
                    selected = false,
                    accent = OzColors.Error,
                    onClick = onExitToOz,
                )
            }
        }
    }
}

@Composable
private fun OzOverlayHeader(
    gameTitle: String,
    consoleLabel: String,
    consoleAccent: Color,
    coreName: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OzBrandEmblem(size = 36.dp, circular = true, glow = true)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OzHudTag(text = "OZ HUD", accent = OzColors.AccentPrimary)
                OzHudTag(text = consoleLabel, accent = consoleAccent)
            }
            Text(
                text = gameTitle.uppercase(),
                style = OzTypography.cardTitle.copy(fontSize = 13.5.sp),
                color = OzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Core: $coreName · D-Pad / B",
                style = OzTypography.meta.copy(fontSize = 10.sp),
                color = OzColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(OzColors.SurfaceElevated)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar menú",
                tint = OzColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun OzOverlayStatusToast(text: String) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OzColors.AccentPrimary.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = OzTypography.meta.copy(fontSize = 11.sp),
            color = OzColors.AccentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OzOverlayActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = OzColors.AccentPrimary,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "oz-overlay-row-scale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> accent.copy(alpha = 0.18f)
            focused -> OzColors.SurfaceElevated
            else -> OzColors.SurfaceElevated.copy(alpha = 0.55f)
        },
        label = "oz-overlay-row-bg",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (active) Modifier.ozNeonGlow(accent, radius = 8.dp, alpha = 0.22f) else Modifier)
            .clip(shape)
            .background(bgColor)
            .then(if (active) Modifier.border(1.2.dp, accent.copy(alpha = 0.85f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active || accent == OzColors.Error) accent else OzColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = OzTypography.cardTitle.copy(fontSize = 12.sp),
                color = if (accent == OzColors.Error) OzColors.Error else OzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = OzTypography.body.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                color = OzColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OzOverlayQuickTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) OzColors.AccentPrimary.copy(alpha = 0.20f) else OzColors.SurfaceElevated.copy(alpha = 0.65f))
            .then(if (selected) Modifier.border(1.2.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OzColors.AccentPrimary else OzColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label.uppercase(),
            style = OzTypography.meta.copy(fontSize = 9.5.sp),
            color = if (selected) OzColors.TextPrimary else OzColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OzSaveStatesDeck(
    slots: List<OzSaveSlotUi>,
    activeSlot: Int,
    consoleAccent: Color,
    onSelectSlot: (Int) -> Unit,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    compact: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SAVE STATES VISUALES",
                style = OzTypography.section.copy(fontSize = 12.sp),
                color = OzColors.TextPrimary,
            )
            OzHudTag(text = "SLOT $activeSlot", accent = OzColors.AccentPrimary)
        }

        // 2x2 slot grid
        val rows = slots.chunked(2)
        rows.forEach { rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowSlots.forEach { slot ->
                    val isSelected = slot.slot == activeSlot
                    val slotShape = remember { RoundedCornerShape(10.dp) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(slotShape)
                            .background(
                                if (isSelected) OzColors.SurfaceElevated else OzColors.Surface.copy(alpha = 0.85f),
                            )
                            .then(
                                if (isSelected) Modifier.border(1.4.dp, ozHudBorderBrush(0.95f), slotShape) else Modifier,
                            )
                            .clickable { onSelectSlot(slot.slot) }
                            .padding(if (compact) 6.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (compact) Modifier.height(54.dp) else Modifier.aspectRatio(1.65f))
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            if (slot.occupied) consoleAccent.copy(alpha = 0.30f) else OzColors.Bg.copy(alpha = 0.6f),
                                            OzColors.Bg.copy(alpha = 0.90f),
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (slot.occupied) "STATE ${slot.slot}" else "VACÍO",
                                style = OzTypography.meta.copy(fontSize = 10.sp),
                                color = if (slot.occupied) OzColors.TextPrimary else OzColors.TextSecondary.copy(alpha = 0.65f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = slot.label.uppercase(),
                                style = OzTypography.meta.copy(fontSize = 9.5.sp),
                                color = if (isSelected) OzColors.AccentPrimary else OzColors.TextPrimary,
                            )
                            Text(
                                text = slot.timestampLabel,
                                style = OzTypography.body.copy(fontSize = 9.5.sp),
                                color = OzColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OzHudButton(
                text = "Guardar Slot $activeSlot",
                leadingVector = Icons.Rounded.Save,
                primary = true,
                compact = true,
                onClick = { onQuickSave(activeSlot) },
                modifier = Modifier.weight(1f),
            )
            OzHudButton(
                text = "Cargar",
                leadingVector = Icons.Rounded.Restore,
                primary = false,
                compact = true,
                onClick = { onQuickLoad(activeSlot) },
                modifier = Modifier.weight(0.75f),
            )
        }
    }
}

@Composable
private fun OzVideoShadersDeck(
    state: OzInGameOverlayState,
    onSelectVideoSignal: (OzVideoSignalPreset) -> Unit,
    onSelectShader: (OzShaderPreset) -> Unit,
    onSelectAspectRatio: (OzAspectRatioPreset) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "VIDEO, SEÑAL Y SHADERS CRT",
            style = OzTypography.section.copy(fontSize = 11.5.sp),
            color = OzColors.TextPrimary,
        )

        // 1. Señal de video (RF, Compuesto, S-Video, RGB)
        Text(
            text = "SEÑAL DE VIDEO",
            style = OzTypography.hudTag.copy(fontSize = 9.sp),
            color = OzColors.TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzVideoSignalPreset.entries.forEach { signal ->
                OzHudChip(
                    label = signal.label,
                    selected = state.videoSignalPreset == signal,
                    compact = true,
                    accent = Color(0xFF22D3EE),
                    onClick = { onSelectVideoSignal(signal) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. Shader CRT (Zfast-CRT, CRT-Easymode, CRT-Geom, CRT-Royale, CRT-HyLLian, Sin Shader)
        Text(
            text = "SHADER CRT",
            style = OzTypography.hudTag.copy(fontSize = 9.sp),
            color = OzColors.TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzShaderPreset.entries.take(3).forEach { preset ->
                OzHudChip(
                    label = preset.label,
                    selected = state.shaderPreset == preset,
                    compact = true,
                    accent = Color(0xFF22D3EE),
                    onClick = { onSelectShader(preset) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzShaderPreset.entries.drop(3).forEach { preset ->
                OzHudChip(
                    label = preset.label,
                    selected = state.shaderPreset == preset,
                    compact = true,
                    accent = Color(0xFF22D3EE),
                    onClick = { onSelectShader(preset) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3. Aspecto / Tamaño de pantalla (Original, 4:3, Entero (Pixel), Pantalla completa)
        Text(
            text = "ASPECTO Y TAMAÑO DE PANTALLA",
            style = OzTypography.hudTag.copy(fontSize = 9.sp),
            color = OzColors.TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzAspectRatioPreset.entries.take(2).forEach { ratio ->
                OzHudChip(
                    label = ratio.label,
                    selected = state.aspectRatioPreset == ratio,
                    compact = true,
                    accent = Color(0xFF22D3EE),
                    onClick = { onSelectAspectRatio(ratio) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OzAspectRatioPreset.entries.drop(2).forEach { ratio ->
                OzHudChip(
                    label = ratio.label,
                    selected = state.aspectRatioPreset == ratio,
                    compact = true,
                    accent = Color(0xFF22D3EE),
                    onClick = { onSelectAspectRatio(ratio) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OzSessionTuningDeck(
    state: OzInGameOverlayState,
    onBackdropOpacityChange: (Float) -> Unit,
    onToggleAutoPause: (Boolean) -> Unit,
    onToggleFastForward: (Boolean) -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onToggleTouchPill: (Boolean) -> Unit,
    onScreenshot: () -> Unit,
) {
    val opacityPresets = remember {
        listOf(
            0.65f to "Sutil 65%",
            0.80f to "Equilibrado 80%",
            0.92f to "Sólido 92%",
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SESIÓN Y HUD",
                style = OzTypography.section.copy(fontSize = 12.sp),
                color = OzColors.TextPrimary,
            )
            OzHudButton(
                text = "Capturar",
                leadingVector = Icons.Rounded.CameraAlt,
                primary = false,
                compact = true,
                onClick = onScreenshot,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            opacityPresets.forEach { (alphaVal, label) ->
                OzHudChip(
                    label = label,
                    selected = kotlin.math.abs(state.backdropOpacity - alphaVal) < 0.04f,
                    compact = true,
                    onClick = { onBackdropOpacityChange(alphaVal) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        OzOverlayToggleLine("Pausa automática al abrir menú", state.autoPauseOnMenu, onToggleAutoPause)
        OzOverlayToggleLine("Avance rápido (Fast-Forward)", state.fastForwardEnabled, onToggleFastForward)
        OzOverlayToggleLine("Silenciar audio del emulador", state.audioMuted, onToggleMute)
        OzOverlayToggleLine("Mostrar píldora táctil en pantalla", state.touchPillVisible, onToggleTouchPill)
    }
}

@Composable
private fun OzOverlayToggleLine(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(OzColors.Surface.copy(alpha = 0.82f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = OzTypography.body.copy(fontSize = 11.5.sp),
            color = OzColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        OzHudToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OzControlsReferenceDeck() {
    val shortcuts = remember {
        listOf(
            "PÍLDORA OZ / NOTIF." to "Abrir Oz HUD (sin chocar con RetroArch)",
            "D-PAD + A (MANDO)" to "Navegar y confirmar dentro del HUD",
            "B / BACK / ESC" to "Reanudar juego y devolver foco al mando",
            "SELECT + R1 / L1" to "Guardado / carga rápida (Quick State)",
            "L3 + R3 (NATIVO)" to "Menú avanzado propio de RetroArch",
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "ATAJOS DE MANDO",
            style = OzTypography.section.copy(fontSize = 12.5.sp),
            color = OzColors.TextPrimary,
        )
        shortcuts.forEach { (combo, action) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(OzColors.Surface.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OzHudTag(text = combo, accent = OzColors.AccentPrimary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = action,
                    style = OzTypography.body.copy(fontSize = 11.5.sp),
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Console-style floating RetroAchievements Trophy Toast displayed over gameplay when an achievement unlocks:
 * - Left: Glowing Trophy emblem
 * - Center: "LOGRO DESBLOQUEADO", title, and points
 * - Right: Real achievement badge artwork thumbnail
 */
@Composable
fun OzAchievementToast(
    title: String,
    points: Int,
    gameTitle: String,
    badgeUrl: String? = null,
    hardcore: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val toastShape = remember { RoundedCornerShape(16.dp) }
    val goldAccent = Color(0xFFF5B700)
    val iceCyan = Color(0xFF22D3EE)

    Row(
        modifier = modifier
            .clip(toastShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFF161D29).copy(alpha = 0.96f),
                        Color(0xFF0E131D).copy(alpha = 0.98f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        goldAccent.copy(alpha = 0.85f),
                        iceCyan.copy(alpha = 0.55f),
                    ),
                ),
                shape = toastShape,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Trophy icon on the left
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(goldAccent, Color(0xFFD97706)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Trofeo desbloqueado",
                tint = Color(0xFF0B101B),
                modifier = Modifier.size(24.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "LOGRO DESBLOQUEADO",
                    style = OzTypography.hudTag.copy(fontSize = 9.5.sp, letterSpacing = 1.1.sp),
                    color = goldAccent,
                )
                if (hardcore) {
                    OzHudTag(text = "+$points PTS", accent = iceCyan)
                }
            }
            Text(
                text = title,
                style = OzTypography.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFFF8FAFC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = gameTitle,
                style = OzTypography.meta.copy(fontSize = 10.5.sp),
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Achievement photo/badge on the right
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, iceCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!badgeUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(badgeUrl).crossfade(120).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = goldAccent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
