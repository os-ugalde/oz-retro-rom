# Informe: sprint "cores de confianza"

Rama `ag/cores-confianza`. Prerrequisito de H3 (Fase 0) y de la Fase B por empresa.

## Qué hay ahora
- `android/app/src/main/assets/trusted_cores.json`: 32 cores arm64-v8a con SHA-256 del paquete y de la biblioteca.
- `RetroArchManager` solo instala un core si el host es `buildbot.libretro.com` y ambos hashes coinciden.
- `CORE_DOWNLOAD_POLICY` es `pinned` en debug y release. El modo sin verificación exige compilar con `-PozDevCores=true`.
- `TrustedCoreCoverageTest` falla si un core del catálogo o de `EmulatorProfiles.kt` no está fijado.

## Decisión: fijado contra nightly (aprobada por el usuario)
buildbot solo publica cores en `nightly/android/latest/`, que se reconstruye a diario. Un hash fijado
caduca cuando su core se reconstruye; la app muestra "La firma SHA-256 … no coincide. No se instalará."

Procedimiento en **cada release**:
1. `python3 android/scripts/update_trusted_cores.py --allow-missing`
2. Revisar el diff de `trusted_cores.json` y correr `:app:testDebugUnitTest`.
3. Compilar el APK (`android/04_COMPILAR_RELEASE_SEGURO_TERMUX.sh`) y publicar sin demora.

Entre releases, un core reconstruido puede dejar de instalarse en esa versión: es el costo aceptado.

## Pendientes conocidos
- `azahar_libretro_android.so`: HTTP 404 en buildbot (3DS está `launchValidated=true`). Sprint Nintendo.
- Conflicto PS1 `pcsx_rearmed` (JSON) vs `swanstation` (perfil). Sprint Sony.
- `04_COMPILAR_RELEASE_SEGURO_TERMUX.sh` ejecuta `scripts/validate_project.py`, que ya fallaba en `main`.

## Aviso: migrar de APK debug a release
Mismo `applicationId` (`cl.gakuto.kizuna`) y sin sufijo: Android exige **desinstalar** la versión debug.
Con `allowBackup=false` se pierden base de datos, preferencias, secretos y permisos SAF.
Antes de migrar, anotar las carpetas SAF usadas y reconfigurarlas después. Un respaldo vía Hub no está implementado.

## Verificación
- `:app:testDebugUnitTest` + `:app:assembleDebug`: PASS (suite completa, 2 omitidos).
- Descarga real de cores y lanzamiento en dispositivo: NOT RUN.
