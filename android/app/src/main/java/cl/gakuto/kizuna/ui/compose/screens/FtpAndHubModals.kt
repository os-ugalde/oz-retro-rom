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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
    onOpenConfig: (() -> Unit)? = null,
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
                title = "Enviar a consola",
                subtitle = game.title,
                onDismiss = onDismiss,
            )

            if (targets.isEmpty()) {
                Text(
                    "Sin consolas. Agrega una en Ajustes › Enviar a consola (FTP).",
                    style = OzTypography.bodyMedium,
                    color = OzColors.TextSecondary,
                )
                if (onOpenConfig != null) {
                    OzHudButton(text = "Configurar", primary = true, compact = true, onClick = onOpenConfig)
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(targets, key = { it.id }) { target ->
                    val resolvedDefault = remember(
                        target.id,
                        target.basePath,
                        target.pathOverrides,
                        target.splitByConsole,
                        game.systemId,
                    ) {
                        if (target.isReadyFor(game.systemId)) target.resolveRemoteDir(game.systemId) else ""
                    }
                    var destinationDir by remember(target.id, game.systemId, resolvedDefault) {
                        mutableStateOf(resolvedDefault)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(OzColors.SurfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(target.name, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
                                Text(
                                    if (target.host.isBlank()) "Falta la IP. Configúrala en Ajustes."
                                    else "${target.host}:${target.port}",
                                    style = OzTypography.meta,
                                    color = if (target.host.isNotBlank()) OzColors.TextSecondary else OzColors.Warning,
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
                                enabled = target.host.isNotBlank() && destinationDir.isNotBlank(),
                                onClick = {
                                    val cleanDir = destinationDir.trim()
                                    val effectiveTarget = if (cleanDir != target.resolveRemoteDir(game.systemId)) {
                                        target.withConsoleOverride(game.systemId, cleanDir)
                                    } else {
                                        target
                                    }
                                    if (effectiveTarget != target) {
                                        viewModel.saveFtpTargets(targets.map { if (it.id == target.id) effectiveTarget else it })
                                    }
                                    viewModel.sendGameViaFtp(game, effectiveTarget, usePatched)
                                },
                            )
                        }
                        ModalTextField(
                            value = destinationDir,
                            onValueChange = { destinationDir = it },
                            label = "Carpeta de destino (respeta mayúsculas)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (jobs.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Envíos", style = OzTypography.hudTag, color = OzColors.AccentPrimary)
                    }
                    items(jobs.take(5), key = { it.jobId }) { job ->
                        FtpJobProgressRow(job)
                    }
                }
            }
        }
    }
}

/** "192.168.1.5:2121 → /data/roms/snes", or what is still missing. */
internal fun ftpSendHint(target: FtpTargetConfig, systemId: String): String = when {
    target.host.isBlank() -> "Falta la IP. Configúrala en Ajustes."
    !target.isReady && target.overrideFor(systemId).isBlank() -> "Falta elegir la carpeta de juegos."
    else -> "${target.host}:${target.port} → ${target.resolveRemoteDir(systemId)}"
}

