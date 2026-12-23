package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.launch.RetroBiosValidator.Ps1Bios

/**
 * Text and "show it once" decision for the BIOS notice (D-14, D-15). Pure. The notice never blocks
 * a game, never claims a BIOS is missing unless OZ read the folder, and never says where to get one.
 */
object BiosNotice {
    const val PS1_MISSING = "No encontré la BIOS de PS1 en tu carpeta System. Algunos juegos pueden no abrir."
    const val PS1_UNKNOWN = "Este emulador puede necesitar una BIOS de PS1."

    const val AZAHAR_NEEDS =
        "Azahar solo abre juegos de 3DS descifrados, y algunos pueden necesitar archivos de sistema de una 3DS. Si el juego no abre, revísalo en Azahar."
    const val MELONDS_DSI_NEEDS =
        "melonDS necesita BIOS, firmware y NAND de DSi para abrir juegos de DSi. Si el juego no abre, revísalo en melonDS."

    const val DOLPHIN_SYS_MISSING =
        "No encontré la carpeta Sys de Dolphin en tu carpeta System. GameCube y Wii pueden no abrir."
    const val DOLPHIN_SYS_UNKNOWN = "Dolphin en RetroArch necesita su carpeta Sys dentro de System/dolphin-emu."
    const val DSI_RETROARCH_MISSING =
        "No encontré la BIOS, el firmware o la NAND de DSi en tu carpeta System. Los juegos de DSi pueden no abrir."
    const val DSI_RETROARCH_UNKNOWN =
        "RetroArch necesita BIOS, firmware y NAND de DSi en su carpeta System para abrir juegos de DSi."

    private val PS2_EMULATORS = setOf("ARMSX2", "NetherSX2")

    /**
     * Null when there is nothing to say. [ps1] is the three-state result of reading the System folder
     * ([Ps1Bios] now serves any console OZ can check there, not only PS1): it is read for PS1, and
     * for DSi, GameCube and Wii when they open in RetroArch. External apps keep their files in a
     * private folder OZ cannot read, so for them the text only says what the emulator needs.
     */
    fun text(systemId: String, emulatorName: String, ps1: Ps1Bios): String? = when {
        systemId == "ps1" -> when (ps1) {
            Ps1Bios.FOUND -> null
            Ps1Bios.MISSING -> PS1_MISSING
            Ps1Bios.UNVERIFIABLE -> PS1_UNKNOWN
        }
        systemId == "ps2" && emulatorName in PS2_EMULATORS ->
            "$emulatorName necesita su propia BIOS de PS2. Si el juego no abre, revísala en $emulatorName."
        (systemId == "gamecube" || systemId == "wii") && emulatorName == "RetroArch" -> when (ps1) {
            Ps1Bios.FOUND -> null
            Ps1Bios.MISSING -> DOLPHIN_SYS_MISSING
            Ps1Bios.UNVERIFIABLE -> DOLPHIN_SYS_UNKNOWN
        }
        systemId == "dsi" && emulatorName == "RetroArch" -> when (ps1) {
            Ps1Bios.FOUND -> null
            Ps1Bios.MISSING -> DSI_RETROARCH_MISSING
            Ps1Bios.UNVERIFIABLE -> DSI_RETROARCH_UNKNOWN
        }
        systemId == "3ds" && emulatorName == "Azahar" -> AZAHAR_NEEDS
        systemId == "dsi" && emulatorName == "melonDS" -> MELONDS_DSI_NEEDS
        else -> null
    }

    fun key(systemId: String, emulatorName: String): String =
        "oz_bios_notice_v1_${systemId}_${emulatorName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"

    /**
     * The text to show now, or null. [markIfFirst] must atomically mark the key and return true
     * only for the caller that marked it, so two openings at once show it at most once.
     */
    fun decide(
        systemId: String,
        emulatorName: String,
        ps1: Ps1Bios,
        markIfFirst: (String) -> Boolean,
    ): String? {
        val text = text(systemId, emulatorName, ps1) ?: return null
        return if (markIfFirst(key(systemId, emulatorName))) text else null
    }
}
