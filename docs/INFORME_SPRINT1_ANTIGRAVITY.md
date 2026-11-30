# Informe Sprint 0 (Base) + Sprint 1 (Hub Seguro) — Antigravity

Fecha: 2026-11-30 · Workspace: `F:\OzretroRom` · Para revisión del Director y el Coach.

---

## 1. Estado de ramas y commits

- **`main`:** `07e240c` *(intacto, sin push).*
- **`ag/base`:** `3342ef3` — `chore(ag): Sprint 0 base snapshot before security & reliability sprints`
- **`ag/s1-hub-seguro`:** `4f6ced7` — `feat(s1): Hub LAN X-Oz-Token auth, redacted secrets and Coil cover auth`
- **`F:\OzretroRom - Claude version`:** sin modificar (solo lectura).

---

## 2. Qué se implementó en el Sprint 1 (Hub Seguro)

### A. Python Hub (`python-hub/`)
1. **Autenticación LAN por token (`X-Oz-Token`) manteniendo `0.0.0.0`:**
   - Se creó `python-hub/app/security.py` con middleware HTTP para todas las rutas `/api/*` y `/oz/*`.
   - El PC local (`loopback`: `127.0.0.1`, `::1`, `localhost`) sigue accediendo a la interfaz web sin fricción.
   - Cualquier cliente en la Wi-Fi/LAN debe enviar `X-Oz-Token` (comparación en tiempo constante con `hmac.compare_digest`, insensible a guiones y mayúsculas). Sin token o con token incorrecto responde `401 Unauthorized` (`{"code": "pairing_required"}`).
   - El token (`XXXX-XXXX-XXXX`) persiste en `data/hub_pairing_token.txt` (o vía `OZ_HUB_TOKEN`; desactivable explícitamente con `OZ_HUB_REQUIRE_TOKEN=0`).
   - `/health` permanece abierto (`200`) para descubrimiento LAN.
   - `GET /api/v1/pairing` devuelve el código solo a peticiones locales (`403` desde LAN).
2. **Enmascaramiento de secretos en `/api/v1/settings`:**
   - `GET /api/v1/settings` y `PUT /api/v1/settings` nunca devuelven en texto plano `steamgriddb_api_key`, `ia_access_key`, `ia_secret_key`, `ia_cookie` ni `ai_api_key` (se reemplazan por `"********"` y se incluye el mapa booleano `secrets_configured`).
   - Al guardar el formulario con `"********"` sin editar, `drop_masked_secrets()` preserva el secreto almacenado sin sobreescribirlo.
   - Los botones de prueba (`test-steamgriddb`, `test-ai`, `test-ia`) resuelven `"********"` contra el secreto guardado en BD.
3. **UI Web del Hub:**
   - Se agregó el campo de solo lectura y botón **Copiar** del código de emparejamiento en **Ajustes › Red LAN**.
4. **Higiene Sprint 0:**
   - Se sincronizó `python-hub/app/data/sagas_catalog.json` con `shared/sagas_catalog.json`.

### B. Android (`android/`)
1. **Envío de `X-Oz-Token` en API, SSE y carátulas (Coil):**
   - `GameVaultHubClient.kt`: `pairingInterceptor` adjunta `X-Oz-Token` a todas las peticiones del Hub (API y SSE) y traduce el `401` a un mensaje claro en español.
   - **Corrección del fallo `401` en carátulas LAN (detectado en revisión cruzada):** se agregó `GameVaultHubClient.coilImageHttpClient` y se registró en `OzApplication.kt` mediante `OkHttpNetworkFetcherFactory`.
   - **Seguridad anti-fuga:** `shouldAttachHubToken(url)` adjunta `X-Oz-Token` **estrictamente** cuando la URL coincide con el host/puerto configurado del PC Hub o es una ruta protegida del Hub (`/api/v1/covers/`, `/oz/`) en red privada LAN. **Nunca** envía el token a dominios externos (`thumbnails.libretro.com`, `cdn2.steamgriddb.com`, etc.).
