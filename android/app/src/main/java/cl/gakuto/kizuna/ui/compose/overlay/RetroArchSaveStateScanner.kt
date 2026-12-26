package cl.gakuto.kizuna.ui.compose.overlay

import android.os.Environment
import cl.gakuto.kizuna.launch.RetroArchConfigBuilder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Antigravity Save State Scanner: reads RetroArch's real `.state` / `.stateN` files and
 * `.stateN.png` thumbnails on external storage so the In-Game Overlay displays a visual
 * save-state gallery with real timestamps instead of blind numbered slots.
 */
object RetroArchSaveStateScanner {
    fun scanForGame(
        coreName: String,
        romBaseName: String,
        maxSlots: Int = 10,
    ): List<OzSaveSlotUi> {
        val cleanBase = romBaseName.trim()
        if (cleanBase.isBlank()) return emptySlots(maxSlots)
        val externalRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            ?: return emptySlots(maxSlots)
        val coreDirName = RetroArchConfigBuilder.coreOverrideDirectoryName(coreName)
        val coreStatesDir = File(externalRoot, "RetroArch/states/$coreDirName")
        val rootStatesDir = File(externalRoot, "RetroArch/states")
        if (coreStatesDir.isDirectory) {
            val fromCore = scanDirectory(coreStatesDir, cleanBase, maxSlots)
            if (fromCore.any { it.occupied || it.thumbnailPath != null }) return fromCore
        }
        return if (rootStatesDir.isDirectory) {
            scanDirectory(rootStatesDir, cleanBase, maxSlots)
        } else {
            emptySlots(maxSlots)
        }
    }

    internal fun scanDirectory(
        statesDir: File,
        romBaseName: String,
        maxSlots: Int = 10,
    ): List<OzSaveSlotUi> {
        if (!statesDir.isDirectory || romBaseName.isBlank()) return emptySlots(maxSlots)
        val formatter = SimpleDateFormat("dd/MM HH:mm", Locale("es"))
        return (0 until maxSlots).map { slot ->
            val stateFile = stateFileForSlot(statesDir, romBaseName, slot)
            val thumbFile = File(stateFile.parentFile, "${stateFile.name}.png")
            val occupied = stateFile.isFile && stateFile.length() > 0L
            val thumb = thumbFile.takeIf { it.isFile && it.length() > 0L }?.absolutePath
            val timestamp = if (occupied) formatter.format(Date(stateFile.lastModified())) else "Vacío"
            OzSaveSlotUi(
                slot = slot,
                label = "Slot ${slot + 1}",
                occupied = occupied,
                timestampLabel = timestamp,
                thumbnailPath = thumb,
            )
        }
    }

    internal fun stateFileForSlot(statesDir: File, romBaseName: String, slot: Int): File {
        val suffix = if (slot == 0) "state" else "state$slot"
        return File(statesDir, "$romBaseName.$suffix")
    }

    fun emptySlots(maxSlots: Int = 10): List<OzSaveSlotUi> =
        (0 until maxSlots).map { OzSaveSlotUi(slot = it, label = "Slot ${it + 1}", timestampLabel = "Vacío", occupied = false) }
}
