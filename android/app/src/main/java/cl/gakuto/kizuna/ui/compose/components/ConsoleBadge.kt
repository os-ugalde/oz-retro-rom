package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.theme.ConsolePalette
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzShapes
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

@Composable
fun ConsoleBadge(
    systemId: String?,
    modifier: Modifier = Modifier,
) {
    val isLight = OzColors.isLightTheme
    val visual = remember(systemId, isLight) { ConsolePalette.forSystem(systemId, isLightTheme = isLight) }
    Text(
        text = visual.shortLabel,
        style = OzTypography.meta.copy(fontSize = 10.sp),
        color = visual.accent,
        modifier = modifier
            .clip(OzShapes.pill)
            .background(visual.badgeBg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
