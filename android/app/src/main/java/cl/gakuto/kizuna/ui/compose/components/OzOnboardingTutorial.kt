package cl.gakuto.kizuna.ui.compose.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import cl.gakuto.kizuna.launch.SteamGridDbClient
import kotlinx.coroutines.Dispatchers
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

private enum class TutorialActionKind {
    NONE,
    STEAMGRIDDB,
    INTERNET_ARCHIVE,
    RETROACHIEVEMENTS,
}

@Immutable
private data class OzTutorialStep(
    val badge: String,
    val title: String,
    val description: String,
    val friendlyTip: String,
    val icon: ImageVector,
    val actionKind: TutorialActionKind,
)

private val OZ_TUTORIAL_STEPS = listOf(
    OzTutorialStep(
        badge = "PASO 1 DE 4 · TU BÓVEDA",
        title = "Bienvenido a OZ Retro ROM",
        description = "Tu bóveda personal de videojuegos clásicos. Descarga ROMs desde Buscar, organízalos por consola o saga, y lánzalos al instante con RetroArch o tu mando.",
        friendlyTip = "Desliza entre Inicio, Bóveda, Sagas y Buscar, o navega con L1/R1 en tu mando.",
        icon = Icons.Rounded.SportsEsports,
        actionKind = TutorialActionKind.NONE,
    ),
    OzTutorialStep(
        badge = "PASO 2 DE 4 · CARÁTULAS HD",
        title = "Conecta SteamGridDB",
        description = "Activa carátulas oficiales, logos de franquicias y fondos panorámicos. Crea una cuenta gratuita en SteamGridDB, copia tu API Key y pégala abajo.",
        friendlyTip = "Al guardar la clave, OZ sincronizará tus portadas automáticamente en segundo plano.",
        icon = Icons.Rounded.Image,
        actionKind = TutorialActionKind.STEAMGRIDDB,
    ),
    OzTutorialStep(
        badge = "PASO 3 DE 4 · CATÁLOGO DIGITAL",
        title = "Vincula Internet Archive",
        description = "Inicia sesión con tu cuenta de Internet Archive para desbloquear descargas directas del catálogo preservado sin restricciones ni enlaces rotos.",
        friendlyTip = "Tu sesión se guarda de forma segura en el dispositivo y puedes gestionarla en Ajustes → MiNERVA.",
        icon = Icons.Rounded.CloudDone,
        actionKind = TutorialActionKind.INTERNET_ARCHIVE,
    ),
    OzTutorialStep(
        badge = "PASO 4 DE 4 · LOGROS Y OVERLAY",
        title = "Activa RetroAchievements",
        description = "Desbloquea trofeos en tiempo real mientras juegas clásicos. Además, puedes activar la capa visual OZ desde Ajustes → Emuladores para shaders CRT y guardado rápido.",
        friendlyTip = "Puedes volver a abrir esta guía cuando quieras en Ajustes → Apariencia.",
        icon = Icons.Rounded.EmojiEvents,
        actionKind = TutorialActionKind.RETROACHIEVEMENTS,
    ),
)

/**
 * Ultra-simple, zero-jargon First-Time Walkthrough for OZ Retro ROM.
 * Designed so anyone (even non-technical players) can link SteamGridDB, Internet Archive,
 * and RetroAchievements directly from the tutorial.
 */
