package cl.gakuto.kizuna.catalog

import cl.gakuto.kizuna.catalog.minerva.MinervaLiveCatalog
import cl.gakuto.kizuna.catalog.sourceindex.MinervaExpansionCatalog
import cl.gakuto.kizuna.catalog.sourceindex.SourceIndexCatalogs
import cl.gakuto.kizuna.data.GameDescriptor
import java.util.Locale

enum class SourceAvailabilityTier {
    LOCAL_READY,
    DIRECT_HTTPS,
    DIRECT_AND_TORRENT,
    TORRENT_ONLY,
    TORRENT_REQUIRED_OFF,
    AUTO_DISABLED,
    LOCAL_ROM_ONLY,
}

data class SourceAvailability(
    val tier: SourceAvailabilityTier,
    val badgeLabel: String,
    val detailHint: String,
)

/**
 * Antigravity Source Radar: honest, evidence-based classification of how OZ can acquire a game
 * for a given console, derived directly from the live resolvers (SourceIndex, Internet Archive,
 * MiNERVA live, MiNERVA offline shard, and ROMgi). Never promises automatic downloads for
 * local-only consoles.
 */
object SourceAvailabilityPolicy {
    /** Consoles with direct HTTPS coverage via Source Index or Internet Archive resolvers. */
    private val DIRECT_HTTPS_SYSTEMS = setOf(
        "nes", "fds", "snes", "n64", "gb", "gbc", "gba", "nds", "dsi",
        "master-system", "genesis", "game-gear", "sega-32x", "sega-cd",
        "pc-engine", "pc-engine-cd", "pc-fx", "saturn", "dreamcast",
        "ps1", "ps2", "psp", "gamecube", "wii",
        "atari-2600", "atari-5200", "atari-7800", "atari-jaguar", "atari-lynx",
        "colecovision", "virtual-boy", "pokemon-mini",
    )

    /** Consoles whose automatic coverage is predominantly torrent-backed (MiNERVA). */
    private val TORRENT_ONLY_SYSTEMS = setOf(
        "arcade-fbneo", "n64dd",
        "wonderswan", "wonderswan-color",
        "ngp", "ngpc",
        "commodore-64", "amiga", "msx", "msx2",
    )

    fun evaluate(
        systemId: String,
        hasLocalRom: Boolean,
        torrentsEnabled: Boolean,
        autoDownloadEnabled: Boolean,
    ): SourceAvailability {
        if (hasLocalRom) {
            return SourceAvailability(
                tier = SourceAvailabilityTier.LOCAL_READY,
                badgeLabel = "En biblioteca",
                detailHint = "ROM lista en tu dispositivo para iniciar al instante.",
            )
        }
        val normalized = systemId.trim().lowercase(Locale.ROOT)
        val hasMinerva = normalized in MinervaLiveCatalog.SYSTEMS ||
            MinervaExpansionCatalog.supportsSystem(normalized)
        val hasDirect = normalized in DIRECT_HTTPS_SYSTEMS ||
            SourceIndexCatalogs.forSystem(normalized) != null ||
            (GameDescriptor.supports(normalized) && normalized !in TORRENT_ONLY_SYSTEMS)

        if (!hasDirect && !hasMinerva) {
            return SourceAvailability(
                tier = SourceAvailabilityTier.LOCAL_ROM_ONLY,
                badgeLabel = "Solo ROM propia",
                detailHint = "Este sistema no tiene descarga automática; importa tu ROM desde tu biblioteca.",
            )
        }
        if (!autoDownloadEnabled) {
            return SourceAvailability(
                tier = SourceAvailabilityTier.AUTO_DISABLED,
                badgeLabel = "Auto desactivada",
                detailHint = "Activa las descargas automáticas en Ajustes o importa tu propia ROM.",
            )
        }
        if (!hasDirect && hasMinerva) {
            return if (torrentsEnabled) {
                SourceAvailability(
                    tier = SourceAvailabilityTier.TORRENT_ONLY,
                    badgeLabel = "Vía MiNERVA",
                    detailHint = "Disponible por red MiNERVA (torrent verificado).",
                )
            } else {
                SourceAvailability(
                    tier = SourceAvailabilityTier.TORRENT_REQUIRED_OFF,
                    badgeLabel = "Requiere torrents",
                    detailHint = "Disponible en MiNERVA; activa torrents en Ajustes para descargarlo.",
                )
            }
        }
        if (hasDirect && hasMinerva && torrentsEnabled) {
            return SourceAvailability(
                tier = SourceAvailabilityTier.DIRECT_AND_TORRENT,
                badgeLabel = "Directa · MiNERVA",
                detailHint = "Descarga directa HTTPS con respaldo automático en MiNERVA.",
            )
        }
        return SourceAvailability(
            tier = SourceAvailabilityTier.DIRECT_HTTPS,
            badgeLabel = "Descarga directa",
            detailHint = "Disponible por descarga directa HTTPS.",
        )
    }
}
