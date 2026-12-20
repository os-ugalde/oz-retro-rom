# Informe sprint Computadoras y otros (`ag/computadoras-otros`)

7 sistemas: commodore-64, amiga, msx, msx2, colecovision, scummvm, arcade-fbneo. No se tocó `catalog/` ni descargas.

## A) Seguridad
- Cores fijados con SHA-256: vice_x64, puae, bluemsx, scummvm, fbneo (`ComputersOthersContractTest`). PASS.
- Todo por RetroArch; sin intents externos nuevos. Sin BIOS/Kickstart/ROMs de máquina empaquetados.

## B) Funcionamiento
- Perfiles nuevos (6): commodore-64 (VICE), amiga (PUAE), msx y msx2 (blueMSX), colecovision (blueMSX), scummvm. Extensiones tomadas de `RomPayloadPolicy`. Todos `launchValidated=false`.
- `arcade-fbneo`: el catálogo dice `FBNeo` y el perfil `fbneo_libretro_android.so`; son el mismo core. `RetroArchManager.normalizeCoreId` ya los unificaba; ahora la función es pura (`normalizeCoreIdOf`) y el test lo verifica.
- Requisitos de BIOS/Machines (blueMSX, Kickstart, colecovision.rom) quedan como texto informativo: Oz no los exige hasta confirmar en dispositivo.
- `launchValidated=true` solo en arcade-fbneo (evidencia previa); un test lo fija.

## Lista de prueba en dispositivo (NOT RUN)
c64 (d64/t64/crt), amiga (adf, con y sin Kickstart), msx y msx2 (con y sin carpeta Machines), colecovision, scummvm (.scummvm), arcade-fbneo (romset exacto).

## Verificación
`:app:testDebugUnitTest`: PASS (un aborto intermitente exit 134, repetido y PASS). Dispositivo: NOT RUN.

## C) UI/UX
La etiqueta "Sin validar en dispositivo" cubre los 6 sistemas sin validar. Capturas y ayuda de BIOS: pase final.
