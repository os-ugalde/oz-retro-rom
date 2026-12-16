package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.data.AppPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** OK = verified, MISSING = verified absent, UNKNOWN = OZ can't tell yet (never shown as OK). */
enum class SetupCheckState { OK, MISSING, UNKNOWN }

/** What the step's button does. The screen maps each one to a real Android intent. */
enum class SetupFix {
    INSTALL_RETROARCH,
    OPEN_RETROARCH,
    ALL_FILES_ACCESS,
    OVERLAY_PERMISSION,
    NOTIFICATIONS,
    DOWNLOAD_NIGHTLY,
    RECHECK_CORES,
}

data class SetupCheck(
    val id: String,
    val title: String,
    /** One plain sentence: why OZ needs it. */
    val why: String,
    val state: SetupCheckState,
    /** What OZ found, in plain words. */
    val detail: String,
    val fixLabel: String? = null,
    val fix: SetupFix? = null,
    /** Numbered instructions shown under the step when it isn't OK. */
    val howTo: List<String> = emptyList(),
    /** Optional steps can be missing without blocking play. */
    val optional: Boolean = false,
)

data class InstalledRetroArch(val packageName: String, val label: String, val versionName: String?)

/** Result of asking RetroArch which cores it has, for the consoles the user has games for. */
data class CoreCheckInput(
    /** False when RetroArch didn't answer the core query: presence is unknown, not missing. */
    val answered: Boolean,
    val present: List<String>,
    val missing: List<String>,
)

/** Antigravity Slangp Disk Verifier: real existence check of the selected `.slangp` file on disk. */
data class ShaderDiskCheckInput(
    val presetLabel: String,
    val expectedPath: String,
    /** Null when unreadable (e.g. RetroArch not installed, preset is RetroArch's own, or no storage access). */
    val existsOnDisk: Boolean?,
)

data class RetroArchSetupInputs(
    val installed: List<InstalledRetroArch>,
    val allFilesAccess: Boolean,
    val overlayPermission: Boolean,
    /** Null on Android 12 and older, where notifications need no runtime permission. */
    val notificationsGranted: Boolean?,
    val commandsLastResult: String?,
    val commandsLastCheckedAt: Long,
    /** Null while the query is running or when no console has downloaded games yet. */
    val cores: CoreCheckInput?,
    val coresChecking: Boolean = false,
    val shaderDisk: ShaderDiskCheckInput? = null,
)

/**
 * Pure rules for the "Preparar RetroArch" assistant. Every OK here comes from something OZ
 * measured on this device (package installed, permission granted, RetroArch answered GET_STATUS
 * in a real game, the core query listed the core, or `.slangp` verified on disk). Anything OZ
 * can't measure stays UNKNOWN.
 */
object RetroArchSetupChecks {
    const val NIGHTLY_URL = "https://buildbot.libretro.com/nightly/android/"

    fun evaluate(input: RetroArchSetupInputs): List<SetupCheck> = buildList {
        add(retroArch(input))
        add(allFiles(input))
        add(overlay(input))
        add(notifications(input))
        add(commands(input))
        add(cores(input))
        if (input.shaderDisk != null) {
            add(shaderDisk(input.shaderDisk))
        }
    }

    /** True when nothing required is MISSING (unknown steps don't block). */
    fun readyToPlay(checks: List<SetupCheck>): Boolean =
        checks.none { !it.optional && it.state == SetupCheckState.MISSING }

