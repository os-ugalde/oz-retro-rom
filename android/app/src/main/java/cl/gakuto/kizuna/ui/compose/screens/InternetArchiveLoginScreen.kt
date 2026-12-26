package cl.gakuto.kizuna.ui.compose.screens

import android.view.InputDevice
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography

/** A message under the form. [error] = true shows it in the warning colour. */
data class IaLoginMessage(val text: String, val error: Boolean)

private const val IA_LEAD =
    "Algunos juegos de Internet Archive piden una cuenta gratis. Entras una vez y OZ descarga por ti."
private const val IA_PRIVACY =
    "Tu contraseña no se guarda. OZ solo guarda, cifradas, las claves de descarga."

/**
 * Main Internet Archive sign-in: email + password in an OZ glass card, one "Entrar". Stateless so it
 * can be captured; [cl.gakuto.kizuna.ui.InternetArchiveLoginActivity] owns the state and the network
 * call. The other ways in (IA-S3 keys, web sign-in) stay folded under "Otras formas de entrar".
 *
 * Gamepad: focus starts on Correo, Enter on the password signs in, B / Back closes.
 * [connectedMessage] replaces the form with the "Conectado como …" confirmation.
 * [contentInsets] defaults to the real system bars + cutout; captures pass a fake one.
 */
@Composable
fun InternetArchiveLoginForm(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    busy: Boolean,
    message: IaLoginMessage?,
    onLogin: () -> Unit,
    onCreateAccount: () -> Unit,
    onForgotPassword: () -> Unit,
    onUseKeys: () -> Unit,
    onUseWeb: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initiallyShowOtherWays: Boolean = false,
    connectedMessage: String? = null,
    contentInsets: WindowInsets = WindowInsets.safeDrawing,
    focusOnOpen: Boolean = rememberFocusOnOpen(),
) {
    var showPassword by remember { mutableStateOf(false) }
    var otherWays by remember { mutableStateOf(initiallyShowOtherWays) }
    val canLogin = !busy && email.contains('@') && password.isNotEmpty()
    val emailFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(focusOnOpen) { if (focusOnOpen) requestFocusSoon(emailFocus) }
    IaLoginScaffold(
        title = "Conecta tu cuenta",
        lead = IA_LEAD,
        note = IA_PRIVACY,
        onClose = onClose,
        contentInsets = contentInsets,
        modifier = modifier,
    ) { compact ->
        if (connectedMessage != null) {
            IaConnected(connectedMessage)
            return@IaLoginScaffold
        }
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Correo") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            colors = iaFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().focusRequester(emailFocus),
        )
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Contraseña") },
            singleLine = true,
            enabled = !busy,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canLogin) onLogin() }),
            trailingIcon = {
                Text(
                    text = if (showPassword) "Ocultar" else "Ver",
                    style = OzTypography.meta,
                    color = OzColors.TextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { showPassword = !showPassword }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            },
            colors = iaFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    // A hardware keyboard or gamepad "Enter" on the password signs in.
                    if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                        if (canLogin) onLogin()
                        true
                    } else {
                        false
                    }
                },
        )
        IaPrimaryButton(
            text = if (busy) "Entrando…" else "Entrar",
            enabled = canLogin,
            onClick = onLogin,
        )
        IaStatus(busy = busy, busyText = "Conectando con Internet Archive…", message = message)
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IaTextLink("Crear cuenta", onCreateAccount)
            Text("·", style = OzTypography.meta, color = OzColors.TextSecondary)
            IaTextLink("Olvidé mi contraseña", onForgotPassword)
        }
        if (!compact) HorizontalDivider(color = OzColors.Border.copy(alpha = 0.5f))
        IaTextLink(
            text = if (otherWays) "Otras formas de entrar  −" else "Otras formas de entrar  +",
            onClick = { otherWays = !otherWays },
            modifier = Modifier.fillMaxWidth(),
            primaryColor = true,
        )
        AnimatedVisibility(visible = otherWays) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "¿Creaste tu cuenta con Google? OZ no puede usar el acceso con Google. Prueba \"Olvidé mi contraseña\" con ese mismo correo para crear una contraseña, y luego entra arriba.",
                    style = OzTypography.meta,
                    color = OzColors.TextSecondary,
                )
                OzHudButton(
                    text = "Entrar con la web",
                    primary = false,
                    compact = true,
                    enabled = !busy,
                    onClick = onUseWeb,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
                OzHudButton(
                    text = "Pegar mis claves IA-S3",
                    primary = false,
                    compact = true,
                    enabled = !busy,
                    onClick = onUseKeys,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
            }
        }
    }
}

