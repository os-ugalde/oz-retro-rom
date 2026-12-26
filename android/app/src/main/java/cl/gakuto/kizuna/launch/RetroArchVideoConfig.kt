package cl.gakuto.kizuna.launch

import java.util.Locale

/**
 * Real RetroArch Vulkan (.slangp) shader & filter presets.
 * Paths are resolved against RetroArch's dataDir (e.g. /data/user/0/com.retroarch.aarch64).
 */
enum class RetroShaderPreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val slangRelativePath: String?,
    val videoSmooth: Boolean,
) {
    NONE(
        id = "NONE",
        label = "Sin shader (Nítido / Pixel)",
        shortLabel = "Pixel nítido",
        slangRelativePath = null,
        videoSmooth = false,
    ),
    BILINEAR(
        id = "BILINEAR",
        label = "Suavizado Bilinear",
        shortLabel = "Bilinear",
        slangRelativePath = null,
        videoSmooth = true,
    ),
    CRT_EASYMODE(
        id = "CRT_EASYMODE",
        label = "CRT Easymode",
        shortLabel = "CRT Easymode",
        slangRelativePath = "shaders/shaders_slang/crt/crt-easymode.slangp",
        videoSmooth = false,
    ),
    CRT_GEOM(
        id = "CRT_GEOM",
        label = "CRT Geom",
        shortLabel = "CRT Geom",
        slangRelativePath = "shaders/shaders_slang/crt/crt-geom.slangp",
        videoSmooth = false,
    ),
    ZFAST_CRT(
        id = "ZFAST_CRT",
        label = "Zfast CRT (ligero)",
        shortLabel = "Zfast CRT",
        slangRelativePath = "shaders/shaders_slang/crt/zfast-crt.slangp",
        videoSmooth = false,
    ),
    CRT_LOTTES(
        id = "CRT_LOTTES",
        label = "CRT Lottes",
        shortLabel = "CRT Lottes",
        slangRelativePath = "shaders/shaders_slang/crt/crt-lottes.slangp",
        videoSmooth = false,
    ),
    LCD3X(
        id = "LCD3X",
        label = "Handheld LCD3x",
        shortLabel = "LCD3x",
        slangRelativePath = "shaders/shaders_slang/handheld/lcd3x.slangp",
        videoSmooth = false,
    ),
    CRT_ROYALE_FAST_SNES(
        id = "CRT_ROYALE_FAST_SNES",
        label = "CRT Royale Fast · compuesto SNES",
        shortLabel = "CRT Royale SNES",
        slangRelativePath = "shaders/shaders_slang/presets/crt-royale-fast/crt-royale-fast-ntsc-composite-aperture-snes.slangp",
        videoSmooth = false,
    );

    val shaderEnabled: Boolean get() = slangRelativePath != null

    companion object {
        fun fromId(raw: String?): RetroShaderPreset {
            val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return when (key) {
                "SHARP_BILINEAR" -> BILINEAR
                "SCANLINES_CLEAN" -> ZFAST_CRT
                else -> entries.firstOrNull { it.id == key } ?: NONE
            }
        }

        fun fromIdOrNull(raw: String?): RetroShaderPreset? {
            val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            if (key.isEmpty()) return null
            return entries.firstOrNull { it.id == key }
        }
    }
}

/**
 * Real RetroArch aspect ratio and integer scaling presets.
 */
enum class RetroAspectPreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val aspectRatioIndex: String,
    val integerScale: Boolean,
) {
    CORE_PROVIDED(
        id = "CORE_PROVIDED",
        label = "Original del núcleo",
        shortLabel = "Original",
        aspectRatioIndex = "22",
        integerScale = false,
    ),
    RATIO_4_3(
        id = "RATIO_4_3",
        label = "4:3 Clásico",
        shortLabel = "4:3",
        aspectRatioIndex = "0",
        integerScale = false,
    ),
    PIXEL_PERFECT(
        id = "PIXEL_PERFECT",
        label = "Pixel Perfect (Entero)",
        shortLabel = "Pixel Perfect",
        aspectRatioIndex = "22",
        integerScale = true,
    ),
    FULLSCREEN_16_9(
        id = "FULLSCREEN_16_9",
        label = "Pantalla completa (16:9)",
        shortLabel = "16:9",
        aspectRatioIndex = "1",
        integerScale = false,
    );

    companion object {
        fun fromId(raw: String?): RetroAspectPreset {
            val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return when (key) {
                "INTEGER_SCALE" -> PIXEL_PERFECT
                "STRETCH_16_9" -> FULLSCREEN_16_9
                else -> entries.firstOrNull { it.id == key } ?: CORE_PROVIDED
            }
        }

        fun fromIdOrNull(raw: String?): RetroAspectPreset? {
            val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            if (key.isEmpty()) return null
            return entries.firstOrNull { it.id == key }
        }
    }
}

