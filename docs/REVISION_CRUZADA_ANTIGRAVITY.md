# Resumen de Revisión Cruzada — Antigravity (2026-11-29)

Este documento resume dónde estamos parados, qué revisó **Antigravity** (en modo solo lectura sobre `F:\OzretroRom - Claude version`) y qué pruebas faltan hacer en tu teléfono.

---

## 1. Dónde estamos parados

- **Modo activo:** Opción A (**Revisión cruzada**).
  - **Claude** implementó los **Sprints 0 a 6** en ramas locales `remake/*` dentro de `F:\OzretroRom - Claude version` y compiló el APK de prueba (`android/app/build/outputs/apk/debug/app-debug.apk`). Nada se subió a `main`.
  - **Antigravity** auditó esos 7 commits en **solo lectura** (sin modificar `F:\OzretroRom - Claude version`), verificó los comandos oficiales de RetroArch y armó tu guía de pruebas para el teléfono y el **GameSir X5 Lite**.

---

## 2. Resumen de lo auditado (Sprints 0 a 6)

| Rama | Tema | Estado de auditoría |
|---|---|---|
| `remake/base` (`c4a0553`) | Snapshot base + sync catálogo sagas Hub | OK (base de referencia). |
| `remake/s1-hub-seguro` (`7dc17a5`) | Token `X-Oz-Token` en LAN + ocultar secretos en Hub | **1 fallo ALTO** (carátulas del Hub darán 401 en Android). |
| `remake/s2-no-perder` (`8f70ba3`) | `onSaveInstanceState`, multidisco, cifrado Keystore, sync | **1 fallo ALTO** y **1 MEDIO** en `PersistentRomLibrary.kt`. |
| `remake/s3-descargas` (`3ab7b53`) | Cola por tarea, StatFs, rechazo HTML, IDs de consola | **1 fallo ALTO** y **3 MEDIOS** (ver lista abajo). |
| `remake/s4-verdad` (`5af4aad`) | Quitar logros falsos, `GET_STATUS`, pausa, shaders, slots | **1 fallo MEDIO** (carrera al cerrar/cargar) y **1 BAJO**. |
| `remake/s5-lanzamiento` (`ade9641`) | Disco único, sin `delay` artificiales, caché SteamGridDB | **OK** (limpio, sin fallos bloqueantes). |
| `remake/s6-mando` (`39d9c12`) | Pantalla "Probar mi mando" + foco inicial en biblioteca | **2 fallos MEDIOS** (límite de 14 líneas del log y foco). |

---

## 3. Fallos concretos encontrados (para pasarle a Claude)

### Prioridad ALTA (conviene corregir antes de cerrar)
1. **Carátulas del PC Hub bloqueadas con `401` en Android (`Sprint 1`)**
   - **Archivos:** `python-hub/app/security.py:32`, `python-hub/app/routers/covers.py:26`, `android/.../OzApplication.kt:59`.
   - **Qué pasa:** El Hub protege todo `/api/` (incluyendo `GET /api/v1/covers/{entry_id}.webp`), pero Coil en Android no envía la cabecera `X-Oz-Token` al cargar imágenes.
   - **Cómo se nota:** La lista del Hub carga, pero las carátulas `.webp` servidas desde el PC fallan con `401 Unauthorized`.

2. **Tamaño `<= 0` todavía aceptado tras `renameTo()` (`Sprint 2`)**
   - **Archivo:** `android/.../launch/PersistentRomLibrary.kt:261-262`.
   - **Qué pasa:** En `persist()` sigue viva la condición `persistedLength <= 0L || persistedLength == record.bytes` después de renombrar, aceptando `0` o `-1` sin revalidar SHA-256.

3. **Cancelación de descarga en Android 14+ y arranque de ForegroundService (`Sprint 3`)**
   - **Archivos:** `android/.../launch/RomDownloadScheduler.kt:85-92`, `RomDownloadForegroundService.kt:275`.
   - **Qué pasa:** En Android 14+, `cancel()` sigue llamando `startService(RomDownloadForegroundService)` fuera de un `else` (aunque Android 14+ usa `JobService`). Y en Android < 14, si `findByTaskId()` devuelve `null`, `onStartCommand` retorna sin `startForeground()`/`stopIfIdle()`.

### Prioridad MEDIA
4. **Multidisco no limpia marcadores huérfanos previos (`Sprint 2`)**
   - **Archivo:** `PersistentRomLibrary.kt:313-375`.
   - **Qué pasa:** `persistSet()` nunca llama `reconcilePendingMarkers(game)` al iniciar (solo `persist()` lo hace) y el `.m3u` no pasa por `verifyWritten()`.

5. **Notificación fija pisada en Android < 14 (`Sprint 3`)**
   - **Archivo:** `RomDownloadForegroundService.kt:280-287`.
   - **Qué pasa:** Al encolar una 2.ª descarga mientras la 1.ª corre, `startForeground()` reemplaza la notificación activa por la del juego en cola (`QUEUED`).

6. **ID de Sega 32X mal escrito en Internet Archive (`Sprint 3`)**
   - **Archivo:** `InternetArchiveDirectResolver.kt:66`.
   - **Qué pasa:** Dice `"32x"`, pero la app usa `"sega-32x"` (según `libretro_systems.json:377`). También faltan `atari-jaguar`, `colecovision`, `commodore-64`, `amiga`, `msx`, `msx2`, `fds`, `pc-engine-cd`, `pc-fx`.

