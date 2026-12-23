# OZ Retro ROM — Contexto y Reglas del Proyecto

Monorepo de **OZ Retro ROM** (`F:\OzretroRom`). Arquitectura modular para cambios pequeños, coherentes, verificables y con estética de consola real (cero UI genérica de IA).

## Territorio y Ramas (AntiGravity)
- **Workspace exclusivo:** `F:\OzretroRom`. Nunca edites, commitees ni cambies ramas en `F:\OzretroRom - Claude version` (solo lectura de referencia).
- **Ramas propias:** Trabaja en ramas `ag/<sprint>` o `feature/<tema>` / `fix/<tema>` cortadas desde `main`. Nunca hagas push directo a `main` ni toques ramas `remake/*`.
- **Stage controlado:** Nunca uses `git add -A` ni `git add .`; agrega archivos uno por uno por ruta.
- **Micro-commits verificables:** No acumules decenas de archivos sueltos de temas distintos. Cada vez que un fix o feature puntual quede en verde (`PASS`), haz un commit limpio y atómico antes de pasar al siguiente problema.

## Mapa del Monorepo
- `android/`: App Android Kotlin + Jetpack Compose (`cl.gakuto.kizuna`). UI en `ui/compose/`, lanzamiento en `launch/`, catálogo en `catalog/`, utilidades de arte en `util/`.
- `python-hub/`: Servicios FastAPI y automatizaciones (`app/main.py`, tests en `tests/`).
- `shared/`: Contratos y datos compartidos (`sagas_catalog.json`, `logo_master.jpg`, `splash_hylian.gif`). **Regla crítica:** `android/app/src/main/resources/sagas_catalog.json` y `python-hub/app/data/sagas_catalog.json` deben mantenerse idénticos a `shared/sagas_catalog.json`.
- `docs/ui-captures/`: Capturas visuales de referencia generadas por Roborazzi.

## Reglas Operativas (Always-On)
- **Jerarquía de reglas:** Este archivo manda por encima de `android/AGENTS.md` y `android/docs/ai/`. Esos documentos son solo consulta bajo demanda; **no** cargues plantillas burocráticas ni bloques `[INSTRUCCIONES ENTENDIDAS]` por defecto.
- **Idioma:** Responde al Director en español claro y directo; el código y commits pueden ir en inglés.
- **Evidencia primero:** No inventes APIs de Android, Intents, cores de RetroArch/libretro, rutas de ROMgi, URLs de carátulas, identidades de juegos ni logros/puntajes. Si un dato no existe, la UI muestra estado vacío honesto.
- **Cambios coherentes por objetivo:** Mantén el alcance acotado a un objetivo claro por iteración. Si un arreglo de UI requiere corregir su causa raíz en `util/` o `launch/` (ej. `ArtworkResolver` o `RetroArchManager`), haz el cambio mínimo necesario con tests.
- **Seguridad operativa:** Prohibido `git reset --hard`, `clean -fd`, `push --force` o descartar descargas parciales, saves o estados multidisco recuperables.
- **Validación real:** Compilar Gradle no equivale a validar UI ni dispositivo. Reporta siempre comando ejecutado y resultado (`PASS`, `FAIL` o `NOT RUN`).
- **Regla Anti-Vueltas (Root-Cause 2-Strike):** Si un mismo bug (FTP, descarga, multidisco, Gradle) falla 2 intentos seguidos, **detente**: prohibido seguir parchando a ciegas. Captura el log real (`logcat`, traza FTP/HTTP o `pytest`), explica la causa raíz y propón un cambio de estrategia antes de editar otra vez.

## Comandos de Verificación
- **Build Android:** `cd android; .\gradlew.bat assembleDebug --no-daemon`
- **Tests unitarios Android:** `cd android; .\gradlew.bat testDebugUnitTest --no-daemon`
- **Verificar capturas Roborazzi:** `cd android; .\gradlew.bat verifyRoborazziDebug --no-daemon`
- **Actualizar capturas Roborazzi (solo tras cambio visual intencional):** `cd android; .\gradlew.bat recordRoborazziDebug --no-daemon`
- **Tests Python Hub:** `cd python-hub; .\.venv\Scripts\python.exe -m pytest tests`

## Capacidades Nativas de AntiGravity
- **UI rápida:** Usa `compose-preview` para previsualizar `@Preview` al iterar pantallas antes de correr Roborazzi completo, y `unslop-anything` cuando audites o pulas pantallas para eliminar estética genérica.
- **Dispositivo real / AVD:** Usa `android-device-hub` / `android` CLI para verificar flujos reales en pantalla cuando el cambio toque lanzamiento, mando o overlay.
- **Publicación por Sprint:** Al cerrar un sprint con build en verde, sube la APK (`app-debug.apk` renombrada) y su `.md` de cambios a Google Drive (`1gF7B4CunoN60QSTlilGbfSmVp6wULXQ1` → `APK-Sprints/<Sprint>/`) usando `gdrive`.

## Skills Bajo Demanda (Progressive Disclosure)
Carga el skill correspondiente solo cuando la tarea lo requiera:
- **Auditoría visual / UI / Roborazzi:** `oz-ui-auditor`
- **Carátulas, logos, fondos y caché:** `oz-artwork-pipeline`
- **Overlay sobre RetroArch, shaders CRT, UDP y mando:** `oz-ingame-overlay`
- **Descargas, multidisco (.m3u) y rendimiento FTP:** `oz-downloads-ftp`
- **Seguridad de APIs, Keystore y Zero-Telemetry:** `oz-security-privacy`
- **Puente de solo lectura hacia Claude (`worktrees` y commits):** `oz-claude-bridge`
- **Pruebas en dispositivo real (ADB, APK y logcat):** `oz-device-verify`
- **Identidad visual, logo y banners:** `oz-brand-architect`
