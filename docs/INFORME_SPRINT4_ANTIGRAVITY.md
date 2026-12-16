# Informe Sprint 4 (Verdad en pantalla, Overlay honesto e Ícono centrado) — Antigravity

Fecha: 2026-12-02 · Workspace: `F:\OzretroRom` · Rama: `ag/s4-verdad` (desde `origin/main` `f205667`).

---

## 1. Qué se implementó en el Sprint 4

1. **Logros honestos en `GameDetailScreen.kt`:**
   - Se eliminó `buildRetroAchievementsPreview()` y todo cálculo inventado con `hashCode()`.
   - Se reemplazó `MarioQuestionBlockIcon` (sin assets de terceros/Nintendo) por `OzLockedAchievementIcon`: un ícono `?` propio estilo OZ en escala de grises y opacidad reducida (`0.58f`).
   - Cuando no hay datos reales de logros, la tarjeta muestra `"Sin datos de logros"` y `"RetroAchievements disponible próximamente."` con porcentaje `"—"` en vez de cifras simuladas.

2. **Comandos UDP oficiales y parseo limpio (`RetroArchNetworkCommands.kt`):**
   - Se creó `RetroArchNetworkCommands.kt` usando exclusivamente comandos UDP oficiales verificados (`GET_STATUS`, `PAUSE_TOGGLE`, `SAVE_STATE_SLOT <n>`, `LOAD_STATE_SLOT <n>`, `SHADER_NEXT`, `SHADER_PREV`, `FAST_FORWARD`, `MUTE`, `SCREENSHOT`, `QUIT`), eliminando `STATE_SLOT <n>` y `ASPECT_RATIO_TOGGLE`.
   - `parseStatusResponse()` limpia el sufijo `,crc32=XXXXXXXX` para que `content` muestre el título limpio del juego y separa `crc32` en su propio campo.

3. **Overlay serializado, feedback real y aviso de permiso (`OzInGameOverlayService.kt`, `OzInGameMenuContent.kt`):**
   - Se incorporó `OverlayCommandCoordinator` con `Mutex` para serializar `GET_STATUS` antes de `PAUSE_TOGGLE`, apertura/cierre rápido (`< 450 ms`) y `quickLoadAndResume()` (`LOAD_STATE_SLOT <n>` antes de `PAUSE_TOGGLE`), evitando dejar el juego pausado con el menú cerrado.
   - `defaultSaveSlots()` inicializa los 4 slots en `"Sin datos"` (sin fechas inventadas), y las acciones UDP distinguen visualmente `"Enviado"` (datagrama despachado) vs `"Confirmado"` (respuesta válida a `GET_STATUS`).
   - `OzVideoShadersDeck` muestra controles reales **Shader anterior** (`SHADER_PREV`) / **Siguiente shader** (`SHADER_NEXT`) con aviso honesto sobre señal y aspecto.
   - `OzInGameOverlayService.startForSession()` muestra un `Toast` claro al usuario si falta el permiso `"Mostrar sobre otras apps"` (`!canDrawOverlays(context)`) en lugar de fallar en silencio.

4. **Quick-win visual — Ícono adaptativo centrado (`ic_launcher_foreground.png`):**
   - Se centró el octágono dorado + cristal en las 5 densidades (`mipmap-mdpi` a `mipmap-xxxhdpi`) dentro de la zona segura de Android (ej. `+11 px, -2 px` en `xxxhdpi`), corrigiendo el desplazamiento previo hacia la izquierda.

---

## 2. Archivos creados / modificados (11)

- **Android — Producción (9):**
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/GameDetailScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/RetroArchNetworkCommands.kt` *(nuevo)*
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/OzInGameOverlayService.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/OzInGameMenuContent.kt`
  - `android/app/src/main/res/mipmap-mdpi/ic_launcher_foreground.png`
  - `android/app/src/main/res/mipmap-hdpi/ic_launcher_foreground.png`
  - `android/app/src/main/res/mipmap-xhdpi/ic_launcher_foreground.png`
  - `android/app/src/main/res/mipmap-xxhdpi/ic_launcher_foreground.png`
  - `android/app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png`
- **Android — Tests (1):**
  - `android/app/src/test/java/cl/gakuto/kizuna/ui/compose/overlay/RetroArchNetworkCommandsTest.kt` *(nuevo, 7 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT4_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **329 passed, 0 failed, 0 skipped** (incluye los 7 tests nuevos de `RetroArchNetworkCommandsTest`). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.5 MB`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 4)* | **NOT RUN** | Última ejecución en Sprint 2: 34/34 PASS. |

---

## 4. Qué queda para el Sprint 5

- Disco de lanzamiento / Sagas y mejoras pendientes de flujo de lanzamiento según el plan maestro.
