package cl.gakuto.kizuna.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
import cl.gakuto.kizuna.auth.InternetArchivePasswordLogin
import cl.gakuto.kizuna.auth.InternetArchiveS3PageParser
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.screens.IaLoginMessage
import cl.gakuto.kizuna.ui.compose.screens.InternetArchiveKeysForm
import cl.gakuto.kizuna.ui.compose.screens.InternetArchiveLoginForm
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTheme
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * App-local Internet Archive sign-in. The main path is email + password through IA's official
 * xauthn login ([InternetArchivePasswordLogin]); the password is never stored. Two fallbacks stay
 * under "Otras formas de entrar": pasting IA-S3 keys, and the web sign-in, where OZ reads existing
 * IA-S3 fields only from the exact official keys page and never installs a JavaScript bridge.
 */
class InternetArchiveLoginActivity : ComponentActivity() {
    private lateinit var auth: InternetArchiveAuthManager
    private var authExchangeInFlight = false

    private enum class Mode { PASSWORD, S3_KEYS, WEB }

    private companion object {
        /** How long "Conectado como …" stays on screen before returning to OZ. */
        const val CONNECTED_HOLD_MS = 1_400L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the bars ourselves; every mode pads by safeDrawing so nothing sits under the clock.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        auth = InternetArchiveAuthManager(this)
        setContent {
            OzTheme {
                // Bar icons follow OZ's theme, not the phone's: a dark OZ screen on a phone in light
                // mode would otherwise get dark clock and icons on a dark background.
                val lightBars = OzColors.isLightTheme
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                    }
                }
                var mode by remember { mutableStateOf(Mode.PASSWORD) }
                var busy by remember { mutableStateOf(false) }
                var message by remember { mutableStateOf<IaLoginMessage?>(null) }
                var email by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var accessKey by remember { mutableStateOf("") }
                var secretKey by remember { mutableStateOf("") }
                var webStatus by remember { mutableStateOf("Abriendo Internet Archive…") }
                var webView by remember { mutableStateOf<WebView?>(null) }
                var connectedMessage by remember { mutableStateOf<String?>(null) }

                fun completeConnection(screenName: String? = null) {
                    password = ""
                    setResult(RESULT_OK)
                    // Say who is connected on the screen itself, then go back to OZ.
                    connectedMessage = screenName?.takeIf { it.isNotBlank() }?.let { "Conectado como $it" }
                        ?: "Internet Archive conectado"
                    if (mode == Mode.WEB) {
                        webView?.stopLoading()
                        webView?.destroy()
                        webView = null
                        mode = Mode.PASSWORD
                    }
                    lifecycleScope.launch {
                        delay(CONNECTED_HOLD_MS)
                        finish()
                    }
                }

                fun openInBrowser(url: String) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .onFailure { message = IaLoginMessage("Android no encontró un navegador para abrir la página.", true) }
                }

                fun beginExchange(
                    failureMessage: String,
                    block: suspend () -> InternetArchiveAuthManager.Session?,
                ) {
                    if (authExchangeInFlight) return
                    authExchangeInFlight = true
                    busy = true
                    message = null
                    lifecycleScope.launch {
                        val session = try {
                            block()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            null
                        } finally {
                            authExchangeInFlight = false
                            busy = false
                        }
                        if (session != null) {
                            completeConnection()
                        } else {
                            message = IaLoginMessage(failureMessage, true)
                            webStatus = failureMessage
                        }
                    }
                }

                fun loginWithPassword() {
                    if (authExchangeInFlight) return
                    authExchangeInFlight = true
                    busy = true
                    message = null
                    val sentEmail = email
                    val sentPassword = password
                    lifecycleScope.launch {
                        val outcome = try {
                            auth.loginWithPassword(sentEmail, sentPassword)
                        } finally {
                            authExchangeInFlight = false
                            busy = false
                        }
                        when (outcome) {
                            is InternetArchivePasswordLogin.Outcome.Success -> completeConnection(outcome.screenName)
                            is InternetArchivePasswordLogin.Outcome.Failure -> {
                                message = IaLoginMessage(InternetArchivePasswordLogin.userMessage(outcome), true)
                                if (outcome.kind == InternetArchivePasswordLogin.FailureKind.WRONG_PASSWORD) password = ""
                            }
                        }
                    }
                }

                fun closeWeb() {
                    webView?.stopLoading()
                    webView?.destroy()
                    webView = null
                }

