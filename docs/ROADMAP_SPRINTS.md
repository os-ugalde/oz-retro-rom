# Roadmap Maestro de Sprints — OZ Retro ROM (`F:\OzretroRom`)

> **Estado:** Plan aprobado el 2026-12-22 · **Rama base actual:** `ag/s11-antigravity-evolution` (HEAD `42b4fc6`, 21 archivos modificados sin commitear).
> **Referencia de solo lectura:** `F:\OzretroRom - Claude version` (`main` `3.2.0-claude` / `75bac49`, `fix/nintendo-cierre` `86e208c`, worktree `fix/ftp-velocidad` `59a4b15`).

---

## Reglas Operativas y de Tokens
1. **1 Sprint = 1 entorno/conversación nueva:** Cada sprint se ejecuta en una conversación limpia para ahorrar tokens. Al cerrar, dejar un **handoff mínimo de 5 líneas** (rama, HEAD, tests `PASS/FAIL`, bloqueos, siguiente sprint).
2. **Solo lectura sobre Claude (`oz-claude-bridge`):** Prohibido editar, commitear o cambiar ramas en `F:\OzretroRom - Claude version`. Todo port se adapta hacia ramas `ag/*` en `F:\OzretroRom`.
3. **Micro-commits atómicos:** Nunca usar `git add -A` ni `git add .`. Stage archivo por archivo y commit en verde antes de pasar al siguiente punto.
4. **Regla Anti-Vueltas (2-Strike):** Si un bug falla 2 intentos seguidos, detenerse, capturar log real (`logcat`, traza FTP/HTTP o `pytest`) y cambiar de estrategia desde la causa raíz.
5. **Gate de salida (OBLIGATORIO desde S13):** Reportar comando ejecutado y resultado real (`PASS` / `FAIL` / `NOT RUN`). Compilar APK, subirla renombrada + su `.md` de cambios a Google Drive (`1gF7B4CunoN60QSTlilGbfSmVp6wULXQ1` → `APK-Sprints/Sprint<N>-<Tema>/`), enumerar los cambios a revisar y registrar errores detectados en `docs/BACKLOG_POR_EMPRESA.md`. Si un sprint se alarga, usar `/compact`.

---

## Mapa de Sprints (S11 → S16)

