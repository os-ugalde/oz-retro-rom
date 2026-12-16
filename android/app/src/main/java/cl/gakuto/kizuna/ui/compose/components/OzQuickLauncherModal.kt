package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.data.AppThemePreset
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.launch.RetroShaderPreset
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver
import cl.gakuto.kizuna.util.CatalogFilters

/**
 * Global Quick-Launcher (`SELECT` on gamepad).
 * Styled with OZ's native rounded sheet/panel language matching [OzGameMenu] — no sharp octagonal dialog.
 */
@Composable
fun OzQuickLauncherModal(
    visible: Boolean,
    viewModel: OzViewModel,
    onDismiss: () -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onOpenGameDetail: (String) -> Unit,
) {
    if (!visible) return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isLight = OzColors.isLightTheme
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val local by viewModel.local.collectAsStateWithLifecycle()
    val inlineDownloads by viewModel.inlineDownloads.collectAsStateWithLifecycle()
    val activeDownload = inlineDownloads.values.firstOrNull { it.active }
    val themePreset by viewModel.appThemePreset.collectAsStateWithLifecycle()
    var shaderPreset by remember(visible) { mutableStateOf(viewModel.preferences.retroShaderPreset) }
    var query by remember { mutableStateOf("") }

    val gamesPool = remember(recent, local, query) {
        val base = (recent + local).distinctBy { it.id }
        val needle = query.trim().lowercase()
        if (needle.isBlank()) base.take(5)
        else {
            base.filter {
                CatalogFilters.displayTitle(it.title).lowercase().contains(needle) ||
                    it.platform.lowercase().contains(needle)
            }.take(8)
        }
    }

    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isLight) 0.38f else 0.64f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.Escape || event.key == Key.ButtonSelect)
                    ) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                },
        ) {
            val sidePanel = maxWidth > maxHeight && maxWidth >= 600.dp
            val panelShape = if (sidePanel) RoundedCornerShape(22.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            AnimatedVisibility(
                visibleState = appear,
                enter = fadeIn(tween(160)) + if (sidePanel) slideInHorizontally(tween(220)) { it / 3 } else slideInVertically(tween(240)) { it / 2 },
                modifier = if (sidePanel) {
                    Modifier.align(Alignment.CenterEnd).padding(16.dp).width(420.dp)
                } else {
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                },
            ) {
                Column(
                    modifier = Modifier
                        .clip(panelShape)
                        .background(OzColors.PanelRaised)
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isLight) 0.45f else 0.16f),
                                    OzColors.AccentPrimary.copy(alpha = 0.24f),
                                ),
                            ),
                            panelShape,
                        )
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Lanzador rápido",
                                style = OzTypography.section.copy(fontSize = 16.sp),
                                color = OzColors.TextPrimary,
                            )
                            Text(
                                text = "SELECT o B para cerrar",
                                style = OzTypography.meta.copy(fontSize = 11.sp),
                                color = OzColors.TextSecondary,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = OzColors.TextSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OzHudChip(
                            label = "Tema: ${themePreset.label}",
                            selected = true,
                            compact = true,
                            onClick = {
                                OzHaptics.tickFocus(haptic)
                                val all = AppThemePreset.entries
                                val next = all[(all.indexOf(themePreset) + 1) % all.size]
                                viewModel.setAppThemePreset(next)
                            },
                        )
                        OzHudChip(
                            label = "Shader: ${shaderPreset.label}",
                            selected = false,
                            compact = true,
                            onClick = {
                                OzHaptics.tickFocus(haptic)
                                val all = RetroShaderPreset.entries
                                val next = all[(all.indexOf(shaderPreset) + 1) % all.size]
                                shaderPreset = next
                                viewModel.preferences.retroShaderPreset = next
                            },
                        )
                    }

                    if (activeDownload != null) {
                        val pctLabel = if (activeDownload.total > 0L) {
                            "${((activeDownload.downloaded * 100L) / activeDownload.total).toInt().coerceIn(0, 100)}% · "
                        } else {
                            ""
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OzColors.AccentPrimary.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Downloading, contentDescription = null, tint = OzColors.AccentPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${activeDownload.gameTitle}: $pctLabel${activeDownload.stage}",
                                style = OzTypography.meta.copy(fontSize = 11.sp),
                                color = OzColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    OzHudSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Buscar en tu bóveda o recientes…",
                        onClear = if (query.isNotBlank()) ({ query = "" }) else null,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (gamesPool.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (query.isBlank()) "Aún no hay juegos recientes ni en bóveda." else "Sin coincidencias para \"$query\".",
                                style = OzTypography.body,
                                color = OzColors.TextSecondary,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
                        ) {
                            items(gamesPool, key = { it.id }) { game ->
                                val console = remember(game.systemId) { ConsolePalette.forSystem(game.systemId) }
                                val cands = remember(game.id, game.title, game.thumbnailRepo) {
                                    ArtworkResolver.tileCandidates(context, viewModel.preferences, game)
                                }
                                var focused by remember { mutableStateOf(false) }
                                val focusProgress = ozFocusProgress(focused, "quick-launcher-row")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .ozFocusHalo(
                                            progress = focusProgress,
                                            corner = 12.dp,
                                            accent = console.accent,
                                            scale = 1.02f,
                                            lift = 1.dp,
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(OzColors.SurfaceElevated.copy(alpha = 0.72f))
                                        .onFocusChanged { focused = it.hasFocus }
                                        .clickable {
                                            OzHaptics.pressConfirm(haptic)
                                            onDismiss()
                                            onPlayGame(game)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OzCoverImage(
                                        candidates = cands,
                                        title = game.title,
                                        systemId = game.systemId,
                                        contentScale = ContentScale.Crop,
                                        adaptiveBlur = false,
                                        showTitleOnFallback = false,
                                        consoleCardOnFallback = true,
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = CatalogFilters.displayTitle(game.title),
                                            style = OzTypography.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = OzColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val playtimeLabel = formatPlaytimeShort(game.playtimeSeconds, game.sessionCount)
                                        Text(
                                            text = if (playtimeLabel != null) "${console.shortLabel} · $playtimeLabel" else console.fullName,
                                            style = OzTypography.meta.copy(fontSize = 11.sp),
                                            color = OzColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenGameDetail(game.id)
                                        },
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Ver ficha",
                                            tint = OzColors.TextSecondary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            OzHaptics.pressConfirm(haptic)
                                            onDismiss()
                                            onPlayGame(game)
                                        },
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Jugar", tint = console.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatPlaytimeShort(seconds: Long, sessions: Int): String? {
    if (seconds <= 0L && sessions <= 0) return null
    val mins = (seconds / 60L).toInt()
    val hours = mins / 60
    val remMins = mins % 60
    val timeText = when {
        hours > 0 -> "${hours}h ${remMins}m"
        mins > 0 -> "${mins}m"
        else -> "<1m"
    }
    return if (sessions > 0) "$timeText · $sessions ${if (sessions == 1) "sesión" else "sesiones"}" else timeText
}
