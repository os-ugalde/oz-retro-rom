# Fase 0: auditoría de seguridad de la APK

Rama `ag/seguridad-fase0`, sobre `main` (`ef129bc`). Revisión estática de lectura.
Compilación y tests Android: **NOT RUN** (el entorno no tiene Android SDK).

## Hallazgos

| # | Sev. | Hallazgo | Dónde | Fix propuesto | Estado |
|---|---|---|---|---|---|
| H1 | **Alta** | **Confused deputy por ruta de archivo.** `SessionActivity` está exportada (necesario para iiSU). `validateFilePath` acepta cualquier archivo legible con extensión permitida (`json`, `zip`...) y no excluye el directorio privado de la propia app. Con `MANAGE_EXTERNAL_STORAGE` activo el alcance crece. Confirmado: `PublicSessionStore.publish(File)` (`launch/PublicSessionStore.kt:22-40`) **copia el archivo a `Download/OzRetroRom/Sessions/`**, que es almacenamiento compartido, así que una app externa podría sacar archivos privados de Oz (exfiltración). | `launch/SessionLaunchValidator.kt:77-86` | Rechazar rutas canónicas bajo `dataDir`, `filesDir`, `cacheDir`, `codeCacheDir` y `noBackupFilesDir`. Test unitario. | **Superado**: corregido en `SessionLaunchValidator.kt` y luego eliminado al retirar iiSU; `SessionActivity` ya no está exportada |
| H2 | Media | **Confused deputy por `content://` propio.** `validateContentUri` usa `checkUriPermission` con el UID de Oz; para su propio `FileProvider` ese permiso siempre sale concedido, así que una app externa puede pasar `content://<appId>.files/...` sin permiso real. | `launch/SessionLaunchValidator.kt:88-96`, `res/xml/file_paths.xml` | Rechazar la autoridad `${packageName}.files` y cualquier URI de proveedor propio. Test unitario. | **Superado**: igual que H1; la actividad ya no se puede abrir desde fuera |
| H3 | Alta (según el APK instalado) | **El APK debug apaga el pinning SHA-256 de cores `.so`.** Además `app/src/main/assets/trusted_cores.json` tiene **0 entradas**: un release no puede instalar ningún core (hoy solo funciona el modo `development`) (`CORE_DOWNLOAD_POLICY="development"`) y es depurable. Los cores son código nativo. El Sprint 3 generó `assembleDebug`. `release` no define `signingConfig`. | `app/build.gradle.kts:43-55`, `launch/RetroArchManager.kt:377,423-429` | Primero poblar `trusted_cores.json` con SHA-256 verificados (`scripts/update_trusted_cores.py`; requiere acceso a la fuente de cores, no disponible en este entorno); después separar el pinning del tipo de build (`-PozDevCores=true` para desarrollo) y firmar release con `keystore.properties` o variables de entorno. Cambiar de firma debug a release obliga a desinstalar (mismo `applicationId`, sin `applicationIdSuffix`) y con `allowBackup=false` se pierden datos locales. | Bloqueado por el catálogo |
| H4 | Media | `MANAGE_EXTERNAL_STORAGE` (acceso total a almacenamiento). Google Play lo restringe. Se usa para configurar RetroArch. | `AndroidManifest.xml:16`, `ui/compose/screens/OzRetroArchSetupScreen.kt:149`, `HylianSettingsScreen.kt:480` | Distribución solo por sideload (Play Store no es viable: descargas de ROMs por torrent/Myrient/Internet Archive y overlay). Se mantiene y se documenta. | Aceptado |
| H5 | Baja | `EXTRA_COVER_URL` llega por intent externo y se pasa a Coil sin validar esquema ni host. Permite que otra app haga que Oz pida una URL arbitraria (expone la IP del equipo). | `launch/SessionActivity.kt:1957`, `ui/compose/RetroPreparationPanel.kt:359-362` | Aceptar solo la URL que Oz ya cargó para ese juego (`ArtworkResolver.trustedLaunchCoverUrl`); cualquier otra se ignora. | **Corregido** (3 tests PASS) |
| H6 | Baja-Media | El token `X-Oz-Token` viaja por HTTP en claro dentro de la LAN; cualquiera en la misma red puede capturarlo. | `hub/GameVaultHubClient.kt:203,257-266,279` | HTTPS opcional en el Hub con certificado fijado, o documentar el riesgo. | Nota |
| H7 | Info | El Hub escucha en `0.0.0.0` y exime a loopback del token. | `python-hub/app/config.py:47`, `app/security.py` | Fuera de alcance de esta rama (regla de un módulo por turno). | Nota |
| H8 | Baja | `DiagnosticLogger` redacta tokens, URLs y magnets, pero no IPs privadas, rutas con nombre de usuario ni seriales. Los logs se comparten por `FileProvider`. | `util/DiagnosticLogger.kt:130-142` | Añadir redacción de IPv4 privadas, `C:\Users\<x>` y seriales. | **Corregido** (5 tests PASS; `DiagnosticLogger.sanitize` ahora es `internal`) |
| H9 | Info | `SYSTEM_ALERT_WINDOW` y `FOREGROUND_SERVICE_SPECIAL_USE` los usa el overlay en partida. | `AndroidManifest.xml:11-12` | Se mantienen. | Aceptado |

