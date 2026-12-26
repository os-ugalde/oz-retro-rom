package cl.gakuto.kizuna.ui.compose

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.shadow
import cl.gakuto.kizuna.ui.compose.theme.ConsoleVisual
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/** Slow, calm rotation: the disc is ambience, not a spinner. */
const val OZ_DISC_SPIN_DURATION_MS = 3200

/** How long each "¿Sabías que…?" card stays on screen. */
const val OZ_LOADING_CARD_MS = 6000
private const val SYNOPSIS_MAX_CHARS = 170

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
    /** Game logo candidates (libretro Named_Logos, then cached SteamGridDB). Empty = title as text. */
    val logoUrls: List<String> = emptyList(),
    val releaseYear: Int? = null,
    val platformName: String = "",
    val cachedSynopsis: String? = null,
    val genre: String? = null,
    val region: String? = null,
    val lastPlayedAt: Long? = null,
    val sessionCount: Int = 0,
    val playtimeSeconds: Long = 0L,
    val activeShaderLabel: String? = null,
)

enum class LoadingCardKind { GAME, FACTS_SHEET, HISTORY, CONSOLE_FACT, OZ_TIP }

data class LoadingFootnote(
    val heading: String,
    val body: String,
    val kind: LoadingCardKind = LoadingCardKind.CONSOLE_FACT,
)

/**
 * Pure-Kotlin builder for the rotating loading cards. Never performs network I/O: it only uses
 * what OZ already has locally (cached synopsis, catalog fields, last played date) plus the
 * reviewed offline facts in [RetroLoadingFacts]. Missing data means fewer cards, never filler.
 */
object RetroLoadingContextResolver {
    private const val MAX_CARDS = 9
    private const val DAY_MS = 86_400_000L
    private val UNKNOWN_GENRES = setOf("", "sin clasificar", "unknown", "desconocido")

    fun cards(state: RetroPreparationUiState, nowMillis: Long = System.currentTimeMillis()): List<LoadingFootnote> {
        val cards = mutableListOf<LoadingFootnote>()
        cleanSynopsis(state.cachedSynopsis)?.let {
            cards += LoadingFootnote("Sobre este juego", it, LoadingCardKind.GAME)
        }
        factsSheet(state)?.let { cards += LoadingFootnote("Ficha", it, LoadingCardKind.FACTS_SHEET) }
        state.lastPlayedAt?.takeIf { it in 1..nowMillis }?.let { playedAt ->
            cards += LoadingFootnote("Tu historial", "Tu última partida fue ${relativeDay(playedAt, nowMillis)}.", LoadingCardKind.HISTORY)
        }
        val playtime = cl.gakuto.kizuna.ui.compose.components.formatPlaytimeShort(state.playtimeSeconds, state.sessionCount)
        val sessionText = buildString {
            if (state.sessionCount > 0) {
                append("Sesión #${state.sessionCount + 1}")
                if (playtime != null) append(" · $playtime acumulados")
            } else {
                append("Primera partida en OZ")
            }
            state.activeShaderLabel?.takeIf { it.isNotBlank() }?.let { append(" · Shader: $it") }
        }
        cards += LoadingFootnote("Tu sesión", sessionText, LoadingCardKind.HISTORY)
        val seed = (state.gameTitle + state.systemId).hashCode().toLong()
        val facts = RetroLoadingFacts.consoleFacts(state.systemId).shuffled(java.util.Random(seed))
        val tips = RetroLoadingFacts.OZ_TIPS.shuffled(java.util.Random(seed xor 0x5A5A))
        var factIdx = 0
        var tipIdx = 0
        while (cards.size < MAX_CARDS && (factIdx < facts.size || tipIdx < tips.size)) {
            repeat(2) {
                if (factIdx < facts.size && cards.size < MAX_CARDS) {
                    cards += LoadingFootnote("¿Sabías que…?", facts[factIdx++], LoadingCardKind.CONSOLE_FACT)
                }
            }
            if (tipIdx < tips.size && cards.size < MAX_CARDS) {
                cards += LoadingFootnote("Consejo OZ", tips[tipIdx++], LoadingCardKind.OZ_TIP)
            }
        }
        return cards
    }

    /** First card only — kept for callers that show a single line. */
    fun resolve(state: RetroPreparationUiState): LoadingFootnote = cards(state).first()