/** Advanced path: paste the two IA-S3 keys by hand. */
@Composable
fun InternetArchiveKeysForm(
    accessKey: String,
    onAccessKeyChange: (String) -> Unit,
    secretKey: String,
    onSecretKeyChange: (String) -> Unit,
    busy: Boolean,
    message: IaLoginMessage?,
    onOpenKeysPage: () -> Unit,
    onValidate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    connectedMessage: String? = null,
    contentInsets: WindowInsets = WindowInsets.safeDrawing,
    focusOnOpen: Boolean = rememberFocusOnOpen(),
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(focusOnOpen) { if (focusOnOpen) requestFocusSoon(firstFocus) }
    IaLoginScaffold(
        title = "Pegar claves IA-S3",
        lead = "Para quien ya tiene sus claves. Están en archive.org, en la página de claves IA-S3 de tu cuenta.",
        note = "No compartas capturas de esa página: muestran tu clave secreta.",
        noteWarning = true,
        onClose = onBack,
        closeLabel = "Volver",
        contentInsets = contentInsets,
        modifier = modifier,
    ) { _ ->
        if (connectedMessage != null) {
            IaConnected(connectedMessage)
            return@IaLoginScaffold
        }
        OutlinedTextField(
            value = accessKey,
            onValueChange = { onAccessKeyChange(it.take(64)) },
            label = { Text("Access Key") },
            singleLine = true,
            enabled = !busy,
            colors = iaFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
        )
        OutlinedTextField(
            value = secretKey,
            onValueChange = { onSecretKeyChange(it.take(64)) },
            label = { Text("Secret Key") },
            singleLine = true,
            enabled = !busy,
            visualTransformation = PasswordVisualTransformation(),
            colors = iaFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        IaPrimaryButton(
            text = if (busy) "Comprobando…" else "Comprobar y conectar",
            enabled = !busy && accessKey.isNotBlank() && secretKey.isNotBlank(),
            onClick = onValidate,
        )
        IaStatus(busy = busy, busyText = "Comprobando con Internet Archive…", message = message)
        IaTextLink(
            text = "Abrir página de claves",
            onClick = onOpenKeysPage,
            modifier = Modifier.fillMaxWidth(),
            primaryColor = true,
        )
    }
}

/**
 * Focus the first field on open only when the user drives OZ with a gamepad or a hardware keyboard:
 * on a touch phone, focusing a text field pops the soft keyboard over half the form before the user
 * asked for it. Touch users tap the field instead.
 */
@Composable
private fun rememberFocusOnOpen(): Boolean {
    val inputMode = LocalInputModeManager.current.inputMode
    return remember(inputMode) { inputMode == InputMode.Keyboard || hasHardwareNavigation() }
}

/** A real (non-virtual) gamepad, joystick or full hardware keyboard is attached. */
internal fun hasHardwareNavigation(): Boolean = runCatching {
    InputDevice.getDeviceIds().any { id ->
        val dev = InputDevice.getDevice(id) ?: return@any false
        !dev.isVirtual && (
            (dev.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (dev.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            )
    }
}.getOrDefault(false)

/** Retries focus for a few frames: the field only exists after the first layout pass. */
private suspend fun requestFocusSoon(requester: FocusRequester) {
    repeat(10) {
        withFrameNanos { }
        if (runCatching { requester.requestFocus() }.isSuccess) return
    }
}

/**
 * Shared frame: insets-safe, B / Back closes, and the explanation + glass card. Portrait stacks them
 * centred with a max width; landscape puts the explanation left and the card right, so nothing needs
 * scrolling. The card content gets `compact = true` on short landscape screens.
 */
@Composable
private fun IaLoginScaffold(
    title: String,
    lead: String,
    note: String,
    onClose: () -> Unit,
    contentInsets: WindowInsets,
    modifier: Modifier = Modifier,
    closeLabel: String = "Cerrar",
    noteWarning: Boolean = false,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    BackHandler(onBack = onClose)
    val isLight = OzColors.isLightTheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OzColors.DeepSpace)
            .background(
                Brush.verticalGradient(
                    0f to OzColors.AccentPrimary.copy(alpha = if (isLight) 0.10f else 0.14f),
                    0.55f to Color.Transparent,
                ),
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonB, Key.Escape -> { onClose(); true }
                    else -> false
                }
            }
            .windowInsetsPadding(contentInsets)
            .imePadding(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight && maxWidth >= 600.dp
            val compact = landscape && maxHeight < 480.dp
            val availableHeight = maxHeight
            if (landscape) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = if (compact) 12.dp else 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        IaHeader(title, lead)
                        Spacer(Modifier.height(16.dp))
                        IaNote(note, noteWarning)
                        Spacer(Modifier.height(20.dp))
                        IaCloseLink(closeLabel, onClose)
                    }
                    IaGlassCard(
                        compact = compact,
                        modifier = Modifier
                            .width(400.dp)
                            .heightIn(max = availableHeight)
                            .verticalScroll(rememberScrollState()),
                    ) { content(compact) }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Centred in the screen (no empty half), still scrolls if the keyboard squeezes it.
                        Column(
                            modifier = Modifier
                                .heightIn(min = availableHeight)
                                .widthIn(max = 460.dp)
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                        ) {
                            IaHeader(title, lead)
                            IaGlassCard(compact = false, modifier = Modifier.fillMaxWidth()) { content(false) }
                            IaNote(note, noteWarning, centered = true)
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        IaCloseLink(closeLabel, onClose)
                    }
                }
            }
        }
    }
}