    private fun retroArch(input: RetroArchSetupInputs): SetupCheck {
        val first = input.installed.firstOrNull()
        return if (first == null) {
            SetupCheck(
                id = "retroarch",
                title = "RetroArch instalado",
                why = "OZ abre tus juegos con RetroArch, el emulador libre que hace el trabajo pesado.",
                state = SetupCheckState.MISSING,
                detail = "No encontramos RetroArch en este equipo.",
                fixLabel = "Descargar RetroArch",
                fix = SetupFix.DOWNLOAD_NIGHTLY,
                howTo = listOf(
                    "Toca \"Descargar RetroArch\": se abre la página oficial de descargas de libretro.",
                    "Busca el archivo con la fecha más reciente que termina en RetroArch_aarch64.apk (sirve para casi todos los teléfonos actuales) y descárgalo.",
                    "Abre el archivo descargado y acepta instalarlo.",
                    "Vuelve a OZ: este paso se revisa solo.",
                ),
            )
        } else {
            val version = first.versionName?.takeIf { it.isNotBlank() }?.let { " · versión $it" }.orEmpty()
            SetupCheck(
                id = "retroarch",
                title = "RetroArch instalado",
                why = "OZ abre tus juegos con RetroArch, el emulador libre que hace el trabajo pesado.",
                state = SetupCheckState.OK,
                detail = "${first.label}$version",
                fixLabel = "Abrir RetroArch",
                fix = SetupFix.OPEN_RETROARCH,
            )
        }
    }

    private fun allFiles(input: RetroArchSetupInputs) = SetupCheck(
        id = "files",
        title = "Acceso a archivos",
        why = "Permite que OZ deje en RetroArch el shader y el aspecto de cada juego sin tocar tu configuración.",
        state = if (input.allFilesAccess) SetupCheckState.OK else SetupCheckState.MISSING,
        detail = if (input.allFilesAccess) "Concedido." else "Sin el permiso.",
        fixLabel = if (input.allFilesAccess) null else "Dar acceso",
        fix = if (input.allFilesAccess) null else SetupFix.ALL_FILES_ACCESS,
        howTo = if (input.allFilesAccess) emptyList() else listOf(
            "Toca \"Dar acceso\".",
            "En la pantalla de Android, activa \"Permitir acceso a todos los archivos\".",
            "Vuelve con el botón atrás.",
        ),
    )

    private fun overlay(input: RetroArchSetupInputs) = SetupCheck(
        id = "overlay",
        title = "Botón OZ sobre el juego",
        why = "Muestra el botón flotante de OZ encima de RetroArch para guardar, cargar y cambiar shaders.",
        state = if (input.overlayPermission) SetupCheckState.OK else SetupCheckState.MISSING,
        detail = if (input.overlayPermission) "Permiso concedido." else "Sin el permiso \"Mostrar sobre otras apps\".",
        fixLabel = if (input.overlayPermission) null else "Dar permiso",
        fix = if (input.overlayPermission) null else SetupFix.OVERLAY_PERMISSION,
        howTo = if (input.overlayPermission) emptyList() else listOf(
            "Toca \"Dar permiso\".",
            "Busca OZ en la lista (si no se abre directo) y activa \"Mostrar sobre otras apps\".",
            "Vuelve con el botón atrás.",
        ),
    )

    private fun notifications(input: RetroArchSetupInputs): SetupCheck {
        val granted = input.notificationsGranted
        return SetupCheck(
            id = "notifications",
            title = "Notificación del menú",
            why = "Segunda forma de abrir el menú de OZ mientras juegas, desde la barra de notificaciones.",
            state = if (granted == false) SetupCheckState.MISSING else SetupCheckState.OK,
            detail = when (granted) {
                null -> "Tu versión de Android no pide este permiso."
                true -> "Permitida."
                false -> "Las notificaciones de OZ están bloqueadas."
            },
            fixLabel = if (granted == false) "Permitir" else null,
            fix = if (granted == false) SetupFix.NOTIFICATIONS else null,
            optional = true,
        )
    }

