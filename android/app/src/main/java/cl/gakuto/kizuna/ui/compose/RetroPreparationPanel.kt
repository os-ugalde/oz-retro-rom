package cl.gakuto.kizuna.ui.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import cl.gakuto.kizuna.ui.compose.components.OzBrandEmblem
import cl.gakuto.kizuna.ui.compose.components.ozNeonGlow
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RetroStepStatus { WAITING, PROCESSING, COMPLETE, ERROR }

data class RetroPreparationStep(
    val id: String,
    val label: String,
    val status: RetroStepStatus = RetroStepStatus.WAITING,
    val detail: String = "",
)

data class RetroPreparationUiState(
    val visible: Boolean = false,
    val steps: List<RetroPreparationStep> = defaultRetroSteps(),
    val loadingMediaUri: String? = null,
    val gameTitle: String = "",
    val systemId: String = "",
    val coverUrl: String? = null,
)

class RetroPreparationViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RetroPreparationUiState())
    val uiState: StateFlow<RetroPreparationUiState> = _uiState.asStateFlow()

    fun begin(
        loadingMediaUri: String? = null,
        gameTitle: String = "",
        systemId: String = "",
        coverUrl: String? = null,
    ) {
        _uiState.value = RetroPreparationUiState(
            visible = true,
            loadingMediaUri = loadingMediaUri,
            gameTitle = gameTitle,
            systemId = systemId,
            coverUrl = coverUrl,
            steps = defaultRetroSteps().mapIndexed { index, step ->
                if (index == 0) step.copy(status = RetroStepStatus.PROCESSING) else step
            },
        )
    }

    fun mark(id: String, status: RetroStepStatus, detail: String = "") {
        _uiState.update { current ->
            current.copy(
                visible = true,
                steps = current.steps.map { step -> if (step.id == id) step.copy(status = status, detail = detail) else step },
            )
        }
    }

    fun processing(id: String, detail: String = "") = mark(id, RetroStepStatus.PROCESSING, detail)
    fun complete(id: String, detail: String = "") = mark(id, RetroStepStatus.COMPLETE, detail)
    fun error(id: String, detail: String) = mark(id, RetroStepStatus.ERROR, detail)
}

private fun defaultRetroSteps() = listOf(
    RetroPreparationStep("file", "Archivo"),
    RetroPreparationStep("core", "Motor"),
    RetroPreparationStep("compatibility", "Sistema"),
    RetroPreparationStep("bios", "BIOS"),
    RetroPreparationStep("open", "RetroArch"),
)

/**
 * Clean, theme-matched spinning game disc visual (adapts automatically to Light or Dark OzTheme).
 * Displays the game's real cover art printed inside a smooth spinning optical disc with metallic rim
 * and center spindle hole — zero extra boxes, zero dark-only hardcoding, zero clutter text.
 */
@Composable
fun OzSpinningGameDisc(
    coverUrl: String?,
    title: String,
    size: Dp = 188.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    val infiniteTransition = rememberInfiniteTransition(label = "oz-disc-spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "oz-disc-angle",
    )

    val rimBrush = remember(isLight, OzColors.AccentPrimary, OzColors.AccentSecondary) {
        Brush.sweepGradient(
            listOf(
                OzColors.AccentPrimary,
                if (isLight) Color(0xFFFFFFFF) else Color(0xFFE2E8F0),
                OzColors.AccentSecondary,
                if (isLight) Color(0xFFD8D0F5) else Color(0xFF94A3B8),
                OzColors.AccentPrimary,
            ),
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .ozNeonGlow(OzColors.AccentPrimary, radius = 26.dp, alpha = if (isLight) 0.24f else 0.36f)
            .graphicsLayer { rotationZ = spinAngle },
        contentAlignment = Alignment.Center,
    ) {
        // Outer metallic/theme rim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(rimBrush)
                .padding(5.dp)
                .clip(CircleShape)
                .background(OzColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            // Game cover art printed directly on the spinning disc
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUrl)
                        .crossfade(140)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                OzBrandEmblem(size = size * 0.72f, circular = true, glow = false)
            }

            // Subtle holographic specular sheen across disc surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                                OzColors.AccentPrimary.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // Inner transparent clamp ring + spindle hole matching the active theme background
            Box(
                modifier = Modifier
                    .size(size * 0.30f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isLight) 0.55f else 0.26f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    .padding(size * 0.065f)
                    .clip(CircleShape)
                    .background(OzColors.Bg),
            )
        }
    }
}

/**
 * Minimal, theme-matched launch stage used when launching a game into RetroArch.
 * Adapts 100% to the user's selected OzTheme (Light or Dark) with zero clutter.
 */
@Composable
fun RetroPreparationPanel(state: RetroPreparationUiState, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = state.visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
    ) {
        val hasError = state.steps.any { it.status == RetroStepStatus.ERROR }
        val errorStep = state.steps.firstOrNull { it.status == RetroStepStatus.ERROR }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(OzColors.Bg.copy(alpha = 0.96f))
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (hasError) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(OzColors.Error.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Error",
                        tint = OzColors.Error,
                        modifier = Modifier.size(42.dp),
                    )
                }
            } else {
                OzSpinningGameDisc(
                    coverUrl = state.coverUrl,
                    title = state.gameTitle,
                    size = 188.dp,
                )
            }

            if (state.gameTitle.isNotBlank()) {
                Text(
                    text = state.gameTitle,
                    style = OzTypography.hero.copy(fontSize = 18.sp),
                    color = OzColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = if (hasError) {
                    errorStep?.detail?.ifBlank { "No se pudo iniciar la partida" } ?: "No se pudo iniciar la partida"
                } else {
                    "Abriendo en RetroArch…"
                },
                style = OzTypography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (hasError) OzColors.Error else OzColors.AccentPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
