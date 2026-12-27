package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

@Immutable
data class OzNavItem(val key: String, val label: String, val icon: ImageVector)

private data class SlotBounds(val x: Dp, val width: Dp)

/**
 * OZ's section switcher, shared by the landscape top bar and the portrait dock. A selection
 * pill slides between tabs (spring), the newly selected icon bounces, and small L1 / R1 hints
 * at the ends light up when the shoulder buttons move the selection.
 *
 * [labelsBelow] = portrait dock: every tab shows icon + label stacked, tabs share the width.
 * Otherwise (landscape bar) tabs are compact and only the selected one shows its label.
 * [selectedIndex] may be -1 when the current screen isn't one of [items].
 */
@Composable
fun OzNavStrip(
    items: List<OzNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelsBelow: Boolean = false,
    leftShoulderTick: Int = 0,
    rightShoulderTick: Int = 0,
    focusable: Boolean = true,
    activeTabFocusRequester: FocusRequester? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (labelsBelow) 2.dp else 6.dp),
    ) {
        OzShoulderHint("L1", leftShoulderTick)
        Box(
            modifier = if (labelsBelow) Modifier.weight(1f).fillMaxHeight() else Modifier,
            contentAlignment = Alignment.CenterStart,
        ) {
            val bounds = remember { mutableStateMapOf<Int, SlotBounds>() }
            val target = bounds[selectedIndex]
            val pillX by animateDpAsState(
                target?.x ?: 0.dp,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "oz-nav-pill-x",
            )
            val pillW by animateDpAsState(
                target?.width ?: 0.dp,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "oz-nav-pill-w",
            )
            val pillAlpha by animateFloatAsState(if (target != null) 1f else 0f, tween(160), label = "oz-nav-pill-alpha")
            // Sliding selection pill, drawn behind the tabs.
            Box(
                modifier = Modifier
                    .offset(x = pillX)
                    .width(pillW)
                    .then(if (labelsBelow) Modifier.fillMaxHeight().padding(vertical = 4.dp) else Modifier.height(40.dp))
                    .graphicsLayer { alpha = pillAlpha }
                    .clip(RoundedCornerShape(if (labelsBelow) 16.dp else 999.dp))
                    .background(OzColors.AccentPrimary.copy(alpha = if (OzColors.isLightTheme) 0.16f else 0.22f))
                    .border(1.dp, OzColors.AccentPrimary.copy(alpha = 0.55f), RoundedCornerShape(if (labelsBelow) 16.dp else 999.dp)),
            )
            val density = LocalDensity.current
            Row(
                modifier = if (labelsBelow) Modifier.fillMaxWidth().fillMaxHeight() else Modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (labelsBelow) 0.dp else 2.dp),
            ) {
                items.forEachIndexed { index, item ->
                    val isFocusTarget = activeTabFocusRequester != null &&
                        (index == selectedIndex || (selectedIndex < 0 && index == 0))
                    OzNavTab(
                        item = item,
                        selected = index == selectedIndex,
                        labelsBelow = labelsBelow,
                        focusable = focusable,
                        onClick = { onSelect(index) },
                        modifier = Modifier
                            .then(if (labelsBelow) Modifier.weight(1f).fillMaxHeight() else Modifier)
                            .then(if (isFocusTarget) Modifier.focusRequester(activeTabFocusRequester!!) else Modifier)
                            .onGloballyPositioned { coords ->
                                with(density) {
                                    bounds[index] = SlotBounds(
                                        x = coords.positionInParent().x.toDp(),
                                        width = coords.size.width.toDp(),
                                    )
                                }
                            },
                    )
                }
            }
        }
        trailing?.invoke()
        OzShoulderHint("R1", rightShoulderTick)
    }
}

@Composable
private fun OzNavTab(
    item: OzNavItem,
    selected: Boolean,
    labelsBelow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusable: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val pressScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.90f
            focused -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "oz-nav-tab-scale",
    )
    // Bounce the icon each time this tab becomes the selected one.
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) {
            bounce.snapTo(0.75f)
            bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }
    val tint by animateColorAsState(
        if (selected || focused) OzColors.AccentPrimary else OzColors.TextSecondary,
        label = "oz-nav-tab-tint",
    )
    val shape = RoundedCornerShape(if (labelsBelow) 16.dp else 999.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .then(if (focused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), shape) else Modifier)
            .focusProperties { canFocus = focusable }
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                contentDescription = item.label
                this.selected = selected
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab) {
                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (labelsBelow) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp).graphicsLayer {
                        scaleX = bounce.value
                        scaleY = bounce.value
                    },
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.label,
                    style = OzTypography.hudTag.copy(fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                    color = tint,
                    maxLines = 1,
                )
            }
        } else {
            // Stable widths in landscape top bar: keep short labels always visible so
            // moving D-pad focus never shifts adjacent pills or recalculates bounds.
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp).graphicsLayer {
                        scaleX = bounce.value
                        scaleY = bounce.value
                    },
                )
                Text(
                    text = item.label,
                    style = OzTypography.meta.copy(
                        fontSize = 12.sp,
                        fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Small "L1" / "R1" keycap that flashes when [tick] changes (the shoulder was pressed). */
@Composable
private fun OzShoulderHint(label: String, tick: Int) {
    val flash = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick != 0) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(450))
        }
    }
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = label,
        style = OzTypography.hudTag.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
        color = OzColors.TextSecondary.copy(alpha = 0.75f + 0.25f * flash.value),
        modifier = Modifier
            .graphicsLayer {
                val s = 1f + 0.18f * flash.value
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(OzColors.AccentPrimary.copy(alpha = 0.10f + 0.45f * flash.value))
            .border(1.dp, OzColors.TextSecondary.copy(alpha = 0.35f), shape)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}