@Composable
fun FtpJobProgressRow(job: FtpTransferJob) {
    val color = when (job.state) {
        FtpTransferState.COMPLETE -> OzColors.Positive
        FtpTransferState.UNVERIFIED -> OzColors.Warning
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
                color = if (job.state == FtpTransferState.ERROR) OzColors.Error else OzColors.TextSecondary,
                maxLines = 3,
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

/** Consoles shown in the folder preview, in the order people usually send them. */
private val FTP_PREVIEW_SYSTEMS = listOf("snes" to "SNES", "genesis" to "Genesis", "ps1" to "PS1")

@Composable
fun FtpConfigModal(
    viewModel: OzViewModel,
    onDismiss: () -> Unit,
) {
    val savedTargets by viewModel.ftpTargets.collectAsState()
    val jobs by viewModel.ftpJobs.collectAsState()
    var editable by remember(savedTargets) { mutableStateOf(savedTargets) }
    // Folder picker: which card, and whether it picks the games folder or a console exception.
    var picker by remember { mutableStateOf<FtpPickerRequest?>(null) }
    val modalShape = remember { RoundedCornerShape(18.dp) }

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
                title = "Enviar a consola (FTP)",
                subtitle = "Dónde deja OZ los juegos en cada consola",
                onDismiss = onDismiss,
            )

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (editable.isEmpty()) {
                    item {
                        Text(
                            "Sin consolas. Agrega una.",
                            style = OzTypography.bodyMedium,
                            color = OzColors.TextSecondary,
                        )
                    }
                }
                items(editable.size) { index ->
                    val item = editable[index]
                    FtpTargetCard(
                        target = item,
                        onChange = { updated -> editable = editable.toMutableList().also { it[index] = updated } },
                        onRemove = { editable = editable.toMutableList().also { it.removeAt(index) } },
                        onTest = { viewModel.testFtpTarget(item) },
                        onPickFolder = { picker = FtpPickerRequest(index, systemId = null) },
                        onPickException = { systemId -> picker = FtpPickerRequest(index, systemId) },
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OzHudButton(
                            text = "+ PS4",
                            primary = false,
                            compact = true,
                            onClick = { editable = editable + FtpTargetConfig.ps4GoldhenPreset(newFtpId(editable)) },
                            modifier = Modifier.weight(1f),
                        )
                        OzHudButton(
                            text = "+ EmuELEC",
                            primary = false,
                            compact = true,
                            onClick = {
                                editable = editable + FtpTargetConfig.emuelecPreset().copy(id = newFtpId(editable))
                            },
                            modifier = Modifier.weight(1f),
                        )
                        OzHudButton(
                            text = "+ Otra",
                            primary = false,
                            compact = true,
                            onClick = { editable = editable + FtpTargetConfig.customPreset(newFtpId(editable)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val finished = jobs.filter { it.state != FtpTransferState.QUEUED && it.state != FtpTransferState.UPLOADING }
                if (jobs.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Envíos", style = OzTypography.hudTag, color = OzColors.AccentPrimary)
                            if (finished.isNotEmpty()) {
                                OzHudButton(
                                    text = "Limpiar terminados",
                                    primary = false,
                                    compact = true,
                                    onClick = { viewModel.clearFinishedFtpJobs() },
                                )
                            }
                        }
                    }
                    items(jobs.take(8), key = { it.jobId }) { job -> FtpJobProgressRow(job) }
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

    picker?.let { request ->
        val target = editable.getOrNull(request.index)
        if (target == null) {
            picker = null
        } else {
            val start = if (request.systemId == null) target.basePath else target.overrideFor(request.systemId)
            FtpFolderPickerDialog(
                viewModel = viewModel,
                target = target,
                startPath = start.ifBlank { target.basePath }.ifBlank { "/" },
                title = if (request.systemId == null) "Carpeta de juegos" else "Carpeta para ${request.systemId}",
                onPick = { path ->
                    val updated = if (request.systemId == null) target.copy(basePath = path)
                    else target.withConsoleOverride(request.systemId, path)
                    editable = editable.toMutableList().also { it[request.index] = updated }
                    picker = null
                },
                onDismiss = { picker = null },
            )
        }
    }
}

private data class FtpPickerRequest(val index: Int, val systemId: String?)

private fun newFtpId(existing: List<FtpTargetConfig>): String {
    var n = existing.size + 1
    while (existing.any { it.id == "target-$n" }) n++
    return "target-$n"
}

@Composable
private fun FtpTargetCard(
    target: FtpTargetConfig,
    onChange: (FtpTargetConfig) -> Unit,
    onRemove: () -> Unit,
    onTest: () -> Unit,
    onPickFolder: () -> Unit,
    onPickException: (String) -> Unit,
) {
    var advanced by remember { mutableStateOf(false) }
    var newExceptionConsole by remember { mutableStateOf("") }
    var newExceptionPath by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OzColors.SurfaceElevated)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Dns,
                contentDescription = null,
                tint = OzColors.AccentPrimary,
                modifier = Modifier.size(18.dp),
            )
            ModalTextField(
                value = target.name,
                onValueChange = { onChange(target.copy(name = it)) },
                label = "Nombre",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalTextField(
                value = target.host,
                onValueChange = { onChange(target.copy(host = it.trim())) },
                label = "IP de la consola",
                modifier = Modifier.weight(0.68f),
            )
            ModalTextField(
                value = target.port.toString(),
                onValueChange = { v ->
                    val parsed = v.filter { it.isDigit() }.take(5).toIntOrNull()
                    if (parsed != null) onChange(target.copy(port = parsed.coerceIn(1, 65535)))
                },
                label = "Puerto",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(0.32f),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModalTextField(
                value = target.basePath,
                onValueChange = { onChange(target.copy(basePath = it)) },
                label = "Carpeta de juegos",
                modifier = Modifier.weight(1f),
            )
            OzHudButton(
                text = "Elegir",
                leadingVector = Icons.Rounded.FolderOpen,
                primary = target.basePath.isBlank(),
                compact = true,
                enabled = target.host.isNotBlank(),
                onClick = onPickFolder,
            )
        }
        OzHudChip(
            label = if (target.splitByConsole) "Una carpeta por consola: Sí" else "Una carpeta por consola: No",
            selected = target.splitByConsole,
            onClick = { onChange(target.copy(splitByConsole = !target.splitByConsole)) },
        )
        Text(
            text = if (target.basePath.isBlank()) {
                "Elige la carpeta de juegos para ver dónde quedará cada juego."
            } else {
                FTP_PREVIEW_SYSTEMS.joinToString("\n") { (id, label) -> "$label → ${target.resolveRemoteDir(id)}" } +
                    if (target.splitByConsole) {
                        "\nSi la consola ya tiene su carpeta (por ejemplo md para Genesis), OZ usa esa."
                    } else {
                        ""
                    }
            },
            style = OzTypography.meta.copy(fontSize = 11.5.sp),
            color = OzColors.TextSecondary,
        )

        if (target.pathOverrides.isNotEmpty()) {
            Text("Excepciones", style = OzTypography.hudTag, color = OzColors.AccentPrimary)
            target.pathOverrides.toSortedMap().forEach { (console, path) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModalTextField(
                        value = path,
                        onValueChange = { updatedPath ->
                            onChange(target.copy(pathOverrides = target.pathOverrides + (console to updatedPath)))
                        },
                        label = "Carpeta para $console",
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = "Quitar",
                        primary = false,
                        compact = true,
                        onClick = { onChange(target.copy(pathOverrides = target.pathOverrides - console)) },
                    )
                }
            }
        }

        if (advanced) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModalTextField(
                    value = target.username,
                    onValueChange = { onChange(target.copy(username = it)) },
                    label = "Usuario",
                    modifier = Modifier.weight(0.5f),
                )
                ModalTextField(
                    value = target.password,
                    onValueChange = { onChange(target.copy(password = it)) },
                    label = "Clave",
                    modifier = Modifier.weight(0.5f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModalTextField(
                    value = newExceptionConsole,
                    onValueChange = { newExceptionConsole = it.trim().lowercase() },
                    label = "Consola (ej. ps1)",
                    modifier = Modifier.weight(0.45f),
                )
                ModalTextField(
                    value = newExceptionPath,
                    onValueChange = { newExceptionPath = it },
                    label = "Ruta (ej. /data/DuckStation)",
                    modifier = Modifier.weight(0.55f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OzHudButton(
                    text = "Agregar excepción",
                    primary = false,
                    compact = true,
                    enabled = newExceptionConsole.isNotBlank() && newExceptionPath.isNotBlank(),
                    onClick = {
                        onChange(target.withConsoleOverride(newExceptionConsole, newExceptionPath))
                        newExceptionConsole = ""
                        newExceptionPath = ""
                    },
                    modifier = Modifier.weight(1f),
                )
                OzHudButton(
                    text = "Elegir carpeta",
                    primary = false,
                    compact = true,
                    enabled = newExceptionConsole.isNotBlank() && target.host.isNotBlank(),
                    onClick = {
                        onPickException(newExceptionConsole)
                        newExceptionConsole = ""
                        newExceptionPath = ""
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OzHudButton(
                text = "Probar",
                primary = false,
                compact = true,
                enabled = target.host.isNotBlank(),
                onClick = onTest,
                modifier = Modifier.weight(1f),
            )
            OzHudButton(
                text = if (advanced) "Ocultar avanzado" else "Avanzado",
                primary = false,
                compact = true,
                onClick = { advanced = !advanced },
                modifier = Modifier.weight(1f),
            )
            OzHudButton(
                text = "Eliminar",
                primary = false,
                compact = true,
                onClick = onRemove,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Browses the console's folders over FTP so the user taps a folder instead of typing a path. */
@Composable
fun FtpFolderPickerDialog(
    viewModel: OzViewModel,
    target: FtpTargetConfig,
    startPath: String,
    title: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    displayEndpointOverride: String? = null,
) {
    var path by remember { mutableStateOf(normalizeFtpPath(startPath)) }
    var folders by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(path, target.host, target.port) {
        loading = true
        error = null
        viewModel.listFtpFolders(target, path)
            .onSuccess { folders = it }
            .onFailure {
                folders = emptyList()
                error = it.message ?: "No pude leer $path"
            }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(OzColors.Surface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OzModalHeader(title = title, subtitle = "${displayEndpointOverride ?: "${target.host}:${target.port}"} · $path", onDismiss = onDismiss)
            ModalTextField(
                value = path,
                onValueChange = { path = it },
                label = "Ruta (respeta mayúsculas)",
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (path != "/") {
                    item { FtpFolderRow(label = ".. (subir)") { path = parentFtpPath(path) } }
                }
                when {
                    loading -> item { Text("Leyendo carpetas…", style = OzTypography.meta, color = OzColors.TextSecondary) }
                    error != null -> item { Text(error.orEmpty(), style = OzTypography.meta, color = OzColors.Error) }
                    folders.isEmpty() -> item { Text("Sin subcarpetas.", style = OzTypography.meta, color = OzColors.TextSecondary) }
                    else -> items(folders, key = { it }) { name ->
                        FtpFolderRow(label = name) { path = childFtpPath(path, name) }
                    }
                }
            }
            OzHudButton(
                text = "Usar esta carpeta: ${path.trim().ifBlank { "/" }}",
                leadingVector = Icons.Rounded.FolderOpen,
                primary = true,
                compact = true,
                enabled = path.isNotBlank() && !loading,
                onClick = { onPick(path.trim().ifBlank { "/" }) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FtpFolderRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OzColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Folder, contentDescription = null, tint = OzColors.AccentPrimary, modifier = Modifier.size(18.dp))
        Text(label, style = OzTypography.bodyMedium, color = OzColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun normalizeFtpPath(path: String): String {
    val clean = path.trim().replace('\\', '/').trimEnd('/')
    return when {
        clean.isBlank() -> "/"
        clean.startsWith("/") -> clean
        else -> "/$clean"
    }
}

internal fun parentFtpPath(path: String): String =
    normalizeFtpPath(path).substringBeforeLast('/').ifBlank { "/" }

internal fun childFtpPath(path: String, name: String): String =
    if (normalizeFtpPath(path) == "/") "/$name" else "${normalizeFtpPath(path)}/$name"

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
                        OzHudTag(text = "En vivo", accent = OzColors.Positive)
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
    val container = if (OzColors.isLightTheme) OzColors.SurfaceTonal.copy(alpha = 0.45f) else OzColors.Bg.copy(alpha = 0.65f)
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
