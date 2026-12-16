package cl.gakuto.kizuna.launch

import android.content.Intent

/**
 * Valida lo que llega a SessionActivity.
 *
 * SessionActivity no está exportada: solo Oz la abre, con un Intent explícito, sin acción y con
 * el id del juego (`SessionActivity.EXTRA_GAME_ID`). Aun así se valida el id para que una ruta
 * interna con datos corruptos nunca llegue a una consulta, una ruta de archivo o una URL.
 */
object SessionLaunchValidator {
    private val gameIdPattern = Regex("[A-Za-z0-9._-]{1,120}")

    internal fun isInternalAction(action: String?): Boolean = action == null

    fun requireInternalLaunch(intent: Intent) {
        require(isInternalAction(intent.action)) { "Acción externa no permitida: ${intent.action}" }
    }

    fun validatedGameId(raw: String?): String? {
        val value = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        require(gameIdPattern.matches(value)) { "Identificador de juego inválido." }
        return value
    }
}
