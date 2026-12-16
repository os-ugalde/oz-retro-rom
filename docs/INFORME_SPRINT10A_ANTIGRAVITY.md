# Informe Sprint 10A — Modo Consola Fullscreen en Landscape (`ag/s10a-fullscreen-hud-sagas`)

## Resumen Ejecutivo
Se implementó el modo consola a pantalla completa real en orientación horizontal (`LANDSCAPE_HANDHELD`), integrando estado del sistema en el HUD de OZ, barra superior auto-oculta con control por mando y tacto, y tarjetas de Sagas más compactas sin recortes.

## Cambios Implementados

1. **Pantalla completa inmersiva real (`MainActivity.kt`, `SessionActivity.kt`):**
   - Activado `WindowCompat.setDecorFitsSystemWindows(window, false)`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` (API 28+) y `WindowInsetsControllerCompat` con `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` ocultando `WindowInsetsCompat.Type.systemBars()`.
   - Re-aplicado automáticamente en `onWindowFocusChanged(hasFocus)` para mantener ocultas la barra de estado y navegación de Android al volver de diálogos o del emulador.

2. **Estado del sistema integrado en el HUD (`OzSystemStatusCluster.kt`, `OzApp.kt`):**
   - Nuevo componente `OzSystemStatusCluster` (estilo Switch / Steam Deck) con hora local (`HH:mm`), estado Wi-Fi/offline y porcentaje + ícono dinámico de batería/carga (`ACTION_BATTERY_CHANGED` + refresco periódico y `contentDescription` accesible).
   - Helpers puros testeables `OzSystemStatusFormatter` y `OzLandscapeHudPolicy`.

3. **Menú superior auto-oculto en Landscape (`OzApp.kt`):**
   - En `LANDSCAPE_HANDHELD`, el contenido ocupa el **100% de la pantalla** y `OzHandheldTopBar` permanece oculto por defecto.
   - Invocación y repliegue suave (`AnimatedVisibility` con `slideInVertically` / `slideOutVertically` + `fadeIn` / `fadeOut`):
     - **Mando:** `Key.ButtonMode`, `Key.Menu` o `Key.ButtonSelect` alternan el HUD; `Key.ButtonB` / `Key.Back` repliega primero el buscador y luego el HUD.
     - **Táctil:** deslizar hacia abajo desde la franja superior (`24.dp`) o tocar el indicador minimalista centrado en el borde superior; deslizar hacia arriba sobre la barra o elegir cualquier destino/acción repliega el menú automáticamente.

4. **Sagas compactas sin cortes en Landscape (`SagasScreens.kt`):**
   - Grilla horizontal ampliada a **4 columnas** (`5` en pantallas `>= 1080.dp`) con espaciado compacto (`8.dp`).
   - `SagaSpotlightCard` con `heightIn(min = 108.dp)` y `maxLines = 2` en título/tagline; `SagaBannerCard` en proporción panorámica `1.45f` con tipografía `>= 11.sp` y badges sin recortes.

## Verificación Ejecutada
- **Comando:** `$env:TEMP='F:\tmp'; $env:TMP='F:\tmp'; Set-Location android; .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon`
- **Resultado:** **PASS** — **358/358** tests unitarios en verde (**0 fallos**, **0 errores**, **0 omitidos**), incluyendo 4 tests nuevos en `OzSystemStatusClusterTest.kt`.
- **APK generado:** `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`47,729,941 bytes` / `45.52 MB`).
