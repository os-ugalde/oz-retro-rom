package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.gakuto.kizuna.util.CatalogFilters
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/** One line of the game menu: a verb and what it does. Only real actions are ever listed. */
data class OzGameMenuAction(
    val id: String,
    val title: String,
    val detail: String,
    val onClick: () -> Unit,
)

/**
 * Which actions apply to [game], in order. Pure, so it can be tested without a screen.
 * - A ROM on the phone plays (or continues); otherwise the game page handles the download.
 * - FTP sends only exist for a ROM on the phone.
 */
fun ozGameMenuActions(
    game: GameEntity,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onOpenDetails: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCollection: () -> Unit,
    onArtwork: () -> Unit,
    onSendFtp: () -> Unit,
    onDownloadOnly: (() -> Unit)? = null,
): List<OzGameMenuAction> {
    val local = !game.contentUri.isNullOrBlank()
    return buildList {
        if (local) {
            val resume = game.lastPlayedAt != null
            add(OzGameMenuAction("play", if (resume) "Continuar" else "Jugar", "Abrir en RetroArch", onPlay))
        } else {
            add(OzGameMenuAction("download_play", "Descargar y jugar", "Bajar en segundo plano y abrir al terminar", onPlay))
            if (onDownloadOnly != null) {
                add(OzGameMenuAction("download_only", "Solo descargar", "Guardar en tu bóveda sin abrir RetroArch", onDownloadOnly))
            }
        }
        add(OzGameMenuAction("details", "Ver ficha", "Info, emulador, shader e idioma", onOpenDetails))
        add(
            OzGameMenuAction(
                "favorite",
                if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                if (isFavorite) "Deja de aparecer en Favoritos" else "Aparece en Favoritos",
                onToggleFavorite,
            ),
        )
        add(OzGameMenuAction("collection", "Agregar a colección", "Guárdalo en una de tus listas", onCollection))
        add(OzGameMenuAction("artwork", "Cambiar carátula", "Elegir otra imagen para este juego", onArtwork))
        if (local) add(OzGameMenuAction("ftp", "Enviar a consola", "Copiarlo por FTP a tu PS4 u otra consola", onSendFtp))
    }
}

/**
 * The game menu (START on a card or the hero, "⋮" or a long press on touch). Text only: the game's
 * own cover and console colour carry the identity, never generic icons. A sheet from below on a
 * phone, a side panel in landscape. A selects; B, START or Back close it.
 */
@Composable
fun OzGameMenu(
    game: GameEntity,
    preferences: AppPreferences,
    actions: List<OzGameMenuAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = OzColors.isLightTheme
    val visual = remember(game.systemId, isLight) { ConsolePalette.forSystem(game.systemId, isLightTheme = isLight) }
    val displayTitle = remember(game.title) { CatalogFilters.displayTitle(game.title).ifBlank { game.title } }
    val firstFocus = remember { FocusRequester() }
    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
    // Its own window: focus can't wander to the screen behind, and Back closes it.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (isLight) 0.38f else 0.62f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonB, Key.Back, Key.Escape, Key.ButtonStart -> { onDismiss(); true }
                    else -> false
                }
            },
    ) {
        // Focus the first action once the menu's window and rows exist (a frame or two after opening).
        LaunchedEffect(game.id) {
            repeat(10) {
                androidx.compose.runtime.withFrameNanos { }
                if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
        val sidePanel = maxWidth > maxHeight && maxWidth >= 600.dp
        // A short landscape screen: every action must fit without scrolling.
        val compact = sidePanel && maxHeight < 480.dp
        val panelShape = if (sidePanel) RoundedCornerShape(22.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        AnimatedVisibility(
            visibleState = appear,
            enter = fadeIn(tween(160)) + if (sidePanel) {
                slideInHorizontally(tween(220)) { it / 3 }
            } else {
                slideInVertically(tween(240)) { it / 2 }
            },
            modifier = if (sidePanel) {
                Modifier.align(Alignment.CenterEnd).padding(if (compact) 12.dp else 20.dp).width(380.dp)
            } else {
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxHeight * 0.86f)
            },
        ) {
            Column(
                modifier = Modifier
                    .clip(panelShape)
                    .background(
                        Brush.verticalGradient(
                            0f to visual.accent.copy(alpha = if (isLight) 0.12f else 0.22f),
                            0.45f to OzColors.Surface,
                            1f to OzColors.Surface,
                        ),
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (isLight) 0.55f else 0.16f), Color.Transparent),
                        ),
                        shape = panelShape,
                    )
                    // Taps inside the panel must not reach the backdrop.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(if (compact) 14.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
            ) {
                OzGameMenuHeader(game, preferences, displayTitle, visual.accent, visual.shortLabel, compact)
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                ) {
                    actions.forEachIndexed { index, action ->
                        OzGameMenuRow(
                            action = action,
                            accent = visual.accent,
                            primary = index == 0,
                            compact = compact,
                            modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        )
                    }
                }
                if (!compact) {
                    Text(
                        MENU_HINT,
                        style = OzTypography.meta,
                        color = OzColors.TextSecondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
    }
}

private const val MENU_HINT = "A elegir  ·  B cerrar"

@Composable
private fun OzGameMenuHeader(
    game: GameEntity,
    preferences: AppPreferences,
    displayTitle: String,
    accent: Color,
    consoleLabel: String,
    compact: Boolean,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val candidates = remember(game.id, game.title, game.thumbnailRepo) { ArtworkResolver.candidates(context, preferences, game) }
    val local = !game.contentUri.isNullOrBlank()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(if (compact) 56.dp else 76.dp)
                .clip(RoundedCornerShape(12.dp))
                .ozPlasticCase(focused = false, corner = 12.dp),
        ) {
            OzCoverImage(
                candidates = candidates,
                title = game.title,
                systemId = game.systemId,
                contentScale = ContentScale.Crop,
                adaptiveBlur = false,
                showTitleOnFallback = false,
                consoleCardOnFallback = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)) {
            Text(
                displayTitle,
                style = OzTypography.section.copy(fontSize = if (compact) 16.sp else 18.sp),
                color = OzColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    consoleLabel,
                    style = OzTypography.meta.copy(fontSize = 11.sp),
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    listOfNotNull(game.year?.toString(), if (local) "En tu teléfono" else "Sin descargar").joinToString(" · "),
                    style = OzTypography.meta,
                    color = OzColors.TextSecondary,
                    maxLines = 1,
                )
            }
            if (compact) Text(MENU_HINT, style = OzTypography.meta, color = OzColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun OzGameMenuRow(
    action: OzGameMenuAction,
    accent: Color,
    primary: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val rest = if (primary) {
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f)))
    } else {
        Brush.horizontalGradient(listOf(OzColors.SurfaceElevated, OzColors.SurfaceElevated.copy(alpha = 0.72f)))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .ozFocusHalo(ozFocusProgress(focused, "oz-game-menu-${action.id}"), corner = 14.dp, accent = accent, scale = 1.02f, lift = 1.dp, glow = 10.dp)
            .clip(shape)
            .background(rest)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = action.onClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 9.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            action.title,
            style = OzTypography.cardTitle,
            color = if (focused) OzColors.TextPrimary else OzColors.TextPrimary.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // On a short landscape screen only the first action keeps its explanation.
        if (!compact || primary) Text(
            action.detail,
            style = OzTypography.meta,
            color = OzColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
