package cl.gakuto.kizuna.ui.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ftp.FtpTransferJob
import cl.gakuto.kizuna.ftp.FtpTransferState
import cl.gakuto.kizuna.ui.compose.CatalogPreparationUi
import cl.gakuto.kizuna.ui.compose.CollectionArtworkSyncUi
import cl.gakuto.kizuna.ui.compose.CollectionDownloadUi
import cl.gakuto.kizuna.ui.compose.domain.HubSseActivity
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/**
 * Sleek, borderless floating activity pill rendered ONLY when downloads, cover syncs,
 * translations, catalog indexing, or FTP transfers are actively running (0dp when idle).
 */
@Composable
fun OzActivityFloatingSheet(
    downloadUi: CollectionDownloadUi,
    artworkSyncUi: CollectionArtworkSyncUi,
    ftpJobs: List<FtpTransferJob>,
    isApplyingPatch: Boolean,
    catalogPreparation: CatalogPreparationUi,
    pcHubSseConnected: Boolean,
    latestHubEvent: HubSseActivity?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenFtpModal: () -> Unit,
    inlineDownloads: Map<String, cl.gakuto.kizuna.ui.compose.InlineDownloadUi> = emptyMap(),
    onOpenGame: (String) -> Unit = {},
    onCancelInlineDownload: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeInline = remember(inlineDownloads) {
        inlineDownloads.values.filter { it.active }
    }
    // Finished sends stay here (with their result) until cleared in the FTP screen, so a
    // failure is never lost when the send dialog is closed.
    val activeFtp = remember(ftpJobs) {
        ftpJobs.filter { it.state != FtpTransferState.CANCELLED }
    }
    val hasActiveWork = activeInline.isNotEmpty() ||
        downloadUi.running ||
        artworkSyncUi.running ||
        activeFtp.isNotEmpty() ||
        isApplyingPatch ||
        catalogPreparation.running

    if (!hasActiveWork) return

    val (summaryText, overallProgress) = when {
        activeInline.isNotEmpty() -> {
            val first = activeInline.first()
            val pct = if (first.total > 0L) ((first.downloaded * 100L) / first.total).toInt().coerceIn(0, 100) else null
            val speed = if (first.bytesPerSecond > 0L) {
                val kb = first.bytesPerSecond / 1024.0
                if (kb >= 1024.0) String.format(java.util.Locale.US, "%.1f MB/s", kb / 1024.0) else "${kb.toInt()} KB/s"
            } else ""
            val extra = if (activeInline.size > 1) " (+${activeInline.size - 1} en cola)" else ""
            val pctText = pct?.let { " · $it%" } ?: ""
            val speedText = if (speed.isNotBlank()) " · $speed" else ""
            val label = first.gameTitle.ifBlank { "tu juego" }
            "Preparando $label$pctText$speedText$extra" to ((pct ?: 15) / 100f)
        }
        downloadUi.running -> {
            val p = if (downloadUi.total > 0) downloadUi.completed.toFloat() / downloadUi.total else 0.25f
            "Preparando ${downloadUi.gameTitle} (${downloadUi.completed}/${downloadUi.total})" to p
        }
        artworkSyncUi.running -> {
            val p = if (artworkSyncUi.total > 0) artworkSyncUi.completed.toFloat() / artworkSyncUi.total else 0.25f
            "Sincronizando carátulas (${artworkSyncUi.completed}/${artworkSyncUi.total})" to p
        }
        isApplyingPatch -> "Aplicando traducción…" to 0.5f
        activeFtp.isNotEmpty() -> {
            val first = activeFtp.first()
            if (first.state == FtpTransferState.QUEUED || first.state == FtpTransferState.UPLOADING) {
                "FTP → ${first.targetName}: ${first.title} (${first.progressPct}%)" to (first.progressPct / 100f)
            } else {
                "FTP → ${first.targetName}: ${first.message}" to 1f
            }
        }
        else -> {
            val p = if (catalogPreparation.totalSystems > 0) {
                catalogPreparation.readySystems.toFloat() / catalogPreparation.totalSystems
            } else 0.25f
            "Actualizando catálogo (${catalogPreparation.readySystems}/${catalogPreparation.totalSystems})" to p
        }
    }

    var focused by remember { mutableStateOf(false) }
    val shape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val isLight = OzColors.isLightTheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .then(
                if (focused) Modifier.ozNeonGlow(OzColors.AccentPrimary, radius = 12.dp, alpha = if (isLight) 0.22f else 0.34f) else Modifier,
            )
            .clip(shape)
            .background(
                if (isLight) OzColors.Surface.copy(alpha = 0.96f)
                else OzColors.SurfaceElevated.copy(alpha = 0.96f),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(interactionSource = interactionSource, indication = null, onClick = onToggleExpanded)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(OzColors.AccentPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = OzColors.AccentPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = summaryText,
                    style = OzTypography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = OzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                contentDescription = if (expanded) "Contraer" else "Ver detalle",
                tint = OzColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }

        // Sleek integrated 3dp progress rail along the bottom edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(OzColors.Bg.copy(alpha = 0.45f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(overallProgress.coerceIn(0.06f, 1f))
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(OzColors.AccentPrimary, OzColors.AccentSecondary),
                        ),
                    ),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                activeInline.forEach { item ->
                    val prog = if (item.total > 0L) (item.downloaded.toFloat() / item.total.toFloat()).coerceIn(0f, 1f) else 0.18f
                    val pct = if (item.total > 0L) "${((item.downloaded * 100L) / item.total).toInt().coerceIn(0, 100)}%" else "…"
                    val speed = if (item.bytesPerSecond > 0L) {
                        val kb = item.bytesPerSecond / 1024.0
                        if (kb >= 1024.0) String.format(java.util.Locale.US, " · %.1f MB/s", kb / 1024.0) else " · ${kb.toInt()} KB/s"
                    } else ""
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGame(item.gameId) },
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ActivityProgressRow(
                            title = item.gameTitle.ifBlank { "Preparando tu juego" },
                            subtitle = "${OzDownloadCopy.friendlyStage(item.stage)} ($pct$speed)",
                            progress = prog,
                            accent = OzColors.AccentPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OzHudButton(
                                text = "Ver juego",
                                primary = false,
                                compact = true,
                                onClick = { onOpenGame(item.gameId) },
                                modifier = Modifier.weight(1f),
                            )
                            OzHudButton(
                                text = "Cancelar",
                                primary = false,
                                compact = true,
                                onClick = { onCancelInlineDownload(item.gameId) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (downloadUi.running) {
                    val prog = if (downloadUi.total > 0) downloadUi.completed.toFloat() / downloadUi.total else 0f
                    ActivityProgressRow(
                        title = "Descarga: ${downloadUi.gameTitle}",
                        subtitle = "${OzDownloadCopy.friendlyStage(downloadUi.stage)} · ${downloadUi.completed}/${downloadUi.total}",
                        progress = prog,
                        accent = OzColors.AccentPrimary,
                    )
                }
                if (artworkSyncUi.running) {
                    val prog = if (artworkSyncUi.total > 0) artworkSyncUi.completed.toFloat() / artworkSyncUi.total else 0f
                    ActivityProgressRow(
                        title = artworkSyncUi.gameTitle.ifBlank { "Sincronizando carátulas" },
                        subtitle = "${artworkSyncUi.resolved} actualizadas · ${artworkSyncUi.completed}/${artworkSyncUi.total}",
                        progress = prog,
                        accent = OzColors.AccentPrimary,
                    )
                }
                if (isApplyingPatch) {
                    Text("Aplicando parche de traducción…", style = OzTypography.meta, color = OzColors.AccentPrimary)
                }
                if (catalogPreparation.running) {
                    val prog = if (catalogPreparation.totalSystems > 0) {
                        catalogPreparation.readySystems.toFloat() / catalogPreparation.totalSystems
                    } else 0f
                    ActivityProgressRow(
                        title = "Catálogo: ${catalogPreparation.currentSystem}",
                        subtitle = "${catalogPreparation.readySystems}/${catalogPreparation.totalSystems} sistemas",
                        progress = prog,
                        accent = OzColors.AccentPrimary,
                    )
                }
                activeFtp.take(3).forEach { job ->
                    ActivityProgressRow(
                        title = "FTP · ${job.title} → ${job.targetName}",
                        subtitle = "${job.message} (${job.progressPct}%)",
                        progress = (job.progressPct / 100f).coerceIn(0f, 1f),
                        accent = if (job.state == FtpTransferState.ERROR || job.state == FtpTransferState.UNVERIFIED) OzColors.Warning else OzColors.AccentSecondary,
                    )
                }
                if (ftpJobs.isNotEmpty()) {
                    OzHudButton(
                        text = "Abrir monitor FTP",
                        primary = false,
                        compact = true,
                        onClick = onOpenFtpModal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityProgressRow(
    title: String,
    subtitle: String,
    progress: Float,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = OzTypography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = OzColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(OzColors.Bg.copy(alpha = 0.55f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
        }
        Text(subtitle, style = OzTypography.body.copy(fontSize = 11.sp), color = OzColors.TextSecondary, maxLines = 1)
    }
}
