package cl.gakuto.kizuna.ui.compose.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.gakuto.kizuna.ui.compose.theme.OzColors
import cl.gakuto.kizuna.ui.compose.theme.OzTypography
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Network as Android reports it. Mobile data is not shown as Wi-Fi. */
enum class OzLinkKind { WIFI, CELLULAR, ETHERNET, OFFLINE }

@Immutable
data class OzSystemStatusSnapshot(
    val clockText: String = "--:--",
    val link: OzLinkKind = OzLinkKind.OFFLINE,
    /** 0..4, or null when Android does not report a signal level. */
    val signalLevel: Int? = null,
    /** null when the battery level is unknown (never a fake 100%). */
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    /** null when the state cannot be read (no adapter / no permission). */
    val bluetoothOn: Boolean? = null,
    val controllers: Int = 0,
) {
    @Deprecated("Use link") val wifiConnected: Boolean get() = link == OzLinkKind.WIFI
}

/** Pure-Kotlin formatting & policy helpers for the console HUD status cluster. */
object OzSystemStatusFormatter {
    fun formatClock(epochMillis: Long, locale: Locale = Locale.getDefault(), is24h: Boolean = true): String {
        val formatter = SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", locale)
        return formatter.format(Date(epochMillis))
    }

    /** Milliseconds until the next minute boundary, so the clock flips exactly on time. */
    fun millisToNextMinute(epochMillis: Long): Long = 60_000L - (epochMillis % 60_000L)

    fun computeBatteryPercent(level: Int, scale: Int): Int? {
        if (level < 0 || scale <= 0) return null
        return ((level * 100) / scale).coerceIn(0, 100)
    }

    fun isLowBattery(percent: Int?, isCharging: Boolean): Boolean = percent != null && !isCharging && percent <= 20

    /** Lit cells (0..4) of the OZ battery glyph. */
    fun batteryCells(percent: Int?): Int = when {
        percent == null -> 0
        percent >= 88 -> 4
        percent >= 63 -> 3
        percent >= 38 -> 2
        percent >= 10 -> 1
        else -> 0
    }
}

/** What brought the landscape bar up: a touch / Select, or an L1/R1 section change. */
enum class OzHudTrigger { TOUCH, SHOULDER }

/** Pure-Kotlin key policy for toggling the auto-hidden landscape console HUD. */
object OzLandscapeHudPolicy {
    fun isHudToggleKey(key: Key): Boolean =
        key == Key.ButtonMode || key == Key.Menu || key == Key.ButtonSelect

    /**
     * How long the landscape bar stays after it appears: a quick glance when L1/R1 brought it
     * up (it's just showing where you moved), longer when opened on purpose by touch or Select.
     */
    fun autoHideDelayMs(trigger: OzHudTrigger): Long = when (trigger) {
        OzHudTrigger.SHOULDER -> 1_500L
        OzHudTrigger.TOUCH -> 4_000L
    }
}

/**
 * OZ status cluster: own-drawn glyphs (segmented battery cell, Wi-Fi arcs with real signal level,
 * Bluetooth rune, controller count) next to a tabular clock that flips exactly on the minute.
 */