| Sprint | Foco Principal | Rama | Criterio de Salida (`Gate`) | Estado |
|---|---|---|---|---|
| **S11 (Cierre)** | Micro-commits de los 21 archivos locales, sync `origin/main` y limpieza de ramas en GitHub | `ag/s11-antigravity-evolution` | `testDebugUnitTest` + `assembleDebug` + push limpio | `PENDIENTE` |
| **S12** | Paridad **Sony** (`CoverCopy`/`LibretroSymlink`, `ExternalEntryChooser` ARMSX2/NetherSX2/PPSSPP, `StoredGameDeletePlan`, `BiosNotice`) + eval `fix/ftp-velocidad` | `ag/s12-sony-parity` | Tests portados en verde + `assembleDebug` + prueba Sony Xiaomi 14T | `PENDIENTE` |
| **S13** | Paridad **Nintendo** (`group=No-Intro` + nombres MiNERVA GB/GBC/GBA, `.info` formatos, `StoredGameSize`/`spacePreflight`, avisos 3DS/DSi/Dolphin `Sys`) | `ag/s13-nintendo-parity` | Tests portados en verde + `assembleDebug` + APK en Drive | `DONE (55b05c4)` |
| **S14** | **Emulación & RA + Diagnóstico `SY-B0`**: IDs `RetroAchievementsClient`, conectar `OzAchievementToast`, retirar XML legacy en `SessionActivity`, `SY18` y `stopReason` (`SY20`) para diagnosticar cortes silenciosos de descargas PS1 | `ag/s14-emulation-ra` | Tests RA + `stopReason` + `assembleDebug` + APK en Drive | `DONE` |
| **S15** | **UI & Roborazzi**: auditoría `oz-ui-auditor` + `unslop-anything`, render determinista y re-baseline de capturas | `ag/s15-ui-polish-unslop` | `recordRoborazziDebug` / `verifyRoborazziDebug` PASS + APK en Drive | `DONE` |
| **S15d** | **Modernización Total de UI y Botones (4 fases):** sistema redondeado + 19 `isLightTheme` + contraste WCAG, pantallas principales, Buscar/Catálogo + 6 modales, Overlay/Ajustes/Onboarding/IA + cierre `GEN-B2` (`verifyRoborazziDebug` 0 FAIL) | `ag/s15d-ui-buttons` | `verifyRoborazziDebug` 0 FAIL + `assembleDebug` PASS + APK en Drive | `DONE` |
| **S15e** | **Píldora In-Game (`GEN-B1` + Shaders), Copy `"Solo descargar"`, Estante realista, Catálogo (`Descubrir · Consolas · Mis listas`) y Navegación fluida con mando Landscape (`915x411dp`)** | `ag/s15e-overlay-shelf-gamepad` | `testDebugUnitTest` + `verifyRoborazziDebug` 0 FAIL + `assembleDebug` PASS + APK en Drive | `DONE (pendiente prueba Xiaomi 14T)` |
| **S16** | **PC Hub, Seguridad & Release**: `pytest`, sincronía 3x `sagas_catalog.json`, `oz-security-privacy`, `lint`, `assembleRelease` y merge a `main` | `ag/s16-hub-security-release` | `pytest` + `assembleRelease` + merge limpio + APK en Drive | `PENDIENTE` |
| **S17** | **Cierre Backlog por Empresa**: resolver errores registrados en `docs/BACKLOG_POR_EMPRESA.md` (Sony → Nintendo → Sega → Arcade → Atari → NEC/SNK/Bandai → Computadoras/Otros) | `ag/s17-backlog-fixes` | Regresión tests + prueba dispositivo + APK final en Drive | `PENDIENTE` |

---

## S11 (Cierre Inmediato): Higiene GitHub y Micro-commits
- [ ] **Commit A (Descargas/Catálogo):** `CatalogPreparationScheduler.kt`, `BackgroundRomDownloadEngine.kt`, `CollectionDownloadScheduler.kt`, `RomArchivePreparer.kt`, `RomDownloadScheduler.kt`, `SegmentedMultiServerDownloader.kt`.
- [ ] **Commit B (FTP UI):** `FtpAndHubModals.kt`, `OzViewModel.kt`.
- [ ] **Commit C (Docs y capturas):** `GEMINI.md`, `docs/ROADMAP_SPRINTS.md` y 12 PNGs en `docs/ui-captures/`.
- [ ] `git fetch origin`, inspeccionar los 11 commits de `origin/main`, actualizar `main` local (`--ff-only`).
- [ ] Borrar ramas locales (`ag/base`, `ag/s1`..`ag/s10b`) y remotas (`origin/ag/s3-descargas`, `origin/ag/s10b-retroarch-shaders-real`) solo si ya están integradas; conservar `ag/s11-antigravity-evolution` y hacer `git push`.
- [ ] **Gate:** `testDebugUnitTest` + `assembleDebug`.

---

## S12: Paridad Sony + Descargas / Borrado Seguro
- [ ] Portar `CoverCopy.kt`, `LibretroSymlink.kt` y adaptación en `ArtworkResolver.kt`, `LibretroThumbnailHelper.kt`, `OzCoverImage.kt` (`SY6`/`SY7`) + tests.
- [ ] Portar `ExternalEntryChooser.kt` (ARMSX2 + NetherSX2 + diálogo "Preguntar") y validar intent directo a PPSSPP (`SY16`/`SY17`) + tests.
- [ ] Portar `StoredGameDeletePlan.kt` y adaptar `PersistentRomLibrary.kt` / `HomeViewModel.kt` (`PT-10`) + tests.
- [ ] Portar `BiosNotice.kt` + sondas `RetroBiosValidator.kt` (`PT-11`) + tests.
- [ ] Evaluar `fix/ftp-velocidad` (`59a4b15`, chunks 1 MB) vs nuestro `8801bed`; portar solo mejoras medidas.

