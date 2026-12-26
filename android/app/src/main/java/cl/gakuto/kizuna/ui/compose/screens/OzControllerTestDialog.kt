package cl.gakuto.kizuna.ui.compose.screens

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.gakuto.kizuna.ui.compose.components.OzHudButton
import cl.gakuto.kizuna.ui.compose.components.OzHudTag
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

data class GamepadAxisSnapshot(
    val deviceName: String = "",
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val hatX: Float = 0f,
    val hatY: Float = 0f,
    val l2: Float = 0f,
    val r2: Float = 0f,
) {
    fun activeAxesSummary(deadzone: Float = 0.15f): List<String> = buildList {
        if (abs(leftX) >= deadzone) add(String.format(Locale.US, "LS X %.2f", leftX))
        if (abs(leftY) >= deadzone) add(String.format(Locale.US, "LS Y %.2f", leftY))
        if (abs(rightX) >= deadzone) add(String.format(Locale.US, "RS X %.2f", rightX))
        if (abs(rightY) >= deadzone) add(String.format(Locale.US, "RS Y %.2f", rightY))
        if (abs(hatX) >= deadzone) add(String.format(Locale.US, "HAT X %.2f", hatX))
        if (abs(hatY) >= deadzone) add(String.format(Locale.US, "HAT Y %.2f", hatY))
        if (l2 >= deadzone) add(String.format(Locale.US, "L2 %.2f", l2))
        if (r2 >= deadzone) add(String.format(Locale.US, "R2 %.2f", r2))
    }
}

enum class GamepadTriggerEdge {
    L2_PRESSED,
    R2_PRESSED,
}

/**
 * Pure-Kotlin hysteresis detector for analog L2 / R2 triggers (`AXIS_LTRIGGER` / `AXIS_RTRIGGER`).
 */
class AnalogTriggerEdgeDetector(
    private val pressThreshold: Float = 0.55f,
    private val releaseThreshold: Float = 0.20f,
) {
    private var l2Down = false
    private var r2Down = false

    fun update(l2: Float, r2: Float): List<GamepadTriggerEdge> {
        val edges = mutableListOf<GamepadTriggerEdge>()
        if (!l2Down && l2 >= pressThreshold) {
            l2Down = true
            edges += GamepadTriggerEdge.L2_PRESSED
        } else if (l2Down && l2 <= releaseThreshold) {
            l2Down = false
        }

        if (!r2Down && r2 >= pressThreshold) {
            r2Down = true
            edges += GamepadTriggerEdge.R2_PRESSED
        } else if (r2Down && r2 <= releaseThreshold) {
            r2Down = false
        }
        return edges
    }
}

/**
 * Shared activity-level bus for real-time analog gamepad axes & L2/R2 trigger edges
 * (any Android InputDevice with SOURCE_JOYSTICK / SOURCE_GAMEPAD; no brand is assumed).
 */
object GamepadInputBus {
    private val _axisState = MutableStateFlow(GamepadAxisSnapshot())
    val axisState: StateFlow<GamepadAxisSnapshot> = _axisState

    private val _triggerEdges = MutableSharedFlow<GamepadTriggerEdge>(extraBufferCapacity = 8)
    val triggerEdges: SharedFlow<GamepadTriggerEdge> = _triggerEdges

    private val triggerDetector = AnalogTriggerEdgeDetector()

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        val l2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE),
        ).coerceIn(0f, 1f)
        val r2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS),
        ).coerceIn(0f, 1f)

        val snapshot = GamepadAxisSnapshot(
            deviceName = event.device?.name.orEmpty(),
            leftX = event.getAxisValue(MotionEvent.AXIS_X),
            leftY = event.getAxisValue(MotionEvent.AXIS_Y),
            rightX = event.getAxisValue(MotionEvent.AXIS_Z),
            rightY = event.getAxisValue(MotionEvent.AXIS_RZ),
            hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X),
            hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            l2 = l2,
            r2 = r2,
        )
        _axisState.value = snapshot
        triggerDetector.update(l2, r2).forEach { _triggerEdges.tryEmit(it) }
        return false
    }
}

data class ControllerTestEvent(
    val id: Long,
    val keyCode: Int,
    val buttonName: String,
    val detail: String,
)

/**
 * Pure-Kotlin ring buffer for controller diagnostic events (retains at least 32 events; default 48).
 */