@Composable
fun OzSystemStatusCluster(
    modifier: Modifier = Modifier,
    /** Battery cell + clock only, for tight corners. */
    compact: Boolean = false,
    /** Optional fixed clock label for deterministic tests / screenshots. */
    clockOverride: String? = null,
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(readSystemStatus(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                snapshot = readSystemStatus(
                    context,
                    batteryIntent = intent?.takeIf { it.action == Intent.ACTION_BATTERY_CHANGED },
                )
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? android.hardware.input.InputManager
        val inputListener = object : android.hardware.input.InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { snapshot = readSystemStatus(context) }
            override fun onInputDeviceRemoved(deviceId: Int) { snapshot = readSystemStatus(context) }
            override fun onInputDeviceChanged(deviceId: Int) { snapshot = readSystemStatus(context) }
        }
        runCatching { inputManager?.registerInputDeviceListener(inputListener, null) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { inputManager?.unregisterInputDeviceListener(inputListener) }
        }
    }

    LaunchedEffect(context) {
        while (true) {
            snapshot = readSystemStatus(context)
            delay(OzSystemStatusFormatter.millisToNextMinute(System.currentTimeMillis()).coerceAtLeast(1_000L))
        }
    }

    val lowBattery = OzSystemStatusFormatter.isLowBattery(snapshot.batteryPercent, snapshot.isCharging)
    val idle = OzColors.TextSecondary
    val batteryColor = when {
        snapshot.isCharging -> OzColors.Positive
        lowBattery -> OzColors.Error
        else -> OzColors.TextPrimary.copy(alpha = 0.86f)
    }
    val displayClock = clockOverride ?: snapshot.clockText
    val statusDescription = buildString {
        append("Hora $displayClock")
        append(
            when (snapshot.link) {
                OzLinkKind.WIFI -> ", Wi-Fi conectado"
                OzLinkKind.CELLULAR -> ", datos móviles"
                OzLinkKind.ETHERNET -> ", red por cable"
                OzLinkKind.OFFLINE -> ", sin conexión"
            },
        )
        if (snapshot.bluetoothOn == true) append(", Bluetooth activado")
        if (snapshot.controllers > 0) append(", ${snapshot.controllers} mando(s) conectado(s)")
        snapshot.batteryPercent?.let { append(", batería $it%") }
        if (snapshot.isCharging) append(" cargando")
    }

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = statusDescription
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (!compact && snapshot.controllers > 0) {
            OzControllerGlyph(count = snapshot.controllers, tint = OzColors.AccentPrimary)
        }
        if (!compact && snapshot.bluetoothOn == true) {
            OzBluetoothGlyph(tint = idle)
        }
        if (!compact) {
            OzLinkGlyph(kind = snapshot.link, level = snapshot.signalLevel, tint = idle)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OzBatteryGlyph(
                cells = OzSystemStatusFormatter.batteryCells(snapshot.batteryPercent),
                charging = snapshot.isCharging,
                tint = batteryColor,
                known = snapshot.batteryPercent != null,
            )
            snapshot.batteryPercent?.takeIf { !compact }?.let { pct ->
                Text(
                    text = "$pct%",
                    style = OzTypography.meta.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = batteryColor,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = displayClock,
            style = OzTypography.section.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                fontFeatureSettings = "tnum",
            ),
            color = OzColors.TextPrimary,
            maxLines = 1,
        )
    }
}

