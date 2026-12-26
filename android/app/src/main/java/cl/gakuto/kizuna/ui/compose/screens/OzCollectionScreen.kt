package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.HylianGameCard
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.gridColumnsForDensity
import cl.gakuto.kizuna.ui.compose.theme.LocalOzShellLayout
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/**
 * One collection's games, aligned with OzLibraryScreen (responsive grid, error state, gamepad focus).
 */
@Composable
fun OzCollectionScreen(
    viewModel: OzViewModel,
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
    onStartGameMenu: (GameEntity) -> Unit,
) {
    val summary by viewModel.selectedCollection.collectAsStateWithLifecycle()
    val games = viewModel.collectionGames.collectAsLazyPagingItems()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteIds = remember(favorites) { favorites.mapTo(hashSetOf()) { it.id } }
    val shellLayout = LocalOzShellLayout.current
    val density by viewModel.gameGridDensity.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg)
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OzHudButton(
                text = "Volver",
                leadingVector = Icons.AutoMirrored.Rounded.ArrowBack,
                onClick = onBack,
                primary = false,
                compact = true,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = summary?.collection?.name ?: "Colección",
                    style = OzTypography.section.copy(fontSize = 16.sp),
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                summary?.let {
                    Text(
                        text = "${it.gameCount} juegos · ${it.localCount} en tu bóveda",
                        style = OzTypography.meta.copy(fontSize = 11.sp),
                        color = OzColors.TextSecondary,
                    )
                }
            }
        }

        val refreshState = games.loadState.refresh
        when {
            refreshState is LoadState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "No pudimos cargar esta colección.",
                            style = OzTypography.body,
                            color = OzColors.Error,
                        )
                        OzHudButton(
                            text = "Reintentar",
                            onClick = { games.retry() },
                            primary = false,
                            compact = true,
                        )
                    }
                }
            }
            games.itemCount == 0 -> {
                val loading = refreshState is LoadState.Loading
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (loading) "Cargando…" else "Esta colección no tiene juegos.",
                        style = OzTypography.body,
                        color = OzColors.TextSecondary,
                    )
                }
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val wide = shellLayout != cl.gakuto.kizuna.ui.compose.theme.OzShellLayout.PORTRAIT_PHONE
                    val cols = gridColumnsForDensity(
                        density = density,
                        wide = wide,
                        maxWidthDp = maxWidth.value,
                        shellLayout = shellLayout,
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            count = games.itemCount,
                            key = { idx -> games.peek(idx)?.id ?: "col-slot-$idx" },
                        ) { idx ->
                            val game = games[idx]
                            if (game != null) {
                                HylianGameCard(
                                    game = game,
                                    preferences = viewModel.preferences,
                                    isFavorite = game.id in favoriteIds,
                                    onToggleFavorite = { viewModel.toggleFavorite(game.id) },
                                    onOpen = { onOpenGame(game.id) },
                                    onStart = { onStartGameMenu(game) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