    internal fun factsSheet(state: RetroPreparationUiState): String? {
        // Platform and year are already under the title; the sheet only adds what is new.
        val parts = listOfNotNull(
            state.genre?.trim()?.takeIf { it.lowercase(Locale.ROOT) !in UNKNOWN_GENRES },
            regionLabel(state.region)?.let { "Región $it" },
        )
        if (parts.isEmpty()) return null
        return parts.joinToString(" · ")
    }

    internal fun regionLabel(raw: String?): String? = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        null, "", "unknown", "desconocida", "desconocido" -> null
        "world" -> "Mundial"
        "europe" -> "Europa"
        "japan" -> "Japón"
        "usa" -> "EE. UU."
        else -> raw.trim()
    }

    internal fun relativeDay(playedAt: Long, nowMillis: Long): String {
        val days = ((nowMillis - playedAt) / DAY_MS).toInt()
        return when {
            days <= 0 -> "hoy"
            days == 1 -> "ayer"
            days < 30 -> "hace $days días"
            days < 60 -> "hace 1 mes"
            days < 365 -> "hace ${days / 30} meses"
            else -> "hace más de un año"
        }
    }

    /** Up to two sentences, about 220 characters, cut on a word. */
    internal fun cleanSynopsis(raw: String?): String? {
        val normalized = raw?.replace(Regex("""\s+"""), " ")?.trim().orEmpty()
        if (normalized.length < 24) return null
        val sentences = Regex("""(?<=[.!?])\s+""").split(normalized)
        val out = StringBuilder()
        for (sentence in sentences) {
            if (out.isNotEmpty() && out.length + sentence.length + 1 > SYNOPSIS_MAX_CHARS) break
            if (out.isNotEmpty()) out.append(' ')
            out.append(sentence)
            if (out.length >= 120) break
        }
        val text = out.toString()
        // Cut on a word boundary and drop a dangling comma so the card never ends mid-word or mid-number.
        return if (text.length <= SYNOPSIS_MAX_CHARS) text
        else text.take(SYNOPSIS_MAX_CHARS - 5).substringBeforeLast(' ').trimEnd(',', ';', ':') + "…"
    }

    internal fun firstCleanSentence(raw: String?): String? = cleanSynopsis(raw)
}

class RetroPreparationViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RetroPreparationUiState())
    val uiState: StateFlow<RetroPreparationUiState> = _uiState.asStateFlow()

    fun begin(
        loadingMediaUri: String? = null,
        gameTitle: String = "",
        systemId: String = "",
        coverUrl: String? = null,
        logoUrls: List<String> = emptyList(),
        releaseYear: Int? = null,
        platformName: String = "",
        cachedSynopsis: String? = null,
        genre: String? = null,
        region: String? = null,
        lastPlayedAt: Long? = null,
        sessionCount: Int = 0,
        playtimeSeconds: Long = 0L,
        activeShaderLabel: String? = null,
    ) {
        _uiState.value = RetroPreparationUiState(
            visible = true,
            loadingMediaUri = loadingMediaUri,
            gameTitle = gameTitle,
            systemId = systemId,
            coverUrl = coverUrl,
            logoUrls = logoUrls,
            releaseYear = releaseYear,
            platformName = platformName,
            cachedSynopsis = cachedSynopsis,
            genre = genre,
            region = region,
            lastPlayedAt = lastPlayedAt,
            sessionCount = sessionCount,
            playtimeSeconds = playtimeSeconds,
            activeShaderLabel = activeShaderLabel,
            steps = defaultRetroSteps().mapIndexed { index, step ->
                if (index == 0) step.copy(status = RetroStepStatus.PROCESSING) else step
            },
        )
    }

    /** A real synopsis that arrived after the panel opened (looked up in the background). */
    fun updateLogoUrls(urls: List<String>) {
        _uiState.value = _uiState.value.copy(logoUrls = urls)
    }

    fun updateSynopsis(synopsis: String) {
        _uiState.update { current -> if (current.cachedSynopsis.isNullOrBlank()) current.copy(cachedSynopsis = synopsis) else current }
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
 * Calm optical game disc (slow linear rotation, [OZ_DISC_SPIN_DURATION_MS]) displaying the game's real cover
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
 * Launch stage shown while OZ prepares RetroArch. One window, no scroll.
 * Left: the real cover with the game's medium (disc or cartridge) behind it.
 * Right: console, title, the five real preparation steps and their state.
 * Bottom: rotating cards about the game, your history, the console and OZ itself.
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
        val accent = consoleVisual.resolvedAccent(isLight)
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
            hasError -> {
                val reason = errorStep?.detail?.ifBlank { null } ?: "No se pudo iniciar la partida"
                errorStep?.let { "Falló en ${it.label}: $reason" } ?: reason
            }
            activeStep != null && activeStep.detail.isNotBlank() -> activeStep.detail
            activeStep != null -> "Preparando ${activeStep.label.lowercase(Locale.ROOT)}…"
            else -> "Abriendo en RetroArch…"
        }
        val cards = remember(state.cachedSynopsis, state.systemId, state.releaseYear, state.platformName, state.genre, state.region, state.lastPlayedAt, state.sessionCount, state.playtimeSeconds, state.activeShaderLabel, state.gameTitle) {
            RetroLoadingContextResolver.cards(state)
        }
        val mediaKind = remember(state.systemId) { RetroLoadingFacts.mediaKind(state.systemId) }
        val consoleName = state.platformName.ifBlank { consoleVisual.fullName }
        val metaLine = remember(state.releaseYear, state.genre) {
            listOfNotNull(state.releaseYear?.toString(), state.genre?.takeIf { it.isNotBlank() }).joinToString(" · ")
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (isLight) Color(0xFFFAF8FC) else Color(0xFF080A14)),
        ) {
            val isLandscape = maxWidth > maxHeight
            val panelHeight = maxHeight

            // 1. Blurred cover backdrop, tinted by the console color.
            if (!state.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(state.coverUrl).crossfade(180).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(28.dp) else Modifier)
                        .graphicsLayer { alpha = if (isLight) 0.26f else 0.40f },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = if (isLight) 0.10f else 0.16f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .background(
                        Brush.verticalGradient(
                            if (isLight) {
                                listOf(Color(0xFFFAF8FC).copy(alpha = 0.70f), Color(0xFFFAF8FC).copy(alpha = 0.95f))
                            } else {
                                listOf(Color(0xFF080A14).copy(alpha = 0.55f), Color(0xFF070912).copy(alpha = 0.95f))
                            },
                        ),
                    ),
            )

            if (isLandscape) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                    ) {
                        LoadingMediaStage(
                            hasError = hasError,
                            coverUrl = state.coverUrl,
                            gameTitle = state.gameTitle,
                            visual = consoleVisual,
                            accent = accent,
                            mediaKind = mediaKind,
                            height = (panelHeight * 0.60f).coerceIn(130.dp, 260.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LoadingIdentity(state, consoleName, metaLine, accent, center = false)
                            Spacer(Modifier.height(2.dp))
                            LoadingProgressTrack(hasError = hasError, progress = stepProgress, accent = accent, modifier = Modifier.fillMaxWidth())
                            LoadingStepsRow(steps = state.steps, accent = accent)
                            Text(
                                text = statusText,
                                style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = if (hasError) OzColors.Error else OzColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LoadingCardsCarousel(cards = cards, accent = accent, center = false, modifier = Modifier.fillMaxWidth())
                    if (!hasError) LoadingCancelHint(modifier = Modifier.align(Alignment.End).padding(top = 8.dp))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        LoadingMediaStage(
                            hasError = hasError,
                            coverUrl = state.coverUrl,
                            gameTitle = state.gameTitle,
                            visual = consoleVisual,
                            accent = accent,
                            mediaKind = mediaKind,
                            height = (panelHeight * 0.30f).coerceIn(160.dp, 280.dp),
                        )
                        LoadingIdentity(state, consoleName, metaLine, accent, center = true)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LoadingProgressTrack(hasError = hasError, progress = stepProgress, accent = accent, modifier = Modifier.fillMaxWidth())
                        LoadingStepsColumn(steps = state.steps, accent = accent)
                        if (hasError) {
                            Text(
                                text = statusText,
                                style = OzTypography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = OzColors.Error,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LoadingCardsCarousel(cards = cards, accent = accent, center = false, modifier = Modifier.fillMaxWidth())
                        if (!hasError) LoadingCancelHint()
                    }
                }
            }
        }
    }
}

