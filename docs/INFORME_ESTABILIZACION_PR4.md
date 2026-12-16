# Informe de Estabilización Definitiva PR #4 (`ag/s10b-retroarch-shaders-real`)

## Resumen Ejecutivo
Se resolvieron los hallazgos `Major` de CodeRabbit en PR #4 y los bugs observados en dispositivo físico (Xiaomi 14T · Android 16 · `com.retroarch.aarch64` · GameSir X5 Lite), cerrando con **368/368** tests unitarios en verde y **0 fallos**.

## Correcciones Aplicadas

1. **RetroArch nunca arranca "desde cero" (`RetroArchManager.kt`, `RetroArchVideoConfig.kt`, `SessionActivity.kt`):**
   - Eliminado el paso de un `CONFIGFILE` vacío/sintético cuando Scoped Storage bloquea la lectura del `retroarch.cfg` base.
   - `buildDirectLaunchIntent` siempre pasa `defaultConfigPath(packageName)` para preservar intactos el gamepad, idioma y ajustes del usuario.
   - Los shaders Vulkan y aspecto ahora se aplican vía **overrides nativos de RetroArch** en `/storage/emulated/0/RetroArch/config/<CoreName>/<RomBaseName>.cfg` + `.slangp` (`#reference "<shaderPath>"`) mediante `writeNativeGameOverride(...)`.

2. **Búsqueda funcional y sin robo de foco (`OzHudPrimitives.kt`, `OzLibraryScreen.kt`, `OzApp.kt`):**
   - `OzHudSearchField` mantiene `readOnly = false` (editable al tacto en portrait y landscape; primer `B` cierra teclado y libera foco).
   - `OzLibraryScreen`: `shiftSection` envuelto en `rememberUpdatedState` y la restauración de foco se omite mientras el buscador esté enfocado o con texto (`GamepadImeGuard.searchFieldFocused || query.isNotBlank()`).
   - `OzApp`: cierre de IME con `B` con fallback global (`rootKeyboardController?.hide()` + `rootFocusManager.clearFocus(force = true)`) para cubrir `CatalogHubScreen` y cualquier `OutlinedTextField`.

3. **Menú en Landscape sin conflicto con la barra de Android (`OzApp.kt`):**
   - Eliminado el swipe desde el borde superior que chocaba con el panel de notificaciones de Android.
   - Reemplazado por una pastilla discreta en la esquina superior izquierda (`top = 12.dp, start = 12.dp`, área táctil `>= 48.dp`) + invocación por mando (`ButtonMode`/`Menu`/`Select`) y auto-ocultado al elegir destino, tocar fuera o tras 4 s de inactividad.

4. **Overlay In-Game: pestaña `Video` sin crash y UDP honesto (`OzInGameMenuContent.kt`, `OzInGameOverlayService.kt`, `RetroArchNetworkCommands.kt`):**
   - **Causa raíz corregida:** `OzVideoShadersDeck` tenía un `verticalScroll` anidado dentro del `verticalScroll` de portrait (`Constraints.Infinity`), lo que cerraba el servicio del overlay al tocar la pestaña `Video`. Corregido con `scrollable = true` en landscape y `scrollable = false` en portrait.
   - `OverlayCommandCoordinator` cancela el auto-pause pendiente si el menú se cierra mientras `GET_STATUS` sigue en vuelo (cero doble `PAUSE_TOGGLE`).
   - Acciones UDP reportan honestamente `"Enviado"` sin asumir confirmación falsa, y `saveStateSlot(0)` / `loadStateSlot(0)` usan `SAVE_STATE` / `LOAD_STATE` para compatibilidad con versiones anteriores de RetroArch.

5. **Pantalla de carga sin giro Portrait→Landscape y sin cortes (`AndroidManifest.xml`, `SessionActivity.kt`, `RetroPreparationPanel.kt`):**
   - `SessionActivity` configurada con `android:screenOrientation="behind"` para heredar instantáneamente la orientación de `MainActivity`.
   - `showSourceRequired()` oculta `binding.preparationCompose` (`View.GONE`) para no tapar el botón `ELEGIR ROM`.
   - Bloque `"¿Sabías que...?"` con `maxLines = 5` y `wrapContentHeight()`.

6. **Descripción completa y `"Ver más / Ver menos"` real (`GameDetailScreen.kt`):**
   - `GameHookSynopsisSection` usa `animateContentSize()`, `maxLines = if (expanded) Int.MAX_VALUE else 4` y un botón pill con área táctil `heightIn(min = 38.dp)` enfocable con mando y tacto.

7. **Covers y logos reales en Sagas (`SagasScreens.kt`, `SagasRepository.kt`, `SteamGridDbClient.kt`):**
   - Validación estricta `pickTrustedSagaMatch` + clave de caché versionada `"saga-v2-${saga.id}"` + `buildEntryCoverCandidates` con `Named_Boxarts`, `Named_Snaps`, `Named_Titles` y respaldo SteamGridDB cacheado por sesión.

8. **FTP y Mando (`FtpBackgroundManager.kt`, `FtpAndHubModals.kt`, `OzControllerTestDialog.kt`):**
   - `FtpBackgroundManager.cancelTransfer(jobId)` cierra inmediatamente el socket de control y el socket de datos activo (`abortSockets()`).
   - Preset `EmuELEC` en `FtpAndHubModals.kt` limpia `pathOverrides = emptyMap()` antes de aplicar rutas EmuELEC (eliminando overrides residuales de PS4).
   - `OzControllerTestDialog` reenvía `OnGenericMotionListener` desde la ventana del `Dialog` hacia `GamepadInputBus` para capturar ejes analógicos (`L2`/`R2`, sticks) dentro del diálogo.

9. **Descargas PS1 con `.chd`/`.pbp` prioritario y soporte completo `.cue`/`.bin` (`InternetArchiveDirectResolver.kt`, `RomArchivePreparer.kt`, `PersistentRomLibrary.kt`):**
   - `InternetArchiveDirectResolver` prioriza `.chd` y `.pbp` sobre `.zip` para PS1 incluso a través de múltiples resultados de búsqueda.
   - `RomArchivePreparer` extrae de forma atómica ZIPs PS1 con `.cue` + todas sus pistas `.bin` referenciadas (`parseCueReferencedFiles`), y `PersistentRomLibrary.persist(...)` guarda las pistas `.bin` junto al `.cue` dentro de una subcarpeta dedicada del juego.

## Verificación Ejecutada
- **Tests unitarios nuevos/actualizados:** `RomArchivePreparerOpticalTest.kt` (extracción atómica de ZIP PS1 `.cue` + 2 pistas `.bin`), `RetroArchVideoConfigTest.kt` (directorios nativos por core y `#reference` `.slangp`), `Ps1ArchivePreparationTest.kt`, `RomArchivePreparerArchiveAsRomsetAnchorTest.kt`, `RetroArchNetworkCommandsTest.kt`.
- **Comando:** `$env:TEMP='F:\tmp'; $env:TMP='F:\tmp'; Set-Location android; .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` + `.\gradlew.bat testDebugUnitTest --no-daemon`
- **Resultado:** **PASS** — **368/368** tests en verde (**0 fallos**, **0 errores**, **0 omitidos**).
- **APK generado:** `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`47,729,941 bytes` / `45.52 MB`).