class ControllerTestLogState(
    val maxEvents: Int = DEFAULT_MAX_EVENTS,
) {
    init {
        require(maxEvents >= 32) { "ControllerTestLogState must retain at least 32 events" }
    }

    private var seq = 0L
    private val _events = ArrayDeque<ControllerTestEvent>(maxEvents)

    val events: List<ControllerTestEvent>
        get() = _events.toList()

    fun recordKey(keyCode: Int, actionLabel: String = "DOWN"): ControllerTestEvent {
        val entry = ControllerTestEvent(
            id = ++seq,
            keyCode = keyCode,
            buttonName = friendlyGamepadKeyName(keyCode),
            detail = "keyCode=$keyCode · $actionLabel",
        )
        append(entry)
        return entry
    }

    fun recordAxis(axisLabel: String, value: Float): ControllerTestEvent {
        val entry = ControllerTestEvent(
            id = ++seq,
            keyCode = -1,
            buttonName = axisLabel,
            detail = String.format(Locale.US, "eje=%.2f", value),
        )
        append(entry)
        return entry
    }

    fun clear() {
        _events.clear()
    }

    private fun append(entry: ControllerTestEvent) {
        _events.addFirst(entry)
        while (_events.size > maxEvents) {
            _events.removeLast()
        }
    }

    companion object {
        const val DEFAULT_MAX_EVENTS = 48
    }
}

fun friendlyGamepadKeyName(keyCode: Int): String = when (keyCode) {
    AndroidKeyEvent.KEYCODE_BUTTON_A -> "A (BUTTON_A)"
    AndroidKeyEvent.KEYCODE_BUTTON_B -> "B (BUTTON_B)"
    AndroidKeyEvent.KEYCODE_BUTTON_X -> "X (BUTTON_X)"
    AndroidKeyEvent.KEYCODE_BUTTON_Y -> "Y (BUTTON_Y)"
    AndroidKeyEvent.KEYCODE_BUTTON_L1 -> "L1 (BUTTON_L1)"
    AndroidKeyEvent.KEYCODE_BUTTON_R1 -> "R1 (BUTTON_R1)"
    AndroidKeyEvent.KEYCODE_BUTTON_L2 -> "L2 (BUTTON_L2)"
    AndroidKeyEvent.KEYCODE_BUTTON_R2 -> "R2 (BUTTON_R2)"
    AndroidKeyEvent.KEYCODE_BUTTON_THUMBL -> "L3 (THUMBL)"
    AndroidKeyEvent.KEYCODE_BUTTON_THUMBR -> "R3 (THUMBR)"
    AndroidKeyEvent.KEYCODE_BUTTON_START -> "START"
    AndroidKeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
    AndroidKeyEvent.KEYCODE_BUTTON_MODE -> "HOME / MODE"
    AndroidKeyEvent.KEYCODE_DPAD_UP -> "D-Pad ↑"
    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> "D-Pad ↓"
    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> "D-Pad ←"
    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> "D-Pad →"
    AndroidKeyEvent.KEYCODE_DPAD_CENTER -> "D-Pad Centro"
    AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> "ENTER"
    AndroidKeyEvent.KEYCODE_BACK -> "BACK"
    AndroidKeyEvent.KEYCODE_ESCAPE -> "ESC"
    else -> "KEYCODE_$keyCode"
}

/**
 * Determines whether `onPreviewKeyEvent` in [OzControllerTestDialog] should consume [keyCode].
 * Never blocks `A` / `Enter` / `DPAD_CENTER` when the "Cerrar" button is focused, and never
 * blocks directional D-Pad / Tab navigation so the user can always reach and activate "Cerrar".
 */
fun shouldConsumeControllerTestKey(
    keyCode: Int,
    isCloseButtonFocused: Boolean,
): Boolean {
    if (keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT ||
        keyCode == AndroidKeyEvent.KEYCODE_TAB
    ) {
        return false
    }
    if (isCloseButtonFocused && (
            keyCode == AndroidKeyEvent.KEYCODE_BUTTON_A ||
                keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER ||
                keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER
            )
    ) {
        return false
    }
    return true
}

/**
 * Pure-Kotlin predicate for classifying physical gamepads / joysticks (any brand).
 */
fun isGamepadOrJoystickSource(sources: Int, isVirtual: Boolean): Boolean {
    if (isVirtual) return false
    val hasGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
    val hasJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
    return hasGamepad || hasJoystick
}

