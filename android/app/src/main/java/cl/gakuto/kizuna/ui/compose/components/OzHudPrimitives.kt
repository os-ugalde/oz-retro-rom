package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.R
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlin.math.max

/** Standard HUD heights (Spec §1.3, adjusted by product decision for Fase 1). */
val OZ_HUD_CHIP_HEIGHT: Dp = 30.dp
val OZ_HUD_SEGMENTED_HEIGHT: Dp = 34.dp
val OZ_HUD_SEARCH_HEIGHT: Dp = 38.dp
val OZ_HUD_BUTTON_HEIGHT: Dp = 44.dp
val OZ_HUD_BUTTON_COMPACT_HEIGHT: Dp = 34.dp
val OZ_HUD_TOGGLE_WIDTH: Dp = 44.dp
val OZ_HUD_TOGGLE_HEIGHT: Dp = 24.dp

private const val BORDER_ALPHA_IDLE = 0.32f
private const val BORDER_ALPHA_ACTIVE = 0.95f

/**
 * 45° Chamfered HUD geometry per docs/mockups/.
 */
fun OzChamferShape(cut: Dp = 10.dp): CutCornerShape = CutCornerShape(cut)

/**
 * Centered ambient radial neon glow rendered behind a component without clipping.
 */
fun Modifier.ozNeonGlow(
    color: Color,
    radius: Dp = 14.dp,
    alpha: Float = 0.42f,
): Modifier = drawBehind {
    // Cap radius safely so wide buttons never draw giant hardware-rendered circles when IME resizes
    val maxSafeRadius = (size.minDimension * 0.78f + radius.toPx()).coerceIn(1f, 52.dp.toPx())
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.28f),
                color.copy(alpha = 0f),
            ),
            center = center,
            radius = maxSafeRadius,
        ),
        radius = maxSafeRadius,
        center = center,
    )
}

/** Real cyan→violet (or emerald→gold in Hylian) gradient border brush. */
fun ozHudBorderBrush(alpha: Float = 0.4f): Brush = Brush.linearGradient(
    listOf(
        OzColors.AccentPrimary.copy(alpha = alpha),
        OzColors.AccentSecondary.copy(alpha = alpha),
    ),
)

/**
 * Single official brand emblem (replaces the legacy chest logo and text-only avatar circles).
 * Uses the raster `ic_launcher_foreground` PNG (never the adaptive XML round icon).
 */
@Composable
fun OzBrandEmblem(
    size: Dp,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = "Oz RetroRom",
) {
    val shape: Shape = if (circular) CircleShape else OzChamferShape(if (size >= 40.dp) 8.dp else 6.dp)
    val doubleRing = circular && glow
    val outerRing = Brush.linearGradient(listOf(OzColors.AccentPrimary, OzColors.AccentSecondary))
    val innerRing = Brush.linearGradient(
        listOf(OzColors.AccentSecondary.copy(alpha = 0.85f), OzColors.AccentPrimary.copy(alpha = 0.85f)),
    )
    Box(
        modifier = modifier
            .size(size)
            .then(if (glow) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = size * 0.32f, alpha = 0.5f) else Modifier)
            .border(if (doubleRing) 2.dp else 1.dp, outerRing, shape)
            .padding(if (doubleRing) 3.dp else 1.5.dp)
            .clip(shape)
            .background(OzColors.Bg)
            .then(if (doubleRing) Modifier.border(1.dp, innerRing, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.oz_brand_mascot),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun OzHudCard(
    modifier: Modifier = Modifier,
    cut: Dp = 10.dp,
    elevated: Boolean = false,
    focused: Boolean = false,
    accentColor: Color = OzColors.AccentPrimary,
    containerColor: Color = if (elevated) OzColors.SurfaceElevated else OzColors.Surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember(cut) { RoundedCornerShape(cut) }
    val bgBrush = Brush.verticalGradient(
        listOf(
            if (elevated) OzColors.SurfaceElevated else OzColors.SurfaceElevated.copy(alpha = 0.65f),
            containerColor,
        ),
    )
    Surface(
        modifier = modifier
            .then(if (focused) Modifier.ozNeonGlow(accentColor, radius = 12.dp, alpha = 0.24f) else Modifier),
        shape = shape,
        color = Color.Transparent,
        border = if (focused) BorderStroke(1.5.dp, ozHudBorderBrush(BORDER_ALPHA_ACTIVE)) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush),
            content = content,
        )
    }
}

