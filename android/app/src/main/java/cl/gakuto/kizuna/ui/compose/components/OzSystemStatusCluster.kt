package cl.gakuto.kizuna.ui.compose.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Battery2Bar
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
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

@Immutable
data class OzSystemStatusSnapshot(
    val clockText: String = "00:00",
    val wifiConnected: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
)

/** Pure-Kotlin formatting & policy helpers for the console HUD status cluster. */
object OzSystemStatusFormatter {
    fun formatClock(epochMillis: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("HH:mm", locale)
        return formatter.format(Date(epochMillis))
    }

    fun computeBatteryPercent(level: Int, scale: Int): Int {
        if (level < 0 || scale <= 0) return 100
        return ((level * 100) / scale).coerceIn(0, 100)
    }

    fun isLowBattery(percent: Int, isCharging: Boolean): Boolean = !isCharging && percent <= 20
}

/** Pure-Kotlin key policy for toggling the auto-hidden landscape console HUD. */
object OzLandscapeHudPolicy {
    fun isHudToggleKey(key: Key): Boolean =
        key == Key.ButtonMode || key == Key.Menu || key == Key.ButtonSelect
}

/**
 * Minimalist Switch / Steam Deck style status cluster: local time (HH:mm),
 * Wi-Fi / offline indicator, and battery icon + percentage.
 */
@Composable
fun OzSystemStatusCluster(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(readSystemStatus(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                snapshot = readSystemStatus(context, batteryIntent = intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(context) {
        while (true) {
            snapshot = readSystemStatus(context)
            delay(15_000L)
        }
    }

    val lowBattery = OzSystemStatusFormatter.isLowBattery(snapshot.batteryPercent, snapshot.isCharging)
    val batteryColor = when {
        snapshot.isCharging -> OzColors.Positive
        lowBattery -> OzColors.Error
        else -> OzColors.TextSecondary
    }
    val batteryIcon = when {
        snapshot.isCharging -> Icons.Rounded.BatteryChargingFull
        lowBattery -> Icons.Rounded.BatteryAlert
        snapshot.batteryPercent >= 85 -> Icons.Rounded.BatteryFull
        snapshot.batteryPercent >= 45 -> Icons.Rounded.Battery5Bar
        else -> Icons.Rounded.Battery2Bar
    }
    val statusDescription = buildString {
        append("Hora ${snapshot.clockText}, ")
        append(if (snapshot.wifiConnected) "Wi-Fi conectado" else "Sin Wi-Fi")
        append(", batería ${snapshot.batteryPercent}%")
        if (snapshot.isCharging) append(" cargando")
    }

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = statusDescription
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = snapshot.clockText,
            style = OzTypography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = OzColors.TextPrimary,
            maxLines = 1,
        )
        Icon(
            imageVector = if (snapshot.wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = if (snapshot.wifiConnected) OzColors.TextSecondary else OzColors.TextSecondary.copy(alpha = 0.55f),
            modifier = Modifier.size(15.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = batteryIcon,
                contentDescription = null,
                tint = batteryColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "${snapshot.batteryPercent}%",
                style = OzTypography.meta.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = batteryColor,
                maxLines = 1,
            )
        }
    }
}

private fun readSystemStatus(
    context: Context,
    batteryIntent: Intent? = null,
): OzSystemStatusSnapshot {
    val clock = OzSystemStatusFormatter.formatClock(System.currentTimeMillis())
    val wifi = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = if (network != null) cm.getNetworkCapabilities(network) else null
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(false)

    val intent = batteryIntent ?: runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    val percent = OzSystemStatusFormatter.computeBatteryPercent(level, scale)

    return OzSystemStatusSnapshot(
        clockText = clock,
        wifiConnected = wifi,
        batteryPercent = percent,
        isCharging = isCharging,
    )
}
