# Informe Sprint 5 (Lanzamiento fluido, Sagas instantáneas y Colores por plataforma) — Antigravity

Fecha: 2026-12-02 · Workspace: `F:\OzretroRom` · Rama: `ag/s5-lanzamiento-sagas` (desde `ag/s4-verdad` `87994d4`).

---

## 1. Qué se implementó en el Sprint 5

1. **Lanzamiento sin esperas falsas ni doble disco (`GameDetailScreen.kt`, `SessionActivity.kt`, `OzCoverImage.kt`):**
   - Se eliminaron los `delay(520L)` y `delay(900L)` artificiales y el overlay duplicado `launchingOverlayVisible` (`OzSpinningGameDisc`) en `GameDetailScreen.kt`. Ahora el lanzamiento abre `SessionActivity` directamente con **un solo disco/transición limpia**.
   - `OzCoverImage` expone `onLoadedUrl` al cargar con éxito (`onSuccess`), `ArtworkResolver` registra la URL real cargada (`recordLoadedUrl`/`cachedLoadedUrl`) y `GameDetailScreen` la envía en `SessionActivity.EXTRA_COVER_URL` (evitando usar `artworkCandidates.firstOrNull()` a ciegas).

2. **Cero bloqueos en el hilo de UI (`ArtworkResolver.kt`, `GameDetailScreen.kt`, `OzApplication.kt`):**
   - `ArtworkResolver.localArtwork()` ya no indexa carpetas SAF (`DocumentFile.fromTreeUri().listFiles()`) en el hilo de UI: si el árbol aún no está indexado, dispara `warmLocalIndexAsync()` en `Dispatchers.IO` y notifica reactivamente vía `localIndexVersion: StateFlow<Long>`.
   - `resolveRomSizeLabel()` (`ContentResolver.query`) se movió a `LaunchedEffect` + `Dispatchers.IO` en `GameDetailScreen.kt`, mostrando de inmediato la estimación ligera (`estimateRomSizeLabel`).
   - Se agregó `GameDetailSteamGridCache` en memoria por sesión para evitar llamadas repetidas a SteamGridDB al reabrir la misma ficha.

3. **Pestaña `Sagas` instantánea sin parpadeo (`SagasRepository.kt`, `SagasViewModel.kt`, `SagasScreens.kt`, `OzApplication.kt`):**
   - Se añadió `SagasRepository.preload()` y `cachedSagasOrPreload()` respaldados por `cachedSagasRef`, ejecutando `SagasRepository.preload()` en `OzApplication.onCreate()` (`Dispatchers.IO`).
   - `SagasDomainHolder.sagas` pasó de `SharingStarted.WhileSubscribed(5_000)` + `emptyList()` a `SharingStarted.Eagerly` + `SagasRepository.cachedSagasOrPreload()`, eliminando el parpadeo inicial y el estado vacío falso `"0 cronologías curadas"`.

4. **Distinción visual por plataforma en Oscuro y Claro Morado (`ConsolePalette.kt`, `ConsoleBadge.kt`, `OzHudPrimitives.kt`):**
   - Se añadieron `lightAccent` y `lightBadgeBg` de alto contraste (WCAG >= 4.5:1) para PS1, SNES, N64, GBA, Arcade/FBNeo, Dreamcast, Genesis y demás plataformas canónicas en `ConsolePalette`, más `lightInkForAccent()` / `lightTintForAccent()`.
   - `ConsoleBadge` aplica los colores del tema activo (`OzColors.isLightTheme`) y **elimina el borde en reposo**.
   - `OzHudTag` preserva el color de acento de plataforma en Tema Claro Morado con tinta de alto contraste.

---

## 2. Archivos creados / modificados (13)

- **Android — Producción (10):**
  - `android/app/src/main/java/cl/gakuto/kizuna/OzApplication.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/SessionActivity.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/sagas/SagasRepository.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/components/ConsoleBadge.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/components/OzCoverImage.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/components/OzHudPrimitives.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/domain/SagasViewModel.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/SagasScreens.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/theme/ConsolePalette.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/util/ArtworkResolver.kt`
- **Android — Tests (2):**
  - `android/app/src/test/java/cl/gakuto/kizuna/sagas/SagasRepositoryCacheTest.kt` *(nuevo, 2 tests)*
  - `android/app/src/test/java/cl/gakuto/kizuna/ui/compose/theme/ConsolePaletteTest.kt` *(nuevo, 2 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT5_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **333 passed, 0 failed, 0 skipped** (incluye `SagasRepositoryCacheTest` y `ConsolePaletteTest`). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.5 MB`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 5)* | **NOT RUN** | Última ejecución en Sprint 2: 34/34 PASS. |

---

## 4. Qué queda para el Sprint 6

- Pantalla de mando / controles y mejoras pendientes según el plan maestro.