7. **Espacio de ZIP, pisos por consola y hashes (`Sprint 3`)**
   - **Archivos:** `RomPayloadPolicy.kt:552-567,614-619`, `RomPreparedPayloadValidator.kt:49`, `BackgroundRomDownloadEngine.kt:333`.
   - **Qué pasa:**
     - Solo separa `1 KB` (Atari/Coleco) vs `4 KB` (todo lo demás): un PS1/SNES truncado de 5 KB pasa, y un `.scummvm` válido de pocos bytes falla.
     - Para `.zip`, calcula `remaining + expectedBytes + 64 MB` en vez de leer el tamaño descomprimido del directorio central del ZIP.
     - `validateMultiDiscPlaylist` pasa `systemId = null`.
     - Sigue pendiente validar hashes contra el catálogo y quitar el reintento basado en texto de error.

8. **Carrera en pausa/carga rápida del overlay (`Sprint 4`)**
   - **Archivo:** `OzInGameOverlayService.kt:223-244,280-282`.
   - **Qué pasa:** `handleQuickLoad()` lanza `LOAD_STATE_SLOT` y `onMenuClosed()` (`GET_STATUS` + `PAUSE_TOGGLE`) en corrutinas separadas sin orden garantizado. Además, abrir y cerrar el menú en `< 450 ms` puede dejar el juego pausado con el menú ya cerrado.

9. **Log de "Probar mi mando" muy corto y ubicación en Ajustes (`Sprint 6`)**
   - **Archivos:** `OzControllerTestDialog.kt:108-118`, `HylianSettingsScreen.kt:696`.
   - **Qué pasa:** El log guarda solo 14 botones (un mando completo tiene 16–18, así que se borran los primeros al pulsar todos). `onPreviewKeyEvent` bloquea también el botón `A` sobre "Cerrar". Además, "Mando" quedó dentro de **Almacenamiento**.

10. **Foco en Biblioteca incompleto (`Sprint 6`)**
    - **Archivo:** `OzLibraryScreen.kt:479-489`.
    - **Qué pasa:** El foco inicial solo funciona en **vista Grid** (no en Lista) y no se restaura al volver desde la ficha de un juego con `B`.

### Prioridad BAJA
11. **Parseo de `GET_STATUS` con `crc32` (`Sprint 4`)**
    - **Archivo:** `RetroArchNetworkCommands.kt:383`.
    - **Qué pasa:** Deja `,crc32=XXXXXXXX` pegado al nombre del juego en el campo `content`.

---

## 4. Comandos UDP de RetroArch verificados oficialmente

Contrastado contra `docs.libretro.com` y el código fuente oficial (`libretro/RetroArch` `command.h` / `command.c`):

| Comando | Existe oficialmente | Detalle clave |
|---|---|---|
| `GET_STATUS` | Sí | Devuelve `PLAYING`, `PAUSED` o `CONTENTLESS`. Requiere `network_cmd_enable = "true"` (puerto `55355`). |
| `PAUSE_TOGGLE` | Sí | Solo alterna pausa (no existen `PAUSE`/`UNPAUSE` separados). Consultar `GET_STATUS` antes es correcto. |
| `LOAD_STATE_SLOT <n>` | Sí | Documentado en `docs.libretro.com` y `command.c`. |
| `SAVE_STATE_SLOT <n>` | Sí (en `command.c`) | Existe en upstream actual, pero **versiones viejas de RetroArch Android pueden ignorarlo**. Hay que probarlo en tu teléfono. |
| `SHADER_NEXT` / `SHADER_PREV` | Sí | Solo ciclan shaders; no existe comando UDP para elegir un shader por nombre. |
| `ASPECT_RATIO_TOGGLE` / `STATE_SLOT <n>` | **No existen** | Bien eliminados por Claude en Sprint 4. |

---

## 5. Qué tienes que probar ahora en tu teléfono (APK `app-debug.apk`)

### Paso A — Mando GameSir X5 Lite (lo más importante para armar el mapa real)
1. Conecta el **GameSir X5 Lite** y abre **Ajustes › Almacenamiento › Mando › "Probar mi mando"**.
2. Toma **2 capturas** (porque el log solo muestra 14 líneas):
   - **Captura 1:** Pulsa `A, B, X, Y, L1, R1, L2, R2, Start, Select, Home`. Fíjate si `L2`/`R2` salen en botones o en **EJES ACTIVOS**.
   - **Captura 2:** Pulsa `D-pad` (4 direcciones), `L3, R3` y mantén inclinado un stick al sacar la captura.
3. Cierra tocando **"Cerrar"** en la pantalla.
4. Prueba moverte por la **Biblioteca** (en Grid y en Lista) y entrar/salir de un juego con `A` y `B` sin tocar la pantalla.

### Paso B — Chequeo rápido de Sprints 1 a 5
1. **PC Hub (S1):** Copia el código desde la web del Hub (`Ajustes`), pégalo en OZ (**Ajustes › PC Hub**) y pulsa **Conectar**. Revisa si la lista carga y si las carátulas se ven o salen en blanco (`401`).
2. **Volver de RetroArch (S2):** Activa **Opciones de desarrollador › No conservar actividades**, abre un juego y vuelve con Atrás → confirma que **no se relanza** solo. *(Luego desactiva esa opción).*
3. **Descargas (S3):** Encola 2 juegos, cancela solo 1 y prueba bajar 1 juego de **Atari 2600** (2–4 KB) y buscar **GameCube** / **Master System**.
4. **Overlay en RetroArch (S4):** Activa en RetroArch **Ajustes › Red › Comandos de red (55355)**. Prueba abrir/cerrar menú (pausa/reanuda), abrir menú estando ya pausado, **Guardar/Cargar en Slot 2** (para confirmar si tu RetroArch soporta `SAVE_STATE_SLOT 2`) y **Siguiente shader**.
5. **Lanzamiento (S5):** Pulsa **Jugar** en un juego descargado → confirma **un solo disco girando** con carátula y sin pausas falsas.
