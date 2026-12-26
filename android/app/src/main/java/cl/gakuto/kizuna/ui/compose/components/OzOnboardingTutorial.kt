package cl.gakuto.kizuna.ui.compose.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cl.gakuto.kizuna.auth.InternetArchiveAuthManager
import cl.gakuto.kizuna.launch.SteamGridDbClient
import cl.gakuto.kizuna.ui.compose.screens.RetroArchSetupChecklist
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Outcome of "Probar clave" for SteamGridDB. Only [Ok] means SteamGridDB accepted the key. */
sealed interface KeyTestResult {
    data object Ok : KeyTestResult
    data class Invalid(val reason: String) : KeyTestResult
    /** The test couldn't run (no internet, rate limit…): the key is kept but not confirmed. */
    data class Unverified(val reason: String) : KeyTestResult
}

/** Turns a real SteamGridDB search into an honest verdict about the key. */
object SteamGridKeyCheck {
    const val TEST_QUERY = "Chrono Trigger"

    fun interpret(result: Result<List<SteamGridDbClient.GameMatch>>): KeyTestResult {
        val error = result.exceptionOrNull()
        if (error != null) {
            val message = error.message.orEmpty()
            return if (message.contains("inválida", ignoreCase = true)) {
                KeyTestResult.Invalid("SteamGridDB rechazó la clave. Revisa que la copiaste completa.")
            } else {
                KeyTestResult.Unverified("No pudimos comprobarla ahora (${message.ifBlank { "sin conexión" }}).")
            }
        }
        return if (result.getOrNull().isNullOrEmpty()) {
            KeyTestResult.Unverified("SteamGridDB no devolvió resultados; puede ser la conexión.")
        } else {
            KeyTestResult.Ok
        }
    }

    suspend fun test(key: String): KeyTestResult = withContext(Dispatchers.IO) {
        interpret(runCatching { SteamGridDbClient.searchGames(TEST_QUERY, key.trim()) })
    }
}

private enum class TutorialStepKind { WELCOME, RETROARCH, STEAMGRIDDB, INTERNET_ARCHIVE, RETROACHIEVEMENTS, DONE }

@Immutable
private data class OzTutorialStep(
    val kind: TutorialStepKind,
    val short: String,
    val title: String,
    val gives: String,
    val icon: ImageVector,
    val optional: Boolean,
)

private val OZ_TUTORIAL_STEPS = listOf(
    OzTutorialStep(
        TutorialStepKind.WELCOME, "Inicio", "Bienvenido a OZ Retro ROM",
        "Tu colección de clásicos, ordenada por consola y saga. Buscas un juego, OZ lo descarga y lo abre con RetroArch. Este recorrido deja todo listo en unos minutos.",
        Icons.Rounded.SportsEsports, optional = false,
    ),
    OzTutorialStep(
        TutorialStepKind.RETROARCH, "RetroArch", "Prepara RetroArch",
        "Es lo único imprescindible: el emulador que corre tus juegos. OZ revisa cada parte por ti.",
        Icons.Rounded.SportsEsports, optional = false,
    ),
    OzTutorialStep(
        TutorialStepKind.STEAMGRIDDB, "Carátulas", "Carátulas con SteamGridDB",
        "Portadas, logos y fondos en alta calidad para tu colección. Sin esto OZ usa las miniaturas libres de libretro.",
        Icons.Rounded.Image, optional = true,
    ),
    OzTutorialStep(
        TutorialStepKind.INTERNET_ARCHIVE, "Archive", "Conecta Internet Archive",
        "Algunas descargas del archivo piden una cuenta. Con tu cuenta conectada, esas descargas funcionan.",
        Icons.Rounded.CloudDone, optional = true,
    ),
    OzTutorialStep(
        TutorialStepKind.RETROACHIEVEMENTS, "Logros", "Logros con RetroAchievements",
        "Desbloquea logros en juegos clásicos, como en las consolas modernas. Se activan dentro de RetroArch.",
        Icons.Rounded.EmojiEvents, optional = true,
    ),
    OzTutorialStep(
        TutorialStepKind.DONE, "Listo", "¡Todo listo!",
        "Esto es lo que quedó configurado. Lo que falte puedes hacerlo cuando quieras desde Ajustes.",
        Icons.Rounded.Check, optional = false,
    ),
)

