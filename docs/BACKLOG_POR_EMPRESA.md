# Backlog de Errores por Empresa — OZ Retro ROM

> Se completa con los hallazgos reales en teléfono durante S13–S16.  
> El cierre ordenado de estos ítems se ejecuta en **S17 (`ag/s17-backlog-fixes`)** — o antes si un fallo `P0` bloquea el flujo principal.

---

## Sony
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `SY-B0` | PS1 | **Descargas fallan aleatoriamente:** dejan de descargar y cierran la ventana de progreso **sin mostrar ningún error**. **Avance S14 (`SY20`):** `RomDownloadStopPolicy.kt`, `stopReason`/`stopReasonLabel` persistidos en `RomDownloadTaskStore`, logging en `RomDownloadJobService` (`logcat -s OzDownloadJob OzInlineDownload`), fin de salidas silenciosas (`snap == null`, `CANCELLED` no iniciado por usuario, crash de `keepPartialOnNext` al cambiar de fuente, fallos al reprogramar huérfanas). | **P0** | `PENDIENTE PRUEBA` |
| `SY-B1` | PS1 / PS2 / PSP | Validar en Xiaomi 14T: `ExternalEntryChooser` (ARMSX2/NetherSX2), PPSSPP directo y `CoverCopy` | P1 | `PENDIENTE PRUEBA` |
| `SY-B2` | General | `SY12` auto-ocultar filtro de consolas / `SY13` unir Buscar con Catálogo/Listas | P3 | `BACKLOG` |

## Nintendo
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `NT-B1` | NES | `.fds` sin `disksys.rom` hoy bloquea en RetroArch (`NT8`/`N4`); decidir si pasa a solo aviso | P3 | `ABIERTA` |
| `NT-B2` | Varias | Aviso de formato no soportado sale en el diálogo de lanzamiento, no en la ficha (`NT9`) | P2 | `ABIERTA` |
| `NT-B3` | DSi | Solo 13/1.068 carátulas en libretro; decidir si agregar fuente externa | P2 | `ABIERTA` |
| `NT-B4` | DSi | Confirmar en teléfono si melonDS externo abre `.dsi` (`NT5`, hoy en `EXTERNAL_GAPS`) | P2 | `PENDIENTE PRUEBA` |
| `NT-B5` | NES | **Sagas descarga `Super Mario Bros. 2` japonés:** `InternetArchiveDirectResolver.kt` devuelve el primer `docCandidate` válido sin comparar `regionRank` entre docs y prioriza `japan` (rank 3) sobre `europe` (rank 4); `sagas_catalog.json` no excluye `Lost Levels`/`(Japan)`. Arreglar comparando todos los docs + `excludeMatchRegex`. | P1 | `ABIERTO` |

## Sega
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `SG-B1` | Master System / GG / Saturn / DC / Sega CD | *(Por registrar tras pruebas en dispositivo)* | — | `PENDIENTE` |

## Arcade (FBNeo / MAME)
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `AR-B1` | FBNeo / MAME | *(Por registrar tras pruebas en dispositivo)* | — | `PENDIENTE` |

## Atari
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `AT-B1` | 2600 / 5200 / 7800 / Lynx | *(Por registrar tras pruebas en dispositivo)* | — | `PENDIENTE` |

## NEC / SNK / Bandai
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `NSB-B1` | PC Engine / CD / NGP / NGPC / WS / WSC | *(Por registrar tras pruebas en dispositivo)* | — | `PENDIENTE` |

## Computadoras / Otros
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `CO-B1` | Amiga / C64 / ScummVM / MSX / Virtual Boy | *(Por registrar tras pruebas en dispositivo)* | — | `PENDIENTE` |

## General / Descargas / UI
| ID | Consola | Descripción del error / decisión | Severidad | Estado |
|---|---|---|---|---|
| `GEN-B1` | General | **Botón Reanudar en la píldora requiere más de 1 toque:** reportado 2026-12-25. **Resuelto en S15e (Fase 1):** corregido `LaunchedEffect` con clave `closing` en `OzInGameMenuContent` y verificación real de `GET_STATUS` al abrir/cerrar en `OverlayCommandCoordinator` / `OzInGameOverlayService` + `SET_SHADER` con comillas y verificación de driver `vulkan`. | P2 | `RESUELTO (S15e · pendiente prueba real Xiaomi 14T)` |
| `GEN-B2` | Tests UI (Roborazzi) | **2 capturas no deterministas en `verifyRoborazziDebug` (S15):** `status_cluster.png` renderiza reloj real (`11:34` vs hora actual) y `ftp_folder_picker_portrait.png` renderiza puerto efímero de `FakeFtpServer` (`127.0.0.1:<port>`). **Resuelto en S15d:** `clockOverride = "12:00"` en `OzSystemStatusCluster` + `displayEndpointOverride = "127.0.0.1:2121"` en `FtpFolderPickerDialog` + `Bóveda y LAN` en `FtpUiCaptureTest` + `viewModel.setAppThemeMode/Preset` en `renderSettings`. `verifyRoborazziDebug` **PASS (0 FAIL)**. | P3 | `CERRADO (S15d)` |
