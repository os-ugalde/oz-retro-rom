# Informe sprint Sega (`ag/sega`)

7 sistemas: master-system, genesis, game-gear, sega-32x, sega-cd, saturn, dreamcast.

## A) Seguridad
- Mismos intents externos que Nintendo (`setPackage` explícito, solo lectura): Flycast y Yaba Sanshiro. PASS (lectura de código, ver `INFORME_NINTENDO.md`).
- Los cores (genesis_plus_gx, picodrive, mednafen_saturn, flycast) están fijados con SHA-256; `SegaContractTest` lo verifica con los alias de `coreCandidatesOf`. PASS.
- BIOS: `RetroBiosValidator` exige BIOS para sega-cd y saturn; Dreamcast es opcional salvo Naomi/Atomiswave. Sin BIOS empaquetadas.

## B) Funcionamiento
- Hueco cerrado: `sega-32x` no tenía perfil; ahora usa PicoDrive (ext. `32x`, `bin`, `zip`), `launchValidated=false`.
- `launchValidated=true` solo en genesis (evidencia previa); `SegaContractTest` lo fija.
- Saturn: motor AUTO (Beetle Saturn o Yaba Sanshiro externo); Dreamcast: Flycast externo. Sin evidencia en dispositivo.

## Lista de prueba en dispositivo (NOT RUN, la hace el usuario)
master-system, game-gear, genesis, sega-32x (PicoDrive), sega-cd (con BIOS regional), saturn (Beetle y Yaba), dreamcast (Flycast; formatos gdi/chd/cdi).

## Verificación
`:app:testDebugUnitTest`: PASS (suite completa; un aborto intermitente exit 134, repetido y PASS). Dispositivo: NOT RUN.

## C) UI/UX
La etiqueta "Sin validar en dispositivo" ya cubre Sega (PR de Nintendo-UI). Capturas y ayuda de BIOS: pase final.