2. **UI Android:**
   - Campo **Código de emparejamiento** agregado en `PcHubModal` y en **Ajustes › PC Hub** (`HylianSettingsScreen.kt`), persistido en `AppPreferences.pcHubPairingToken` y cargado al iniciar `OzApplication`.

---

## 3. Archivos creados / modificados (18)

- **Python Hub (10):**
  - `python-hub/app/security.py` *(nuevo)*
  - `python-hub/app/main.py`
  - `python-hub/app/routers/library.py`
  - `python-hub/app/routers/catalog.py`
  - `python-hub/app/data/sagas_catalog.json`
  - `python-hub/app/static/ui.html`
  - `python-hub/app/static/js/app.js`
  - `python-hub/app/static/js/views/settings.js`
  - `python-hub/tests/test_hub.py`
  - `python-hub/tests/test_hub_security.py` *(nuevo)*
- **Android (8):**
  - `android/app/src/main/java/cl/gakuto/kizuna/OzApplication.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/data/AppPreferences.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/hub/GameVaultHubClient.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/OzViewModel.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/domain/HubSyncViewModel.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/FtpAndHubModals.kt`
  - `android/app/src/main/java/cl/gakuto/kizuna/ui/compose/screens/HylianSettingsScreen.kt`
  - `android/app/src/test/java/cl/gakuto/kizuna/hub/HubPairingTokenTest.kt` *(nuevo)*

---

## 4. Resultados exactos de verificación

| Verificación | Comando | Resultado | Detalle |
|---|---|---|---|
| **Tests Python Hub** | `cd python-hub; .\.venv\Scripts\python.exe -m pytest -q` | **PASS** | **33 passed, 0 failed** (incluye los 8 tests nuevos de `test_hub_security.py`). |
| **Compilación APK Debug** | `.\gradlew.bat assembleDebug --no-daemon` | **PASS** | APK en `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk` (`47,7 MB`). |
| **Tests Unitarios Android** | `.\gradlew.bat testDebugUnitTest --no-daemon` *(con `TEMP/TMP` en `F:`)* | **FAIL (preexistentes)** | **308 passed, 6 failed.** Los 4 tests nuevos de `HubPairingTokenTest` (API + Coil + cero fuga externa) **PASS**. Los 6 fallos ya existían en la base: 5 en `PersistentRomLibraryBehaviorTest` y 1 en `GbaSourceIndexCatalogTest`. |

---

## 5. Qué queda pendiente para el Sprint 2 (`ag/s2-no-perder`)

1. **`SessionActivity`:** guardar estado con `onSaveInstanceState` para no relanzar el juego al volver de RetroArch tras muerte de proceso.
2. **`PersistentRomLibrary`:** protección `pending/rename` + `reconcilePendingMarkers()` en `persistSet()` (multidisco), corregir validación de tamaño `<= 0` tras `renameTo()` (`PersistentRomLibrary.kt:261-262`) y revisar los 5 tests de `PersistentRomLibraryBehaviorTest`.
3. **Sincronización honesta del Hub:** `appliedIds`, evitar sobrescribir cambios locales más recientes, propagar quitar favorito y registrar partidas jugadas localmente.
4. **Cifrado local en Android:** cifrar `ftpTargetsJson`, API keys (`steamGridDbApiKey`, `geminiApiKey`) y `pcHubPairingToken` con Android Keystore AES-GCM (`LocalSecretCipher`).

---

## 6. Prueba rápida sugerida en teléfono (Sprint 1)

1. Instala `F:\OzretroRom\android\app\build\outputs\apk\debug\app-debug.apk`.
2. Abre la web del Hub en tu PC → **Ajustes › Red LAN** → copia el **Código para OZ Android**.
3. En otro navegador o celular en la misma Wi-Fi, abre `http://<IP-PC>:17894/api/v1/settings` sin código → debe devolver **401**.
4. En OZ Android (**Ajustes › PC Hub**), pega el código y pulsa **Conectar** → debe cargar la biblioteca **y las carátulas `.webp` del Hub sin error 401**.
