# Informe Sprint 9 (UX Horizontal Minimalista + FTP por Consola en Ajustes) — Antigravity

Fecha: 2026-12-03 · Workspace: `F:\OzretroRom` · Rama: `ag/s9-handheld-polish-ftp` (desde `ag/s8-ux-mando-unslop` `8f6d280`).

---

## 1. Qué se implementó en el Sprint 9

1. **Higiene Git (`.gitignore`):**
   - Agregadas las carpetas locales `.claude/`, `.gemini/` y `.unslop-anything/` a `.gitignore` para mantener `git status` completamente limpio.

2. **Barra superior minimalista de solo íconos + Buscar desplegable (`OzApp.kt`):**
   - En orientación horizontal (`OzShellLayout.LANDSCAPE_HANDHELD`), se creó `OzHandheldTopBar` (`48.dp`) con íconos limpios y enfocables (`>= 48.dp` de área táctil, `contentDescription` accesible, foco visible y cero bordes en reposo) en lugar de textos.
   - El ícono de **Buscar (lupa)** despliega un buscador inline en la barra superior (`handheldSearchExpanded`) que se abre al tocar o pulsar `A` y se repliega con `B` sin sacarte de tu pantalla actual.

3. **Ficha de Juego en horizontal sin doble scroll (`GameDetailScreen.kt`):**
   - Se eliminó el doble `LazyColumn` independiente en horizontal.
   - Nueva composición limpia en 2 columnas:
     - **Izquierda (estática, sin scroll):** botón volver, badge de consola, carátula limpia y píldora de estado local + tamaño.
     - **Derecha (un único flujo vertical):** Título/Logo → botón principal **`Jugar ahora`** → fila compacta de acciones secundarias (`Idioma`, `Favorito`, `Enviar FTP`, `Borrar ROM`) → descripción + RetroAchievements + Saga.

4. **Pestaña `Sagas` limpia y directa en horizontal (`SagasScreens.kt`):**
   - En horizontal (`isWide`), se eliminó el bloque superior redundante (`SAGAS` + subtítulo) dejando una sola fila compacta de filtros + búsqueda (`6.dp` de margen vertical) para que las tarjetas/banners de sagas protagonicen la pantalla desde el primer píxel.

5. **Servidor FTP y Rutas por Consola directo en Ajustes (`HylianSettingsScreen.kt`, `FtpAndHubModals.kt`):**
   - Se añadió la sección dedicada **`Servidor FTP y Rutas por Consola`** en Ajustes (operable en 1 solo pulso con mando), mostrando la vista previa de rutas activas (`Base`, `PS1`, `Dreamcast`) y botones de 1 toque para:
     - **EmuELEC** (por defecto para sistemas clásicos: `/storage/roms`)
     - **PS1 — DuckStation:** `data/duckstation/games`
     - **Dreamcast — Resonance:** `data/resonance/games`
   - Botón principal **`Configurar servidor FTP y carpetas`** abre `FtpConfigModal` (que también incluye los 3 presets y edición manual).

---

## 2. Archivos creados / modificados (8)

- **Repo (1):**
  - `.gitignore`
- **Android — Producción (5):**
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/OzApp.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/SagasScreens.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/FtpAndHubModals.kt`
- **Android — Tests (1):**
  - `android/app/src/test/java/cl/gakuto/kizuna/Sprint9HandheldPolishFtpTest.kt` *(nuevo, 2 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT9_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **349 passed, 0 failed, 0 skipped** (incluye los 2 tests nuevos de `Sprint9HandheldPolishFtpTest` verificando persistencia JSON de PS1 DuckStation y Dreamcast Resonance + EmuELEC). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK final en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.52 MB` / `47,729,941 bytes`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 9)* | **NOT RUN** | Última ejecución en Sprint 7: 34/34 PASS. |
