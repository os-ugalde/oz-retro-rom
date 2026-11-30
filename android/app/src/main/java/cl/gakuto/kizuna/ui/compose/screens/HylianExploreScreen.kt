package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.gakuto.kizuna.catalog.CatalogSystem
import cl.gakuto.kizuna.ui.compose.OzViewModel
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import cl.gakuto.kizuna.ui.compose.components.ConsoleBadge
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.ozHudBorderBrush
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

private enum class ExploreSegment(val label: String) {
    SAGAS("Sagas"),
    CONSOLES("Consolas"),
    MINERVA("MiNERVA"),
}

/**
 * Console destination 2 ("Explorar"):
 * - Clean segmented toggle: Sagas | Consolas (touch >= 48dp & D-Pad L2/R2)
 * - Sagas renders official libretroArt backgrounds from sagas_catalog.json
 * - Consolas launches clean platform collection or MiNERVA catalog drill-down
 */
@Composable
fun HylianExploreScreen(
    viewModel: OzViewModel,
    onOpenSaga: (String) -> Unit,
    onOpenSystemCollection: (String) -> Unit,
    onOpenFullCatalog: () -> Unit,
    onOpenFullLibrary: () -> Unit,
) {
    // Direct, frameless entry into Sagas (removed redundant Sagas / Consolas / MiNERVA top buttons)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OzColors.Bg),
    ) {
        SagasGalleryScreen(
            viewModel = viewModel,
            onSagaClick = onOpenSaga,
            onBackToCollections = {},
        )
    }
}

@Composable
private fun ConsolesExploreGrid(
    systems: List<CatalogSystem>,
    systemLocalCounts: Map<String, Int>,
    onSystemClick: (CatalogSystem) -> Unit,
    onOpenFullLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val cols = if (maxWidth >= 720.dp) 3 else 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                ConsoleExploreCard(
                    title = "Biblioteca completa",
                    subtitle = "Todas las ROMs locales",
                    badge = "LOCAL",
                    onClick = onOpenFullLibrary,
                )
            }
            items(systems, key = { it.id }) { sys ->
                val count = systemLocalCounts["system-${sys.id}"] ?: 0
                val visual = ConsolePalette.forSystem(sys.id)
                ConsoleExploreCard(
                    title = sys.name,
                    subtitle = if (count > 0) "$count locales" else sys.platform,
                    badge = visual.shortLabel,
                    systemId = sys.id,
                    onClick = { onSystemClick(sys) },
                )
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun ConsoleExploreCard(
    title: String,
    subtitle: String,
    badge: String,
    systemId: String? = null,
    onClick: () -> Unit,
) {
    var focused by remember(title) { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "console-tile-focus")
    val shape = remember { RoundedCornerShape(14.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .scale(scale)
            .clip(shape)
            .background(
                if (focused) OzColors.SurfaceElevated else OzColors.Surface,
            )
            .then(
                if (focused) Modifier.border(1.5.dp, ozHudBorderBrush(0.95f), shape) else Modifier,
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (systemId != null) {
                ConsoleBadge(systemId = systemId)
            } else {
                Text(badge, style = OzTypography.hudTag, color = OzColors.AccentPrimary)
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = OzTypography.cardTitle, color = OzColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = OzTypography.meta, color = OzColors.TextSecondary, maxLines = 1)
        }
    }
}
