package cl.gakuto.kizuna.ui.compose.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzDownloadCopy
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.ozPlasticCase
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/** What the launch screen's buttons do; each maps to the SessionActivity action it replaced. */
data class SessionScreenActions(
    val onCancel: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onPickRom: () -> Unit = {},
    val onDeletePartial: () -> Unit = {},
)

/**
 * The screen between pressing "Jugar" and RetroArch taking over: finding a source, downloading,
 * and any stop on the way. The game's own cover, under glass, over its blurred art; one clear bar;
 * only the actions that apply right now. While RetroArch is being prepared, [preparation] (the
 * existing preparation panel) takes the whole screen.
 */
@Composable
fun OzSessionScreen(
    state: SessionScreenState,
    actions: SessionScreenActions,
    modifier: Modifier = Modifier,
    /** null = decide from the input device; captures pass true to show the gamepad path. */
    focusOnOpen: Boolean? = null,
    preparation: @Composable () -> Unit = {},
) {
    val autoFocus = focusOnOpen ?: rememberSessionFocusOnOpen()
    val isLight = OzColors.isLightTheme
    val accent = remember(state.systemId, isLight) {
        ConsolePalette.forSystem(state.systemId, isLightTheme = isLight).resolvedAccent(isLight)
    }
    val dialog = state.dialog
    BackHandler(enabled = dialog != null) { state.dialog = null }

    Box(modifier = modifier.fillMaxSize().background(OzColors.Bg)) {
        if (!state.preparationCompose.isShown) {
            var backdropUrl by rememberSaveable { mutableStateOf<String?>(null) }
            SessionBackdrop(backdropUrl, accent)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    // The dialog owns the D-pad while it is open.
                    .focusProperties { canFocus = dialog == null },
            ) {
                val landscape = maxWidth > maxHeight
                val portraitCoverWidth = maxWidth * 0.52f
                val showCover = state.sessionIdentityColumn.isShown
                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showCover) {
                            SessionCover(
                                state = state,
                                onLoaded = { backdropUrl = it },
                                modifier = Modifier.fillMaxHeight(0.92f),
                            )
                            Spacer(Modifier.width(28.dp))
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            SessionDetails(state, accent, compact = true)
                            Spacer(Modifier.height(16.dp))
                            SessionActionsRow(state, actions, focusable = dialog == null, focusOnOpen = autoFocus)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (showCover) {
                            SessionCover(
                                state = state,
                                onLoaded = { backdropUrl = it },
                                modifier = Modifier.width(portraitCoverWidth),
                            )
                            Spacer(Modifier.height(24.dp))
                        }
                        SessionDetails(state, accent, compact = false)
                        Spacer(Modifier.height(20.dp))
                        SessionActionsRow(state, actions, focusable = dialog == null, focusOnOpen = autoFocus)
                    }
                }
            }
        }
        if (state.preparationCompose.isShown) preparation()
        if (dialog != null) {
            OzSessionDialog(spec = dialog, onDismiss = { state.dialog = null }, focusOnOpen = autoFocus)
        }
    }
}

@Composable
private fun SessionBackdrop(url: String?, accent: Color) {
    val isLight = OzColors.isLightTheme
    val context = LocalContext.current
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(url).crossfade(220).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(30.dp) else Modifier)
                .graphicsLayer { alpha = if (isLight) 0.24f else 0.42f },
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(accent.copy(alpha = if (isLight) 0.10f else 0.18f), Color.Transparent)))
            .background(
                Brush.verticalGradient(
                    listOf(OzColors.Bg.copy(alpha = if (isLight) 0.55f else 0.35f), OzColors.Bg.copy(alpha = 0.94f)),
                ),
            ),
    )
}

@Composable
private fun SessionCover(state: SessionScreenState, onLoaded: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.72f)
            .ozPlasticCase(focused = false, corner = 12.dp)
            .clip(shape),
    ) {
        OzCoverImage(
            candidates = state.artworkCandidates,
            title = state.sessionTitle.text.toString(),
            systemId = state.systemId,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            consoleCardOnFallback = true,
            onLoadedUrl = onLoaded,
        )
    }
}

