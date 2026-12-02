# Informe Sprint 2 (No perder datos) — Antigravity

Fecha: 2026-11-30 · Workspace: `F:\OzretroRom` · Rama: `ag/s2-no-perder` (desde `ag/s1-hub-seguro`).

---

## 1. Qué se implementó en el Sprint 2

1. **Estado al volver de RetroArch (`SessionActivity.kt`, `AndroidManifest.xml`):**
   - Se implementó `onSaveInstanceState` / restauración en `onCreate` guardando `STATE_SESSION_ID`, `STATE_EMULATOR_LAUNCHED` y `STATE_RETURN_TO_EXTERNAL`. Si Android mata el proceso de OZ mientras juegas en RetroArch, al volver **no relanza el juego** automáticamente; cierra la sesión limpiamente de vuelta a OZ.
   - Se amplió `android:configChanges` en `SessionActivity` (`screenLayout|keyboard|navigation|uiMode`) para evitar recreaciones innecesarias al conectar el mando o cambiar el tema.

2. **Persistencia segura y multidisco (`PersistentRomLibrary.kt` + `PersistentRomLibraryBehaviorTest.kt`):**
   - Se incorporó `verifyWritten(uri, expectedBytes, expectedSha, label)`, que **nunca acepta tamaño `<= 0`** sin verificar: si el proveedor SAF reporta `0` o `-1`, relee el archivo y exige coincidencia exacta de SHA-256 (rechazando automáticamente archivos de 0 bytes o truncados).
   - En `persist()` (single-disc), se corrigió la validación posterior a `renameTo()` para usar `canRead()` + `verifyWritten()` en lugar del antiguo `persistedLength <= 0L || persistedLength == record.bytes`.
   - En `persistSet()` (multidisco), se agregó `reconcilePendingMarkers(game)` al iniciar para limpiar marcadores huérfanos previos, escritura de cada disco y del `.m3u` bajo marcadores `.oz-pending-*-d<n>.part` / `.oz-pending-*-m3u.part`, verificación con `verifyWritten()` antes y después de `renameTo()`, y soporte de `markerNames` en `savePendingIntent()` / `reconcilePendingMarkers()`.
   - Se repararon los **5 fallos preexistentes** de `PersistentRomLibraryBehaviorTest` (causados por `DocumentsProvider.query(5-arg)` en Robolectric SDK 34 mediante `SafCompatDocumentsProvider`) y se sumaron 2 tests nuevos (`case11_persistSetUsesPendingMarkersAndCleansPreviousOrphans` y `case12_zeroByteAfterRenameIsRejected`).

3. **Sincronización honesta con el Hub (`HubSyncRepository.kt`, `Daos.kt`, `GameVaultHubClient.kt`, `SessionActivity.kt`, `python-hub/app/db.py`):**
   - El PC Hub ahora devuelve `appliedIds` en `POST /api/v1/sync` (`python-hub/app/db.py` + test `test_hub_sync_applied.py`).
   - En Android, `HubSyncRepository` limpia `dirty = 0` únicamente para las filas confirmadas en `appliedIds` y solo si no cambiaron durante la petición (`markSyncedIfUnchanged`), preserva cambios locales más recientes al hacer pull y propaga `favorite = false` eliminando la membresía de favoritos.
   - `SessionActivity.markPlayed()` ahora registra también la partida jugada en `HubSyncRepository.recordLocalPlayed()`.

4. **Cifrado de secretos locales (`LocalSecretCipher.kt`, `AppPreferences.kt`):**
   - Se creó `LocalSecretCipher` (Android Keystore AES-GCM, formato `enc:v1:<base64(iv+ciphertext)>`, con migración transparente desde texto plano).
   - Se cifraron en `AppPreferences`: `ftpTargetsJson`, `pcHubPairingToken`, `steamGridDbApiKey` y `geminiApiKey`.

---

## 2. Archivos creados / modificados (12)

- **Android (10):**
  - `android/app/src/main/AndroidManifest.xml`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/SessionActivity.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/launch/PersistentRomLibrary.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/security/LocalSecretCipher.kt` *(nuevo)*
  - `android/app/src/main/java/cl/gakuto/kizuna/data/AppPreferences.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/data/Daos.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/hub/GameVaultHubClient.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/hub/HubSyncRepository.kt`
  - `android/app/src/test/java/cl/gakuto/kizuna/launch/PersistentRomLibraryBehaviorTest.kt`
- **Python Hub (2):**
  - `python-hub/app/db.py`
  - `python-hub/tests/test_hub_sync_applied.py` *(nuevo)*
- **Documentación (1):**
  - `docs/INFORME_SPRINT2_ANTIGRAVITY.md` *(este archivo)*

---

## 3. Resultados exactos de validación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Tests Python Hub** | `cd python-hub; .\.venv\Scripts\python.exe -m pytest -q` | **PASS** | **34 passed, 0 failed** (incluye `test_hub_sync_applied.py`). |
| **`PersistentRomLibraryBehaviorTest`** | `.\gradlew.bat testDebugUnitTest --tests "cl.gakuto.kizuna.launch.PersistentRomLibraryBehaviorTest" --no-daemon` | **PASS** | **13 passed, 0 failed** (los 5 fallos preexistentes corregidos + 2 tests nuevos de multidisco y 0-bytes tras rename). |
| **Compilación APK Debug** | `.\gradlew.bat assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk`. |
| **Suite completa Android** | `.\gradlew.bat testDebugUnitTest --no-daemon` *(con `TEMP/TMP` en `F:`)* | **315 passed, 1 failed** | Único fallo restante: `GbaSourceIndexCatalogTest` (preexistente, pertenece al alcance de catálogo/descargas del Sprint 3). |

---

## 4. Qué queda para el Sprint 3 (`ag/s3-descargas`)

- Cola real por tarea en `RomDownloadForegroundService` y `RomDownloadJobService` (una descarga nunca cancela otra; cancelar en Android 14+ sin invocar `startService` innecesariamente; no pisar la notificación foreground en Android < 14).
- Chequeo real de espacio (`StatFs`) leyendo tamaño descomprimido del directorio central del ZIP + margen.
- Rechazo de páginas HTML (`Content-Type` y magic bytes) sin guardar parciales reanudables y sin reintentar errores no recuperables ni decidir reintentos por texto de error.
- Validación de hash cuando el catálogo lo provee.
- Corrección completa de `PLATFORM_TERMS` (`gamecube`, `master-system`, `game-gear`, `sega-32x`, etc.), pisos mínimos reales por consola (`>=`) y tabla única de extensiones, además de revisar el fallo preexistente de `GbaSourceIndexCatalogTest`.