/**
 * A physical controller exactly as Android reports it: its own name plus USB/BT vendor and
 * product ids. OZ never assumes a brand; [family] only comes from a vendor id it recognises.
 */
data class ConnectedController(
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val external: Boolean,
) {
    val family: ControllerFamily get() = ControllerFamily.fromVendorId(vendorId)
    val idLabel: String?
        get() = if (vendorId > 0) String.format(java.util.Locale.ROOT, "%04X:%04X", vendorId, productId) else null

    /** e.g. "Xbox Wireless Controller · Xbox · 045E:0B13" or "USB Gamepad · 0079:0011". */
    val summary: String
        get() = listOfNotNull(name, family.label, idLabel).joinToString(" · ")
}

/** Button-layout family from the vendor id. Unknown vendors stay UNKNOWN: no guessed brand. */
enum class ControllerFamily(val label: String?) {
    XBOX("Xbox"),
    PLAYSTATION("PlayStation"),
    NINTENDO("Nintendo"),
    UNKNOWN(null);

    companion object {
        fun fromVendorId(vendorId: Int): ControllerFamily = when (vendorId) {
            0x045E -> XBOX // Microsoft (also controllers running in Xbox / XInput mode)
            0x054C -> PLAYSTATION // Sony
            0x057E -> NINTENDO // Nintendo
            else -> UNKNOWN
        }
    }
}

fun detectConnectedControllers(): List<ConnectedController> = runCatching {
    InputDevice.getDeviceIds().toList().mapNotNull { id ->
        val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
        if (!isGamepadOrJoystickSource(dev.sources, dev.isVirtual)) return@mapNotNull null
        val name = dev.name?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ConnectedController(
            name = name,
            vendorId = dev.vendorId,
            productId = dev.productId,
            external = if (android.os.Build.VERSION.SDK_INT >= 29) dev.isExternal else true,
        )
    }.distinctBy { "${it.name}|${it.vendorId}|${it.productId}" }
}.getOrDefault(emptyList())

fun detectConnectedGamepads(): List<String> = detectConnectedControllers().map { it.summary }

@Composable
fun rememberConnectedGamepads(): List<String> {
    val context = androidx.compose.ui.platform.LocalContext.current
    var gamepads by remember { mutableStateOf(detectConnectedGamepads()) }
    androidx.compose.runtime.DisposableEffect(context) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                gamepads = detectConnectedGamepads()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                gamepads = detectConnectedGamepads()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                gamepads = detectConnectedGamepads()
            }
        }
        runCatching { inputManager?.registerInputDeviceListener(listener, null) }
        gamepads = detectConnectedGamepads()
        onDispose {
            runCatching { inputManager?.unregisterInputDeviceListener(listener) }
        }
    }
    return gamepads
}

