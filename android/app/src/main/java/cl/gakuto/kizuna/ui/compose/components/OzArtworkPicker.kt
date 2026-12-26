package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage

@Composable
fun OzArtworkPicker(
    game: GameEntity,
    viewModel: OzViewModel,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val candidates by viewModel.artworkCandidates.collectAsStateWithLifecycle()
    val loading by viewModel.isFetchingArtwork.collectAsStateWithLifecycle()
    var selectedStyle by remember { mutableStateOf("grids") }

    LaunchedEffect(visible, selectedStyle) {
        if (visible) {
            viewModel.fetchArtworkCandidates(game, selectedStyle)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier
                .fillMaxSize()
                .background(OzColors.Bg.copy(alpha = 0.97f))
                .padding(20.dp),
        ) {
            Text(
                "SELECCIONAR ARTWORK",
                style = OzTypography.section,
                color = OzColors.TextPrimary,
            )
            Text(
                game.title.uppercase(),
                style = OzTypography.meta,
                color = OzColors.AccentPrimary,
            )

            Spacer(Modifier.height(14.dp))

            // Tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OzHudChip(label = "CARÁTULAS", selected = selectedStyle == "grids", compact = true, onClick = { selectedStyle = "grids" })
                OzHudChip(label = "ICONOS", selected = selectedStyle == "icons", compact = true, onClick = { selectedStyle = "icons" })
                OzHudChip(label = "HEROES", selected = selectedStyle == "heroes", compact = true, onClick = { selectedStyle = "heroes" })
            }

            Spacer(Modifier.height(14.dp))

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (loading) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center),
                        color = OzColors.AccentPrimary,
                    )
                } else if (candidates.isEmpty()) {
                    Text(
                        "No se encontraron alternativas para este juego.",
                        style = OzTypography.body,
                        color = OzColors.TextSecondary,
                        modifier = Modifier.align(Alignment.Center),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    val gridCols = when (selectedStyle) {
                        "heroes" -> GridCells.Adaptive(260.dp)
                        "icons" -> GridCells.Adaptive(100.dp)
                        else -> GridCells.Adaptive(140.dp)
                    }
                    LazyVerticalGrid(
                        columns = gridCols,
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(candidates, key = { it.url }) { asset ->
                            ArtworkCandidateTile(asset) {
                                viewModel.setManualArtwork(game.id, asset.url)
                                onDismiss()
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OzHudButton(text = "Volver", primary = false, compact = true, onClick = onDismiss)
                Spacer(Modifier.weight(1f))
                OzHudButton(
                    text = "Restaurar automático",
                    primary = false,
                    compact = true,
                    tone = OzButtonTone.TONAL,
                    onClick = {
                        viewModel.restoreAutomaticArtwork(game.id)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun ArtworkCandidateTile(
    asset: cl.gakuto.kizuna.launch.SteamGridDbClient.Asset,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, "oz-art-tile-focus")
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "oz-art-tile-scale")

    Box(
        Modifier
            .scale(scale)
            .ozFocusHalo(progress = progress, corner = 10.dp, scale = 1.02f, lift = 1.dp)
            .aspectRatio(if (asset.style == "icons") 1f else if (asset.style == "heroes") 2.5f else 0.7f)
            .clip(RoundedCornerShape(10.dp))
            .background(OzColors.PanelRaised)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable(),
    ) {
        AsyncImage(
            model = asset.thumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