private const val STEAMGRIDDB_API_URL = "https://www.steamgriddb.com/profile/preferences/api"
private const val ARCHIVE_SIGNUP_URL = "https://archive.org/account/signup"
private const val RETROACHIEVEMENTS_URL = "https://retroachievements.org/"

/**
 * First-run walkthrough. Every key step explains what it gives, how to get it (numbered, with
 * the site's real flow), opens the right page, pastes from the clipboard and tests the key for
 * real. Optional steps can be skipped; the stepper ticks what is really configured.
 *
 * [retroArchContent] is the live RetroArch checklist; captures pass a fixed one.
 */
@Composable
fun OzOnboardingTutorial(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    initialStep: Int = 0,
    onStepChange: (Int) -> Unit = {},
    initialSteamGridKey: String = "",
    onSaveSteamGridKey: (String) -> Unit = {},
    onTestSteamGridKey: suspend (String) -> KeyTestResult = { SteamGridKeyCheck.test(it) },
    onOpenInternetArchiveLogin: () -> Unit = {},
    isInternetArchiveConnected: (() -> Boolean)? = null,
    retroArchContent: @Composable () -> Unit = { RetroArchSetupChecklist() },
) {
    val context = LocalContext.current
    var stepIndex by rememberSaveable(initialStep) { mutableIntStateOf(initialStep.coerceIn(0, OZ_TUTORIAL_STEPS.lastIndex)) }
    var steamGridDraft by rememberSaveable(initialSteamGridKey) { mutableStateOf(initialSteamGridKey) }
    var steamGridSaved by rememberSaveable { mutableStateOf(initialSteamGridKey.isNotBlank()) }
    var steamGridResult by remember { mutableStateOf<KeyTestResult?>(null) }
    var steamGridTesting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Internet Archive status is re-read every time the user comes back (e.g. from the login screen).
    val iaManager = remember { if (isInternetArchiveConnected == null) InternetArchiveAuthManager(context.applicationContext) else null }
    val iaCheck: () -> Boolean = isInternetArchiveConnected
        ?: { runCatching { iaManager?.isLoggedIn() == true }.getOrDefault(false) }
    var resumeRev by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumeRev += 1 }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val iaConnected = remember(resumeRev) { iaCheck() }

    val goTo: (Int) -> Unit = { target ->
        stepIndex = target.coerceIn(0, OZ_TUTORIAL_STEPS.lastIndex)
        onStepChange(stepIndex)
    }
    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    val completed: (TutorialStepKind) -> Boolean = { kind ->
        when (kind) {
            TutorialStepKind.STEAMGRIDDB -> steamGridSaved
            TutorialStepKind.INTERNET_ARCHIVE -> iaConnected
            else -> false
        }
    }

    val step = OZ_TUTORIAL_STEPS[stepIndex]
    val isLast = stepIndex == OZ_TUTORIAL_STEPS.lastIndex

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(OzColors.Bg, if (OzColors.isLightTheme) OzColors.SurfaceElevated else OzColors.Surface))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OzBrandEmblem(size = 30.dp, circular = true, glow = false)
                OzTutorialStepper(
                    current = stepIndex,
                    isDone = { index ->
                        val kind = OZ_TUTORIAL_STEPS[index].kind
                        (kind == TutorialStepKind.WELCOME && index < stepIndex) || completed(kind)
                    },
                    onSelect = goTo,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cerrar",
                    style = OzTypography.meta.copy(fontSize = 12.sp),
                    color = OzColors.TextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onFinish)
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }

            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 6 * dir } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(160)) { -it / 6 * dir } + fadeOut(tween(120)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "oz-tutorial-step",
            ) { index ->
                val active = OZ_TUTORIAL_STEPS[index]
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StepHeader(active, number = index + 1, total = OZ_TUTORIAL_STEPS.size)
                    when (active.kind) {
                        TutorialStepKind.WELCOME -> WelcomeBody()
                        TutorialStepKind.RETROARCH -> retroArchContent()
                        TutorialStepKind.STEAMGRIDDB -> SteamGridBody(
                            draft = steamGridDraft,
                            saved = steamGridSaved,
                            testing = steamGridTesting,
                            result = steamGridResult,
                            onDraftChange = {
                                steamGridDraft = it
                                steamGridResult = null
                            },
                            onOpenPage = { openUrl(STEAMGRIDDB_API_URL) },
                            onTest = {
                                val key = steamGridDraft.trim()
                                if (key.isNotEmpty() && !steamGridTesting) {
                                    steamGridTesting = true
                                    scope.launch {
                                        val result = onTestSteamGridKey(key)
                                        steamGridResult = result
                                        steamGridTesting = false
                                        // Keep a key unless SteamGridDB itself rejected it.
                                        if (result !is KeyTestResult.Invalid) {
                                            onSaveSteamGridKey(key)
                                            steamGridSaved = true
                                        }
                                    }
                                }
                            },
                        )
                        TutorialStepKind.INTERNET_ARCHIVE -> ArchiveBody(
                            connected = iaConnected,
                            onConnect = onOpenInternetArchiveLogin,
                            onCreateAccount = { openUrl(ARCHIVE_SIGNUP_URL) },
                        )
                        TutorialStepKind.RETROACHIEVEMENTS -> AchievementsBody(onOpenSite = { openUrl(RETROACHIEVEMENTS_URL) })
                        TutorialStepKind.DONE -> SummaryBody(
                            steamGridSaved = steamGridSaved,
                            iaConnected = iaConnected,
                            onGoTo = goTo,
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stepIndex > 0) {
                    OzHudButton(
                        text = "Atrás",
                        leadingVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        primary = false,
                        compact = true,
                        onClick = { goTo(stepIndex - 1) },
                        modifier = Modifier.weight(0.45f).heightIn(min = 48.dp),
                    )
                }
                val skipping = step.optional && !completed(step.kind)
                OzHudButton(
                    text = when {
                        isLast -> "Empezar a jugar"
                        skipping -> "Saltar por ahora"
                        else -> "Siguiente"
                    },
                    leadingVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                    primary = !skipping,
                    compact = true,
                    onClick = {
                        if (isLast) onFinish() else goTo(stepIndex + 1)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun StepHeader(step: OzTutorialStep, number: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(OzColors.AccentPrimary.copy(alpha = if (OzColors.isLightTheme) 0.14f else 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(step.icon, contentDescription = null, tint = OzColors.AccentPrimary, modifier = Modifier.size(24.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Paso $number de $total" + if (step.optional) " · opcional" else "",
                style = OzTypography.meta.copy(fontSize = 12.sp),
                color = OzColors.AccentPrimary,
            )
            Text(step.title, style = OzTypography.hero.copy(fontSize = 22.sp, lineHeight = 27.sp), color = OzColors.TextPrimary)
        }
    }
    Text(step.gives, style = OzTypography.body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = OzColors.TextSecondary)
}

@Composable
private fun WelcomeBody() {
    TutorialHowTo(
        title = "Cómo se usa",
        lines = listOf(
            "Inicio, Biblioteca, Sagas y Buscar son las secciones. Con mando, L1 y R1 cambian de sección.",
            "En Buscar eliges un juego y OZ lo descarga a tu equipo.",
            "Al jugar aparece un botón OZ flotante: tócalo para guardar, cargar o cambiar el aspecto.",
        ),
    )
}

@Composable
private fun SteamGridBody(
    draft: String,
    saved: Boolean,
    testing: Boolean,
    result: KeyTestResult?,
    onDraftChange: (String) -> Unit,
    onOpenPage: () -> Unit,
    onTest: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    TutorialHowTo(
        title = "Cómo conseguir tu clave (gratis)",
        lines = listOf(
            "Necesitas una cuenta de Steam: SteamGridDB solo deja entrar con Steam. Si no tienes, créala gratis en store.steampowered.com.",
            "Toca \"Abrir SteamGridDB\" y entra con \"Login via Steam\".",
            "Llegarás a la página de API: genera tu clave (API Key) y cópiala.",
            "Vuelve a OZ, toca \"Pegar\" y luego \"Probar clave\".",
        ),
    )
    OzHudButton(
        text = "Abrir SteamGridDB",
        leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
        primary = false,
        compact = true,
        onClick = onOpenPage,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    )
    OzHudSearchField(
        value = draft,
        onValueChange = onDraftChange,
        placeholder = "Tu clave de SteamGridDB",
        onClear = if (draft.isNotBlank()) ({ onDraftChange("") }) else null,
        leadingIcon = Icons.Rounded.Key,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OzHudButton(
            text = "Pegar",
            leadingVector = Icons.Rounded.ContentPaste,
            primary = false,
            compact = true,
            onClick = {
                scope.launch {
                    val text = runCatching {
                        clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                    }.getOrNull()
                    if (!text.isNullOrBlank()) onDraftChange(text.trim())
                }
            },
            modifier = Modifier.weight(0.7f).heightIn(min = 48.dp),
        )
        OzHudButton(
            text = if (testing) "Probando…" else "Probar clave",
            leadingVector = Icons.Rounded.Verified,
            primary = true,
            compact = true,
            enabled = draft.isNotBlank() && !testing,
            onClick = onTest,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
    }
    when {
        testing -> TutorialStatusLine(null, "Preguntando a SteamGridDB…", OzColors.TextSecondary, busy = true)
        result is KeyTestResult.Ok -> TutorialStatusLine(Icons.Rounded.Check, "Clave correcta y guardada. Se usará para logos, fondos y carátulas que Libretro no tenga.", OzColors.Positive)
        result is KeyTestResult.Invalid -> TutorialStatusLine(null, result.reason, OzColors.Warning)
        result is KeyTestResult.Unverified -> TutorialStatusLine(null, "${result.reason} La guardamos igual; se probará al buscar carátulas.", OzColors.Warning)
        saved -> TutorialStatusLine(Icons.Rounded.Check, "Ya tienes una clave guardada.", OzColors.Positive)
    }
}

@Composable
private fun ArchiveBody(connected: Boolean, onConnect: () -> Unit, onCreateAccount: () -> Unit) {
    TutorialHowTo(
        title = "Cómo conectarla (gratis)",
        lines = listOf(
            "Si no tienes cuenta, toca \"Crear cuenta\" y regístrate en archive.org con tu correo.",
            "Toca \"Conectar cuenta\", escribe tu correo y contraseña de archive.org y toca \"Entrar\".",
            "Tu contraseña no se guarda: OZ solo guarda, cifradas, las claves de descarga.",
        ),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OzHudButton(
            text = if (connected) "Volver a conectar" else "Conectar cuenta",
            leadingVector = Icons.Rounded.CloudDone,
            primary = !connected,
            compact = true,
            onClick = onConnect,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
        OzHudButton(
            text = "Crear cuenta",
            leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
            primary = false,
            compact = true,
            onClick = onCreateAccount,
            modifier = Modifier.weight(0.8f).heightIn(min = 48.dp),
        )
    }
    if (connected) {
        TutorialStatusLine(Icons.Rounded.Check, "Cuenta conectada.", OzColors.Positive)
    } else {
        TutorialStatusLine(null, "Aún sin conectar.", OzColors.TextSecondary)
    }
}

@Composable
private fun AchievementsBody(onOpenSite: () -> Unit) {
    TutorialHowTo(
        title = "Cómo activarlos (gratis)",
        lines = listOf(
            "Toca \"Abrir RetroAchievements\" y crea tu cuenta gratis en el sitio.",
            "Abre RetroArch y entra a Settings › Achievements.",
            "Activa Achievements y escribe tu usuario y contraseña de RetroAchievements.",
            "Listo: los logros aparecen mientras juegas en RetroArch. OZ no guarda esa contraseña.",
        ),
    )
    OzHudButton(
        text = "Abrir RetroAchievements",
        leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
        primary = false,
        compact = true,
        onClick = onOpenSite,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    )
    TutorialStatusLine(null, "Este paso se hace dentro de RetroArch, así que OZ no puede comprobarlo.", OzColors.TextSecondary)
}

@Composable
private fun SummaryBody(steamGridSaved: Boolean, iaConnected: Boolean, onGoTo: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryRow("RetroArch", "Revísalo cuando quieras en Ajustes › Emuladores › Preparar RetroArch.", null, onClick = { onGoTo(1) })
        SummaryRow("Carátulas SteamGridDB", if (steamGridSaved) "Clave guardada." else "Sin configurar: OZ usa miniaturas libres.", steamGridSaved, onClick = { onGoTo(2) })
        SummaryRow("Internet Archive", if (iaConnected) "Cuenta conectada." else "Sin conectar.", iaConnected, onClick = { onGoTo(3) })
        SummaryRow("Logros", "Se activan dentro de RetroArch.", null, onClick = { onGoTo(4) })
        Text(
            "Puedes repetir este recorrido en Ajustes › Apariencia › Ver tutorial de bienvenida.",
            style = OzTypography.body.copy(fontSize = 12.5.sp),
            color = OzColors.TextSecondary,
        )
    }
}

@Composable
private fun SummaryRow(title: String, detail: String, done: Boolean?, onClick: () -> Unit) {
    val color = when (done) {
        true -> OzColors.Positive
        false -> OzColors.Warning
        null -> OzColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OzColors.Surface)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(26.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = when (done) {
                    true -> Icons.Rounded.Check
                    false -> Icons.Rounded.PriorityHigh
                    null -> Icons.Rounded.Tune
                },
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
            Text(detail, style = OzTypography.body.copy(fontSize = 12.5.sp), color = color)
        }
    }
}

@Composable
private fun TutorialHowTo(title: String, lines: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (OzColors.isLightTheme) OzColors.LightLilacWash.copy(alpha = 0.7f) else OzColors.SurfaceElevated.copy(alpha = 0.85f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = OzTypography.cardTitle, color = OzColors.TextPrimary)
        lines.forEachIndexed { i, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(OzColors.AccentPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${i + 1}", style = OzTypography.hudTag.copy(fontSize = 11.sp), color = OzColors.AccentPrimary)
                }
                Text(line, style = OzTypography.body.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = OzColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun TutorialStatusLine(icon: ImageVector?, text: String, color: Color, busy: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            busy -> CircularProgressIndicator(color = color, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            icon != null -> Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Text(text, style = OzTypography.body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = color)
    }
}

/** Numbered stepper: the current step stretches into a pill with its name; done steps show ✓. */
@Composable
private fun OzTutorialStepper(
    current: Int,
    isDone: (Int) -> Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OZ_TUTORIAL_STEPS.forEachIndexed { index, step ->
            val active = index == current
            val done = !active && isDone(index)
            val bg by animateColorAsState(
                when {
                    active -> OzColors.AccentPrimary
                    done -> OzColors.Positive.copy(alpha = 0.2f)
                    else -> OzColors.TextSecondary.copy(alpha = 0.18f)
                },
                label = "oz-stepper-bg",
            )
            val width by animateDpAsState(if (active) 84.dp else 28.dp, spring(dampingRatio = 0.75f), label = "oz-stepper-w")
            Box(
                modifier = Modifier
                    .width(width)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    active -> Text(step.short, style = OzTypography.hudTag.copy(fontSize = 11.sp), color = OzColors.Bg, maxLines = 1)
                    done -> Icon(Icons.Rounded.Check, contentDescription = "${step.short} listo", tint = OzColors.Positive, modifier = Modifier.size(15.dp))
                    else -> Text("${index + 1}", style = OzTypography.hudTag.copy(fontSize = 11.sp), color = OzColors.TextSecondary)
                }
            }
        }
    }
}