data class ResolvedRetroVideoProfile(
    val shader: RetroShaderPreset,
    val aspect: RetroAspectPreset,
    val shaderSource: String,
    val aspectSource: String,
    /**
     * False when nobody chose a shader in OZ (game, platform or global). OZ then writes no shader
     * keys and sends no SET_SHADER, so RetroArch's own per-core preset stays in charge.
     */
    val shaderFromOz: Boolean = true,
) {
    val shaderLabel: String get() = if (shaderFromOz) shader.label else RETROARCH_SHADER_LABEL
    val shaderShortLabel: String get() = if (shaderFromOz) shader.shortLabel else RETROARCH_SHADER_SHORT_LABEL

    companion object {
        const val RETROARCH_SHADER_LABEL = "Preset de RetroArch (núcleo)"
        const val RETROARCH_SHADER_SHORT_LABEL = "Preset RetroArch"
    }
}

/**
 * Pure-Kotlin builder that generates and merges RetroArch `.cfg` launch overrides
 * while preserving the user's base RetroArch configuration.
 */
object RetroArchConfigBuilder {
    const val DEFAULT_NETWORK_CMD_PORT = 55355
    const val OVERRIDE_FILE_NAME = "oz_launch_override.cfg"

    /**
     * Maps libretro Android core filenames to RetroArch's official per-core override directory name
     * under `/storage/emulated/0/RetroArch/config/<CoreName>/`.
     */
    fun coreOverrideDirectoryName(coreName: String): String {
        val stem = coreName.substringAfterLast('/')
            .removeSuffix("_libretro_android.so")
            .removeSuffix("_libretro.so")
            .removeSuffix(".so")
            .trim()
            .lowercase(Locale.ROOT)
        return when (stem) {
            "pcsx_rearmed" -> "PCSX-ReARMed"
            "swanstation" -> "SwanStation"
            "mednafen_psx_hw", "beetle_psx_hw" -> "Beetle PSX HW"
            "mednafen_psx", "beetle_psx" -> "Beetle PSX"
            "snes9x" -> "Snes9x"
            "snes9x2010" -> "Snes9x 2010"
            "bsnes" -> "bsnes"
            "mgba" -> "mGBA"
            "vba_next" -> "VBA Next"
            "gambatte" -> "Gambatte"
            "mupen64plus_next_gles3", "mupen64plus_next_gles2", "mupen64plus_next" -> "Mupen64Plus-Next"
            "parallel_n64" -> "ParaLLEl N64"
            "fbneo" -> "FinalBurn Neo"
            "mame2003_plus" -> "MAME 2003-Plus"
            "genesis_plus_gx" -> "Genesis Plus GX"
            "picodrive" -> "PicoDrive"
            "flycast" -> "Flycast"
            "nestopia" -> "Nestopia"
            "fceumm" -> "FCEUmm"
            "ppsspp" -> "PPSSPP"
            "melonds" -> "melonDS"
            "desmume" -> "DeSmuME"
            "dolphin" -> "Dolphin"
            "mednafen_pce_fast" -> "Beetle PCE Fast"
            "mednafen_saturn" -> "Beetle Saturn"
            "yabasanshiro" -> "YabaSanshiro"
            "stella" -> "Stella"
            else -> stem.ifBlank { "RetroArch" }
        }
    }

    /** Builds the native `.slangp` reference preset file content for Vulkan shaders. */
    fun buildSlangpReference(
        dataDir: String,
        shader: RetroShaderPreset,
        externalStorageRoot: String? = null,
        fileExists: (String) -> Boolean = { false },
    ): String? {
        val shaderPath = resolveAccessibleShaderPath(
            externalStorageRoot = externalStorageRoot,
            dataDir = dataDir,
            preset = shader,
            fileExists = fileExists,
        ) ?: return null
        return "#reference \"$shaderPath\"\n"
    }

    fun resolveShaderPath(dataDir: String, preset: RetroShaderPreset): String? {
        val relative = preset.slangRelativePath ?: return null
        val cleanRoot = dataDir.trim().trimEnd('/')
        return "$cleanRoot/$relative"
    }

    /**
     * Resolves a `.slangp` preset path preferring the accessible shared folder
     * `<externalStorageRoot>/RetroArch/<relative>` before falling back to RetroArch's
     * private `<dataDir>/<relative>` directory.
     */
    fun resolveAccessibleShaderPath(
        externalStorageRoot: String?,
        dataDir: String,
        preset: RetroShaderPreset,
        fileExists: (String) -> Boolean = { false },
    ): String? {
        val relative = preset.slangRelativePath ?: return null
        val cleanExternal = externalStorageRoot?.trim()?.trimEnd('/').orEmpty()
        if (cleanExternal.isNotBlank()) {
            val sharedCandidate = "$cleanExternal/RetroArch/$relative"
            if (fileExists(sharedCandidate)) return sharedCandidate
        }
        return if (dataDir.isNotBlank()) resolveShaderPath(dataDir, preset) else null
    }

