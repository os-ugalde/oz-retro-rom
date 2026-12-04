package cl.gakuto.kizuna.ui.compose

import android.os.Build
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import cl.gakuto.kizuna.ui.compose.components.ConsoleBadge
import cl.gakuto.kizuna.ui.compose.components.OzBrandEmblem
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

const val OZ_DISC_SPIN_DURATION_MS = 1000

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
    val releaseYear: Int? = null,
    val platformName: String = "",
    val cachedSynopsis: String? = null,
)

data class LoadingFootnote(
    val heading: String,
    val body: String,
)

/**
 * Pure-Kotlin resolver for the bottom loading footnote ("Sobre este juego" / "¿Sabías que...?").
 * Never performs network I/O; uses locally cached description first, then verified console trivia.
 */
object RetroLoadingContextResolver {
    private val CONSOLE_TRIVIA: Map<String, String> = mapOf(
        "ps1" to "PlayStation vendió más de 102 millones de consolas y popularizó el formato CD-ROM.",
        "psx" to "PlayStation vendió más de 102 millones de consolas y popularizó el formato CD-ROM.",
        "snes" to "El chip de sonido SPC700 de SNES fue diseñado por Ken Kutaragi, creador de PlayStation.",
        "n64" to "Nintendo 64 popularizó el stick analógico y el Rumble Pak, definiendo el control 3D.",
        "dreamcast" to "Dreamcast incluyó módem de serie en 1998 y la tarjeta VMU con pantalla LCD propia.",
        "dc" to "Dreamcast incluyó módem de serie en 1998 y la tarjeta VMU con pantalla LCD propia.",
        "gba" to "Game Boy Advance usaba un ARM7 de 32 bits capaz de mover sprites a nivel de consola.",
        "arcade" to "Placas arcade como CPS-2 y Neo Geo corrían a 60 fps con hardware dedicado para sprites.",
        "fbneo" to "Placas arcade como CPS-2 y Neo Geo corrían a 60 fps con hardware dedicado para sprites.",
        "arcade-fbneo" to "Placas arcade como CPS-2 y Neo Geo corrían a 60 fps con hardware dedicado para sprites.",
        "genesis" to "Sega Genesis combinaba un Motorola 68000 con el chip FM Yamaha YM2612 de sonido único.",
        "md" to "Sega Genesis combinaba un Motorola 68000 con el chip FM Yamaha YM2612 de sonido único.",
        "nes" to "NES revitalizó la industria en 1985 con cartuchos que incluían chips de expansión.",
        "ps2" to "PS2 es la consola más vendida de la historia con más de 155 millones de unidades.",
        "psp" to "PSP estrenó los discos UMD de 1.8 GB para llevar experiencias 3D al formato portátil.",
        "gc" to "GameCube usaba mini-discos ópticos de 1.5 GB y arquitectura PowerPC de carga rápida.",
        "gamecube" to "GameCube usaba mini-discos ópticos de 1.5 GB y arquitectura PowerPC de carga rápida.",
    )

    private const val OZ_TIP_FALLBACK =
        "Atajo OZ: abre la píldora flotante para guardar partida, cambiar shaders o volver."

    fun resolve(state: RetroPreparationUiState): LoadingFootnote {
        val cleanSynopsis = firstCleanSentence(state.cachedSynopsis)
        if (!cleanSynopsis.isNullOrBlank()) {
            val yearSuffix = state.releaseYear?.let { " ($it)" }.orEmpty()
            val prefix = state.platformName.takeIf { it.isNotBlank() }?.let { "$it$yearSuffix · " }.orEmpty()
            return LoadingFootnote(
                heading = "Sobre este juego",
                body = "$prefix$cleanSynopsis",
            )
        }
        val key = state.systemId.trim().lowercase(Locale.ROOT)
        val trivia = CONSOLE_TRIVIA[key] ?: OZ_TIP_FALLBACK
        return LoadingFootnote(
            heading = "¿Sabías que...?",
            body = trivia,
        )
    }

    internal fun firstCleanSentence(raw: String?): String? {
        val normalized = raw?.replace(Regex("""\s+"""), " ")?.trim().orEmpty()
        if (normalized.length < 24) return null
        val dotIdx = normalized.indexOf(". ")
        val first = if (dotIdx in 24..145) normalized.substring(0, dotIdx + 1) else normalized
        return if (first.length <= 148) first else first.take(144).substringBeforeLast(' ') + "…"
    }
}

class RetroPreparationViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RetroPreparationUiState())
    val uiState: StateFlow<RetroPreparationUiState> = _uiState.asStateFlow()

    fun begin(
        loadingMediaUri: String? = null,
        gameTitle: String = "",
        systemId: String = "",
        coverUrl: String? = null,
        releaseYear: Int? = null,
        platformName: String = "",
        cachedSynopsis: String? = null,
    ) {
        _uiState.value = RetroPreparationUiState(
            visible = true,
            loadingMediaUri = loadingMediaUri,
            gameTitle = gameTitle,
            systemId = systemId,
            coverUrl = coverUrl,
            releaseYear = releaseYear,
            platformName = platformName,
            cachedSynopsis = cachedSynopsis,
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
 * Brisk, clean optical game disc (`1000 ms` linear rotation) displaying the game's real cover
 * art with a restrained metallic rim and zero loud neon glow or saturated purple rings.
 */
@Composable
fun OzSpinningGameDisc(
    coverUrl: String?,
    title: String,
    size: Dp = 180.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    val infiniteTransition = rememberInfiniteTransition(label = "oz-disc-spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = OZ_DISC_SPIN_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "oz-disc-angle",
    )

    val rimBrush = remember(isLight) {
        Brush.sweepGradient(
            if (isLight) {
                listOf(
                    Color(0xFFD8D0EC),
                    Color(0xFFFFFFFF),
                    Color(0xFFB8A9DC),
                    Color(0xFFEBE6F7),
                    Color(0xFFD8D0EC),
                )
            } else {
                listOf(
                    Color(0xFF475569),
                    Color(0xFFE2E8F0),
                    Color(0xFF64748B),
                    Color(0xFF94A3B8),
                    Color(0xFF475569),
                )
            },
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = spinAngle },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(rimBrush)
                .padding(3.5.dp)
                .clip(CircleShape)
                .background(if (isLight) Color(0xFFECE6F8) else Color(0xFF141824)),
            contentAlignment = Alignment.Center,
        ) {
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(coverUrl)
                        .crossfade(120)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                OzBrandEmblem(size = size * 0.68f, circular = true, glow = false)
            }

            // Subtle optical specular sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.20f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // Inner clamp ring + clean spindle hole
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isLight) 0.65f else 0.22f))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .padding(size * 0.06f)
                    .clip(CircleShape)
                    .background(if (isLight) Color(0xFFFAF8FC) else Color(0xFF0A0D16)),
            )
        }
    }
}

/**
 * Full-bleed PS5 / Steam Deck-inspired launch stage (100% static, zero scroll).
 * Adapts cleanly to Landscape (2 columns) and Portrait (centered stack) in Dark & Light Purple themes.
 */
