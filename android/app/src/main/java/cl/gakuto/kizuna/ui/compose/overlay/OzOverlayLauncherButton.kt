package cl.gakuto.kizuna.ui.compose.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.gakuto.kizuna.ui.compose.components.OzBrandEmblem
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import kotlinx.coroutines.delay

/** Size of the floating OZ button; the service uses the same value to place the window. */
val OZ_OVERLAY_BUTTON_SIZE: Dp = 52.dp

/** Padding around the button inside its window, so the glow isn't clipped. */
val OZ_OVERLAY_BUTTON_WINDOW_PADDING: Dp = 4.dp

/**
 * Round OZ button floating over RetroArch while the menu is closed. It pops in, fades to
 * [idleAlpha] after a few seconds untouched, and wakes up fully on any touch ([touchTick]
 * changes on every finger down, including drags). Tap opens the menu; dragging is handled by
 * the window's [OverlayDragFrame].
 */
@Composable
fun OzOverlayLauncherButton(
    onOpen: () -> Unit,
    idleAlpha: Float,
    touchTick: Long,
    dragging: Boolean,
    modifier: Modifier = Modifier,
) {
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(touchTick, dragging) {
        idle = false
        if (!dragging) {
            delay(3_000L)
            idle = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (idle) idleAlpha else 1f,
        animationSpec = tween(if (idle) 600 else 120),
        label = "oz-button-alpha",
    )
    val entry = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        entry.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = when {
            dragging -> 1.12f
            pressed -> 0.90f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "oz-button-press",
    )

    Box(
        modifier = modifier
            .padding(OZ_OVERLAY_BUTTON_WINDOW_PADDING)
            .size(OZ_OVERLAY_BUTTON_SIZE)
            .graphicsLayer {
                val s = entry.value * pressScale
                scaleX = s
                scaleY = s
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        OzColors.SurfaceElevated.copy(alpha = 0.96f),
                        OzColors.Bg.copy(alpha = 0.92f),
                    ),
                ),
            )
            .border(2.dp, OzColors.AccentPrimary.copy(alpha = if (dragging) 1f else 0.78f), CircleShape)
            .semantics { contentDescription = "Abrir menú OZ" }
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = cl.gakuto.kizuna.R.drawable.oz_brand_mascot),
            contentDescription = "OZ Retro ROM",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.size(34.dp).clip(CircleShape),
        )
    }
}
