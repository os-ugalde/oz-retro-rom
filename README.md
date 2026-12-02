# OZ Retro ROM

> *Play. Preserve. Remember.*

Aplicación Android en **Kotlin + Jetpack Compose** acompañada de un **Python Hub LAN** y un catálogo compartido para organizar, descargar, verificar y preservar colecciones retro (incluyendo títulos multidisco).

*Android app in **Kotlin + Jetpack Compose** paired with a **LAN Python Hub** and a shared catalog to organize, download, verify, and preserve retro collections (including multi-disc titles).*

## Screenshots / Capturas

### Horizontal / Landscape

| Tema Oscuro (*Cyber Vault*) / Dark Theme | Tema Claro Morado / Light Purple Theme |
| :---: | :---: |
| ![Home Cyber Vault](docs/ui-captures/home_landscape.png) | ![Home Light Purple](docs/ui-captures/home_light_landscape.png) |
| **Detalle de Juego / Game Detail** | **Overlay HUD en Partida / In-Game HUD** |
| ![Game Detail](docs/ui-captures/game_detail_landscape.png) | ![In-Game Overlay](docs/ui-captures/ingame_overlay_landscape.png) |

### Vertical / Portrait

| *Cyber Vault* (Oscuro / Dark) | Claro Morado / Light Purple | Detalle / Game Detail | Overlay HUD |
| :---: | :---: | :---: | :---: |
| ![Home Portrait Dark](docs/ui-captures/home_portrait.png) | ![Home Portrait Light](docs/ui-captures/home_light_portrait.png) | ![Game Detail Portrait](docs/ui-captures/game_detail_portrait.png) | ![In-Game Overlay Portrait](docs/ui-captures/ingame_overlay_portrait.png) |

---

## Arquitectura del Monorepo / Monorepo Architecture

```text
OzretroRom/
├── android/      # App Android (Kotlin + Jetpack Compose, paquete cl.gakuto.kizuna)
├── python-hub/   # Hub LAN y servicios/automatizaciones en Python
├── shared/       # Catálogos y contratos compartidos (p. ej. sagas_catalog.json)
└── docs/         # Capturas Roborazzi (docs/ui-captures/), mockups e informes de sprint
```

- **`android/`**: Cliente móvil en Kotlin y Jetpack Compose con almacenamiento seguro en Android Keystore, soporte SAF multidisco y motor de descargas.
- **`python-hub/`**: Servidor/servicios en Python para sincronización en red local (LAN) y automatizaciones.
- **`shared/`**: Definiciones y catálogos compartidos entre el Hub y la app Android (`sagas_catalog.json`).
- **`docs/`**: Documentación técnica, mockups, capturas visuales de referencia con Roborazzi e informes de ingeniería.

---

## Avances Verificados (Sprints 1–3) / Verified Progress (Sprints 1–3)

### Español
- **Seguridad LAN (`X-Oz-Token` + Keystore AES-GCM):** Autenticación de peticiones LAN mediante cabecera `X-Oz-Token`, carga autenticada de carátulas con Coil, redacción de secretos en logs y cifrado de credenciales en Android Keystore (AES-GCM).
- **Persistencia atómica multidisco y sincronización honesta:** Guardado de estado de sesión, operaciones atómicas SAF para juegos multidisco y sincronización transparente con el Python Hub.
- **Motor de descargas robusto:** Colas independientes por tarea, verificación previa de espacio en disco (`StatFs`) para archivos ZIP, validación de respuestas HTML inesperadas y comprobación de hashes, junto con IDs canónicos de sistema.
- **Suite de pruebas en verde:** **322/322 tests unitarios Android** y **34/34 tests en Python Hub** verificados.

### English
- **LAN Security (`X-Oz-Token` + Keystore AES-GCM):** Authenticated LAN requests via `X-Oz-Token`, authenticated Coil cover loading, redacted secrets in logs, and Android Keystore AES-GCM credential encryption.
- **Atomic Multi-Disc Persistence & Honest Sync:** Session state persistence, atomic SAF handling for multi-disc titles, and accurate Hub synchronization.
- **Resilient Download Engine:** Per-task download queues, ZIP `StatFs` storage pre-checks, unexpected HTML/hash validation, and canonical system IDs.
- **Green Test Suite:** **322/322 Android unit tests** and **34/34 Python Hub tests** passing.

---

## Cómo ejecutar los tests / Running Tests

### Android (Unit Tests)
```powershell
cd android
.\gradlew.bat testDebugUnitTest --no-daemon
```
*(En Linux/macOS: `./gradlew testDebugUnitTest --no-daemon`)*

### Python Hub
```powershell
cd python-hub
pytest
```

### Capturas visuales / Visual Regression (Roborazzi)
```powershell
cd android
.\gradlew.bat recordRoborazziDebug --no-daemon
```

---

## Licencia / License

Distribuido bajo la licencia **MIT**. Consulta [LICENSE](LICENSE) para más detalles.