@Composable
fun OzHudSurfaceBox(
    modifier: Modifier = Modifier,
    cut: Dp = 10.dp,
    focused: Boolean = false,
    accentColor: Color = OzColors.AccentPrimary,
    containerColor: Color = OzColors.Surface,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = remember(cut) { RoundedCornerShape(cut) }
    Box(
        modifier = modifier
            .then(if (focused) Modifier.ozNeonGlow(accentColor, radius = 10.dp, alpha = 0.24f) else Modifier)
            .clip(shape)
            .background(containerColor)
            .then(
                if (focused) Modifier.border(1.5.dp, ozHudBorderBrush(BORDER_ALPHA_ACTIVE), shape) else Modifier,
            ),
        content = content,
    )
}

/** Button semantic tones for unified console-grade actions across the app. */
enum class OzButtonTone {
    PRIMARY,
    SECONDARY,
    TONAL,
    DANGER,
    GHOST,
}

/**
 * Console-grade HUD button: 44dp (34dp compact), zenithal top-lit fill when primary,
 * clean tonal surface with zero idle border across both Dark and Light themes,
 * tactile press compression (0.96f) and soft haptic feedback.
 */
@Composable
fun OzHudButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: String? = null,
    cut: Dp = 10.dp,
    leadingVector: ImageVector? = null,
    compact: Boolean = false,
    tone: OzButtonTone? = null,
) {
    val resolvedTone = tone ?: if (primary) OzButtonTone.PRIMARY else OzButtonTone.SECONDARY
    val isPrimary = resolvedTone == OzButtonTone.PRIMARY
    val isDanger = resolvedTone == OzButtonTone.DANGER
    val shape = remember(cut) { RoundedCornerShape(cut) }
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> 0.96f
            focused && enabled -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "oz-btn-scale",
    )
    val bgBrush = when (resolvedTone) {
        OzButtonTone.PRIMARY -> {
            val topTone = Color(
                androidx.core.graphics.ColorUtils.blendARGB(
                    OzColors.AccentPrimary.toArgb(),
                    Color.White.toArgb(),
                    if (OzColors.isLightTheme) 0.08f else 0.16f,
                ),
            )
            val bottomTone = Color(
                androidx.core.graphics.ColorUtils.blendARGB(
                    OzColors.AccentPrimary.toArgb(),
                    OzColors.AccentSecondary.toArgb(),
                    0.28f,
                ),
            )
            Brush.verticalGradient(
                listOf(
                    topTone.copy(alpha = if (enabled) 1f else 0.45f),
                    bottomTone.copy(alpha = if (enabled) 0.96f else 0.42f),
                ),
            )
        }
        OzButtonTone.DANGER -> {
            SolidColor(OzColors.Error.copy(alpha = if (enabled) (if (OzColors.isLightTheme) 0.14f else 0.22f) else 0.08f))
        }
        OzButtonTone.GHOST -> {
            SolidColor(if (focused && enabled) OzColors.SurfaceElevated.copy(alpha = 0.72f) else Color.Transparent)
        }
        OzButtonTone.TONAL -> {
            SolidColor(OzColors.AccentPrimary.copy(alpha = if (enabled) (if (OzColors.isLightTheme) 0.12f else 0.18f) else 0.06f))
        }
        OzButtonTone.SECONDARY -> {
            if (OzColors.isLightTheme) {
                SolidColor(OzColors.SurfaceTonal.copy(alpha = if (enabled) 0.85f else 0.42f))
            } else {
                Brush.verticalGradient(
                    listOf(
                        OzColors.PanelRaised.copy(alpha = if (enabled) 0.95f else 0.50f),
                        OzColors.SurfaceElevated.copy(alpha = if (enabled) 0.90f else 0.45f),
                    ),
                )
            }
        }
    }
    val textColor = when {
        !enabled -> OzColors.TextSecondary
        isPrimary && !OzColors.isLightTheme -> Color(0xFF040812)
        isPrimary && OzColors.isLightTheme -> Color.White
        isDanger -> OzColors.Error
        resolvedTone == OzButtonTone.TONAL -> OzColors.AccentPrimary
        else -> OzColors.TextPrimary
    }
    val height = if (compact) OZ_HUD_BUTTON_COMPACT_HEIGHT else OZ_HUD_BUTTON_HEIGHT
    val hPad = if (compact) 12.dp else 16.dp
    val textStyle = if (compact) OzTypography.hudButton.copy(fontSize = 11.5.sp, letterSpacing = 0.3.sp) else OzTypography.hudButton

    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                when {
                    isPrimary && enabled -> Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 10.dp, alpha = if (focused) 0.44f else 0.28f)
                    focused && enabled -> Modifier.ozNeonGlow(if (isDanger) OzColors.Error else OzColors.AccentPrimary, radius = 10.dp, alpha = 0.28f)
                    else -> Modifier
                },
            )
            .clip(shape)
            .background(bgBrush, shape)
            .then(
                if (focused && enabled) {
                    Modifier.border(
                        1.6.dp,
                        if (isDanger) SolidColor(OzColors.Error) else ozHudBorderBrush(BORDER_ALPHA_ACTIVE),
                        shape,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = hPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        when {
            leadingVector != null -> {
                Icon(
                    imageVector = leadingVector,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                )
                if (text.isNotBlank()) Spacer(Modifier.width(8.dp))
            }
            !leadingIcon.isNullOrBlank() -> {
                Text(
                    text = leadingIcon,
                    style = textStyle,
                    color = textColor,
                )
                if (text.isNotBlank()) Spacer(Modifier.width(8.dp))
            }
        }
        if (text.isNotBlank()) {
            Text(
                text = text,
                style = textStyle,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun OzHudTag(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = OzColors.AccentPrimary,
    cut: Dp = 5.dp,
    compact: Boolean = false,
) {
    val shape = remember(cut) { RoundedCornerShape(cut) }
    val isLight = OzColors.isLightTheme
    val bgColor = if (isLight) {
        cl.gakuto.kizuna.ui.compose.theme.ConsolePalette.lightTintForAccent(accent)
    } else {
        accent.copy(alpha = 0.16f)
    }
    val labelColor = if (isLight) {
        when (accent) {
            OzColors.Positive, OzColors.Error, OzColors.Warning -> accent
            else -> cl.gakuto.kizuna.ui.compose.theme.ConsolePalette.lightInkForAccent(accent)
        }
    } else {
        accent
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .padding(
                horizontal = if (compact) 4.dp else 7.dp,
                vertical = if (compact) 1.5.dp else 2.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = OzTypography.hudTag.copy(
                fontSize = if (compact) 8.5.sp else 9.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Compact console chip: fixed 30dp by default, zero idle border, neon border/glow only when selected or focused. */
@Composable
fun OzHudChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    leadingGlyph: String? = null,
    accent: Color = OzColors.AccentPrimary,
    cut: Dp = 8.dp,
) {
    val shape = remember(cut) { RoundedCornerShape(cut) }
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused
    val isLight = OzColors.isLightTheme
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "oz-chip-scale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) OzColors.TextPrimary else OzColors.TextSecondary,
        label = "oz-chip-text",
    )
    val bg = if (selected) {
        if (isLight) {
            SolidColor(OzColors.SurfaceTonal)
        } else {
            SolidColor(OzColors.AccentPrimary.copy(alpha = 0.22f))
        }
    } else {
        SolidColor(OzColors.SurfaceElevated.copy(alpha = if (isLight) 0.95f else 0.78f))
    }
    val chipHeight = if (compact) OZ_HUD_CHIP_HEIGHT else 36.dp
    val hPad = if (compact) 11.dp else 13.dp
    val textSize = 11.sp

    Row(
        modifier = modifier
            .height(chipHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (focused) Modifier.ozNeonGlow(accent, radius = 9.dp, alpha = 0.28f) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .then(
                if (focused) Modifier.border(1.4.dp, ozHudBorderBrush(BORDER_ALPHA_ACTIVE), shape) else Modifier,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = hPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (!leadingGlyph.isNullOrBlank()) {
            Text(
                text = leadingGlyph,
                style = OzTypography.meta.copy(fontSize = textSize),
                color = if (active) accent else OzColors.TextSecondary,
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = OzTypography.meta.copy(
                fontSize = textSize,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Borderless tonal segmented bar (34dp, 3dp inner padding). The active option gets a
 * soft gradient wash + 2dp luminous bottom bar + subtle glow.
 */
@Composable
fun OzHudSegmentedBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    compact: Boolean = false,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    val segmentShape = remember { RoundedCornerShape(7.dp) }
    val rowModifier = if (scrollable) {
        Modifier.horizontalScroll(rememberScrollState())
    } else {
        Modifier.fillMaxWidth()
    }
    val itemHPad = if (compact) 8.dp else 10.dp
    val itemFontSize = if (compact) 10.5.sp else 11.sp
    Box(
        modifier = modifier
            .height(OZ_HUD_SEGMENTED_HEIGHT)
            .clip(shape)
            .background(OzColors.Surface)
            .padding(3.dp),
    ) {
        Row(
            modifier = rowModifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, label ->
                val active = index == selectedIndex
                var focused by remember { mutableStateOf(false) }
                val barBrush = Brush.horizontalGradient(listOf(OzColors.AccentPrimary, OzColors.AccentSecondary))
                Box(
                    modifier = (if (scrollable) Modifier else Modifier.weight(1f))
                        .fillMaxHeight()
                        .then(if (active) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 6.dp, alpha = 0.22f) else Modifier)
                        .clip(segmentShape)
                        .background(
                            when {
                                active -> Brush.verticalGradient(
                                    listOf(
                                        OzColors.SurfaceElevated,
                                        OzColors.AccentSecondary.copy(alpha = 0.22f),
                                    ),
                                )
                                focused -> SolidColor(OzColors.SurfaceElevated)
                                else -> SolidColor(Color.Transparent)
                            },
                        )
                        .drawBehind {
                            if (active) {
                                val barHeight = 2.dp.toPx()
                                drawRect(
                                    brush = barBrush,
                                    topLeft = Offset(0f, size.height - barHeight),
                                    size = Size(size.width, barHeight),
                                )
                            }
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onSelect(index) }
                        .padding(horizontal = itemHPad),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = OzTypography.meta.copy(
                            fontSize = itemFontSize,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = when {
                            active -> OzColors.TextPrimary
                            focused -> OzColors.AccentPrimary
                            else -> OzColors.TextSecondary
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/**
 * Sleek pill-shaped modern console toggle switch (46x26dp):
 * Smooth sliding circular thumb inside a borderless tonal pill track.
 */
@Composable
fun OzHudToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusable: Boolean = true,
) {
    val trackShape = remember { RoundedCornerShape(999.dp) }
    val knobSize = 20.dp
    val trackPadding = 3.dp
    val toggleWidth = 46.dp
    val toggleHeight = 26.dp
    val knobOffset by animateDpAsState(
        targetValue = if (checked) toggleWidth - knobSize - trackPadding * 2 else 0.dp,
        label = "oz-hud-toggle-knob",
    )
    val trackColor = when {
        checked -> OzColors.AccentPrimary
        OzColors.isLightTheme -> Color(0xFFDCD5EB)
        else -> OzColors.SurfaceElevated
    }
    Box(
        modifier = modifier
            .size(toggleWidth, toggleHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(trackShape)
            .background(trackColor)
            .focusProperties { canFocus = focusable && enabled }
            .then(if (focusable) Modifier.focusable(enabled = enabled) else Modifier)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(trackPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(knobSize)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun OzHudSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionFocusable: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(15.dp)
                    .background(OzColors.AccentPrimary),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = title.uppercase(),
                style = OzTypography.section,
                color = OzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            val pillShape = remember { RoundedCornerShape(7.dp) }
            Text(
                text = "$actionLabel ›",
                style = OzTypography.meta.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                color = OzColors.AccentPrimary,
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.65f)
                        else OzColors.SurfaceElevated.copy(alpha = 0.65f),
                    )
                    .then(if (!actionFocusable) Modifier.focusProperties { canFocus = false } else Modifier)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
    }
}

enum class BackNavigationAction {
    DISMISS_IME_AND_CLEAR_FOCUS,
    NAVIGATE_BACK,
}

/**
 * Pure-Kotlin policy for Search / Library `B` / `Back` handling:
 * first `B` dismisses the keyboard and clears search focus (staying on the screen);
 * second `B` navigates back.
 */
object SearchInputBackPolicy {
    fun decide(isFieldFocused: Boolean, isImeVisible: Boolean): BackNavigationAction =
        if (isFieldFocused || isImeVisible) {
            BackNavigationAction.DISMISS_IME_AND_CLEAR_FOCUS
        } else {
            BackNavigationAction.NAVIGATE_BACK
        }
}

object GamepadImeGuard {
    @Volatile var searchFieldFocused: Boolean = false
    @Volatile var onDismissSearchInput: (() -> Unit)? = null
}

/**
 * Tonal search field: never auto-opens the soft keyboard on gamepad focus pass-through;
 * opens IME only on tap or `A`/`Enter`, and first `B`/`Back` hides IME & clears focus.
 */
@Composable
fun OzHudSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    height: Dp = OZ_HUD_SEARCH_HEIGHT,
    focusRequester: FocusRequester? = null,
    onClear: (() -> Unit)? = null,
    leadingIcon: ImageVector? = Icons.Rounded.Search,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    var focused by remember { mutableStateOf(false) }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val internalFocusRequester = remember { FocusRequester() }
    val activeFocusRequester = focusRequester ?: internalFocusRequester

    val dismissEditing: () -> Unit = {
        GamepadImeGuard.searchFieldFocused = false
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }

    androidx.compose.runtime.DisposableEffect(focused) {
        if (focused) {
            GamepadImeGuard.searchFieldFocused = true
            GamepadImeGuard.onDismissSearchInput = dismissEditing
        }
        onDispose {
            if (GamepadImeGuard.onDismissSearchInput === dismissEditing) {
                GamepadImeGuard.searchFieldFocused = false
                GamepadImeGuard.onDismissSearchInput = null
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .background(if (focused) OzColors.SurfaceElevated else OzColors.Surface, shape)
            .then(
                if (focused) Modifier.border(1.5.dp, ozHudBorderBrush(BORDER_ALPHA_ACTIVE), shape) else Modifier,
            )
            .onFocusChanged { state ->
                focused = state.isFocused || state.hasFocus
                if (!focused) {
                    keyboardController?.hide()
                }
            }
            .clickable {
                runCatching { activeFocusRequester.requestFocus() }
                keyboardController?.show()
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.key) {
                        Key.ButtonA,
                        Key.Enter,
                        Key.DirectionCenter -> {
                            runCatching { activeFocusRequester.requestFocus() }
                            keyboardController?.show()
                            false
                        }
                        Key.ButtonB,
                        Key.Back,
                        Key.Escape -> {
                            if (focused) {
                                dismissEditing()
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = OzColors.AccentPrimary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = OzTypography.body.copy(fontSize = 13.sp),
                    color = OzColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = false,
                singleLine = true,
                textStyle = OzTypography.body.copy(fontSize = 13.sp, color = OzColors.TextPrimary),
                cursorBrush = SolidColor(OzColors.AccentPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(activeFocusRequester),
            )
        }
        if (value.isNotEmpty() && onClear != null) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(OzChamferShape(4.dp))
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Limpiar búsqueda",
                    tint = OzColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (trailingAction != null) {
            Spacer(Modifier.width(6.dp))
            trailingAction()
        }
        Spacer(Modifier.width(6.dp))
    }
}
