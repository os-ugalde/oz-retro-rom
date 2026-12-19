# Informe sprint Nintendo (`ag/nintendo`)

15 sistemas: nes, fds, snes, n64, n64dd, gb, gbc, gba, nds, dsi, 3ds, gamecube, wii, pokemon-mini, virtual-boy.

## A) Seguridad
- Intents a emuladores externos (`ExternalEmulatorManager`): `setPackage` explícito y solo `FLAG_GRANT_READ_URI_PERMISSION`; sin permisos persistentes ni de escritura. PASS (lectura de código).
- Sin BIOS/firmware empaquetados en `assets` (solo `*.json.gz.bin` de índices). PASS.
- Los 15 sistemas tienen un core instalable fijado con SHA-256 (`NintendoContractTest`). PASS.
- Pendiente: revisión de mensajes cuando Dolphin no exporta su actividad (NOT RUN) y de límites de `RomArchivePreparer` para RVZ/WBFS comprimidos.

## B) Funcionamiento
- Perfiles nuevos: `fds` (Mesen, requiere `disksys.rom`), `n64dd` (Mupen64Plus-Next, IPL 64DD; soporte en Android sin verificar), `pokemon-mini` (PokeMini, `bios.min` opcional), `virtual-boy` (Beetle VB). Todos `launchValidated=false`.
- 3DS: `azahar_libretro_android.so` da 404 en buildbot; el respaldo en RetroArch ya resuelve a `panda3ds_libretro_android.so` (fijado). Decisión del usuario: usar panda3ds. Ahora el alias es una función pura (`RetroArchManager.coreCandidatesOf`) cubierta por test. La app externa Azahar sigue siendo el motor principal.
- `NES` mantiene la extensión `.fds` por compatibilidad; FDS tiene perfil propio.
- `launchValidated=true` solo en nes, snes, n64, 3ds (evidencia previa); un test lo fija.

## Lista de prueba en dispositivo (NOT RUN, la hace el usuario)
Para cada sistema: descargar/abrir un juego, lanzar desde Inicio y Detalle, verificar que el core se instala y el juego arranca.
nes, fds (con disksys.rom), snes, n64, n64dd (con IPL; esperado dudoso), gb, gbc, gba, nds (melonDS), dsi (BIOS/firmware/NAND), 3ds (Azahar y fallback panda3ds), gamecube y wii (Dolphin; probar mensaje si la actividad no es exportada), pokemon-mini, virtual-boy.

## Verificación
`:app:testDebugUnitTest`: PASS (suite completa). Dispositivo: NOT RUN.

## C) UI/UX (`ag/nintendo-ui`)
- Hallazgo: `launchValidated` no se mostraba en ninguna pantalla, así que un juego de un sistema sin validar parecía igual a uno validado.
- Cambio: `GameDetailScreen` muestra la etiqueta "Sin validar en dispositivo" (color de advertencia) cuando `launchValidated=false`. Solo toca `ui/`.
- Verificación: `:app:compileDebugKotlin` y `:app:testDebugUnitTest` PASS (un aborto intermitente exit 134 del ejecutor, repetido y PASS).
- Capturas Roborazzi y revisión visual/foco con mando/contraste: NOT RUN (sin dispositivo ni emulador en este entorno).
- Pendiente para el pase final de UX: ayuda de BIOS por sistema (disksys.rom, IPL 64DD, firmware DSi) en el detalle.
