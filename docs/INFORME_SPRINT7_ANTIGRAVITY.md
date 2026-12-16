# Informe Sprint 7 (Torrents sin estancarse en 0%, Sagas/DDR y FTP por consola) — Antigravity

Fecha: 2026-12-03 · Workspace: `F:\OzretroRom` · Rama: `ag/s7-torrents-catalogo-ftp` (desde `ag/s6-mando` `9158771`).

---

## 1. Qué se implementó en el Sprint 7

1. **Descargas Torrent vs. Directo sin estancarse en `0%` (`AuthorizedSourceDownloader.kt`, `OzViewModel.kt`, `GameDetailScreen.kt`):**
   - Se redujo el timeout de metadatos en `AuthorizedSourceDownloader` de `90 s` a `35 s` y se creó `TorrentFallbackPolicy` (`METADATA_STALL_FALLBACK_MS = 22 s`, `ZERO_PROGRESS_FALLBACK_MS = 30 s`).
   - En `OzViewModel.startInlineDownload()` y `resolveOrderedDownloadPlansForInline()`: si un torrent queda en metadatos o `0%` y existe alternativa HTTPS directa, cancela el torrent estancado y cambia automáticamente al enlace directo (y preserva ambos candidatos cuando `RomgiCatalog` ofrece `https://` + `magnet:`).
   - En `GameDetailScreen.kt` (`InlineDownloadProgressCard`), se distingue explícitamente **`TORRENT`** (fase de metadatos, número de pares y velocidad real) frente a **`DIRECTA`** (`Descarga Directa HTTPS`).

2. **Catálogo de Sagas, DDR destacada, Dragon Ball PS1 y filtro de plataforma en descripciones (`sagas_catalog.json` × 3, `SagasRepository.kt`, `GameDescriptions.kt`):**
   - Se agregó la saga **`Dance Dance Revolution`** (`id: "dance-dance-revolution"`, `"featured": true`) con entregas multiplataforma en **Arcade, PS1, N64 y PS2**, sincronizada de forma idéntica en:
     - `shared/sagas_catalog.json`
     - `android/app/src/main/resources/sagas_catalog.json`
     - `python-hub/app/data/sagas_catalog.json`
   - `SagasRepository` parsea `featured` y prioriza sagas destacadas al inicio de `buildSagas()` para que **Dance Dance Revolution** aparezca en primer plano en la pestaña `Sagas`.
   - Se reforzó la cobertura PS1 en **Dragon Ball** (`Ultimate Battle 22`, `The Legend / Idainaru Dragon Ball Densetsu / Legends`, `Dragon Ball GT: Final Bout`).
   - Se agregó `GameDescriptions.isDescriptionCompatibleWithSystem(text, systemId)` para bloquear cruces de consola en caché, curadas y Wikipedia (evitando que un título PS1 muestre una sinopsis de Game Boy Color).

3. **FTP multidisco, rutas por consola, cancelación y verificación `SIZE` (`FtpModels.kt`, `FtpBackgroundManager.kt`, `FtpAndHubModals.kt`):**
   - `FtpTargetConfig` normaliza alias de consola (`psx`↔`ps1`, `dc`↔`dreamcast`, `arcade-fbneo`↔`arcade`, etc.), mantiene presets de **EmuELEC** (`emuelecPreset()`, `/storage/roms`) y expone helpers y botones directos para **DuckStation** (`data/duckstation/games` en PS1) y **Resonance** (`data/resonance/games` en Dreamcast).
   - `FtpBackgroundManager` resuelve y sube **todos los discos + `.m3u`** ordenados con `orderMultiDiscUploadNames()` (discos primero, `.m3u` al final), soporta cancelación en vivo (`cancelTransfer(jobId)` + estado `FtpTransferState.CANCELLED` + botón **Cancelar** en `FtpJobProgressRow`) y verifica tamaño remoto vía RFC 3659 **`SIZE`** al terminar cada archivo cuando el servidor FTP lo soporta.

---

## 2. Archivos creados / modificados (12)

- **Android — Producción (7):**
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/AuthorizedSourceDownloader.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/OzViewModel.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/sagas/SagasRepository.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/catalog/GameDescriptions.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ftp/FtpModels.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ftp/FtpBackgroundManager.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/FtpAndHubModals.kt`
- **Catálogos sincronizados (3):**
  - `shared/sagas_catalog.json`
  - `android/app/src/main/resources/sagas_catalog.json`
  - `python-hub/app/data/sagas_catalog.json`
- **Android — Tests (1):**
  - `android/app/src/test/java/cl/gakuto/kizuna/Sprint7TorrentSagasFtpTest.kt` *(nuevo, 5 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT7_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **343 passed, 0 failed, 0 skipped** (incluye los 5 tests nuevos de `Sprint7TorrentSagasFtpTest`). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK final en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.52 MB` / `47,729,941 bytes`). |
| **Tests Python Hub** | `Set-Location python-hub; .\.venv\Scripts\python.exe -m pytest -q` | **PASS** | **34 passed, 0 failed** (`58.83s`). |

---

## 4. Cierre de etapa (Sprints 1–7)

- Todos los sprints 1–7 quedan verificados en verde (**343/343 Android + 34/34 Python Hub**) con el APK listo para instalar y probar en dispositivo físico.
- Próxima fase (aparte): integración de login oficial de RetroAchievements con credenciales del Director.