/** Replaces the old bottom "Cancelar" button: B on the pad or Back cancels the launch. */
@Composable
private fun LoadingCancelHint(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(1.dp, OzColors.TextSecondary.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "B",
                style = OzTypography.hudTag.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = OzColors.TextSecondary,
            )
        }
        Text(
            text = "Cancelar",
            style = OzTypography.meta.copy(fontSize = 12.sp),
            color = OzColors.TextSecondary,
        )
    }
}

/** Tries each logo URL in turn; while none has loaded (or all fail) the title stays as text. */
@Composable
private fun LoadingGameLogo(
    urls: List<String>,
    title: String,
    center: Boolean,
    modifier: Modifier = Modifier,
) {
    var index by remember(urls) { mutableStateOf(0) }
    var loaded by remember(urls) { mutableStateOf(false) }
    val url = urls.getOrNull(index)
    Box(modifier = modifier, contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
        if (url != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(160).build(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                alignment = if (center) Alignment.Center else Alignment.CenterStart,
                onSuccess = { loaded = true },
                onError = { loaded = false; index += 1 },
                modifier = Modifier
                    .fillMaxWidth()
                    // A fixed height gives Coil a real size to load into while the title shows.
                    .height(80.dp)
                    .graphicsLayer { alpha = if (loaded) 1f else 0f },
            )
        }
        if (!loaded && title.isNotBlank()) {
            Text(
                text = title,
                style = OzTypography.hero.copy(fontSize = 24.sp, lineHeight = 28.sp),
                color = OzColors.TextPrimary,
                textAlign = if (center) TextAlign.Center else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LoadingIdentity(
    state: RetroPreparationUiState,
    consoleName: String,
    metaLine: String,
    accent: Color,
    center: Boolean,
) {
    Column(
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (consoleName.isNotBlank()) {
            // Console identity as an OZ wordmark: its name in the console colour, no brand logos.
            Text(
                text = consoleName.uppercase(Locale.ROOT),
                style = OzTypography.hudTag.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LoadingGameLogo(
            urls = state.logoUrls,
            title = state.gameTitle,
            center = center,
            modifier = Modifier.fillMaxWidth(if (center) 0.82f else 1f),
        )
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = OzTypography.body.copy(fontSize = 13.sp),
                color = OzColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Cover in front, the game's real medium behind it: a slow disc or a cartridge sliding in. */
@Composable
private fun LoadingMediaStage(
    hasError: Boolean,
    coverUrl: String?,
    gameTitle: String,
    visual: ConsoleVisual,
    accent: Color,
    mediaKind: RetroMediaKind,
    height: Dp,
) {
    val coverWidth = height * 0.75f
    val mediaSize = height * 0.84f
    val peek = coverWidth * 0.48f
    val transition = rememberInfiniteTransition(label = "oz-media")
    val insert by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "oz-cart-insert",
    )
    Box(modifier = Modifier.size(width = coverWidth + peek, height = height)) {
        if (!hasError) {
            when (mediaKind) {
                RetroMediaKind.DISC -> OzSpinningGameDisc(
                    coverUrl = coverUrl,
                    title = gameTitle,
                    size = mediaSize,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
                RetroMediaKind.CARTRIDGE -> Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(width = coverWidth * 0.88f, height = height * 0.90f),
                ) {
                    // Subtle vertical seat-in motion into the console slot at the bottom.
                    val seatOffset = (1f - insert) * -14f
                    OzLoadingCartridge(
                        visual = visual,
                        accent = accent,
                        sheenProgress = insert,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(height * 0.78f)
                            .graphicsLayer {
                                translationY = seatOffset.dp.toPx() * 0.45f
                                rotationZ = 1.5f * (1f - insert)
                            },
                    )
                    // Dark console slot lip + subtle glowing slit that brightens as the cartridge seats.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .fillMaxWidth(0.96f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (OzColors.isLightTheme) Color(0xFF28223A) else Color(0xFF0A0D16)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.84f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent.copy(alpha = 0.25f + 0.60f * insert)),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = coverWidth, height = height)
                .shadow(14.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(OzColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(coverUrl).crossfade(160).build(),
                    contentDescription = gameTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LoadingConsoleCover(visual = visual, accent = accent)
            }
            if (hasError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Error al iniciar",
                        tint = OzColors.Error,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
        }
    }
}

/** No cover art: a designed console card (console color and name), never invented art. */
@Composable
private fun LoadingConsoleCover(visual: ConsoleVisual, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(listOf(accent.copy(alpha = 0.38f), OzColors.Surface, OzColors.Surface)),
            )
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = visual.shortLabel,
                style = OzTypography.hero.copy(fontSize = 22.sp, lineHeight = 24.sp),
                color = accent,
                maxLines = 1,
            )
            Text(
                text = visual.fullName,
                style = OzTypography.body.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = OzColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OzBrandEmblem(
            size = 36.dp,
            circular = true,
            glow = false,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

/** Crafted retro cartridge silhouette: stepped shell, grip ribs, recessed label, sheen, gold PCB pins. */
@Composable
fun OzLoadingCartridge(
    visual: ConsoleVisual,
    accent: Color,
    modifier: Modifier = Modifier,
    sheenProgress: Float = 0.5f,
) {
    val isLight = OzColors.isLightTheme
    val shellTop = if (isLight) Color(0xFFD8D2E6) else Color(0xFF3C4256)
    val shellMid = if (isLight) Color(0xFFBFB7D2) else Color(0xFF262B3A)
    val shellDark = if (isLight) Color(0xFF9F96B8) else Color(0xFF191D28)
    val grooveColor = if (isLight) Color(0xFFABA2C4) else Color(0xFF151822)
    val shellShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    val labelShape = RoundedCornerShape(6.dp)
    val goldTop = Color(0xFFE9C96E)
    val goldBottom = Color(0xFFB5892E)

    Box(
        modifier = modifier
            .shadow(10.dp, shellShape)
            .clip(shellShape)
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellDark)))
            .border(1.dp, Color.White.copy(alpha = if (isLight) 0.45f else 0.14f), shellShape),
    ) {
        // Top grip bar / bevel line
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(10.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent))),
        )
        // Side molded grip ribs (right edge always visible next to cover)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp, top = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(5) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 8.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(grooveColor),
                )
            }
        }
        // Recessed label well + animated glossy sheen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 12.dp, top = 14.dp, bottom = 18.dp)
                .clip(labelShape)
                .background(grooveColor)
                .padding(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.92f),
                                accent.copy(alpha = 0.52f),
                                shellDark.copy(alpha = 0.90f),
                            ),
                        ),
                    ),
            ) {
                // Moving light glint across the cartridge label
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    (sheenProgress - 0.35f).coerceIn(0f, 1f) to Color.Transparent,
                                    sheenProgress.coerceIn(0f, 1f) to Color.White.copy(alpha = 0.24f),
                                    (sheenProgress + 0.35f).coerceIn(0f, 1f) to Color.Transparent,
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = visual.shortLabel,
                        style = OzTypography.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = "CARTUCHO",
                        style = OzTypography.hudTag.copy(fontSize = 7.5.sp, letterSpacing = 0.9.sp),
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                    )
                }
                // Subtle down-arrow insert indicator centered at the bottom of the label
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(width = 18.dp, height = 3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.45f)),
                )
            }
        }
        // Exposed metallic gold PCB edge connector pins along the bottom
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.76f)
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        ) {
            repeat(9) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(topStart = 1.dp, topEnd = 1.dp))
                        .background(Brush.verticalGradient(listOf(goldTop, goldBottom))),
                )
            }
        }
    }
}

