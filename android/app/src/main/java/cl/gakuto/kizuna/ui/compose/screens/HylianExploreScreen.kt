package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.theme.OzColors

/**
 * Console destination 2 ("Explorar"): direct, frameless entry into Sagas.
 */
@Composable
fun HylianExploreScreen(
    viewModel: OzViewModel,
    onOpenSaga: (String) -> Unit,
    onOpenSystemCollection: (String) -> Unit,
    onOpenFullCatalog: () -> Unit,
    onOpenFullLibrary: () -> Unit,
) {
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
