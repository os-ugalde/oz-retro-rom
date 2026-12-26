package cl.gakuto.kizuna.ui.compose.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

data class OzAchievementToastUi(
    val title: String,
    val points: Int,
    val gameTitle: String,
    val badgeUrl: String? = null,
    val hardcore: Boolean = true,
)

/**
 * Console-style floating RetroAchievements Trophy Toast displayed over gameplay when an achievement unlocks:
 * - Left: Glowing Trophy emblem
 * - Center: "LOGRO DESBLOQUEADO", title, and points
 * - Right: Real achievement badge artwork thumbnail
 */
@Composable
fun OzAchievementToast(
    title: String,
    points: Int,
    gameTitle: String,
    badgeUrl: String? = null,
    hardcore: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val toastShape = remember { RoundedCornerShape(16.dp) }
    val goldAccent = Color(0xFFF5B700)
    val iceCyan = Color(0xFF22D3EE)

    Row(
        modifier = modifier
            .clip(toastShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFF161D29).copy(alpha = 0.96f),
                        Color(0xFF0E131D).copy(alpha = 0.98f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        goldAccent.copy(alpha = 0.85f),
                        iceCyan.copy(alpha = 0.55f),
                    ),
                ),
                shape = toastShape,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Trophy icon on the left
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(goldAccent, Color(0xFFD97706)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Trofeo desbloqueado",
                tint = Color(0xFF0B101B),
                modifier = Modifier.size(24.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Logro desbloqueado",
                    style = OzTypography.hudTag.copy(fontSize = 11.sp, letterSpacing = 0.6.sp),
                    color = goldAccent,
                )
                if (hardcore) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(iceCyan.copy(alpha = 0.20f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "+$points PTS",
                            style = OzTypography.hudTag.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = iceCyan,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                text = title,
                style = OzTypography.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFFF8FAFC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = gameTitle,
                style = OzTypography.meta.copy(fontSize = 11.sp),
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Achievement photo/badge on the right — collapse cleanly when there is no image URL
        if (!badgeUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(badgeUrl).crossfade(120).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
