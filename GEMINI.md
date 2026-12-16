# OZ Retro ROM — Contexto y Reglas del Proyecto

Monorepo de **OZ Retro ROM** (`F:\OzretroRom`). Sigue una arquitectura modular pensada para cambios pequeños, verificables y sin sobrecarga de contexto.

## Territorio y Ramas (AntiGravity)
- **Workspace exclusivo de escritura:** `F:\OzretroRom`. Nunca edites, commitees ni cambies ramas en `F:\OzretroRom - Claude version` (solo lectura de referencia).
- **Ramas propias:** Trabaja siempre en ramas `ag/<sprint>` (ej. `ag/s1-hub-seguro`). Nunca hagas push directo a `main` ni toques ramas `remake/*`.
- **Stage controlado:** Nunca uses `git add -A`; agrega archivos uno por uno.

## Mapa del Monorepo
- `android/`: App Android en Kotlin + Jetpack Compose (paquete `cl.gakuto.kizuna`).
- `python-hub/`: Servicios y automatizaciones en Python (tests con `pytest`).
- `shared/`: Catálogos y contratos compartidos (`sagas_catalog.json`).
- `docs/ui-captures/`: Capturas visuales de referencia generadas por Roborazzi.

## Reglas Operativas (Always-On)
- **Idioma:** Responde en español claro y directo.
- **Evidencia primero:** No inventes APIs de Android, cores de RetroArch/libretro, rutas de ROMgi ni endpoints. Verifica siempre en el código fuente antes de proponer o editar.
- **Alcance acotado:** Trabaja 1 módulo (`android` o `python-hub`) y 1 objetivo verificable por turno. No mezcles refactors no pedidos.
- **Fronteras protegidas:** Cuando trabajes en UI (`android/.../ui/`), no modifiques `python-hub/`, `catalog/`, `launch/` ni `domain/` salvo autorización explícita.
- **Seguridad operativa:** No ejecutes comandos Git destructivos (`reset --hard`, `clean -fd`, `push --force`) ni descartes contenido del usuario o estados multidisco recuperables.
- **Validación real:** Compilar Gradle no equivale a validar UI ni funcionamiento en dispositivo. Reporta siempre el comando ejecutado y su resultado (`PASS`, `FAIL` o `NOT RUN`).

## Comandos de Verificación
- **Tests unitarios Android:** `cd android && .\gradlew.bat testDebugUnitTest --no-daemon`
- **Capturas visuales Roborazzi:** `cd android && .\gradlew.bat recordRoborazziDebug --no-daemon`
- **Tests Python:** `cd python-hub && pytest`

## Publicación en Google Drive por Sprint
- Al finalizar cada sprint con build en verde, subir la APK compilada (`app-debug.apk` renombrada con el sprint) y su archivo `.md` de cambios a Google Drive dentro de la carpeta del proyecto `OzretroRom` (`1gF7B4CunoN60QSTlilGbfSmVp6wULXQ1`) → subcarpeta `APK-Sprints/<Sprint>/`, para acceso remoto desde el teléfono.

## Contexto Bajo Demanda (Progressive Disclosure)
No cargues documentación extensa por defecto. Lee estos recursos solo cuando la tarea lo requiera:
- **Auditoría visual / UI / Compose:** Activa el skill `oz-ui-auditor` (incluye la guía de composición visual).
- **Branding / logos / banners:** Activa el skill `oz-brand-architect`.
- **Gobernanza y contratos detallados de Android:** Consulta `android/docs/` solo al tocar arquitectura o contratos específicos.
