package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.data.CollectionKind
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

@Composable
fun OzCollectionPicker(
    game: GameEntity,
    viewModel: OzViewModel,
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val summaries by viewModel.collectionSummaries.collectAsStateWithLifecycle()
    val manualCollections = remember(summaries) {
        summaries.filter { it.collection.collectionKind == CollectionKind.MANUAL }
    }
    var memberIds by remember(game.id, manualCollections) {
        mutableStateOf(
            manualCollections
                .filter { summary -> summary.covers.any { it.id == game.id } }
                .map { it.collection.id }
                .toSet(),
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .widthIn(min = 290.dp, max = 380.dp)
                .fillMaxWidth(0.9f)
                .heightIn(max = 380.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(OzColors.PanelRaised)
                .padding(20.dp),
        ) {
            Text(
                "AÑADIR A COLECCIÓN",
                style = OzTypography.section,
                color = OzColors.TextPrimary,
            )
            Text(
                game.title.uppercase(),
                style = OzTypography.meta,
                color = OzColors.AccentPrimary,
                maxLines = 1,
            )

            Spacer(Modifier.height(14.dp))

            if (manualCollections.isEmpty()) {
                Text(
                    "No tienes colecciones personales. Créalas en la pantalla de Colecciones.",
                    style = OzTypography.body,
                    color = OzColors.TextSecondary,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(manualCollections, key = { it.collection.id }) { summary ->
                        val included = summary.collection.id in memberIds
                        CollectionSelectItem(
                            name = summary.collection.name,
                            included = included,
                            onClick = {
                                viewModel.toggleCollection(summary.collection.id, game.id)
                                memberIds = if (included) memberIds - summary.collection.id else memberIds + summary.collection.id
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OzHudButton(
                    text = "Listo",
                    primary = true,
                    compact = true,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun CollectionSelectItem(
    name: String,
    included: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val progress = ozFocusProgress(focused, "col-pick-item")
    Row(
        Modifier
            .fillMaxWidth()
            .ozFocusHalo(progress = progress, corner = 12.dp, scale = 1.02f, lift = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    included -> OzColors.AccentPrimary.copy(alpha = if (OzColors.isLightTheme) 0.14f else 0.20f)
                    focused -> OzColors.SurfaceElevated
                    else -> OzColors.Surface
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, style = OzTypography.body, color = OzColors.TextPrimary, modifier = Modifier.weight(1f))
        if (included) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Incluido",
                tint = OzColors.AccentPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
