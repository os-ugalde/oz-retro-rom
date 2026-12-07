package cl.gakuto.kizuna.auth

import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Email + password sign-in for Internet Archive, the same call the official `internetarchive`
 * library makes in `ia configure` (config.py, get_auth_config):
 * `POST https://archive.org/services/xauthn/?op=login` with form fields `email` and `password`.
 * On success the JSON carries `values.s3.access/secret`, `values.cookies.logged-in-user/sig`
 * and `values.screenname`; on failure `values.reason` (e.g. `account_not_found`,
 * `account_bad_password`).
 *
 * Pure request/response logic so it can be unit tested. The password only lives in the request
 * body built here; nothing in this file stores it.
 */
object InternetArchivePasswordLogin {
    const val LOGIN_URL = "https://archive.org/services/xauthn/?op=login"
    const val SIGNUP_URL = "https://archive.org/account/signup"
    const val FORGOT_PASSWORD_URL = "https://archive.org/forgot-password"

    sealed interface Outcome {
        data class Success(
            val accessKey: String,
            val secretKey: String,
            val cookies: String,
            val screenName: String?,
        ) : Outcome

        data class Failure(val kind: FailureKind, val detail: String? = null) : Outcome
    }

    enum class FailureKind { NO_ACCOUNT, WRONG_PASSWORD, REJECTED, NO_INTERNET, SERVER, KEYS_NOT_CONFIRMED }

    fun formBody(email: String, password: String): String =
        "email=" + URLEncoder.encode(email.trim(), StandardCharsets.UTF_8.name()) +
            "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8.name())

    /** Interprets the HTTP status and body returned by [LOGIN_URL]. */
    fun parse(httpCode: Int, body: String?): Outcome {
        val json = body?.trim()?.takeIf { it.startsWith("{") }?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?: return Outcome.Failure(FailureKind.SERVER, "HTTP $httpCode")
        val values = json.optJSONObject("values")
        if (!json.optBoolean("success", false)) {
            val reason = values?.optString("reason").orEmpty().ifBlank { json.optString("error") }
            return when (reason) {
                "account_not_found" -> Outcome.Failure(FailureKind.NO_ACCOUNT)
                "account_bad_password" -> Outcome.Failure(FailureKind.WRONG_PASSWORD)
                else -> Outcome.Failure(FailureKind.REJECTED, reason.ifBlank { null })
            }
        }
        val s3 = values?.optJSONObject("s3")
        val access = s3?.optString("access").orEmpty().trim()
        val secret = s3?.optString("secret").orEmpty().trim()
        if (access.isBlank() || secret.isBlank()) {
            return Outcome.Failure(FailureKind.SERVER, "sin claves en la respuesta")
        }
        val cookieValues = values?.optJSONObject("cookies")
        val cookies = listOf("logged-in-user", "logged-in-sig")
            .mapNotNull { name ->
                cookieValues?.optString(name)?.takeIf { it.isNotBlank() && '\r' !in it && '\n' !in it }
                    ?.let { "$name=$it" }
            }
            .takeIf { it.size == 2 }
            ?.joinToString("; ")
            .orEmpty()
        val screenName = values?.optString("screenname")?.trim()?.takeIf { it.isNotBlank() }
        return Outcome.Success(access, secret, cookies, screenName)
    }

    /** Plain-Spanish message for the login screen. */
    fun userMessage(failure: Outcome.Failure): String = when (failure.kind) {
        FailureKind.NO_ACCOUNT -> "No existe una cuenta de Internet Archive con ese correo."
        FailureKind.WRONG_PASSWORD -> "La contraseña no es correcta. Revísala o usa \"Olvidé mi contraseña\"."
        FailureKind.REJECTED -> "Internet Archive no aceptó el inicio de sesión" +
            (failure.detail?.let { " ($it)." } ?: ".")
        FailureKind.NO_INTERNET -> "No hay conexión a internet. Revisa el Wi-Fi o los datos e inténtalo de nuevo."
        FailureKind.SERVER -> "Internet Archive no respondió bien" +
            (failure.detail?.let { " ($it)" } ?: "") + ". Inténtalo en un rato."
        FailureKind.KEYS_NOT_CONFIRMED -> "Entraste, pero Internet Archive no confirmó las claves de descarga. Inténtalo de nuevo en un rato."
    }
}