@Composable
fun RetroPreparationPanel(state: RetroPreparationUiState, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = state.visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(160)),
    ) {
        val context = LocalContext.current
        val isLight = OzColors.isLightTheme
        val consoleVisual = remember(state.systemId, isLight) {
            ConsolePalette.forSystem(state.systemId, isLightTheme = isLight)
        }
        val hasError = state.steps.any { it.status == RetroStepStatus.ERROR }
        val errorStep = state.steps.firstOrNull { it.status == RetroStepStatus.ERROR }
        val activeStep = state.steps.lastOrNull { it.status == RetroStepStatus.PROCESSING }
            ?: state.steps.lastOrNull { it.status == RetroStepStatus.COMPLETE }
        val completedSteps = state.steps.count { it.status == RetroStepStatus.COMPLETE }
        val stepProgress = if (state.steps.isNotEmpty()) {
            (completedSteps.toFloat() / state.steps.size.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val statusText = when {
            hasError -> errorStep?.detail?.ifBlank { "No se pudo iniciar la partida" } ?: "No se pudo iniciar la partida"
            activeStep != null && activeStep.detail.isNotBlank() -> "${activeStep.label}: ${activeStep.detail}"
            activeStep != null -> "Preparando ${activeStep.label.lowercase(Locale.ROOT)}…"
            else -> "Abriendo en RetroArch…"
        }
        val footnote = remember(state.cachedSynopsis, state.systemId, state.releaseYear, state.platformName) {
            RetroLoadingContextResolver.resolve(state)
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (isLight) Color(0xFFFAF8FC) else Color(0xFF080A14)),
        ) {
            val isLandscape = maxWidth > maxHeight

            // 1. Full-bleed immersive blurred cover backdrop
            if (!state.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(state.coverUrl)
                        .crossfade(180)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(26.dp) else Modifier)
                        .graphicsLayer { alpha = if (isLight) 0.28f else 0.42f },
                )
            }

            // 2. Clean theme-matched scrim gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (isLight) {
                                listOf(
                                    Color(0xFFFAF8FC).copy(alpha = 0.72f),
                                    Color(0xFFF3EFFA).copy(alpha = 0.88f),
                                    Color(0xFFFAF8FC).copy(alpha = 0.96f),
                                )
                            } else {
                                listOf(
                                    Color(0xFF080A14).copy(alpha = 0.58f),
                                    Color(0xFF0A0D18).copy(alpha = 0.84f),
                                    Color(0xFF070912).copy(alpha = 0.96f),
                                )
                            },
                        ),
                    ),
            )

            // 3. Static main content + bottom footnote
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (isLandscape) 36.dp else 28.dp,
                        vertical = if (isLandscape) 22.dp else 32.dp,
                    ),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(if (isLandscape) 4.dp else 16.dp))

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                    ) {
                        LoadingDiscOrError(
                            hasError = hasError,
                            coverUrl = state.coverUrl,
                            gameTitle = state.gameTitle,
                            discSize = 156.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            if (state.systemId.isNotBlank()) {
                                ConsoleBadge(systemId = state.systemId)
                            }
                            if (state.gameTitle.isNotBlank()) {
                                Text(
                                    text = state.gameTitle,
                                    style = OzTypography.hero.copy(fontSize = 22.sp, lineHeight = 26.sp),
                                    color = OzColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            LoadingProgressTrack(
                                hasError = hasError,
                                progress = stepProgress,
                                accent = consoleVisual.accent,
                                modifier = Modifier.fillMaxWidth(0.88f),
                            )
                            Text(
                                text = statusText,
                                style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = if (hasError) OzColors.Error else OzColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        LoadingDiscOrError(
                            hasError = hasError,
                            coverUrl = state.coverUrl,
                            gameTitle = state.gameTitle,
                            discSize = 184.dp,
                        )
                        if (state.systemId.isNotBlank()) {
                            ConsoleBadge(systemId = state.systemId)
                        }
                        if (state.gameTitle.isNotBlank()) {
                            Text(
                                text = state.gameTitle,
                                style = OzTypography.hero.copy(fontSize = 21.sp, lineHeight = 26.sp),
                                color = OzColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LoadingProgressTrack(
                            hasError = hasError,
                            progress = stepProgress,
                            accent = consoleVisual.accent,
                            modifier = Modifier.fillMaxWidth(0.76f),
                        )
                        Text(
                            text = statusText,
                            style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = if (hasError) OzColors.Error else OzColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 4. Bottom "Sobre este juego" / "¿Sabías que...?" bar (max 5 lines, flexible height, zero truncation)
                Column(
                    modifier = (if (isLandscape) {
                        Modifier.widthIn(max = 560.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    }).wrapContentHeight(),
                    horizontalAlignment = if (isLandscape) Alignment.Start else Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = footnote.heading,
                        style = OzTypography.cardTitle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = consoleVisual.accent,
                        maxLines = 1,
                    )
                    Text(
                        text = footnote.body,
                        style = OzTypography.body.copy(fontSize = 12.sp, lineHeight = 18.sp),
                        color = OzColors.TextSecondary,
                        textAlign = if (isLandscape) TextAlign.Start else TextAlign.Center,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingDiscOrError(
    hasError: Boolean,
    coverUrl: String?,
    gameTitle: String,
    discSize: Dp,
) {
    if (hasError) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(OzColors.Error.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error al iniciar",
                tint = OzColors.Error,
                modifier = Modifier.size(44.dp),
            )
        }
    } else {
        OzSpinningGameDisc(
            coverUrl = coverUrl,
            title = gameTitle,
            size = discSize,
        )
    }
}

@Composable
private fun LoadingProgressTrack(
    hasError: Boolean,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = if (OzColors.isLightTheme) Color(0xFFDDD6FE).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f)
    if (hasError) {
        LinearProgressIndicator(
            progress = { 1f },
            modifier = modifier.height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = OzColors.Error,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round,
        )
    } else if (progress > 0f) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier.height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = accent,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round,
        )
    } else {
        LinearProgressIndicator(
            modifier = modifier.height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = accent,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round,
        )
    }
}