    /** RetroArch's own per-core preset file (what "Preset de RetroArch (núcleo)" means). */
    fun corePresetPath(externalStorageRoot: String, coreName: String): String {
        val dir = coreOverrideDirectoryName(coreName)
        return "${externalStorageRoot.trim().trimEnd('/')}/RetroArch/config/$dir/$dir.slangp"
    }

    /**
     * Shaders the in-game pill can switch live with `SET_SHADER`.
     * Includes both `NONE` (clear shader / sharp pixel) and `BILINEAR` (clear shader / bilinear note).
     */
    fun liveShaderOptions(
        dataDir: String,
        corePresetPath: String?,
        externalStorageRoot: String? = null,
        fileExists: (String) -> Boolean = { false },
    ): List<LiveShaderOption> = buildList {
        if (corePresetPath != null) {
            add(LiveShaderOption(LiveShaderOption.CORE_PRESET_ID, ResolvedRetroVideoProfile.RETROARCH_SHADER_LABEL, corePresetPath))
        }
        add(LiveShaderOption(RetroShaderPreset.NONE.id, "Quitar shader (Nítido)", path = null))
        add(LiveShaderOption(RetroShaderPreset.BILINEAR.id, "Quitar shader (Bilineal)", path = null))
        RetroShaderPreset.entries.forEach { preset ->
            resolveAccessibleShaderPath(
                externalStorageRoot = externalStorageRoot,
                dataDir = dataDir,
                preset = preset,
                fileExists = fileExists,
            )?.let { add(LiveShaderOption(preset.id, preset.label, it)) }
        }
    }

    fun buildOverrides(
        dataDir: String,
        shader: RetroShaderPreset,
        aspect: RetroAspectPreset,
        networkCmdPort: Int = DEFAULT_NETWORK_CMD_PORT,
        includeShader: Boolean = true,
        externalStorageRoot: String? = null,
        fileExists: (String) -> Boolean = { false },
    ): LinkedHashMap<String, String> {
        val shaderPath = resolveAccessibleShaderPath(
            externalStorageRoot = externalStorageRoot,
            dataDir = dataDir,
            preset = shader,
            fileExists = fileExists,
        ).orEmpty()
        val out = LinkedHashMap<String, String>()
        if (includeShader) {
            if (shader.shaderEnabled) {
                // `.slangp` presets require Vulkan (or glcore); force vulkan so `gl` never silently ignores them.
                out["video_driver"] = "vulkan"
            }
            out["video_shader_enable"] = if (shader.shaderEnabled) "true" else "false"
            out["video_shader"] = shaderPath
            out["video_smooth"] = if (shader.videoSmooth) "true" else "false"
        }
        out["aspect_ratio_index"] = aspect.aspectRatioIndex
        out["video_scale_integer"] = if (aspect.integerScale) "true" else "false"
        out["network_cmd_enable"] = "true"
        out["network_cmd_port"] = networkCmdPort.toString()
        return out
    }

    /**
     * Merges [overrides] into [baseConfigText] in RetroArch's `key = "value"` format,
     * replacing existing keys in place and preserving all unrelated user settings.
     */
    fun mergeConfigText(
        baseConfigText: String?,
        overrides: Map<String, String>,
    ): String {
        val remaining = LinkedHashMap(overrides)
        val out = StringBuilder()
        val keyRegex = Regex("""^\s*([A-Za-z0-9_]+)\s*=.*$""")

        if (!baseConfigText.isNullOrEmpty()) {
            baseConfigText.lineSequence().forEach { line ->
                val match = keyRegex.matchEntire(line)
                val key = match?.groupValues?.getOrNull(1)
                if (key != null && remaining.containsKey(key)) {
                    val value = remaining.remove(key).orEmpty()
                    out.append(key).append(" = \"").append(value).append("\"\n")
                } else {
                    out.append(line).append('\n')
                }
            }
        }

        remaining.forEach { (key, value) ->
            out.append(key).append(" = \"").append(value).append("\"\n")
        }

        return out.toString()
    }
}

/** One live shader choice for the in-game pill. [path] null means "turn shaders off" (bare `SET_SHADER`). */
data class LiveShaderOption(val id: String, val label: String, val path: String?) {
    companion object {
        const val CORE_PRESET_ID = "RETROARCH_CORE"
    }
}