## Verificado como correcto
- `allowBackup=false`, `usesCleartextTraffic=false`; el cleartext del `network_security_config.xml` se limita a `local`, `lan.ozvault.local`, `localhost` y `127.0.0.1`.
- `release`: `isDebuggable=false`, `isMinifyEnabled=true`, `isShrinkResources=true`.
- Servicios, receivers y proveedor no exportados. Exportadas solo `MainActivity` y `SessionActivity`.
- `SessionLaunchValidator` rechaza HTTP/HTTPS y acciones no permitidas, limita la referencia a 8 192 caracteres, valida el gameId con regex y bloquea `..` y `%2e%2e`.
- `EXTRA_PATCHED_ROM_PATH` se confina a `filesDir/patched_roms` con ruta canónica.
- Extracción de ZIP: `isSafeArchiveEntryName` bloquea `..`, rutas absolutas y unidades; hay límites de tamaño por sistema (`RomArchivePreparer.kt:404-415`).
- Cores en release: SHA-256 del paquete y de la biblioteca verificados antes de instalar (`RetroArchManager.kt:467,489`).
- Secretos: clave de SteamGridDB y token del Hub cifrados con `LocalSecretCipher` (Keystore AES-GCM); sesión de Internet Archive cifrada.
- WebView de Internet Archive: sin `addJavascriptInterface`, `allowFileAccess=false`, `allowContentAccess=false`, contenido mixto bloqueado, navegación restringida por `InternetArchiveWebLoginPolicy` en `shouldOverrideUrlLoading` y `onPageStarted`.

## Revisiones completadas después de los fixes
- **Intents a emuladores externos** (`launch/ExternalEmulatorManager.kt:73-86`): correcto. Exige `content://`, usa `setPackage` y componente explícito, y concede solo lectura temporal (`FLAG_GRANT_READ_URI_PERMISSION`).
- **`EXTRA_SOURCE_INDEX_RELEASE_ID` y `EXTRA_SOURCE_INDEX_CANDIDATE_ID`**: correcto. Se resuelven contra el índice local (`OzSourceIndexReader.findByIds`, `candidatesForRelease`) y un id desconocido devuelve `null`; no llegan a rutas ni URLs.
- **Dependencias vulnerables**: **NOT RUN**. Este entorno no puede consultar un escáner de avisos. Versiones principales a revisar en un equipo con red: okhttp 4.12.0, commons-compress 1.28.0, xz 1.12, coil 3.2.0, libtorrent4j 2.1.0-32, work-runtime 2.10.1, media3 1.10.1.
- **H6 y H7**: se mantienen como notas (aceptadas); no se editó `python-hub/`.

## No revisado a fondo
- `EXTRA_SOURCE_INDEX_RELEASE_ID` y `EXTRA_SOURCE_INDEX_CANDIDATE_ID` (`SessionActivity.kt:621-622`) llegan a `resolve(...)`; falta confirmar su validación dentro del catálogo.
- `EXTRA_DOWNLOAD_ONLY` y `EXTRA_BACKGROUND_DOWNLOAD` (`SessionActivity.kt:1091,1114`) solo cambian el auto-lanzamiento de una tarea existente de un gameId ya validado; no vi que inicien descargas nuevas, pero no lo probé en ejecución.
- Dependencias vulnerables (`gradle dependencies`): no se puede resolver sin SDK.
- Intents hacia emuladores externos (`ExternalEmulatorManager`).

## Orden de fixes
H1 y H2 (mismo archivo, con tests) → H5 → H8 → H3/H4 según la decisión del usuario. Cada fix en un commit pequeño. Todo código Kotlin queda **NOT RUN** hasta compilar con SDK.

## Verificación de H1 y H2
- `compileDebugKotlin` y `compileDebugUnitTestKotlin`: **PASS**.
- `SessionLaunchValidatorPrivateAccessTest`: **4/4 PASS**.
- Suite completa `testDebugUnitTest` tras H1, H2, H5 y H8: **555 ejecutados, 0 fallos, 2 omitidos (PASS)**. Corridas anteriores fallaron por el entorno: un `429` de Maven al bajar un jar de Robolectric y un aborto intermitente del ejecutor de tests (código 134); ambos se resolvieron al repetir.
- Los tests de H1/H2 cubren la lógica pura (`isInsideAnyRoot`, `isOwnProviderAuthority`). La integración con un intent real de iiSU **NOT RUN** (requiere dispositivo).

## Actualización: se retiró la integración con iiSU
Rama `ag/sin-iisu`. Por decisión del usuario se eliminó la integración con iiSU: `IisuExporter`, sus ajustes, las preferencias, el puente por ROM/descriptores y el intent-filter. `SessionActivity` quedó con `exported="false"`; todos los lanzamientos internos usan un `Intent` explícito con el id del juego y las notificaciones abren `MainActivity`. Con eso la superficie que motivó H1 y H2 desaparece, y por eso se retiró el código y los tests de esos helpers. Se conservaron dos defensas para quien actualice: la limpieza de fuentes autorizadas que apunten a un descriptor `.ozr` viejo y el guard de `RomPreparedFileValidator`. Una migración única suelta los permisos de carpetas que solo usaba iiSU. Los `.ozr` ya exportados son archivos del usuario y no se borran.
- Verificación: `assembleDebug` PASS; `testDebugUnitTest` **555 tests, 0 fallos, 2 omitidos**.
- **NOT RUN** en dispositivo: lanzar un juego desde Inicio, Detalle y Sagas; tocar la notificación de una descarga terminada; confirmar que `adb shell am start -n cl.gakuto.kizuna/.launch.SessionActivity` se rechaza.