                when (mode) {
                    Mode.PASSWORD -> InternetArchiveLoginForm(
                        email = email,
                        onEmailChange = { email = it.take(254); message = null },
                        password = password,
                        onPasswordChange = { password = it.take(256); message = null },
                        busy = busy,
                        message = message,
                        onLogin = ::loginWithPassword,
                        onCreateAccount = { openInBrowser(InternetArchivePasswordLogin.SIGNUP_URL) },
                        onForgotPassword = { openInBrowser(InternetArchivePasswordLogin.FORGOT_PASSWORD_URL) },
                        onUseKeys = { message = null; mode = Mode.S3_KEYS },
                        onUseWeb = { message = null; mode = Mode.WEB },
                        onClose = { finish() },
                        connectedMessage = connectedMessage,
                    )
                    Mode.S3_KEYS -> InternetArchiveKeysForm(
                        accessKey = accessKey,
                        onAccessKeyChange = { accessKey = it; message = null },
                        secretKey = secretKey,
                        onSecretKeyChange = { secretKey = it; message = null },
                        busy = busy,
                        message = message,
                        onOpenKeysPage = { openInBrowser(InternetArchiveAuthManager.S3_KEYS_URL) },
                        onValidate = {
                            beginExchange(
                                "Internet Archive no aceptó esas claves. Revisa que copiaste las dos completas.",
                            ) { auth.importS3Credentials(accessKey, secretKey) }
                        },
                        onBack = { message = null; mode = Mode.PASSWORD },
                        connectedMessage = connectedMessage,
                    )
                    Mode.WEB -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(OzColors.DeepSpace)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .imePadding(),
                    ) {
                        BackHandler {
                            closeWeb()
                            mode = Mode.PASSWORD
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Entrar con la web", style = OzTypography.section, color = OzColors.TextPrimary)
                                Text(
                                    if (busy) "Conectando con Internet Archive…" else webStatus,
                                    style = OzTypography.meta,
                                    color = if (busy) OzColors.AccentPrimary else OzColors.TextSecondary,
                                )
                            }
                            if (busy) CircularProgressIndicator(modifier = Modifier.height(22.dp), strokeWidth = 2.dp)
                            OzHudButton(
                                text = "Volver",
                                primary = false,
                                compact = true,
                                onClick = {
                                    closeWeb()
                                    mode = Mode.PASSWORD
                                },
                            )
                        }
                        InternetArchiveWebView(
                            auth = auth,
                            modifier = Modifier.fillMaxSize(),
                            onWebView = { webView = it },
                            onStatus = { webStatus = it },
                            onPageKeys = { keys, cookies ->
                                beginExchange(
                                    "OZ leyó tus claves, pero Internet Archive no las aceptó. Vuelve e inténtalo con correo y contraseña.",
                                ) { auth.completeLoginFromPageKeys(keys.access, keys.secret, cookies) }
                            },
                            onCookieSession = { cookies ->
                                beginExchange(
                                    "La sesión web no entregó claves válidas. Vuelve e inténtalo con correo y contraseña.",
                                ) { auth.completeLoginFromCookies(cookies) }
                            },
                        )
                    }
                }

                DisposableEffect(Unit) {
                    onDispose { closeWeb() }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@androidx.compose.runtime.Composable
private fun InternetArchiveWebView(
    auth: InternetArchiveAuthManager,
    modifier: Modifier,
    onWebView: (WebView) -> Unit,
    onStatus: (String) -> Unit,
    onPageKeys: (InternetArchiveS3PageParser.Keys, String) -> Unit,
    onCookieSession: (String) -> Unit,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                onWebView(this)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.setSupportMultipleWindows(false)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    settings.safeBrowsingEnabled = true
                }
                val loginWebView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(loginWebView, false)
                }
                webViewClient = object : WebViewClient() {
                    /** Jump to the keys page once per sign-in, so an unexpected redirect can't loop. */
                    private var sentToKeysPage = false

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        val target = request.url.toString()
                        if (!auth.isExpectedWebLoginUrl(target)) {
                            onStatus("OZ solo abre páginas de Internet Archive; el acceso con Google no funciona aquí.")
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        if (url != null && !auth.isExpectedWebLoginUrl(url)) {
                            view.stopLoading()
                            onStatus("OZ solo abre páginas de Internet Archive; el acceso con Google no funciona aquí.")
                            return
                        }
                        onStatus("Internet Archive · conexión segura")
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        val current = url.orEmpty()
                        if (!auth.isExpectedWebLoginUrl(current)) return
                        if (!auth.isS3KeysPageUrl(current)) {
                            val loggedIn = CookieManager.getInstance().getCookie(current).orEmpty()
                                .contains("logged-in-user=")
                            if (loggedIn && !sentToKeysPage) {
                                sentToKeysPage = true
                                // Signed in: IA doesn't come back to the keys page on its own, so OZ does.
                                onStatus("Sesión iniciada. Buscando tus claves de descarga…")
                                view.loadUrl(InternetArchiveAuthManager.S3_KEYS_URL)
                            } else {
                                onStatus(
                                    if (loggedIn) "Sesión iniciada, pero no llegamos a tus claves. Vuelve e inténtalo con correo y contraseña."
                                    else "Inicia sesión con tu cuenta de Internet Archive.",
                                )
                            }
                            return
                        }

                        onStatus("Leyendo tus claves de descarga…")
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.flush()
                        val cookies = cookieManager.getCookie(current).orEmpty()
                        view.evaluateJavascript(InternetArchiveS3PageParser.DOM_EXTRACTION_SCRIPT) { rawResult ->
                            if (!auth.isS3KeysPageUrl(view.url.orEmpty())) {
                                onStatus("La página cambió antes de terminar. Inténtalo otra vez.")
                                return@evaluateJavascript
                            }
                            val keys = InternetArchiveS3PageParser.parseJavascriptResult(rawResult)
                            when {
                                keys != null -> onPageKeys(keys, cookies)
                                cookies.isNotBlank() -> onCookieSession(cookies)
                                else -> onStatus("No encontramos tus claves. Vuelve e inténtalo con correo y contraseña.")
                            }
                        }
                    }
                }
                loadUrl(InternetArchiveAuthManager.S3_KEYS_URL)
            }
        },
    )
}