    private fun commands(input: RetroArchSetupInputs): SetupCheck {
        val base = SetupCheck(
            id = "commands",
            title = "RetroArch responde a OZ",
            why = "Así funcionan los botones del menú: guardar, cargar, capturas y shaders en vivo.",
            state = SetupCheckState.UNKNOWN,
            detail = "",
        )
        val whenText = formatDate(input.commandsLastCheckedAt)
        return when (input.commandsLastResult) {
            AppPreferences.RA_COMMANDS_OK -> base.copy(
                state = SetupCheckState.OK,
                detail = "Funcionó en tu última partida${whenText?.let { " ($it)" }.orEmpty()}.",
            )
            AppPreferences.RA_COMMANDS_NOT_LISTENING -> base.copy(
                state = SetupCheckState.MISSING,
                detail = "En tu última partida${whenText?.let { " ($it)" }.orEmpty()} RetroArch no contestó.",
                fixLabel = "Descargar nightly",
                fix = SetupFix.DOWNLOAD_NIGHTLY,
                howTo = listOf(
                    "La versión estable 1.22.2 de RetroArch no trae los comandos que usa OZ; la versión \"nightly\" sí.",
                    "Toca \"Descargar nightly\" y descarga el archivo con la fecha más reciente que termina en RetroArch_aarch64.apk.",
                    "Ábrela una vez para que termine de prepararse.",
                    "Juega cualquier juego desde OZ y vuelve aquí: este paso se revisa solo.",
                ),
            )
            else -> base.copy(
                detail = "Aún sin comprobar. Juega cualquier juego desde OZ y vuelve: lo revisamos solos.",
            )
        }
    }

    private fun cores(input: RetroArchSetupInputs): SetupCheck {
        val base = SetupCheck(
            id = "cores",
            title = "Núcleos de tus consolas",
            why = "Cada consola necesita su núcleo (el emulador dentro de RetroArch). OZ los instala al jugar si faltan.",
            state = SetupCheckState.UNKNOWN,
            detail = "",
            optional = true,
        )
        if (input.installed.isEmpty()) return base.copy(detail = "Primero instala RetroArch.")
        if (input.coresChecking) return base.copy(detail = "Preguntando a RetroArch…")
        val cores = input.cores ?: return base.copy(detail = "Aún no tienes juegos descargados: sin datos.")
        if (!cores.answered) {
            return base.copy(
                detail = "Tu RetroArch no respondió la consulta de núcleos: sin comprobar.",
                fixLabel = "Revisar de nuevo",
                fix = SetupFix.RECHECK_CORES,
            )
        }
        return if (cores.missing.isEmpty()) {
            base.copy(state = SetupCheckState.OK, detail = "Listos: ${cores.present.joinToString()}.")
        } else {
            base.copy(
                state = SetupCheckState.MISSING,
                detail = "Faltan: ${cores.missing.joinToString()}.",
                fixLabel = "Revisar de nuevo",
                fix = SetupFix.RECHECK_CORES,
                howTo = listOf(
                    "Con \"Auto-instalar cores\" activado (Ajustes › Emuladores), OZ descarga el núcleo la primera vez que juegas esa consola.",
                    "También puedes instalarlo desde RetroArch, en Load Core › Download a Core.",
                ),
            )
        }
    }

    private fun shaderDisk(check: ShaderDiskCheckInput): SetupCheck {
        val base = SetupCheck(
            id = "shader_disk",
            title = "Shader .slangp en disco",
            why = "Confirma que el archivo de shader seleccionado en OZ existe en la carpeta de RetroArch.",
            state = SetupCheckState.UNKNOWN,
            detail = "",
            optional = true,
        )
        return when (check.existsOnDisk) {
            true -> base.copy(
                state = SetupCheckState.OK,
                detail = "${check.presetLabel} verificado en disco.",
            )
            false -> base.copy(
                state = SetupCheckState.MISSING,
                detail = "No encontramos ${check.expectedPath.substringAfterLast('/')} en RetroArch.",
                fixLabel = "Abrir RetroArch",
                fix = SetupFix.OPEN_RETROARCH,
                howTo = listOf(
                    "Abre RetroArch y entra a Online Updater › Update Slang Shaders.",
                    "Espera a que termine la descarga y vuelve a OZ para re-verificar.",
                ),
            )
            null -> base.copy(
                detail = "${check.presetLabel} · sin verificar en disco (requiere RetroArch instalado y acceso a archivos).",
            )
        }
    }

    private fun formatDate(epochMillis: Long): String? =
        if (epochMillis <= 0L) null else SimpleDateFormat("d MMM, HH:mm", Locale("es")).format(Date(epochMillis))
}