@Composable
private fun IaHeader(title: String, lead: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "INTERNET ARCHIVE",
            style = OzTypography.hudTag.copy(fontSize = 11.sp, letterSpacing = 1.6.sp),
            color = OzColors.AccentPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(OzColors.AccentPrimary.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Text(title, style = OzTypography.hero, color = OzColors.TextPrimary)
        Text(lead, style = OzTypography.body.copy(fontSize = 15.sp, lineHeight = 22.sp), color = OzColors.TextSecondary)
    }
}

@Composable
private fun IaNote(text: String, warning: Boolean, centered: Boolean = false) {
    Text(
        text = text,
        style = OzTypography.meta.copy(lineHeight = 16.sp),
        color = if (warning) OzColors.Warning else OzColors.TextSecondary,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The OZ glass panel, same recipe as the game menu: accent wash on top, light rim fading down. */
@Composable
private fun IaGlassCard(
    compact: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLight = OzColors.isLightTheme
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to OzColors.AccentPrimary.copy(alpha = if (isLight) 0.10f else 0.16f),
                    0.5f to OzColors.Surface.copy(alpha = 0.96f),
                    1f to OzColors.Surface.copy(alpha = 0.96f),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (isLight) 0.60f else 0.18f), OzColors.Border.copy(alpha = 0.4f)),
                ),
                shape = shape,
            )
            .padding(horizontal = if (compact) 18.dp else 20.dp, vertical = if (compact) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        content = content,
    )
}

/** "Entrar": one solid accent tone (no gradient, no icon), OZ focus halo for the gamepad. */
@Composable
private fun IaPrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = OzColors.AccentPrimary
    val shape = RoundedCornerShape(14.dp)
    val onAccent = if (accent.luminance() > 0.179f) Color(0xFF0A0B14) else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .then(if (focused) Modifier.border(2.dp, accent, shape) else Modifier)
            .background(if (enabled) accent else accent.copy(alpha = 0.22f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Text(
            text,
            style = OzTypography.hudButton.copy(fontSize = 15.sp, letterSpacing = 0.8.sp),
            color = if (enabled) onAccent else OzColors.TextSecondary,
        )
    }
}

/** Secondary action as plain text (48 dp tall touch target), lit by the focus halo on a gamepad. */
@Composable
private fun IaTextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primaryColor: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(if (focused) Modifier.border(1.5.dp, OzColors.AccentPrimary, RoundedCornerShape(10.dp)) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        Text(
            text,
            style = OzTypography.bodyMedium,
            color = if (primaryColor || focused) OzColors.TextPrimary else OzColors.TextSecondary,
        )
    }
}

@Composable
private fun IaCloseLink(label: String, onClose: () -> Unit) {
    IaTextLink(text = "$label  ·  B", onClick = onClose)
}

@Composable
private fun IaConnected(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.Icon(
            imageVector = androidx.compose.material.icons.Icons.Rounded.Check,
            contentDescription = "Conectado",
            tint = OzColors.Positive,
            modifier = Modifier.size(32.dp),
        )
        Text(text, style = OzTypography.section.copy(fontSize = 18.sp), color = OzColors.Positive, textAlign = TextAlign.Center)
        Text("Volviendo a OZ…", style = OzTypography.meta, color = OzColors.TextSecondary)
    }
}

@Composable
private fun IaStatus(busy: Boolean, busyText: String, message: IaLoginMessage?) {
    when {
        busy -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OzColors.AccentPrimary)
            Text(busyText, style = OzTypography.meta, color = OzColors.TextPrimary)
        }
        message != null -> Text(
            text = message.text,
            style = OzTypography.body,
            color = if (message.error) OzColors.Warning else OzColors.Positive,
        )
    }
}

@Composable
private fun iaFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = OzColors.TextPrimary,
    unfocusedTextColor = OzColors.TextPrimary,
    disabledTextColor = OzColors.TextSecondary,
    focusedBorderColor = OzColors.AccentPrimary,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
    focusedLabelColor = OzColors.AccentPrimary,
    unfocusedLabelColor = OzColors.TextSecondary,
    cursorColor = OzColors.AccentPrimary,
    focusedContainerColor = OzColors.Bg.copy(alpha = 0.55f),
    unfocusedContainerColor = OzColors.Bg.copy(alpha = 0.55f),
    disabledContainerColor = OzColors.Bg.copy(alpha = 0.40f),
)