@Composable
private fun SessionDetails(state: SessionScreenState, accent: Color, compact: Boolean) {
    val align = if (compact) Alignment.Start else Alignment.CenterHorizontally
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        val meta = listOfNotNull(
            state.platformBadge.takeIf { it.isShown }?.text?.toString(),
            state.sourceText.takeIf { it.isShown }?.text?.toString()
                ?.takeUnless(OzDownloadCopy::isTechnicalSourceText),
        ).joinToString("  ·  ")
        if (meta.isNotBlank()) {
            Text(text = meta, style = OzTypography.hudTag, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
        }
        if (state.sessionTitle.isShown) {
            Text(
                text = state.sessionTitle.text.toString(),
                style = if (compact) OzTypography.section else OzTypography.hero.copy(fontSize = 26.sp, lineHeight = 30.sp),
                color = OzColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
        }
        if (state.statusText.isShown) {
            Text(
                text = OzDownloadCopy.friendlyStage(state.statusText.text.toString()),
                style = OzTypography.bodyMedium,
                color = OzColors.TextPrimary,
            )
        }
        if (state.downloadProgressContainer.isShown) {
            Spacer(Modifier.height(14.dp))
            SessionProgressBlock(state, accent)
        }
        if (state.stallWarningText.isShown) {
            Spacer(Modifier.height(10.dp))
            Text(text = state.stallWarningText.text.toString(), style = OzTypography.body, color = OzColors.Warning)
        }
        if (state.helperText.isShown) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = cl.gakuto.kizuna.ui.compose.components.OzDownloadCopy.friendlyStage(state.helperText.text.toString()),
                style = OzTypography.body,
                color = OzColors.TextSecondary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionProgressBlock(state: SessionScreenState, accent: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                text = state.progressPercentText.text.toString(),
                style = OzTypography.cardTitle.copy(fontSize = 20.sp),
                color = OzColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (state.elapsedText.isShown) {
                Text(text = state.elapsedText.text.toString(), style = OzTypography.meta, color = OzColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        SessionProgressBar(
            fraction = state.progressBar.progress / 100f,
            indeterminate = state.progressBar.isIndeterminate,
            accent = accent,
        )
        if (state.fileInfoText.isShown) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.fileInfoText.text.toString(),
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Filler values ("No aplica") say nothing; those tiles stay out instead of showing a dash.
        val stats = listOf(
            "Progreso" to state.downloadedText,
            "Velocidad" to state.speedText,
            "Restante" to state.etaText,
        ).filter { (_, value) -> value.isShown && value.text.toString() != NOT_APPLICABLE }
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.forEach { (label, value) ->
                    Column {
                        Text(text = label, style = OzTypography.meta.copy(fontSize = 10.sp), color = OzColors.TextSecondary)
                        Text(text = value.text.toString(), style = OzTypography.bodyMedium, color = OzColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionProgressBar(fraction: Float, indeterminate: Boolean, accent: Color) {
    val shape = RoundedCornerShape(50)
    val fill = Brush.horizontalGradient(listOf(accent, OzColors.AccentSecondary))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(shape)
            .background(OzColors.TextPrimary.copy(alpha = 0.10f)),
    ) {
        if (indeterminate) {
            val transition = rememberInfiniteTransition(label = "oz-session-bar")
            val offset by transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing)),
                label = "oz-session-bar-offset",
            )
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .padding(start = maxWidth * offset.coerceAtLeast(0f))
                        .width(maxWidth * (0.35f + offset.coerceAtMost(0f)))
                        .fillMaxHeight()
                        .clip(shape)
                        .background(fill),
                )
            }
        } else {
            val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(300), label = "oz-session-bar-fill")
            Box(Modifier.fillMaxWidth(animated).fillMaxHeight().clip(shape).background(fill))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionActionsRow(state: SessionScreenState, actions: SessionScreenActions, focusable: Boolean, focusOnOpen: Boolean) {
    val buttons = listOf(
        state.retryButton to actions.onRetry,
        state.pauseDownloadButton to actions.onPause,
        state.pickRomButton to actions.onPickRom,
        state.deletePartialButton to actions.onDeletePartial,
        state.cancelButton to actions.onCancel,
    ).filter { it.first.isShown }
    if (buttons.isEmpty()) return
    // The main way forward glows: retry when it exists, otherwise picking your own ROM.
    val primary = buttons.firstOrNull { it.first === state.retryButton || it.first === state.pickRomButton }?.first
    val first = remember { FocusRequester() }
    val visibleKey = buttons.joinToString("|") { it.first.text.toString() }
    LaunchedEffect(visibleKey, focusable, focusOnOpen) {
        if (focusable && focusOnOpen) requestFocusSoon(first)
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        buttons.forEachIndexed { index, (button, onClick) ->
            OzHudButton(
                text = button.text.toString(),
                onClick = onClick,
                primary = button === primary,
                enabled = button.isEnabled,
                modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
            )
        }
    }
}

/** Glass card in place of Android's grey AlertDialog: same title, text, choices and buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OzSessionDialog(spec: SessionDialogSpec, onDismiss: () -> Unit, focusOnOpen: Boolean = rememberSessionFocusOnOpen()) {
    val isLight = OzColors.isLightTheme
    val run: (SessionDialogAction) -> Unit = { action ->
        onDismiss()
        action.onClick?.invoke()
    }
    val initial = remember(spec) { FocusRequester() }
    LaunchedEffect(spec, focusOnOpen) { if (focusOnOpen) requestFocusSoon(initial) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Scrim.copy(alpha = if (isLight) 0.45f else 0.66f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                // Opaque: the light palette's surface is translucent and let the screen behind read through.
                .background(OzColors.Bg)
                .background(OzColors.SurfaceElevated)
                // Taps inside the card must not fall through to the scrim and close it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(22.dp),
        ) {
            Text(text = spec.title, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
            if (spec.message.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = spec.message,
                    style = OzTypography.body,
                    color = OzColors.TextSecondary,
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                )
            }
            if (spec.items.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    spec.items.forEachIndexed { index, item ->
                        OzHudButton(
                            text = item.label,
                            onClick = { run(item) },
                            primary = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0 && spec.positive == null) Modifier.focusRequester(initial) else Modifier),
                        )
                    }
                }
            }
            val buttons = listOfNotNull(spec.neutral, spec.negative, spec.positive)
            if (buttons.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    buttons.forEach { action ->
                        val isPositive = action === spec.positive
                        val takesFocus = isPositive || (spec.positive == null && spec.items.isEmpty() && action === buttons.last())
                        OzHudButton(
                            text = action.label,
                            onClick = { run(action) },
                            primary = isPositive,
                            modifier = if (takesFocus) Modifier.focusRequester(initial) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

private const val NOT_APPLICABLE = "No aplica"

/** Start with a button focused only when a gamepad or keyboard drives OZ; touch users just tap. */
@Composable
private fun rememberSessionFocusOnOpen(): Boolean {
    val inputMode = LocalInputModeManager.current.inputMode
    return remember(inputMode) { inputMode == InputMode.Keyboard || hasHardwareNavigation() }
}

private suspend fun requestFocusSoon(requester: FocusRequester) {
    repeat(10) {
        withFrameNanos { }
        if (runCatching { requester.requestFocus() }.isSuccess) return
    }
}
