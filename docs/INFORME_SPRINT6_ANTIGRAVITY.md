# Informe Sprint 6 (Navegación real con Mando y Pantalla de Prueba) — Antigravity

Fecha: 2026-12-02 · Workspace: `F:\OzretroRom` · Rama: `ag/s6-mando` (desde `ag/s5-lanzamiento-sagas` `ab3cc16`).

---

## 1. Qué se implementó en el Sprint 6

1. **Pantalla "Probar mi mando" en su propia sección "Mando y Controles" (`OzControllerTestDialog.kt`, `HylianSettingsScreen.kt`, `MainActivity.kt`):**
   - Se añadió la categoría dedicada **`Mando y Controles`** en `SettingsCategory` (`HylianSettingsScreen.kt`), fuera de Almacenamiento, con el botón **"Probar mi mando"** y la referencia de atajos.
   - Se creó `OzControllerTestDialog.kt` con diagnóstico en tiempo real de `keyCode`, nombre amigable del botón y ejes analógicos (`LS`, `RS`, `D-Pad Hat`, `L2`/`R2`) alimentado desde `MainActivity.onGenericMotionEvent` vía `GamepadInputBus`.
   - `ControllerTestLogState` conserva **48 eventos** (mínimo >= 32 garantizado por contrato, nunca truncado a 14).
   - `shouldConsumeControllerTestKey()` garantiza que `onPreviewKeyEvent` **nunca bloquee** `A` / `Enter` / `DPAD_CENTER` cuando el botón **"Cerrar"** está enfocado, ni las teclas direccionales D-Pad/Tab.

2. **Foco real en Biblioteca (Grid y Lista) y gatillos L2/R2 (`OzLibraryScreen.kt`):**
   - Se implementó `LibraryFocusMemory` y `resolveLibraryFocusTargetIndex()` para foco inicial automático y restauración exacta del juego enfocado al volver desde `GameDetailScreen` con `B`, tanto en **vista Grid** (`LazyVerticalGrid`) como en **vista Lista** (`LazyColumn`), conservando también el modo Grid/Lista.
   - `OzLibraryListRow` ahora es enfocable con borde neón únicamente en foco (cero borde en reposo).
   - Soporte de gatillos analógicos (`AXIS_LTRIGGER` / `AXIS_RTRIGGER` vía `AnalogTriggerEdgeDetector` con histéresis) y digitales (`L2`/`R2`/`L1`/`R1`) para cambiar las pestañas de Biblioteca (`TODOS`, `FAV`, `RECIENTES`, `LOCAL`, `CONSOLAS`).

3. **Atajo seguro y navegación D-Pad en el Overlay (`OzInGameOverlayService.kt`, `OzInGameMenuContent.kt`):**
   - Documentado el contrato de foco/transparencia en `OzInGameOverlayService` (plegado mantiene `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL` sin interferir con RetroArch) y añadido `OzInGameOverlayService.toggle(context)` para apertura/cierre seguro.
   - En `OzInGameMenuContent`, `onPreviewKeyEvent` soporta `L1`/`R1` para recorrer pestañas del menú in-game y `B`/`Escape`/`Back`/`ButtonMode` para cerrar y reanudar limpiamente.

---

## 2. Archivos creados / modificados (8)

- **Android — Producción (6):**
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/MainActivity.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzControllerTestDialog.kt` *(nuevo)*
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/OzLibraryScreen.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/OzInGameOverlayService.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/overlay/OzInGameMenuContent.kt`
- **Android — Tests (1):**
  - `android/app/src/test/java/cl/gakuto/kizuna/ui/compose/screens/GamepadNavigationAndTestDialogTest.kt` *(nuevo, 5 tests)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT6_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` *(con `TEMP/TMP` en `F:\tmp`)* | **PASS** | **338 passed, 0 failed, 0 skipped** (incluye los 5 tests nuevos de `GamepadNavigationAndTestDialogTest`). |
| **Compilación APK Debug** | `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`45.5 MB`). |
| **Tests Python Hub** | *(no se tocó `python-hub/` en Sprint 6)* | **NOT RUN** | Última ejecución en Sprint 2: 34/34 PASS. |

---

## 4. Qué queda para el Sprint 7

- Torrents, catálogo DDR y FTP por consola según el plan maestro.