@Composable
fun OzOnboardingTutorial(
    onFinish: () -> Unit,
    initialStep: Int = 0,
    initialSteamGridKey: String = "",
    onSaveSteamGridKey: (String) -> Unit = {},
    onOpenInternetArchiveLogin: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var stepIndex by remember(initialStep) { mutableIntStateOf(initialStep.coerceIn(0, OZ_TUTORIAL_STEPS.lastIndex)) }
    var steamGridDraft by remember(initialSteamGridKey) { mutableStateOf(initialSteamGridKey) }
    var steamGridSaved by remember { mutableStateOf(initialSteamGridKey.isNotBlank()) }
    val step = OZ_TUTORIAL_STEPS[stepIndex]
    val isLast = stepIndex == OZ_TUTORIAL_STEPS.lastIndex
    val isLight = OzColors.isLightTheme

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        OzColors.Bg,
                        if (isLight) OzColors.SurfaceElevated else OzColors.Surface,
                    ),
                ),
            ),
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left visual stage with OZ Mascot + active step icon
                Box(
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (isLight) OzColors.LightLilacWash.copy(alpha = 0.65f)
                            else OzColors.SurfaceElevated.copy(alpha = 0.85f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        OzBrandEmblem(size = 86.dp, circular = true, glow = true)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(OzColors.AccentPrimary, OzColors.AccentSecondary),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = step.title,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        OzTutorialDots(total = OZ_TUTORIAL_STEPS.size, current = stepIndex)
                    }
                }

                // Right friendly instructions + direct account link actions
                Column(
                    modifier = Modifier
                        .weight(0.60f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OzHudTag(text = step.badge, accent = OzColors.AccentPrimary)
                        Text(
                            text = "OMITIR",
                            style = OzTypography.meta.copy(fontSize = 11.sp),
                            color = OzColors.TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onFinish)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "oz-tutorial-wide",
                    ) { activeStep ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = activeStep.title,
                                style = OzTypography.hero.copy(fontSize = 22.sp, lineHeight = 27.sp),
                                color = OzColors.TextPrimary,
                            )
                            Text(
                                text = activeStep.description,
                                style = OzTypography.body.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                                color = OzColors.TextSecondary,
                            )
                            OzTutorialInlineAction(
                                actionKind = activeStep.actionKind,
                                steamGridDraft = steamGridDraft,
                                steamGridSaved = steamGridSaved,
                                onSteamGridChange = {
                                    steamGridDraft = it
                                    steamGridSaved = false
                                },
                                onSaveSteamGrid = {
                                    onSaveSteamGridKey(steamGridDraft.trim())
                                    steamGridSaved = steamGridDraft.isNotBlank()
                                },
                                onOpenUrl = openUrl,
                                onOpenIaLogin = onOpenInternetArchiveLogin,
                                compact = true,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (stepIndex > 0) {
                            OzHudButton(
                                text = "Atrás",
                                leadingVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                primary = false,
                                compact = true,
                                onClick = { stepIndex -= 1 },
                                modifier = Modifier.weight(0.45f),
                            )
                        }
                        OzHudButton(
                            text = if (isLast) "¡Empezar a jugar!" else "Siguiente",
                            leadingVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                            primary = true,
                            compact = true,
                            onClick = { if (isLast) onFinish() else stepIndex += 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            // Portrait layout — scrollable & IME-aware so keyboard never clips or triggers GPU radial artifacts
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (step.actionKind != TutorialActionKind.NONE) {
                            OzBrandEmblem(size = 32.dp, circular = true, glow = false)
                        }
                        Text(
                            text = "OZ RETRO ROM",
                            style = OzTypography.section.copy(fontSize = 13.sp, letterSpacing = 1.6.sp),
                            color = OzColors.TextPrimary,
                        )
                    }
                    Text(
                        text = "OMITIR",
                        style = OzTypography.meta.copy(fontSize = 11.sp),
                        color = OzColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onFinish)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "oz-tutorial-portrait",
                    ) { activeStep ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                        if (activeStep.actionKind == TutorialActionKind.NONE) {
                            OzBrandEmblem(size = 104.dp, circular = true, glow = true)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(OzColors.AccentPrimary, OzColors.AccentSecondary),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = activeStep.icon,
                                    contentDescription = activeStep.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                        }

                        OzHudTag(text = activeStep.badge, accent = OzColors.AccentPrimary)

                        Text(
                            text = activeStep.title,
                            style = OzTypography.hero.copy(fontSize = 23.sp, lineHeight = 29.sp),
                            color = OzColors.TextPrimary,
                            textAlign = TextAlign.Center,
                        )

                        Text(
                            text = activeStep.description,
                            style = OzTypography.body.copy(fontSize = 14.sp, lineHeight = 21.sp),
                            color = OzColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        OzTutorialInlineAction(
                            actionKind = activeStep.actionKind,
                            steamGridDraft = steamGridDraft,
                            steamGridSaved = steamGridSaved,
                            onSteamGridChange = {
                                steamGridDraft = it
                                steamGridSaved = false
                            },
                            onSaveSteamGrid = {
                                onSaveSteamGridKey(steamGridDraft.trim())
                                steamGridSaved = steamGridDraft.isNotBlank()
                            },
                            onOpenUrl = openUrl,
                            onOpenIaLogin = onOpenInternetArchiveLogin,
                            compact = false,
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isLight) OzColors.LightLilacWash.copy(alpha = 0.72f)
                                    else OzColors.SurfaceElevated.copy(alpha = 0.85f),
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Text(
                                text = activeStep.friendlyTip,
                                style = OzTypography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = OzColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OzTutorialDots(total = OZ_TUTORIAL_STEPS.size, current = stepIndex)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (stepIndex > 0) {
                            OzHudButton(
                                text = "Atrás",
                                leadingVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                primary = false,
                                onClick = { stepIndex -= 1 },
                                modifier = Modifier.weight(0.48f),
                            )
                        }
                        OzHudButton(
                            text = if (isLast) "¡Empezar a jugar!" else "Siguiente",
                            leadingVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                            primary = true,
                            onClick = { if (isLast) onFinish() else stepIndex += 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OzTutorialInlineAction(
    actionKind: TutorialActionKind,
    steamGridDraft: String,
    steamGridSaved: Boolean,
    onSteamGridChange: (String) -> Unit,
    onSaveSteamGrid: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenIaLogin: () -> Unit,
    compact: Boolean,
) {
    when (actionKind) {
        TutorialActionKind.NONE -> Unit
        TutorialActionKind.STEAMGRIDDB -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OzHudSearchField(
                    value = steamGridDraft,
                    onValueChange = onSteamGridChange,
                    placeholder = "Pega aquí tu clave de SteamGridDB",
                    onClear = if (steamGridDraft.isNotBlank()) ({ onSteamGridChange("") }) else null,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OzHudButton(
                        text = "Crear cuenta gratis",
                        leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        primary = false,
                        compact = true,
                        onClick = { onOpenUrl("https://www.steamgriddb.com/profile/preferences/api") },
                        modifier = Modifier.weight(1f),
                    )
                    OzHudButton(
                        text = if (steamGridSaved) "¡Guardada!" else "Guardar",
                        leadingVector = Icons.Rounded.Check,
                        primary = true,
                        compact = true,
                        onClick = onSaveSteamGrid,
                        modifier = Modifier.weight(0.75f),
                    )
                }
            }
        }
        TutorialActionKind.INTERNET_ARCHIVE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OzHudButton(
                    text = "Conectar cuenta",
                    leadingVector = Icons.Rounded.CloudDone,
                    primary = true,
                    compact = compact,
                    onClick = onOpenIaLogin,
                    modifier = Modifier.weight(1f),
                )
                OzHudButton(
                    text = "Crear cuenta",
                    leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    primary = false,
                    compact = compact,
                    onClick = { onOpenUrl("https://archive.org/account/signup") },
                    modifier = Modifier.weight(0.85f),
                )
            }
        }
        TutorialActionKind.RETROACHIEVEMENTS -> {
            OzHudButton(
                text = "Crear cuenta de trofeos gratis",
                leadingVector = Icons.AutoMirrored.Rounded.OpenInNew,
                primary = false,
                compact = compact,
                onClick = { onOpenUrl("https://retroachievements.org/createaccount.php") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OzTutorialDots(total: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { idx ->
            val active = idx == current
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(if (active) 24.dp else 7.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) OzColors.AccentPrimary
                        else OzColors.TextSecondary.copy(alpha = 0.30f),
                    ),
            )
        }
    }
}
