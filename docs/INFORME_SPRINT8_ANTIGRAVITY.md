# Informe Sprint 8 (Ergonomía GameSir X5 Lite + Correcciones `unslop-anything` + Overlay Grafito) — Antigravity

Fecha: 2026-12-03 · Workspace: `F:\OzretroRom` · Rama: `ag/s8-ux-mando-unslop` (desde `ag/s7-torrents-catalogo-ftp` `fbdc9fc`).

---

## 1. Qué se implementó en el Sprint 8

### Bloque 1 — Ergonomía de Mando, Foco y Teclado
1. **Teclado y botón `B` en `Buscar` y `Bóveda` (`OzHudPrimitives.kt`, `OzSearchAddScreen.kt`, `OzApp.kt`):**
   - `OzHudSearchField` ahora usa `readOnly = !editing` para **no abrir el teclado automáticamente** al pasar el foco con mando; solo lo abre al pulsar `A`/`Enter` o tocar el campo.
   - `SearchInputBackPolicy` + `GamepadImeGuard` interceptan `B`/`Back` globalmente en `OzApp` y en `OzHudSearchField`: el **primer `B`** cierra el teclado y libera foco (`clearFocus()`), manteniéndote en la pantalla; recién el **segundo `B`** navega atrás.
   - Se agregó `.imePadding()` en `OzSearchAddScreen` y se oculta la barra/hoja flotante mientras el IME está abierto (`WindowInsets.ime`), eliminando el indicador flotante sobre el teclado.
2. **1 solo pulso en Ajustes + Scroll con mando + Detección automática (`OzHudPrimitives.kt`, `HylianSettingsScreen.kt`, `OzControllerTestDialog.kt`):**
   - Se eliminó el `.focusable()` redundante antes de `.clickable()` en `OzHudButton`, `OzHudChip` y `OzOverlayActionRow`: ahora **1 solo pulso de `A` (o 1 toque)** selecciona y ejecuta inmediatamente.
   - Todos los ítems de **`Mando y Controles`** son enfocables para scrollear arriba/abajo con D-pad/stick en horizontal.
   - `detectConnectedGamepads()` + `rememberConnectedGamepads()` usan `InputManager` + `InputDevice.getDeviceIds()` + `InputDeviceListener` (filtrando `SOURCE_GAMEPAD`/`SOURCE_JOYSTICK` físicos) para mostrar automáticamente `"<Nombre> · Conectado"` (ej. `GameSir X5 Lite · Conectado`).
3. **Disco girando estático (`activity_session.xml`):**
   - Se movió `preparationCompose` fuera de `<ScrollView>` como hijo directo del `<FrameLayout>` raíz (`match_parent` × `match_parent`), dejándolo centrado y fijo sin scroll vertical.

### Bloque 2 — Críticos y Noticeable de `unslop-anything`
4. **Confirmación antes de borrar ROM (`GameDetailScreen.kt`):**
   - `onDeleteLocal` abre un `AlertDialog` con el título del juego (`Cancelar` / `Borrar ROM`) operable con mando y tacto antes de ejecutar `viewModel.deleteDownloadedRom(currentGame.id)`.
5. **Botón de ordenar enfocable + Estados reales Paging 3 (`OzLibraryScreen.kt`):**
   - `OzSortIconButton` ahora expone `semantics { contentDescription = "Ordenar biblioteca" }`, foco activo con anillo y área táctil `>= 48.dp`.
   - `resolveLibraryContentState(games.loadState.refresh, games.itemCount)` separa **`LOADING`** (spinner), **`ERROR`** (mensaje + botón `Reintentar` llamando `games.retry()`), **`EMPTY`** y **`CONTENT`**.
6. **Higiene táctil y anti-slop (`OzLibraryScreen.kt`, `OzHomeScreen.kt`, `OzApp.kt`, `SagasScreens.kt`, `HylianSettingsScreen.kt`):**
   - Objetivos táctiles ampliados a `>= 48.dp` en botones de ordenamiento, filas de lista, limpiar búsqueda y menú del hero.
   - Micro-etiquetas (`7.8.sp`, `8.sp`) elevadas a `11.sp` y `height(38.dp)` sustituido por `heightIn(min = 38.dp)`.
   - Reemplazados todos los usos de `Icons.Rounded.AutoAwesome` y `"✨ "` por `Icons.Rounded.FactCheck` / `Icons.Rounded.Tune` y texto limpio.

### Bloque 3 — Layout Horizontal + Overlay In-Game sobrio
7. **Barra superior compacta en horizontal (`OzApp.kt`):**
   - En `OzShellLayout.LANDSCAPE_HANDHELD`, se reemplazó el rail lateral izquierdo por la barra superior compacta (`OzDesktopTopBar`), dando 100% de ancho a `Inicio`, `Bóveda`, `Sagas` y `Buscar`.
8. **Overlay In-Game grafito sobrio (`OzInGameMenuContent.kt`):**
   - Panel principal actualizado a **grafito oscuro translúcido (`#0F131D`, alpha `0.90`)** con acentos discretos.
   - Botón **`Salir a Oz`** igualado a `48.dp` al igual que `REANUDAR JUEGO` y el resto de filas del menú.
   - En Shaders, botones `Shader anterior` / `Siguiente shader` con feedback visual inmediato al pulsar y nota breve sobre el ciclo UDP en vivo.

---

## 2. Archivos creados / modificados (12)

- **Android — Producción (10):**
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/OzApp.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/components/OzHudPrimitives.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/OzInGameMenuContent.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzControllerTestDialog.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzHomeScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzLibraryScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzSearchAddScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/SagasScreens.kt`
  - `android/app/src/main/res/layout/activity_session.xml`
- **Android — Tests (1):**
  - `android/app/src/test/java/cl/gakuto/kizuna/Sprint8UxMandoUnslopTest.kt` *(nuevo, 4 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT8_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **347 passed, 0 failed, 0 skipped** (incluye los 4 tests nuevos de `Sprint8UxMandoUnslopTest`). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.52 MB` / `47,729,941 bytes`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 8)* | **NOT RUN** | Última ejecución en Sprint 7: 34/34 PASS. |
