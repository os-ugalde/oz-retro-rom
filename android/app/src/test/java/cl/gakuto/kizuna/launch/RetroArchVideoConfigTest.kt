package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroArchVideoConfigTest {

    private val dataDir = "/data/user/0/com.retroarch.aarch64"

    @Test
    fun sinShaderPresetGeneratesCrispPixelConfigWithUdpEnabled() {
        val cfg = RetroArchConfigBuilder.mergeConfigText(
            baseConfigText = null,
            overrides = RetroArchConfigBuilder.buildOverrides(
                dataDir = dataDir,
                shader = RetroShaderPreset.NONE,
                aspect = RetroAspectPreset.CORE_PROVIDED,
            ),
        )
        assertTrue(cfg.contains("""video_shader_enable = "false""""))
        assertTrue(cfg.contains("""video_shader = """""))
        assertTrue(cfg.contains("""video_smooth = "false""""))
        assertTrue(cfg.contains("""aspect_ratio_index = "22""""))
        assertTrue(cfg.contains("""video_scale_integer = "false""""))
        assertTrue(cfg.contains("""network_cmd_enable = "true""""))
        assertTrue(cfg.contains("""network_cmd_port = "55355""""))
    }

    @Test
    fun bilinearPresetEnablesSmoothWithoutShader() {
        val cfg = RetroArchConfigBuilder.mergeConfigText(
            baseConfigText = null,
            overrides = RetroArchConfigBuilder.buildOverrides(
                dataDir = dataDir,
                shader = RetroShaderPreset.BILINEAR,
                aspect = RetroAspectPreset.RATIO_4_3,
            ),
        )
        assertTrue(cfg.contains("""video_shader_enable = "false""""))
        assertTrue(cfg.contains("""video_smooth = "true""""))
        assertTrue(cfg.contains("""aspect_ratio_index = "0""""))
        assertTrue(cfg.contains("""video_scale_integer = "false""""))
        assertTrue(cfg.contains("""network_cmd_enable = "true""""))
    }

    @Test
    fun crtEasymodeAndLcd3xGenerateExactVulkanSlangPaths() {
        val crtCfg = RetroArchConfigBuilder.mergeConfigText(
            baseConfigText = null,
            overrides = RetroArchConfigBuilder.buildOverrides(
                dataDir = dataDir,
                shader = RetroShaderPreset.CRT_EASYMODE,
                aspect = RetroAspectPreset.RATIO_4_3,
            ),
        )
        assertTrue(crtCfg.contains("""video_driver = "vulkan""""))
        assertTrue(crtCfg.contains("""video_shader_enable = "true""""))
        assertTrue(crtCfg.contains("""video_shader = "/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/crt/crt-easymode.slangp""""))
        assertTrue(crtCfg.contains("""video_smooth = "false""""))
        assertTrue(crtCfg.contains("""aspect_ratio_index = "0""""))

        val lcdCfg = RetroArchConfigBuilder.mergeConfigText(
            baseConfigText = null,
            overrides = RetroArchConfigBuilder.buildOverrides(
                dataDir = dataDir,
                shader = RetroShaderPreset.LCD3X,
                aspect = RetroAspectPreset.PIXEL_PERFECT,
            ),
        )
        assertTrue(lcdCfg.contains("""video_shader_enable = "true""""))
        assertTrue(lcdCfg.contains("""video_shader = "/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/handheld/lcd3x.slangp""""))
        assertTrue(lcdCfg.contains("""aspect_ratio_index = "22""""))
        assertTrue(lcdCfg.contains("""video_scale_integer = "true""""))
        assertTrue(lcdCfg.contains("""network_cmd_enable = "true""""))
    }

    @Test
    fun fullscreen16By9AndAllCrtPresetsResolveCorrectly() {
        val overrides = RetroArchConfigBuilder.buildOverrides(
            dataDir = dataDir,
            shader = RetroShaderPreset.CRT_LOTTES,
            aspect = RetroAspectPreset.FULLSCREEN_16_9,
        )
        assertEquals("1", overrides["aspect_ratio_index"])
        assertEquals("false", overrides["video_scale_integer"])
        assertEquals(
            "/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/crt/crt-lottes.slangp",
            overrides["video_shader"],
        )
        assertEquals(
            "/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/crt/crt-geom.slangp",
            RetroArchConfigBuilder.resolveShaderPath(dataDir, RetroShaderPreset.CRT_GEOM),
        )
        assertEquals(
            "/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/crt/zfast-crt.slangp",
            RetroArchConfigBuilder.resolveShaderPath(dataDir, RetroShaderPreset.ZFAST_CRT),
        )
    }

    @Test
    fun mergeConfigTextPreservesBaseSettingsAndReplacesOverridesInPlace() {
        val base = """
            video_driver = "vulkan"
            rgui_config_directory = "/storage/emulated/0/RetroArch/config"
            video_shader_enable = "false"
            video_smooth = "true"
            aspect_ratio_index = "1"
            network_cmd_enable = "false"
        """.trimIndent()

        val merged = RetroArchConfigBuilder.mergeConfigText(
            baseConfigText = base,
            overrides = RetroArchConfigBuilder.buildOverrides(
                dataDir = dataDir,
                shader = RetroShaderPreset.CRT_EASYMODE,
                aspect = RetroAspectPreset.PIXEL_PERFECT,
            ),
        )

        assertTrue(merged.contains("""video_driver = "vulkan""""))
        assertTrue(merged.contains("""rgui_config_directory = "/storage/emulated/0/RetroArch/config""""))
        assertTrue(merged.contains("""video_shader_enable = "true""""))
        assertTrue(merged.contains("""video_smooth = "false""""))
        assertTrue(merged.contains("""aspect_ratio_index = "22""""))
        assertTrue(merged.contains("""video_scale_integer = "true""""))
        assertTrue(merged.contains("""network_cmd_enable = "true""""))
        assertTrue(merged.contains("""network_cmd_port = "55355""""))
        assertFalse(merged.contains("""network_cmd_enable = "false""""))
        assertFalse(merged.contains("""video_shader_enable = "false""""))
    }

    @Test
    fun coreOverrideDirectoryNameAndSlangpReferenceMatchRetroArchConventions() {
        assertEquals("PCSX-ReARMed", RetroArchConfigBuilder.coreOverrideDirectoryName("pcsx_rearmed_libretro_android.so"))
        assertEquals("Snes9x", RetroArchConfigBuilder.coreOverrideDirectoryName("snes9x_libretro_android.so"))
        assertEquals("mGBA", RetroArchConfigBuilder.coreOverrideDirectoryName("mgba_libretro_android.so"))
        assertEquals("FinalBurn Neo", RetroArchConfigBuilder.coreOverrideDirectoryName("fbneo_libretro_android.so"))
        assertEquals(
            "#reference \"/data/user/0/com.retroarch.aarch64/shaders/shaders_slang/crt/crt-easymode.slangp\"\n",
            RetroArchConfigBuilder.buildSlangpReference(dataDir, RetroShaderPreset.CRT_EASYMODE),
        )
        assertEquals(null, RetroArchConfigBuilder.buildSlangpReference(dataDir, RetroShaderPreset.NONE))
    }

    @Test
    fun crtRoyaleSnesPresetPointsAtRetroArchShaders() {
        assertEquals(
            "$dataDir/shaders/shaders_slang/presets/crt-royale-fast/crt-royale-fast-ntsc-composite-aperture-snes.slangp",
            RetroArchConfigBuilder.resolveShaderPath(dataDir, RetroShaderPreset.CRT_ROYALE_FAST_SNES),
        )
    }

    @Test
    fun withoutAnOzChoiceNoShaderKeysAreWrittenSoTheCorePresetRules() {
        val overrides = RetroArchConfigBuilder.buildOverrides(
            dataDir = dataDir,
            shader = RetroShaderPreset.NONE,
            aspect = RetroAspectPreset.CORE_PROVIDED,
            includeShader = false,
        )
        assertFalse(overrides.keys.any { it.startsWith("video_shader") || it == "video_smooth" })
        assertEquals("true", overrides["network_cmd_enable"])
        val profile = ResolvedRetroVideoProfile(RetroShaderPreset.NONE, RetroAspectPreset.CORE_PROVIDED, "RetroArch", "Global", shaderFromOz = false)
        assertEquals("Preset de RetroArch (núcleo)", profile.shaderLabel)
    }

    @Test
    fun liveShaderListStartsWithCorePresetAndIncludesBilinear() {
        val core = RetroArchConfigBuilder.corePresetPath("/storage/emulated/0/", "swanstation_libretro_android.so")
        assertEquals("/storage/emulated/0/RetroArch/config/SwanStation/SwanStation.slangp", core)
        val options = RetroArchConfigBuilder.liveShaderOptions("/data/user/0/com.retroarch", core)
        assertEquals(LiveShaderOption.CORE_PRESET_ID, options.first().id)
        assertEquals(core, options.first().path)
        assertEquals(null, options.first { it.id == "NONE" }.path)
        assertEquals(null, options.first { it.id == "BILINEAR" }.path)
        assertEquals(
            "/data/user/0/com.retroarch/shaders/shaders_slang/crt/zfast-crt.slangp",
            options.first { it.id == "ZFAST_CRT" }.path,
        )
        assertFalse(RetroArchConfigBuilder.liveShaderOptions("/d", null).any { it.id == LiveShaderOption.CORE_PRESET_ID })
    }

    @Test
    fun resolveAccessibleShaderPathPrefersExternalStorageOverDataDir() {
        val expectedShared = "/storage/emulated/0/RetroArch/shaders/shaders_slang/crt/crt-easymode.slangp"
        val resolved = RetroArchConfigBuilder.resolveAccessibleShaderPath(
            externalStorageRoot = "/storage/emulated/0/",
            dataDir = dataDir,
            preset = RetroShaderPreset.CRT_EASYMODE,
            fileExists = { it == expectedShared },
        )
        assertEquals(expectedShared, resolved)

        val fallback = RetroArchConfigBuilder.resolveAccessibleShaderPath(
            externalStorageRoot = "/storage/emulated/0",
            dataDir = dataDir,
            preset = RetroShaderPreset.CRT_EASYMODE,
            fileExists = { false },
        )
        assertEquals("$dataDir/shaders/shaders_slang/crt/crt-easymode.slangp", fallback)
    }
}
