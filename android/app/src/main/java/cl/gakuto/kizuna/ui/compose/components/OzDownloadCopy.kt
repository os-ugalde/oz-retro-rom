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
        "metadatos",
        "minerva",
        "myrient",
        "romgi",
        "servidor",
        "servidores",
        "reanudando desde",
        "descargando desde",
        "http://",
        "https://",
        "ftp://",
        "magnet:",
        "peers",
        "pares",
        "fuente:",
    )

    private val hostLikeRegex = Regex(
        """\b(?:[a-z0-9-]+\.)+(?:org|com|net|me|io|edu|gov|info|biz|cc|to|ru|eu|de|fr|uk|cl)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun isTechnicalSourceText(raw: String): Boolean {
        val low = raw.lowercase()
        return technicalSourceTokens.any { it in low } || hostLikeRegex.containsMatchIn(low)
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
            "reanudando desde" in low -> "Reanudando descarga…"
            isTechnicalSourceText(trimmed) || "descargando" in low -> "Preparando tu juego…"
            else -> trimmed
        }
    }
}
