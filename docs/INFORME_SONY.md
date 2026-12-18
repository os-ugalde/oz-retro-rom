# Informe sprint Sony (`ag/sony`)

3 sistemas: ps1, ps2, psp. No se tocó `catalog/` ni rutas de descarga (el usuario las corrige en su repo local).

## A) Seguridad
- Cores fijados con SHA-256: pcsx_rearmed, swanstation, play, ppsspp (`SonyContractTest`). PASS.
- Intents a DuckStation, Play! y PPSSPP: mismos controles ya revisados (`setPackage` explícito, solo lectura).
- BIOS PS1 recomendada y sin empaquetar.

## B) Funcionamiento
- Conflicto PS1: el catálogo (`libretro_systems.json`, `seed_games.json`, `VaultCatalogSearchEngine`) usa `pcsx_rearmed`; el perfil usa `swanstation`, que es el que usa `SessionActivity` al lanzar. Ambos están fijados y son alias mutuos en `RetroArchManager.coreCandidatesOf`, por lo que sirve cualquiera de los dos instalado. No hay evidencia para elegir uno, así que no se cambia el comportamiento; `ps1CatalogAndProfileCoresAreMutualAliases` documenta y protege la relación.
- Decisión pendiente del usuario tras probar en dispositivo: unificar en un solo core.
- `launchValidated`: ps1 y ps2 true (evidencia previa), psp false.

## Lista de prueba en dispositivo (NOT RUN)
ps1 (con y sin BIOS; con pcsx_rearmed y con swanstation instalado), ps2 (Play!), psp (PPSSPP externo; formatos iso/cso/chd/pbp).

## Verificación
`:app:testDebugUnitTest`: PASS. Dispositivo: NOT RUN.

## C) UI/UX
La etiqueta "Sin validar en dispositivo" cubre psp. Capturas y ayuda de BIOS: pase final.