/** Battery as a console-style cell: chamfered shell, 4 lit segments, bolt when charging. */
@Composable
private fun OzBatteryGlyph(cells: Int, charging: Boolean, tint: Color, known: Boolean) {
    val dim = tint.copy(alpha = 0.22f)
    Canvas(Modifier.size(width = 24.dp, height = 12.dp)) {
        val stroke = 1.4.dp.toPx()
        val nub = 2.2.dp.toPx()
        val bodyW = size.width - nub - stroke
        val r = CornerRadius(2.5.dp.toPx())
        drawRoundRect(
            color = tint.copy(alpha = if (known) 0.9f else 0.45f),
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(bodyW, size.height - stroke),
            cornerRadius = r,
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.9f),
            topLeft = Offset(bodyW + stroke / 2, size.height * 0.3f),
            size = Size(nub, size.height * 0.4f),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
        val pad = stroke + 1.2.dp.toPx()
        val gap = 1.2.dp.toPx()
        val innerW = bodyW - pad * 2 + stroke
        val segW = (innerW - gap * 3) / 4f
        for (i in 0 until 4) {
            drawRoundRect(
                color = if (i < cells) tint else dim,
                topLeft = Offset(pad + i * (segW + gap), pad),
                size = Size(segW, size.height - pad * 2),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
        }
        if (charging) {
            val cx = bodyW / 2f
            val h = size.height
            val bolt = Path().apply {
                moveTo(cx + h * 0.10f, h * 0.08f)
                lineTo(cx - h * 0.28f, h * 0.56f)
                lineTo(cx - h * 0.02f, h * 0.56f)
                lineTo(cx - h * 0.12f, h * 0.92f)
                lineTo(cx + h * 0.28f, h * 0.44f)
                lineTo(cx + h * 0.02f, h * 0.44f)
                close()
            }
            drawPath(bolt, color = Color.Black.copy(alpha = 0.55f), style = Stroke(1.6.dp.toPx()))
            drawPath(bolt, color = Color.White)
        }
    }
}

/** Wi-Fi arcs lit by real signal level; mobile data as rising bars; offline as a crossed dot. */
@Composable
private fun OzLinkGlyph(kind: OzLinkKind, level: Int?, tint: Color) {
    val dim = tint.copy(alpha = 0.25f)
    Canvas(Modifier.size(16.dp, 13.dp)) {
        val w = size.width
        val h = size.height
        when (kind) {
            OzLinkKind.WIFI, OzLinkKind.ETHERNET -> {
                val lit = if (kind == OzLinkKind.ETHERNET) 3 else ((level ?: 3).coerceIn(0, 4) * 3 + 3) / 4
                val center = Offset(w / 2f, h * 0.95f)
                drawCircle(color = tint, radius = 1.6.dp.toPx(), center = center)
                for (i in 1..3) {
                    val radius = h * 0.30f * i
                    drawArc(
                        color = if (i <= lit) tint else dim,
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            OzLinkKind.CELLULAR -> {
                val lit = (level ?: 4).coerceIn(0, 4)
                val barW = w / 6f
                for (i in 0 until 4) {
                    val bh = h * (0.35f + 0.65f * (i + 1) / 4f)
                    drawRoundRect(
                        color = if (i < lit) tint else dim,
                        topLeft = Offset(i * barW * 1.5f, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(1.dp.toPx()),
                    )
                }
            }
            OzLinkKind.OFFLINE -> {
                val center = Offset(w / 2f, h * 0.95f)
                for (i in 1..3) {
                    val radius = h * 0.30f * i
                    drawArc(
                        color = dim,
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                drawLine(tint, Offset(w * 0.15f, h * 0.1f), Offset(w * 0.85f, h * 0.95f), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** Bluetooth rune drawn as strokes (not the stock icon). */
@Composable
private fun OzBluetoothGlyph(tint: Color) {
    Canvas(Modifier.size(9.dp, 13.dp)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.05f, h * 0.28f)
            lineTo(w * 0.92f, h * 0.72f)
            lineTo(w * 0.48f, h * 0.96f)
            lineTo(w * 0.48f, h * 0.04f)
            lineTo(w * 0.92f, h * 0.28f)
            lineTo(w * 0.05f, h * 0.72f)
        }
        drawPath(p, color = tint, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Controller silhouette with a count badge when more than one pad is connected. */
@Composable
private fun OzControllerGlyph(count: Int, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.size(19.dp, 12.dp)) {
            val w = size.width
            val h = size.height
            val body = Path().apply {
                moveTo(w * 0.22f, h * 0.10f)
                lineTo(w * 0.78f, h * 0.10f)
                cubicTo(w * 0.98f, h * 0.10f, w * 1.02f, h * 0.95f, w * 0.86f, h * 0.95f)
                cubicTo(w * 0.76f, h * 0.95f, w * 0.70f, h * 0.70f, w * 0.62f, h * 0.70f)
                lineTo(w * 0.38f, h * 0.70f)
                cubicTo(w * 0.30f, h * 0.70f, w * 0.24f, h * 0.95f, w * 0.14f, h * 0.95f)
                cubicTo(w * -0.02f, h * 0.95f, w * 0.02f, h * 0.10f, w * 0.22f, h * 0.10f)
                close()
            }
            drawPath(body, color = tint, style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round))
            val s = 1.3.dp.toPx()
            drawLine(tint, Offset(w * 0.20f, h * 0.42f), Offset(w * 0.36f, h * 0.42f), s, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.28f, h * 0.28f), Offset(w * 0.28f, h * 0.56f), s, StrokeCap.Round)
            drawCircle(tint, radius = 1.3.dp.toPx(), center = Offset(w * 0.70f, h * 0.34f))
            drawCircle(tint, radius = 1.3.dp.toPx(), center = Offset(w * 0.78f, h * 0.52f))
        }
        if (count > 1) {
            Text(
                text = "×$count",
                style = OzTypography.meta.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = tint,
            )
        }
    }
}

private fun readSystemStatus(
    context: Context,
    batteryIntent: Intent? = null,
): OzSystemStatusSnapshot {
    val is24h = runCatching { android.text.format.DateFormat.is24HourFormat(context) }.getOrDefault(true)
    val clock = OzSystemStatusFormatter.formatClock(System.currentTimeMillis(), is24h = is24h)

    var link = OzLinkKind.OFFLINE
    var signal: Int? = null
    runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        link = when {
            caps == null || !online -> OzLinkKind.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> OzLinkKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> OzLinkKind.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> OzLinkKind.CELLULAR
            else -> OzLinkKind.WIFI
        }
        if (link == OzLinkKind.WIFI && android.os.Build.VERSION.SDK_INT >= 29) {
            val rssi = caps!!.signalStrength
            if (rssi != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED && rssi < 0) {
                @Suppress("DEPRECATION")
                signal = android.net.wifi.WifiManager.calculateSignalLevel(rssi, 5)
            }
        }
    }

    val intent = batteryIntent ?: runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val bluetoothOn = runCatching {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        manager?.adapter?.isEnabled
    }.getOrNull()

    val controllers = runCatching {
        android.view.InputDevice.getDeviceIds().count { id ->
            val dev = android.view.InputDevice.getDevice(id) ?: return@count false
            !dev.isVirtual && (
                (dev.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                    (dev.sources and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
                )
        }
    }.getOrDefault(0)

    return OzSystemStatusSnapshot(
        clockText = clock,
        link = link,
        signalLevel = signal,
        batteryPercent = OzSystemStatusFormatter.computeBatteryPercent(level, scale),
        isCharging = isCharging,
        bluetoothOn = bluetoothOn,
        controllers = controllers,
    )
}
