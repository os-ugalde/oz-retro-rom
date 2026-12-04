package cl.gakuto.kizuna.ui.compose.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.ftp.FtpTargetConfig
import cl.gakuto.kizuna.ftp.FtpTransferJob
import cl.gakuto.kizuna.ftp.FtpTransferState
import cl.gakuto.kizuna.hub.GameVaultHubClient
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.components.ConsoleBadge
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudChip
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.launch

@Composable
private fun OzModalHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = OzTypography.section.copy(fontSize = 16.sp), color = OzColors.TextPrimary)
            Text(
                subtitle,
                style = OzTypography.bodyMedium.copy(fontSize = 12.sp),
                color = OzColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(OzColors.SurfaceElevated)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar",
                tint = OzColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun FtpSendDialog(
    game: GameEntity,
    viewModel: OzViewModel,
    usePatched: Boolean,
    onDismiss: () -> Unit,
) {
    val targets by viewModel.ftpTargets.collectAsState()
    val jobs by viewModel.ftpJobs.collectAsState()
    val modalShape = remember { RoundedCornerShape(18.dp) }
    val itemShape = remember { RoundedCornerShape(14.dp) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .clip(modalShape)
                .background(OzColors.Surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OzModalHeader(
                title = "Enviar por FTP",
                subtitle = game.title,
                onDismiss = onDismiss,
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(targets, key = { it.id }) { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(OzColors.SurfaceElevated)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(target.name, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
                            Text(
                                "${target.host}:${target.port} → ${target.resolveRemoteDir(game.systemId)}",
                                style = OzTypography.meta,
                                color = OzColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        OzHudButton(
                            text = "Enviar",
                            leadingVector = Icons.Rounded.CloudUpload,
                            primary = true,
                            compact = true,
                            onClick = { viewModel.sendGameViaFtp(game, target, usePatched) },
                        )
                    }
                }

                if (jobs.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("COLA EN SEGUNDO PLANO", style = OzTypography.hudTag, color = OzColors.AccentPrimary)
                    }
                    items(jobs.take(5), key = { it.jobId }) { job ->
                        FtpJobProgressRow(job)
                    }
                }
            }
        }
    }
}

@Composable
fun FtpJobProgressRow(job: FtpTransferJob) {
    val color = when (job.state) {
        FtpTransferState.COMPLETE -> OzColors.Positive
        FtpTransferState.ERROR -> OzColors.Error
        FtpTransferState.CANCELLED -> OzColors.Warning
        FtpTransferState.UPLOADING -> OzColors.AccentPrimary
        FtpTransferState.QUEUED -> OzColors.AccentSecondary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OzColors.SurfaceElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${job.title} → ${job.targetName}",
                style = OzTypography.meta,
                color = OzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("${job.progressPct}%", style = OzTypography.meta, color = color)
        }
        LinearProgressIndicator(
            progress = { (job.progressPct / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = OzColors.Bg.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                job.message,
                style = OzTypography.meta,
                color = OzColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (job.state == FtpTransferState.QUEUED || job.state == FtpTransferState.UPLOADING) {
                OzHudButton(
                    text = "Cancelar",
                    primary = false,
                    compact = true,
                    onClick = { cl.gakuto.kizuna.ftp.FtpBackgroundManager.cancelTransfer(job.jobId) },
                )
            }
        }
    }
}

@Composable
fun FtpConfigModal(
    viewModel: OzViewModel,
    onDismiss: () -> Unit,
) {
    val savedTargets by viewModel.ftpTargets.collectAsState()
    var editable by remember(savedTargets) { mutableStateOf(savedTargets) }
    val modalShape = remember { RoundedCornerShape(18.dp) }
    val cardShape = remember { RoundedCornerShape(14.dp) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .clip(modalShape)
                .background(OzColors.Surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OzModalHeader(
                title = "Consolas FTP",
                subtitle = "PS4 EmuSuNi · PS3 webMAN · Switch ftpd/DBI",
                onDismiss = onDismiss,
            )

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(editable.size) { index ->
                    val item = editable[index]
                    val updateItem: (FtpTargetConfig) -> Unit = { updated ->
                        editable = editable.toMutableList().also { it[index] = updated }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(OzColors.SurfaceElevated)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = OzColors.AccentPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(item.name, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
                            }
                            OzHudButton(
                                text = "Probar",
                                primary = false,
                                compact = true,
                                onClick = { viewModel.testFtpTarget(item) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModalTextField(
                                value = item.host,
                                onValueChange = { updateItem(item.copy(host = it)) },
                                label = "IP / Host",
                                modifier = Modifier.weight(0.68f),
                            )
                            ModalTextField(
                                value = item.port.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter { it.isDigit() }.toIntOrNull()
                                    if (parsed != null) updateItem(item.copy(port = parsed.coerceIn(1, 65535)))
                                },
                                label = "Puerto",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(0.32f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModalTextField(
                                value = item.username,
                                onValueChange = { updateItem(item.copy(username = it)) },
                                label = "Usuario",
                                modifier = Modifier.weight(0.5f),
                            )
                            ModalTextField(
                                value = item.password,
                                onValueChange = { updateItem(item.copy(password = it)) },
                                label = "Clave",
                                modifier = Modifier.weight(0.5f),
                            )
                        }
                        ModalTextField(
                            value = item.basePath,
                            onValueChange = { updateItem(item.copy(basePath = it)) },
                            label = "Carpeta base ROMs (EmuELEC por defecto)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModalTextField(
                                value = item.overrideFor("ps1"),
                                onValueChange = { updateItem(item.withConsoleOverride("ps1", it)) },
                                label = "Ruta PS1 (ej. data/duckstation/games)",
                                modifier = Modifier.weight(0.5f),
                            )
                            ModalTextField(
                                value = item.overrideFor("dreamcast"),
                                onValueChange = { updateItem(item.withConsoleOverride("dreamcast", it)) },
                                label = "Ruta Dreamcast (ej. data/resonance/games)",
                                modifier = Modifier.weight(0.5f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OzHudButton(
                                text = "EmuELEC",
                                primary = false,
                                compact = true,
                                onClick = {
                                    updateItem(
                                        item.copy(
                                            basePath = FtpTargetConfig.EMUELEC_DEFAULT_BASE,
                                            pathOverrides = emptyMap(),
                                        )
                                            .withConsoleOverride("ps1", "${FtpTargetConfig.EMUELEC_DEFAULT_BASE}/psx")
                                            .withConsoleOverride("dreamcast", "${FtpTargetConfig.EMUELEC_DEFAULT_BASE}/dreamcast"),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            OzHudButton(
                                text = "PS1 → DuckStation",
                                primary = false,
                                compact = true,
                                onClick = { updateItem(item.withConsoleOverride("ps1", FtpTargetConfig.DUCKSTATION_PS1_PATH)) },
                                modifier = Modifier.weight(1f),
                            )
                            OzHudButton(
                                text = "DC → Resonance",
                                primary = false,
                                compact = true,
                                onClick = { updateItem(item.withConsoleOverride("dreamcast", FtpTargetConfig.RESONANCE_DREAMCAST_PATH)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OzHudButton(
                    text = "Cancelar",
                    primary = false,
                    compact = true,
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.42f),
                )
                OzHudButton(
                    text = "Guardar cambios",
                    leadingVector = Icons.Rounded.Save,
                    primary = true,
                    compact = true,
                    onClick = {
                        viewModel.saveFtpTargets(editable)
                        onDismiss()
                    },
                    modifier = Modifier.weight(0.58f),
                )
            }
        }
    }
}

@Composable
fun PcHubModal(
    viewModel: OzViewModel,
    onDismiss: () -> Unit,
    onOpenCatalogQuery: (String) -> Unit,
) {
    val savedUrl by viewModel.pcHubUrl.collectAsState()
    val status by viewModel.pcHubStatus.collectAsState()
    val games by viewModel.pcHubGames.collectAsState()
    val discoveredHubs by viewModel.discoveredLanHubs.collectAsState()
    val isScanningLan by viewModel.isScanningLanHubs.collectAsState()
    val sseConnected by viewModel.pcHubSseConnected.collectAsState()
    val ftpTargets by viewModel.ftpTargets.collectAsState()
    var urlInput by remember(savedUrl) { mutableStateOf(savedUrl.ifBlank { "http://192.168.100.173:17894" }) }
    val savedToken by viewModel.pcHubToken.collectAsState()
    var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
    var remoteFtpMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val modalShape = remember { RoundedCornerShape(18.dp) }

    DisposableEffect(Unit) {
        viewModel.startLanHubDiscovery()
        onDispose { viewModel.stopLanHubDiscovery() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 650.dp)
                .clip(modalShape)
                .background(OzColors.Surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OzModalHeader(
                title = "Game Vault PC Hub (LAN)",
                subtitle = "Empareja tu servidor local dentro de tu Wi-Fi (RFC-1918).",
                onDismiss = onDismiss,
            )

            ModalTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = "URL LAN (ej. http://192.168.100.173:17894)",
                modifier = Modifier.fillMaxWidth(),
            )

            ModalTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = "Código de emparejamiento (web del Hub › Ajustes)",
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OzHudButton(
                    text = "Conectar y sincronizar",
                    leadingVector = Icons.Rounded.Lan,
                    primary = true,
                    compact = true,
                    onClick = {
                        viewModel.savePcHubToken(tokenInput)
                        viewModel.testAndSyncPcHub(urlInput)
                    },
                    modifier = Modifier.weight(1f),
                )
                OzHudButton(
                    text = "Guardar",
                    primary = false,
                    compact = true,
                    onClick = {
                        viewModel.savePcHubToken(tokenInput)
                        viewModel.savePcHubUrl(urlInput)
                    },
                )
            }

            if (isScanningLan || discoveredHubs.isNotEmpty() || sseConnected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (discoveredHubs.isNotEmpty()) "PC Hubs detectados en LAN (1 toque)"
                        else "Buscando PC Hubs en red local (_ozvault._tcp)…",
                        style = OzTypography.meta,
                        color = OzColors.AccentPrimary,
                    )
                    if (sseConnected) {
                        OzHudTag(text = "EN VIVO", accent = OzColors.Positive)
                    }
                }
                if (discoveredHubs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        discoveredHubs.take(3).forEach { hub ->
                            OzHudChip(
                                label = "${hub.serviceName} (${hub.host})",
                                selected = false,
                                compact = true,
                                onClick = {
                                    urlInput = hub.baseUrl
                                    viewModel.savePcHubToken(tokenInput)
                                    viewModel.pairDiscoveredHub(hub)
                                },
                            )
                        }
                    }
                }
            }

            if (status.isNotBlank()) {
                Text(status, style = OzTypography.meta, color = OzColors.AccentPrimary)
            }
            if (!remoteFtpMsg.isNullOrBlank()) {
                Text(remoteFtpMsg!!, style = OzTypography.meta, color = OzColors.Positive)
            }

            if (games.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(games.take(60), key = { it.entryId }) { remote ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OzColors.SurfaceElevated)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    remote.cleanTitle,
                                    style = OzTypography.tileTitle,
                                    color = OzColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ConsoleBadge(systemId = remote.consoleKey)
                                    if (remote.hasSpanishPatch) {
                                        OzHudTag(text = "ES", accent = OzColors.Warning)
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            val firstTarget = ftpTargets.firstOrNull()
                            if (firstTarget != null) {
                                OzHudChip(
                                    label = "PC→FTP",
                                    selected = false,
                                    compact = true,
                                    accent = OzColors.AccentSecondary,
                                    onClick = {
                                        scope.launch {
                                            remoteFtpMsg = runCatching {
                                                GameVaultHubClient.enqueueRemoteFtp(urlInput, remote.entryId, firstTarget.id)
                                                "Enviado desde PC a ${firstTarget.name}"
                                            }.getOrElse { it.message ?: "Error al encolar FTP en PC" }
                                        }
                                    },
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            OzHudChip(
                                label = "Buscar",
                                selected = false,
                                compact = true,
                                onClick = {
                                    onDismiss()
                                    onOpenCatalogQuery(remote.cleanTitle)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val container = if (OzColors.isLightTheme) OzColors.Bg else OzColors.Bg.copy(alpha = 0.65f)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = OzTypography.meta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = OzColors.AccentPrimary,
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            focusedTextColor = OzColors.TextPrimary,
            unfocusedTextColor = OzColors.TextPrimary,
            focusedLabelColor = OzColors.AccentPrimary,
            unfocusedLabelColor = OzColors.TextSecondary,
        ),
        modifier = modifier,
    )
}