---

## S13: Paridad Nintendo + Formatos, Espacio y Avisos BIOS
- [ ] Búsqueda `VaultCatalogSearchEngine.kt`: `"Nintendo Game Boy"`, `"Color"`, `"Advance"` + `group=No-Intro` (solo cartucho, nunca Redump) + términos IA (`NT-01`) + tests.
- [ ] Formatos `.info` en `EmulatorProfiles.kt`, `RomPayloadPolicy.kt`, `RomArchivePreparer.kt`, `RomLibraryResolver.kt` (`.m3u` Dolphin, `.swc/.bs/.st` Snes9x, `.ciso` Wii, bloquear descarga `.cia` 3DS, proteger saves N64/GC) + `NintendoFormatCrossCheckTest.kt` (`NT-05`).
- [ ] Tamaño real y `spacePreflight` (`StoredGameSize.kt`, `OzViewModel.kt`, `GameDetailScreen.kt`, `SessionActivity.kt`) (`NT-06`) + tests.
- [ ] Avisos 3DS (Azahar), DSi (melonDS — no bloquear en RetroArch) y carpeta `Sys` de Dolphin (`codehandler.bin`) (`NT-03`/`NT-04`).
- [ ] Tests de cobertura de los 11 repositorios de carátulas Nintendo (`LibretroThumbnailHelperTest.kt`, `NT-02`).
- [ ] **Decisiones abiertas a confirmar al iniciar S13:** `NT8`/`N4` (NES `.fds` sin `disksys.rom`: bloquear vs avisar) y `NT9` (aviso de formato en diálogo vs ficha).

---

## S14: Emulación, RetroAchievements, Overlay v2 y Retiro XML Legacy
- [ ] Fix `mapSystemIdToRaConsoleId` en `RetroAchievementsClient.kt` con IDs de `assets/libretro_systems.json` + tests.
- [ ] Integrar `OzAchievementToast.kt` en `OzInGameOverlayService.kt`.
- [ ] Retirar llamadas legacy a `EmulatorSettingsActivity` / `SettingsActivity` en `SessionActivity.kt` (usar Compose).
- [ ] Revisar `SY18` (píldora "Sin datos de OZ" con estados en RetroArch) y registrar `stopReason` en descargas (`SY20`).

---

## S15: Auditoría UI/UX y Re-baseline Roborazzi
- [ ] Auditar con `oz-ui-auditor` + `unslop-anything` (tema oscuro/claro morado, portrait y landscape `915x411dp`).
- [ ] Resolver orden de render determinista y regrabar capturas Roborazzi con revisión visual.
- [ ] Decidir destino de `OzHomeVisualParityLab.kt`.
- [ ] *(Fuera de foco hasta cerrar S15: `feature/inicio-poster` y `fix/sagas-portrait` de Claude).*

---

## S16: PC Hub, Seguridad, Release Check y Merge a `main`
- [ ] `pytest tests` en `python-hub/` y verificar 3 copias idénticas de `sagas_catalog.json`.
- [ ] Revisión con `oz-security-privacy` (Keystore, masking, cero redirects con tokens, cero telemetría).
- [ ] `lint` + `assembleRelease`.
- [ ] Merge ordenado a `main` + APK y `.md` en Google Drive (`APK-Sprints/<Sprint>/`).

---

## Backlog de Ideas (No tocar hasta cerrar el Sprint activo)
- DSi: decidir si se agrega una fuente externa de carátulas (libretro tiene solo 13/1.068).
- `feature/inicio-poster` y `fix/sagas-portrait` de Claude (evaluar solo después de S15).
- Unir Buscar con Catálogo/Listas (`SY13`) y auto-ocultar filtro de consolas (`SY12`).