@Composable
private fun StepIcon(status: RetroStepStatus, accent: Color, size: Dp = 16.dp) {
    when (status) {
        RetroStepStatus.COMPLETE -> Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Listo",
            tint = accent,
            modifier = Modifier.size(size),
        )
        RetroStepStatus.PROCESSING -> CircularProgressIndicator(
            color = accent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(size - 2.dp),
        )
        RetroStepStatus.ERROR -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Error",
            tint = OzColors.Error,
            modifier = Modifier.size(size),
        )
        RetroStepStatus.WAITING -> Box(
            modifier = Modifier
                .size(size)
                .padding(size * 0.3f)
                .clip(CircleShape)
                .background(OzColors.TextSecondary.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun stepLabelColor(status: RetroStepStatus): Color = when (status) {
    RetroStepStatus.COMPLETE -> OzColors.TextPrimary
    RetroStepStatus.PROCESSING -> OzColors.TextPrimary
    RetroStepStatus.ERROR -> OzColors.Error
    RetroStepStatus.WAITING -> OzColors.TextSecondary.copy(alpha = 0.7f)
}

/** Landscape: the five real steps in one compact row. */
@Composable
private fun LoadingStepsRow(steps: List<RetroPreparationStep>, accent: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEach { step ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepIcon(step.status, accent)
                Text(
                    text = step.label,
                    style = OzTypography.body.copy(fontSize = 12.sp, fontWeight = if (step.status == RetroStepStatus.PROCESSING) FontWeight.SemiBold else FontWeight.Normal),
                    color = stepLabelColor(step.status),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Portrait: the steps as a checklist with what OZ found or is doing in each. */
@Composable
private fun LoadingStepsColumn(steps: List<RetroPreparationStep>, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEach { step ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepIcon(step.status, accent, size = 18.dp)
                Text(
                    text = step.label,
                    style = OzTypography.body.copy(fontSize = 14.sp, fontWeight = if (step.status == RetroStepStatus.PROCESSING) FontWeight.SemiBold else FontWeight.Medium),
                    color = stepLabelColor(step.status),
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 78.dp),
                )
                if (step.detail.isNotBlank() && step.status != RetroStepStatus.ERROR) {
                    Text(
                        text = step.detail,
                        style = OzTypography.body.copy(fontSize = 12.sp),
                        color = OzColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Rotating "¿Sabías que…?" cards with position dots. Driven by an infinite transition. */
@Composable
private fun LoadingCardsCarousel(
    cards: List<LoadingFootnote>,
    accent: Color,
    center: Boolean,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    val count = cards.size
    val transition = rememberInfiniteTransition(label = "oz-cards")
    val position by transition.animateFloat(
        initialValue = 0f,
        targetValue = count.toFloat(),
        animationSpec = infiniteRepeatable(tween(OZ_LOADING_CARD_MS * count, easing = LinearEasing), RepeatMode.Restart),
        label = "oz-card-position",
    )
    val index = position.toInt().coerceIn(0, count - 1)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(OzColors.Surface.copy(alpha = if (OzColors.isLightTheme) 0.80f else 0.55f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
            label = "oz-card",
        ) { i ->
            val card = cards[i]
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = card.heading,
                    style = OzTypography.cardTitle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1,
                )
                Text(
                    text = card.body,
                    style = OzTypography.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = OzColors.TextPrimary.copy(alpha = 0.88f),
                    textAlign = if (center) TextAlign.Center else TextAlign.Start,
                    minLines = 2,
                    maxLines = if (card.kind == LoadingCardKind.GAME) 4 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (count > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(count) { dot ->
                    Box(
                        modifier = Modifier
                            .size(width = if (dot == index) 14.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(if (dot == index) accent else OzColors.TextSecondary.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}

/**
 * One continuous bar (no Material 3 gap + stop dot, which read as "two bars" on device).
 * Determinate: animated fill. Unknown progress: a short segment sweeping across the same track.
 */
@Composable
private fun LoadingProgressTrack(
    hasError: Boolean,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = if (OzColors.isLightTheme) Color(0xFFDDD6FE).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f)
    val fillColor = if (hasError) OzColors.Error else accent
    val animated by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (hasError) 1f else progress.coerceIn(0f, 1f),
        animationSpec = tween(320),
        label = "loadingFill",
    )
    val sweep = rememberInfiniteTransition(label = "loadingSweep")
    val sweepX by sweep.animateFloat(
        initialValue = -0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100)),
        label = "loadingSweepX",
    )
    val indeterminate = !hasError && progress <= 0f
    androidx.compose.foundation.Canvas(modifier = modifier.height(4.dp)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = r)
        if (indeterminate) {
            val w = size.width * 0.3f
            val x = (size.width * sweepX).coerceAtLeast(0f)
            val right = (size.width * sweepX + w).coerceAtMost(size.width)
            if (right > x) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
                    size = androidx.compose.ui.geometry.Size(right - x, size.height),
                    cornerRadius = r,
                )
            }
        } else if (animated > 0f) {
            drawRoundRect(
                color = fillColor,
                size = androidx.compose.ui.geometry.Size(size.width * animated, size.height),
                cornerRadius = r,
            )
        }
    }
}