@Composable
fun OzControllerTestDialog(
    onDismiss: () -> Unit,
) {
    val logState = remember { ControllerTestLogState(maxEvents = ControllerTestLogState.DEFAULT_MAX_EVENTS) }
    var eventsSnapshot by remember { mutableStateOf<List<ControllerTestEvent>>(emptyList()) }
    var lastButtonText by remember { mutableStateOf("Pulsa cualquier botón o mueve un stick…") }
    var isCloseFocused by remember { mutableStateOf(false) }
    val closeFocusRequester = remember { FocusRequester() }
    val axisState by GamepadInputBus.axisState.collectAsState()
    val connectedGamepads = rememberConnectedGamepads()
    val detectedLabel = remember(connectedGamepads, axisState.deviceName) {
        val name = connectedGamepads.firstOrNull() ?: axisState.deviceName.takeIf { it.isNotBlank() }
        if (name != null) "$name · Conectado" else "Sin mando conectado · Conecta USB-C o Bluetooth"
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    LaunchedEffect(axisState) {
        val active = axisState.activeAxesSummary()
        if (active.isNotEmpty()) {
            val summary = active.joinToString(" · ")
            lastButtonText = summary
            if (axisState.l2 >= 0.55f) {
                logState.recordAxis("L2 (AXIS_LTRIGGER)", axisState.l2)
            } else if (axisState.r2 >= 0.55f) {
                logState.recordAxis("R2 (AXIS_RTRIGGER)", axisState.r2)
            } else {
                logState.recordAxis(active.first().substringBefore(' '), 1f)
            }
            eventsSnapshot = logState.events
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(dialogView) {
            val rootView = dialogView.rootView ?: dialogView
            val listener = android.view.View.OnGenericMotionListener { _, motionEvent ->
                GamepadInputBus.onGenericMotionEvent(motionEvent)
            }
            rootView.setOnGenericMotionListener(listener)
            dialogView.setOnGenericMotionListener(listener)
            onDispose {
                rootView.setOnGenericMotionListener(null)
                dialogView.setOnGenericMotionListener(null)
            }
        }
        var isClearFocused by remember { mutableStateOf(false) }
        val shape = remember { RoundedCornerShape(16.dp) }
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.86f)
                .clip(shape)
                .background(OzColors.Surface)
                .onPreviewKeyEvent { keyEvent ->
                    val native = keyEvent.nativeKeyEvent
                    if (keyEvent.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                        val code = native.keyCode
                        val recorded = logState.recordKey(code, "DOWN")
                        eventsSnapshot = logState.events
                        lastButtonText = "${recorded.buttonName} (keyCode=$code)"
                        shouldConsumeControllerTestKey(code, isCloseButtonFocused = isCloseFocused || isClearFocused)
                    } else {
                        false
                    }
                }
                .focusable()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "PROBAR MI MANDO",
                        style = OzTypography.section,
                        color = OzColors.TextPrimary,
                    )
                    Text(
                        text = detectedLabel,
                        style = OzTypography.meta,
                        color = if (connectedGamepads.isNotEmpty() || axisState.deviceName.isNotBlank()) OzColors.Positive else OzColors.TextSecondary,
                    )
                }
                OzHudTag(
                    text = "${eventsSnapshot.size}/${logState.maxEvents} EVENTOS",
                    accent = OzColors.AccentPrimary,
                )
            }

            // Live last input banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OzColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = lastButtonText,
                    style = OzTypography.cardTitle.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    color = OzColors.AccentPrimary,
                )
            }

            // Live analog axes & triggers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AxisReadoutTile("LS", String.format(Locale.US, "%.2f, %.2f", axisState.leftX, axisState.leftY), Modifier.weight(1f))
                AxisReadoutTile("RS", String.format(Locale.US, "%.2f, %.2f", axisState.rightX, axisState.rightY), Modifier.weight(1f))
                AxisReadoutTile("D-PAD", String.format(Locale.US, "%.0f, %.0f", axisState.hatX, axisState.hatY), Modifier.weight(1f))
                AxisReadoutTile("L2 / R2", String.format(Locale.US, "%.2f / %.2f", axisState.l2, axisState.r2), Modifier.weight(1f))
            }

            // Event log (>= 32 events retained)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (OzColors.isLightTheme) OzColors.SurfaceElevated else OzColors.Bg.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (eventsSnapshot.isEmpty()) {
                    item {
                        Text(
                            text = "Sin eventos aún. Presiona botones (A, B, X, Y, L1, R1, L2, R2, Start, Select) o mueve los sticks.",
                            style = OzTypography.body,
                            color = OzColors.TextSecondary,
                        )
                    }
                } else {
                    items(eventsSnapshot, key = { it.id }) { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 24.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#${ev.id} · ${ev.buttonName}",
                                style = OzTypography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                ),
                                color = OzColors.TextPrimary,
                            )
                            Text(
                                text = ev.detail,
                                style = OzTypography.meta.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                color = OzColors.TextSecondary,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OzHudButton(
                    text = "Limpiar log",
                    primary = false,
                    compact = true,
                    onClick = {
                        logState.clear()
                        eventsSnapshot = emptyList()
                        lastButtonText = "Log limpio · Pulsa un botón…"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isClearFocused = it.isFocused },
                )
                OzHudButton(
                    text = "Cerrar",
                    primary = true,
                    compact = true,
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(closeFocusRequester)
                        .onFocusChanged { isCloseFocused = it.isFocused },
                )
            }
        }
    }
}

@Composable
private fun AxisReadoutTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(OzColors.SurfaceElevated)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = OzTypography.hudTag.copy(fontSize = 9.sp),
            color = OzColors.TextSecondary,
        )
        Text(
            text = value,
            style = OzTypography.meta.copy(fontFamily = FontFamily.Monospace, fontSize = 10.5.sp),
            color = OzColors.TextPrimary,
            maxLines = 1,
        )
    }
}
