package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/**
 * One collection's games, backed by the collection's own paged query.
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg)
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = OzColors.TextPrimary,
                )
            }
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

        val loading = games.loadState.refresh is LoadState.Loading
        if (games.itemCount == 0) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (loading) "Cargando…" else "Esta colección no tiene juegos.",
                    style = OzTypography.body,
                    color = OzColors.TextSecondary,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 130.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(games.itemCount) { idx ->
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
