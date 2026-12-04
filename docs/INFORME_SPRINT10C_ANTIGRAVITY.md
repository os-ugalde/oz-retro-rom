# Informe Sprint 10C — Torrents PS1, Covers Globales/Sagas, Ventana Única y Publicación en Drive (`ag/s10b-retroarch-shaders-real`)

## Cambios Incluidos en esta Build
1. **Torrents PS1 sin quedarse pegados esperando metadatos (`OzViewModel.kt`, `AuthorizedSourceDownloader.kt`):**
   - `resolveOrderedDownloadPlansForInline` ahora consulta `RomgiCatalog` siempre que falte una fuente directa HTTPS (`out.none { it.first.isHttp }`), evitando que un magnet de MiNERVA quede sin alternativa HTTP directa.
   - `AuthorizedSourceDownloader.waitForMetadata(...)` incorpora un timeout duro de `45 s` (`METADATA_HARD_TIMEOUT_MS`) en lugar de esperar indefinidamente si no hay pares activos.
2. **Covers y Logos reales en Buscar, Sagas y Biblioteca (`OzCoverImage.kt`, `SagasScreens.kt`):**
   - Nuevo `OzCoverRuntimeCache` por sesión en `OzCoverImage`: recuerda la URL verificada que sí cargó (evitando reintentar URLs 404 y parpadeos) y lanza automáticamente un respaldo a **SteamGridDB** (`grids`) cuando los candidatos Libretro se agotan (resuelve carátulas vacías en Buscar y en entregas de Sagas).
   - Nuevo botón **"CARÁTULAS"** (`Sync`) en `SagaHeroBanner` (`SagasScreens.kt`) que fuerza la sincronización del logo oficial (`saga-v2-${saga.id}`) y las carátulas de todas las entregas de la saga con progreso en vivo.
3. **Menús más compactos en una sola ventana para Landscape (`HylianSettingsScreen.kt`, `GameDetailScreen.kt`):**
   - Sidebar de Ajustes compactado (`heightIn(min = 38.dp)`, `spacedBy(3.dp)`) para mostrar las 6 categorías en una sola pantalla horizontal de `360–411 dp`.
   - Columna derecha de `GameDetailScreen` compactada (`spacedBy(7.dp)`) para mostrar título, botón Jugar, acciones rápidas y sinopsis sin scroll innecesario.
4. **Publicación automática en Google Drive (`GEMINI.md`):**
   - Registrada la regla permanente para subir cada sprint (APK + `.md` de cambios) a `OzretroRom/APK-Sprints/<Sprint>/`.

## Verificación Ejecutada
- **Comando:** `$env:TEMP='F:\tmp'; $env:TMP='F:\tmp'; Set-Location android; .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon`
- **Resultado:** **PASS** — **368/368** tests en verde (**0 fallos**, **0 errores**, **0 omitidos**).
- **APK:** `OzRetroRom-Sprint10C.apk` (`47,729,941 bytes` / `45.52 MB`).
