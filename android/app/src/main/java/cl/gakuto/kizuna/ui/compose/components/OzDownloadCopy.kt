package cl.gakuto.kizuna.ui.compose.components

/**
 * Pure-Kotlin helper that turns technical download/source strings (Internet Archive, Torrent,
 * MiNERVA, Myrient, "servidor", etc.) into sleek, player-friendly OZ copy.
 * Internal logs and diagnostic telemetry are never touched — only display labels in Compose UI.
 */
object OzDownloadCopy {
    private val technicalSourceTokens = listOf(
        "internet archive",
        "archive.org",
        "torrent",
        "minerva",
        "myrient",
        "romgi",
        "servidor",
        "peers",
        "pares",
        "fuente:",
    )

    fun isTechnicalSourceText(raw: String): Boolean {
        val low = raw.lowercase()
        return technicalSourceTokens.any { it in low }
    }

    fun friendlyStage(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Preparando tu juego…"
        val low = trimmed.lowercase()
        return when {
            "verific" in low || "hash" in low || "crc" in low -> "Verificando tu copia…"
            "descomprim" in low || "extra" in low || "zip" in low || "7z" in low -> "Alistando archivos…"
            "pausad" in low -> "En pausa · listo para continuar"
            "error" in low || "fall" in low -> trimmed
            "cancel" in low -> "Preparación cancelada"
            "complet" in low || "listo" in low -> "¡Listo para jugar!"
            "buscando" in low || "resolviendo" in low || "consultando" in low -> "Localizando tu juego…"
            isTechnicalSourceText(trimmed) || "descargando" in low -> "Preparando tu juego…"
            else -> trimmed
        }
    }
}
