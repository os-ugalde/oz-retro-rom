package cl.gakuto.kizuna.ftp

import org.json.JSONArray
import org.json.JSONObject

/**
 * One console that receives games over FTP. Where a game lands is always visible to the user:
 * [basePath] ("Carpeta de juegos"), optionally split by console, unless a per-console exception in
 * [pathOverrides] says otherwise. Nothing hidden decides the folder.
 */
data class FtpTargetConfig(
    val id: String,
    val name: String,
    val console: String,
    val host: String,
    val port: Int = 21,
    val username: String = "anonymous",
    val password: String = "",
    val basePath: String = "",
    val pathOverrides: Map<String, String> = emptyMap(),
    val splitByConsole: Boolean = true,
) {
    /** Ready to send: it has an address and a games folder. */
    val isReady: Boolean get() = host.isNotBlank() && basePath.isNotBlank()

    /** Ready to send [systemId]: has a host and either a base folder or a per-console override. */
    fun isReadyFor(systemId: String): Boolean =
        host.isNotBlank() && (basePath.isNotBlank() || overrideFor(systemId).isNotBlank())

    /**
     * Where a game of [systemId] goes. [existingFolders] are the sub-folders the games folder
     * already has on the device: when one of them is this console's (e.g. `md` for Genesis on
     * EmuSuNi), it is used instead of creating a new one.
     */
    fun resolveRemoteDir(systemId: String, existingFolders: List<String>? = null): String {
        val mapped = overrideFor(systemId)
        if (mapped.isNotBlank()) return mapped.trimEnd('/').ifBlank { "/" }
        val base = basePath.trim().trimEnd('/')
        if (!splitByConsole) return base.ifBlank { "/" }
        val folder = existingFolders?.let { matchExistingConsoleFolder(systemId, it) } ?: consoleFolderName(systemId)
        return if (base.isBlank()) folder else "$base/$folder"
    }

    /** True when the folder depends on what already exists on the device. */
    val usesExistingFolders: Boolean get() = splitByConsole

    fun withConsoleOverride(systemId: String, remotePath: String): FtpTargetConfig {
        val key = normalizeSystemKey(systemId)
        val updated = pathOverrides.filterKeys { normalizeSystemKey(it) != key }.toMutableMap()
        val trimmed = remotePath.trim()
        if (trimmed.isNotBlank()) updated[key] = trimmed
        return copy(pathOverrides = updated)
    }

    fun overrideFor(systemId: String): String {
        val canonical = normalizeSystemKey(systemId)
        return pathOverrides.entries.firstOrNull {
            it.key.equals(systemId.trim(), ignoreCase = true) || normalizeSystemKey(it.key) == canonical
        }?.value?.trim().orEmpty()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("console", console)
        put("host", host)
        put("port", port)
        put("username", username)
        put("password", password)
        put("basePath", basePath)
        put("pathOverrides", JSONObject(pathOverrides))
        put("splitByConsole", splitByConsole)
    }

    companion object {
        const val EMUELEC_DEFAULT_BASE = "/storage/roms"
        const val DUCKSTATION_PS1_PATH = "data/duckstation/games"
        const val RESONANCE_DREAMCAST_PATH = "data/resonance/games"

        fun normalizeSystemKey(systemId: String): String = when (systemId.trim().lowercase()) {
            "psx", "ps1", "playstation" -> "ps1"
            "dreamcast", "dc" -> "dreamcast"
            "arcade-fbneo", "fbneo", "mame", "arcade" -> "arcade"
            "md", "megadrive", "mega-drive", "genesis" -> "genesis"
            "master-system", "sms" -> "sms"
            "gamecube", "gc" -> "gc"
            else -> systemId.trim().lowercase()
        }

        /** The folder a console gets inside the games folder when none of its folders exists yet. */
        fun consoleFolderName(systemId: String): String = normalizeSystemKey(systemId)

        /**
         * Names a console's folder commonly has in emulator front-ends. They are only matched
         * against folders that really exist on the device; nothing is created from this list.
         */
        private val CONSOLE_FOLDER_ALIASES: Map<String, List<String>> = mapOf(
            "genesis" to listOf("md", "megadrive", "genesis"),
            "sms" to listOf("sms", "mastersystem"),
            "game-gear" to listOf("gg", "gamegear"),
            "dreamcast" to listOf("dc", "dreamcast"),
            "pc-engine" to listOf("pce", "pcengine", "tg16", "turbografx16"),
            "gc" to listOf("gamecube", "gc", "ngc"),
            "ps1" to listOf("ps1", "psx", "playstation"),
            "arcade" to listOf("arcade", "fbneo", "mame"),
            "atari-jaguar" to listOf("atarijaguar", "jaguar"),
            "atari-lynx" to listOf("atarilynx", "lynx"),
            "sega-32x" to listOf("32x", "sega32x"),
            "sega-cd" to listOf("segacd", "megacd"),
            "wonderswan" to listOf("wonderswan", "ws"),
            "wonderswan-color" to listOf("wonderswancolor", "wsc"),
            "virtual-boy" to listOf("virtualboy", "vb"),
        )

        private fun folderKey(name: String) = name.lowercase().filter(Char::isLetterOrDigit)

        /** The existing folder that belongs to [systemId], or null. */
        fun matchExistingConsoleFolder(systemId: String, existingFolders: List<String>): String? {
            val key = normalizeSystemKey(systemId)
            val wanted = (CONSOLE_FOLDER_ALIASES[key].orEmpty() + key).map(::folderKey).distinct()
            return wanted.firstNotNullOfOrNull { alias -> existingFolders.firstOrNull { folderKey(it) == alias } }
        }

        fun emuelecPreset(host: String = ""): FtpTargetConfig = FtpTargetConfig(
            id = "emuelec-default",
            name = "EmuELEC / RetroArch (Clásico)",
            console = "EmuELEC",
            host = host,
            port = 21,
            username = "root",
            password = "",
            basePath = EMUELEC_DEFAULT_BASE,
            pathOverrides = mapOf(
                "ps1" to "$EMUELEC_DEFAULT_BASE/psx",
                "genesis" to "$EMUELEC_DEFAULT_BASE/megadrive",
                "dreamcast" to "$EMUELEC_DEFAULT_BASE/dreamcast",
            ),
        )

        /** A new PS4 with GoldHEN's FTP server (port 2121). The folder is picked on the console. */
        fun ps4GoldhenPreset(id: String): FtpTargetConfig = FtpTargetConfig(
            id = id,
            name = "PS4 (GoldHEN)",
            console = "PS4",
            host = "",
            port = 2121,
            username = "anonymous",
            password = "",
            basePath = "",
        )

        fun customPreset(id: String): FtpTargetConfig = FtpTargetConfig(
            id = id,
            name = "Consola FTP",
            console = "Custom",
            host = "",
        )

        /** No invented consoles: until the user adds one, there is none. */
        fun defaultTargets(): List<FtpTargetConfig> = emptyList()

        /**
         * Old builds shipped three sample targets with per-console folders the user never saw
         * (they silently won over "Carpeta base"). Reading a saved list drops those hidden
         * folders, and the PS3/Switch samples nobody edited; the address and anything the user
         * wrote stay (a sample IP can be the real console's).
         */
        private val LEGACY_INVENTED_OVERRIDES: Map<String, Map<String, String>> = mapOf(
            "ps4-emusuni" to mapOf(
                "arcade" to "/data/EmuSuNi/Roms/arcade",
                "mame" to "/data/EmuSuNi/Roms/arcade",
                "snes" to "/data/EmuSuNi/Roms/snes",
                "nes" to "/data/EmuSuNi/Roms/nes",
                "genesis" to "/data/EmuSuNi/Roms/md",
                "gba" to "/data/EmuSuNi/Roms/gba",
                "ps1" to "/data/EmuSuNi/Roms/ps1",
            ),
            "ps3-webman" to mapOf(
                "ps1" to "/dev_hdd0/PSXISO",
                "ps2" to "/dev_hdd0/PS2ISO",
                "ps3" to "/dev_hdd0/PS3ISO",
                "psp" to "/dev_hdd0/PSPISO",
            ),
            "switch-ftp" to mapOf("switch" to "/switch/nsp"),
        )

        /** The untouched PS3/Switch samples old builds saved (dropped if nobody edited them). */
        private val LEGACY_SAMPLES: Map<String, FtpTargetConfig> = mapOf(
            "ps3-webman" to FtpTargetConfig(
                id = "ps3-webman", name = "PS3 (webMAN MOD)", console = "PS3", host = "192.168.100.142", port = 21,
                username = "anonymous", password = "anonymous@oz.local", basePath = "/dev_hdd0/ROMS",
            ),
            "switch-ftp" to FtpTargetConfig(
                id = "switch-ftp", name = "Nintendo Switch (ftpd / DBI)", console = "Switch", host = "192.168.100.143",
                port = 5000, username = "anonymous", password = "", basePath = "/roms",
            ),
        )

        internal fun migrateLegacy(target: FtpTargetConfig): FtpTargetConfig? {
            val invented = LEGACY_INVENTED_OVERRIDES[target.id] ?: return target
            val sample = LEGACY_SAMPLES[target.id]
            if (sample != null && target.copy(pathOverrides = emptyMap()) == sample.copy(pathOverrides = emptyMap()) &&
                target.pathOverrides.all { (k, v) -> invented[k] == v }
            ) return null
            return target.copy(pathOverrides = target.pathOverrides.filter { (k, v) -> invented[k] != v })
        }

        fun listFromJson(raw: String?): List<FtpTargetConfig> {
            if (raw.isNullOrBlank()) return defaultTargets()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val ovObj = obj.optJSONObject("pathOverrides")
                        val overrides = buildMap {
                            if (ovObj != null) {
                                ovObj.keys().forEach { k ->
                                    val v = ovObj.optString(k)
                                    if (v.isNotBlank()) put(k, v)
                                }
                            }
                        }
                        val parsed = FtpTargetConfig(
                            id = obj.optString("id", "target-${i + 1}"),
                            name = obj.optString("name", "Consola FTP"),
                            console = obj.optString("console", "Custom"),
                            host = obj.optString("host", ""),
                            port = obj.optInt("port", 21).coerceIn(1, 65535),
                            username = obj.optString("username", "anonymous"),
                            password = obj.optString("password", ""),
                            basePath = obj.optString("basePath", ""),
                            pathOverrides = overrides,
                            splitByConsole = obj.optBoolean("splitByConsole", true),
                        )
                        migrateLegacy(parsed)?.let(::add)
                    }
                }
            }.getOrElse { defaultTargets() }
        }

        fun listToJson(targets: List<FtpTargetConfig>): String =
            JSONArray().apply { targets.forEach { put(it.toJson()) } }.toString()
    }
}

/** [UNVERIFIED]: every byte was sent, but the server could not confirm the file is there. */
enum class FtpTransferState { QUEUED, UPLOADING, COMPLETE, UNVERIFIED, CANCELLED, ERROR }

data class FtpTransferJob(
    val jobId: String,
    val gameId: String,
    val title: String,
    val targetName: String,
    val remotePath: String,
    val totalBytes: Long,
    val transferredBytes: Long = 0L,
    val state: FtpTransferState = FtpTransferState.QUEUED,
    val message: String = "En cola (segundo plano)",
) {
    val progressPct: Int
        get() = if (totalBytes > 0L) ((transferredBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
}
