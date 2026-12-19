# Informe sprint NEC + SNK + Bandai (`ag/nec-snk-bandai`)

7 sistemas: pc-engine, pc-engine-cd, pc-fx (NEC); ngp, ngpc (SNK); wonderswan, wonderswan-color (Bandai). No se tocó `catalog/` ni descargas.

## A) Seguridad
- Cores fijados con SHA-256: mednafen_pce_fast, mednafen_pcfx, mednafen_ngp, mednafen_wswan (`NecSnkBandaiContractTest`). PASS.
- Todo va por RetroArch; sin emuladores externos ni intents nuevos. Sin BIOS empaquetadas.
- Los sistemas en disco (pc-engine-cd, pc-fx) ya tienen política de formato y tamaño en `RomPayloadPolicy`/`RomArchivePreparer`.

## B) Funcionamiento
- Hueco cerrado: `pc-fx` no tenía perfil; ahora usa Beetle PC-FX (cue, bin, chd, m3u, iso), `launchValidated=false`.
- BIOS: pc-engine-cd exige `syscard3.pce` (validador). PC-FX necesita `pcfx.rom` según el core, pero Oz no la exige todavía: añadirla tras confirmar el nombre exacto en dispositivo.
- Ningún sistema del grupo tiene `launchValidated=true`; un test lo fija.

## Lista de prueba en dispositivo (NOT RUN)
pc-engine (HuCard), pc-engine-cd (con y sin syscard3.pce), pc-fx (con y sin pcfx.rom), ngp, ngpc, wonderswan, wonderswan-color.

## Verificación
`:app:testDebugUnitTest`: PASS (un aborto intermitente exit 134, repetido y PASS). Dispositivo: NOT RUN.

## C) UI/UX
La etiqueta "Sin validar en dispositivo" cubre los 7 sistemas. Capturas y ayuda de BIOS: pase final.
