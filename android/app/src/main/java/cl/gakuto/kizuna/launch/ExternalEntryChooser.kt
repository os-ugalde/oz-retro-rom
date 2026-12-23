package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.data.EngineMode

/**
 * Decides which file an external emulator receives. Pure: the caller does the file reading.
 */
object ExternalEntryChooser {
    /** One disc of a saved set, as the playlist lists it. */
    data class Disc(val index: Int, val label: String, val name: String)

    sealed interface Choice {
        /** Hand over the entry as it is. */
        data object Keep : Choice

        /** PS2 emulators boot the BIN track of a `.cue`, not the `.cue`. [disc] is null for the entry itself. */
        data class CueTrack(val disc: Disc?) : Choice

        /** The emulator reads no playlists: open this disc. */
        data class OpenDisc(val disc: Disc) : Choice
    }

    /** The disc a multi-disc game starts on: lowest disc number; equal numbers keep list order. Null if none. */
    fun firstDisc(discs: List<Disc>): Disc? =
        discs.sortedWith(compareBy<Disc> { discNumber(it.label) ?: Int.MAX_VALUE }.thenBy { it.index }).firstOrNull()

    /**
     * @param acceptedExtensions what the selected external emulator reads; null when there is none.
     */
    fun choose(
        systemId: String,
        fileName: String,
        mode: EngineMode,
        acceptedExtensions: Set<String>?,
        discs: List<Disc>,
    ): Choice {
        if (mode == EngineMode.RETROARCH) return Choice.Keep
        if (systemId == "ps2" && fileName.endsWith(".cue", ignoreCase = true)) return Choice.CueTrack(null)
        if (fileName.endsWith(".m3u", ignoreCase = true) && acceptedExtensions != null && "m3u" !in acceptedExtensions) {
            val disc = firstDisc(discs) ?: return Choice.Keep
            return if (systemId == "ps2" && disc.name.endsWith(".cue", ignoreCase = true)) Choice.CueTrack(disc)
            else Choice.OpenDisc(disc)
        }
        return Choice.Keep
    }

    /** RetroArch cannot open a PS2 `.gz`; only ARMSX2 or NetherSX2 can, and only if ready and allowed. */
    fun blocksGz(systemId: String, fileName: String, mode: EngineMode, externalReady: Boolean): Boolean {
        if (systemId != "ps2") return false
        if (!fileName.endsWith(".gz", ignoreCase = true)) return false
        return mode == EngineMode.RETROARCH || !externalReady
    }

    /**
     * True when the game is about to go to RetroArch (RetroArch mode, or Auto with no ready and
     * recommended external app) and its extension is not one RetroArch's core opens for this
     * console. Same test `validateRetroCompatibility` runs later, only earlier. False without a
     * profile ([retroArchExtensions] null) or without an extension: those keep today's path.
     */
    fun retroArchFormatBlock(
        fileName: String,
        mode: EngineMode,
        externalReady: Boolean,
        prefersExternal: Boolean,
        retroArchExtensions: Set<String>?,
    ): Boolean {
        if (retroArchExtensions == null) return false
        val extension = fileName.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        if (extension.isEmpty()) return false
        val goesToRetroArch = when (mode) {
            EngineMode.RETROARCH -> true
            EngineMode.AUTO -> !(prefersExternal && externalReady)
            else -> false
        }
        return goesToRetroArch && extension !in retroArchExtensions
    }

    /** Emulators the "Preguntar" dialog offers: every one that reads this extension and is ready, in profile order. */
    fun readyApps(
        apps: List<ExternalEmulatorApp>,
        extension: String,
        isReady: (ExternalEmulatorApp) -> Boolean,
    ): List<ExternalEmulatorApp> = apps.filter { extension.lowercase() in it.acceptedExtensions && isReady(it) }

    private fun discNumber(label: String): Int? = Regex("""\d+""").find(label)?.value?.toIntOrNull()
}
