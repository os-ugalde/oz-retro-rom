package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.gakuto.kizuna.catalog.GameDescriptions
import cl.gakuto.kizuna.catalog.GameMood
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.ConsoleBadge
import cl.gakuto.kizuna.ui.compose.components.OzButtonTone
import cl.gakuto.kizuna.ui.compose.components.OzCoverImage
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.ozFocusHalo
import cl.gakuto.kizuna.ui.compose.components.ozFocusProgress
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.util.ArtworkResolver

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPickerDialog(
    visible: Boolean,
    viewModel: OzViewModel,
    onDismiss: () -> Unit,
    onPlayGame: (GameEntity) -> Unit,
    onOpenGameDetail: (String) -> Unit,
) {
    if (!visible) return

    var selectedMood by remember { mutableStateOf(GameMood.QUICK) }
    var rollOffset by remember { mutableIntStateOf(0) }
    val picks by viewModel.moodPicks.collectAsState()

    LaunchedEffect(visible, selectedMood, rollOffset) {
        if (visible) {
            viewModel.rollMoodPicks(selectedMood, rollOffset)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isWide = maxWidth >= 680.dp
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OzColors.Panel,
                modifier = Modifier
                    .fillMaxWidth(if (isWide) 0.90f else 1f)
                    .heightIn(max = if (isWide) (maxHeight - 16.dp).coerceAtLeast(260.dp) else 620.dp),
            ) {
                Column(modifier = Modifier.padding(if (isWide) 14.dp else 18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("¿Qué juego hoy?", style = OzTypography.hero, color = OzColors.TextPrimary)
                            Text(
                                "Recomendaciones rápidas según tu humor y bóveda local.",
                                style = OzTypography.meta,
                                color = OzColors.TextSecondary,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = OzColors.TextSecondary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameMood.entries.forEach { mood ->
                            val selected = mood == selectedMood
                            OzHudChip(
                                label = mood.label,
                                selected = selected,
                                compact = true,
                                onClick = {
                                    selectedMood = mood
                                    rollOffset = 0
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val moodIcon = when (selectedMood) {
                                GameMood.QUICK -> Icons.Rounded.Bolt
                                GameMood.ADVENTURE -> Icons.Rounded.Explore
                                GameMood.ACTION -> Icons.Rounded.LocalFireDepartment
                                GameMood.HIDDEN_GEM -> Icons.Rounded.AutoAwesome
                            }
                            Icon(moodIcon, contentDescription = null, tint = OzColors.AccentPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                "Modo: ${selectedMood.durationHint}",
                                style = OzTypography.meta,
                                color = OzColors.TextSecondary,
                            )
                        }
                        OzHudButton(
                            text = "Otro giro",
                            leadingVector = Icons.Rounded.Casino,
                            primary = false,
                            compact = true,
                            tone = OzButtonTone.TONAL,
                            onClick = { rollOffset += 1 },
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (picks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Descarga o prepara el catálogo para obtener sugerencias.",
                                style = OzTypography.body,
                                color = OzColors.TextSecondary,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (isWide) 2 else 1),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            items(picks, key = { it.id }) { game ->
                                MoodPickCard(
                                    game = game,
                                    viewModel = viewModel,
                                    onPlay = {
                                        onDismiss()
                                        onPlayGame(game)
                                    },
                                    onOpenDetail = {
                                        onDismiss()
                                        onOpenGameDetail(game.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodPickCard(
    game: GameEntity,
    viewModel: OzViewModel,
    onPlay: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val context = LocalContext.current
    val isLight = OzColors.isLightTheme
    val console = remember(game.systemId, isLight) { ConsolePalette.forSystem(game.systemId, isLightTheme = isLight) }
    val artwork = remember(game.id, game.title, game.thumbnailRepo) {
        ArtworkResolver.candidates(context, viewModel.preferences, game).firstOrNull()
    }
    val synopsisPreview = remember(game.id, game.title) {
        GameDescriptions.lookupCurated(game.title) ?: GameDescriptions.synthesizeFallback(game)
    }
    val isLocal = !game.contentUri.isNullOrBlank()

    val candidates = remember(game.id, game.title, game.thumbnailRepo) {
        ArtworkResolver.candidates(context, viewModel.preferences, game)
    }
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, "mood-pick-focus")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (focused) OzColors.SurfaceElevated else OzColors.PanelRaised,
        modifier = Modifier
            .fillMaxWidth()
            .ozFocusHalo(progress = progress, corner = 14.dp, accent = console.accent, scale = 1.02f, lift = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onOpenDetail),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 60.dp, height = 78.dp)
                    .clip(RoundedCornerShape(10.dp)),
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
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    game.title,
                    style = OzTypography.cardTitle,
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsoleBadge(systemId = game.systemId)
                    Text(
                        if (isLocal) "Listo local" else "Descarga + RetroArch",
                        style = OzTypography.meta,
                        color = if (isLocal) OzColors.Positive else OzColors.Cyan,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    synopsisPreview,
                    style = OzTypography.meta,
                    color = OzColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OzHudButton(
                        text = "Jugar ahora",
                        leadingVector = Icons.Rounded.PlayArrow,
                        primary = true,
                        compact = true,
                        onClick = onPlay,
                    )
                    OzHudButton(
                        text = "Ficha",
                        primary = false,
                        compact = true,
                        onClick = onOpenDetail,
                    )
                }
            }
        }
    }
}
