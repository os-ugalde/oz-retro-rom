# Informe sprint Atari (`ag/atari`)

5 sistemas: atari-2600, atari-5200, atari-7800, atari-jaguar, atari-lynx. No se tocó `catalog/` ni descargas.

## A) Seguridad
- Cores fijados con SHA-256: stella, a5200, prosystem, virtualjaguar, handy (`AtariContractTest`). PASS.
- Sin BIOS empaquetadas. Todos corren por RetroArch; no hay emuladores externos ni intents nuevos.

## B) Funcionamiento
- Hueco cerrado: `atari-jaguar` no tenía perfil; ahora usa Virtual Jaguar (ext. j64, jag, rom, abs, zip), `launchValidated=false`.
- Ningún sistema Atari tiene `launchValidated=true` (sin evidencia); un test lo fija.
- BIOS: 5200 se declara "requerida" en el perfil y Lynx `lynxboot.img`, pero `RetroBiosValidator` no las bloquea. No se añadió una exigencia sin evidencia del nombre exacto de archivo en dispositivo. Decisión pendiente tras la prueba: si el core 5200 falla sin BIOS, añadir el requisito.

## Lista de prueba en dispositivo (NOT RUN)
2600, 5200 (con y sin BIOS; anotar nombre exacto que pide el core), 7800, jaguar (j64/jag), lynx (con y sin lynxboot.img).

## Verificación
`:app:testDebugUnitTest`: PASS (un aborto intermitente exit 134, repetido y PASS). Dispositivo: NOT RUN.

## C) UI/UX
La etiqueta "Sin validar en dispositivo" cubre los 5 sistemas. Capturas y ayuda de BIOS: pase final.
