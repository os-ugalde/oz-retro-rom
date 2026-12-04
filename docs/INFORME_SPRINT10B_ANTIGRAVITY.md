# Informe Sprint 10B — Shaders, Filtros y Aspecto Reales para RetroArch Vulkan (`ag/s10b-retroarch-shaders-real`)

## Resumen Ejecutivo
Se implementó la configuración y aplicación **real** de shaders Vulkan (`.slangp`), filtrado bilinear, relación de aspecto, escala entera y comandos UDP al lanzar `com.retroarch.aarch64`, con soporte de preset global, override opcional por consola y acceso rápido por juego, además de coherencia visual en el Overlay in-game.

## Cambios Implementados

1. **Modelo de Presets Reales y Generador de Config (`RetroArchVideoConfig.kt`):**
   - **7 presets de Shader/Filtro (Vulkan `.slangp`):**
     - `Sin shader (Nítido / Pixel)` (`video_shader_enable = "false"`, `video_smooth = "false"`)
     - `Suavizado Bilinear` (`video_shader_enable = "false"`, `video_smooth = "true"`)
     - `CRT Easymode` (`.../shaders/shaders_slang/crt/crt-easymode.slangp`)
     - `CRT Geom` (`.../shaders/shaders_slang/crt/crt-geom.slangp`)
     - `Zfast CRT (ligero)` (`.../shaders/shaders_slang/crt/zfast_crt.slangp`)
     - `CRT Lottes` (`.../shaders/shaders_slang/crt/crt-lottes.slangp`)
     - `Handheld LCD3x` (`.../shaders/shaders_slang/handheld/lcd3x.slangp`)
   - **4 presets de Aspecto y Escala:**
     - `Original del núcleo` (`aspect_ratio_index = "22"`, `video_scale_integer = "false"`)
     - `4:3 Clásico` (`aspect_ratio_index = "0"`, `video_scale_integer = "false"`)
     - `Pixel Perfect (Entero)` (`aspect_ratio_index = "22"`, `video_scale_integer = "true"`)
     - `Pantalla completa (16:9)` (`aspect_ratio_index = "1"`, `video_scale_integer = "false"`)
   - `RetroArchConfigBuilder.mergeConfigText(...)` preserva las líneas base legibles del `retroarch.cfg` del usuario (como `video_driver = "vulkan"` y `rgui_config_directory`) mientras sobreescribe explícitamente `video_shader_enable`, `video_shader`, `video_smooth`, `aspect_ratio_index`, `video_scale_integer`, `network_cmd_enable = "true"` y `network_cmd_port = "55355"`.

2. **Preferencias con jerarquía Juego > Plataforma > Global (`AppPreferences.kt`):**
   - `retroShaderPreset`, `retroAspectPreset`, `platformShaderPreset`/`Aspect`, `gameShaderPreset`/`Aspect` y `resolveVideoProfile(gameId, systemId)`.

3. **Aplicación real al lanzar RetroArch (`RetroArchManager.kt`, `SessionActivity.kt`):**
   - `RetroArchManager.prepareLaunchConfigFile(...)` genera `oz_launch_override.cfg` en `/storage/emulated/0/RetroArch/config/` (con fallback a almacenamiento externo de app / caché) usando el `dataDir` real del paquete instalado (`/data/user/0/com.retroarch.aarch64`) y lo pasa vía `EXTRA_CONFIGFILE`.

4. **UI en Ajustes, Ficha de Juego y Overlay In-Game (`HylianSettingsScreen.kt`, `GameDetailScreen.kt`, `OzInGameOverlayService.kt`, `OzInGameMenuContent.kt`):**
   - **Ajustes → Emuladores:** nueva sección *"Video, Shaders y Aspecto (RetroArch Vulkan)"* con selector global y overrides por consola (`PS1`, `SNES`, `N64`, `GBA`, `Arcade`, `Genesis`, `Dreamcast`).
   - **Ficha de Juego:** chip rápido `Shader: <preset>` con diálogo enfocable para override por título o volver a *"Por defecto"*.
   - **Overlay In-Game:** `OzVideoShadersDeck` muestra el **shader y aspecto activos al lanzar** junto a los botones UDP en vivo (`Shader anterior` / `Siguiente shader`).

## Verificación Ejecutada
- **Tests unitarios nuevos:** `RetroArchVideoConfigTest.kt` (5 tests validando `Sin shader`, `Bilinear`, `CRT Easymode`, `CRT Geom`, `Zfast CRT`, `CRT Lottes`, `LCD3x`, `Original`, `4:3`, `Pixel Perfect`, `16:9`, `network_cmd_enable = "true"`, `network_cmd_port = "55355"` y preservación de config base).
- **Comando:** `$env:TEMP='F:\tmp'; $env:TMP='F:\tmp'; Set-Location android; .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon`
- **Resultado:** **PASS** — **363/363** tests en verde (**0 fallos**, **0 errores**, **0 omitidos**).
- **APK generado:** `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`47,729,941 bytes` / `45.52 MB`).
