# Informe Sprint 3 (Descargas confiables y suite 100% en verde) — Antigravity

Fecha: 2026-11-30 · Workspace: `F:\OzretroRom` · Rama: `ag/s3-descargas` (desde `ag/s2-no-perder`).

---

## 1. Qué se implementó en el Sprint 3

1. **Cola real por tarea (`RomDownloadForegroundService.kt`, `RomDownloadJobService.kt`, `RomDownloadScheduler.kt`):**
   - `RomDownloadJobService` (Android 14+) mantiene mapas concurrentes `jobs[taskId]` y `engines[taskId]`: una descarga nunca cancela otra, y `onNetworkChanged` / `onStopJob` actúan solo sobre su `taskId`.
   - `RomDownloadForegroundService` (Android < 14) mantiene `jobs[gameId]` + `Semaphore(1)` secuencial; **no pisa** la notificación foreground activa cuando se encola una tarea `QUEUED`, y si `findByTaskId()` devuelve `null` tras `startForegroundService()`, cumple el contrato `startForeground()` antes de `stopSelf()` para evitar `ForegroundServiceDidNotStartInTimeException`.
   - `RomDownloadScheduler.cancel()` marca `CANCELLED` primero y en Android 14+ cancela exclusivamente vía `JobScheduler` (en `else`, solo en pre-14, envía `ACTION_CANCEL` con `EXTRA_GAME_ID` a `RomDownloadForegroundService`).

2. **Espacio real (`StatFs`) y ZIP (`RomPayloadPolicy.kt`, `BackgroundRomDownloadEngine.kt`, `RomArchivePreparer.kt`):**
   - Chequeo previo a la descarga con `StatFs` (restante + margen 10 % / mín. 32 MB, o tamaño de archivo para comprimidos), fallando rápido con `TransferFailure.NoSpace` (`RetryDisposition.USER_ACTION`, no reintentable).
   - Antes de extraer un ZIP en `RomArchivePreparer.prepareZip()`, lee el **tamaño descomprimido exacto del directorio central del ZIP** (`selected.size`) y exige espacio suficiente (+ 10 % / mín. 32 MB) antes de escribir bytes.

3. **Integridad, rechazo de HTML, hashes y reintentos tipados (`HttpTransferRecovery.kt`, `AuthorizedSourceDownloader.kt`, `BackgroundRomDownloadEngine.kt`):**
   - Se extendió `TransferFailure` con `NoSpace` (`USER_ACTION`), `UnexpectedHtml` (`NEXT_CANDIDATE`) y `HashMismatch` (`NEXT_CANDIDATE`).
   - Se eliminó la clasificación de reintentos por texto de `error.message` en `BackgroundRomDownloadEngine.kt`: ahora se decide únicamente por `TransferFailure.retryDisposition` / tipo de excepción.
   - `AuthorizedSourceDownloader` rechaza respuestas `text/html` / `application/xhtml+xml` por `Content-Type` y magic bytes (borrando el archivo para nunca conservar páginas web como parciales reanudables).
   - Validación real de **SHA-1 / CRC32** (`RomPayloadPolicy.verifyExpectedHash`) alimentada desde los metadatos de Internet Archive (`AuthorizedSource.expectedSha1` / `expectedCrc32`), descartando el archivo si falla la integridad.

4. **Catálogo, IDs reales, pisos por consola y suite 100% en verde (`InternetArchiveDirectResolver.kt`, `RomPayloadPolicy.kt`, `RomPreparedPayloadValidator.kt`, `RomPreparedFileValidator.kt`, `GbaSourceIndexCatalogTest.kt`):**
   - `PLATFORM_TERMS` completado con todos los IDs exactos de `libretro_systems.json` (`gamecube`, `master-system`, `game-gear`, `sega-32x`, `atari-2600/5200/7800/lynx/jaguar`, `pc-engine`, `pc-engine-cd`, `pc-fx`, `wonderswan*`, `ngp*`, `colecovision`, `commodore-64`, `amiga`, `msx*`, `fds`, `n64dd`, `dsi`, `pokemon-mini`, `virtual-boy`, `scummvm`).
   - Tabla única de extensiones en `RomPayloadPolicy.preferredExtensions(systemId)`.
   - Pisos mínimos por consola con `>=` (acepta Atari 2600 de 2–4 KB y lanzadores `.scummvm` pequeños; rechaza SNES/PS1 truncados de 5 KB; pisos hardware completos en resolución remota de catálogo) y propagación de `systemId` real a `validateMultiDiscPlaylist()`.
   - Reparado el último fallo preexistente (`GbaSourceIndexCatalogTest`) y añadida la suite `RomPayloadPolicyTest` (6 tests).

---

## 2. Archivos creados / modificados (15)

- **Android — Producción (12):**
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomPayloadPolicy.kt` *(nuevo)*
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/HttpTransferRecovery.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/data/AppPreferences.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomDownloadForegroundService.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomDownloadJobService.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomDownloadScheduler.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/BackgroundRomDownloadEngine.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/AuthorizedSourceDownloader.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomArchivePreparer.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomPreparedPayloadValidator.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/RomPreparedFileValidator.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/catalog/sourceindex/InternetArchiveDirectResolver.kt`
- **Android — Tests (2):**
  - `android/app/src/test/java/cl/gakuto/kizuna/catalog/sourceindex/GbaSourceIndexCatalogTest.kt`
  - `android/app/src/test/java/cl/gakuto/kizuna/launch/RomPayloadPolicyTest.kt` *(nuevo)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT3_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de validación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest --no-daemon` *(con `TEMP/TMP` en `F:`)* | **PASS** | **322 passed, 0 failed** (100% en verde, incluyendo `GbaSourceIndexCatalogTest`, `PersistentRomLibraryBehaviorTest` y los 6 nuevos de `RomPayloadPolicyTest`). |
| **Compilación APK Debug** | `.\gradlew.bat assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`47,7 MB`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 3)* | **NOT RUN** | Última ejecución en Sprint 2: 34/34 PASS. |

---

## 4. Qué queda para el Sprint 4 (`ag/s4-verdad`)

- Quitar los logros simulados por `hashCode()` en `GameDetailScreen.kt` y mostrar un estado honesto `"Sin datos de logros"` (con ícono propio de OZ, sin bloque `?` de Mario).
- En el overlay (`OzInGameOverlayService.kt` / `OzInGameMenuContent.kt` / `RetroArchNetworkCommands.kt`):
  - Consultar `GET_STATUS` antes de pausar/reanudar (serializando cierre y carga rápida para evitar carreras `LOAD_STATE_SLOT` vs `PAUSE_TOGGLE` y cierres rápidos `< 450 ms`).
  - Reemplazar los comandos inexistentes (`STATE_SLOT <n>`, `ASPECT_RATIO_TOGGLE`) por `SAVE_STATE_SLOT <n>` / `LOAD_STATE_SLOT <n>`, parsear `GET_STATUS` limpiando `,crc32=...`, etiquetar shaders/señal/aspecto con honestidad y agregar botones reales `Shader anterior / Siguiente shader`.
  - Slots de guardado iniciando en `"Sin datos"` en lugar de fechas inventadas.
