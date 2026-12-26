package cl.gakuto.kizuna.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.gakuto.kizuna.OzApplication
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.AppOrientationMode
import cl.gakuto.kizuna.ui.compose.OzApp
import cl.gakuto.kizuna.ui.compose.OzViewModel
import cl.gakuto.kizuna.ui.compose.screens.GamepadInputBus
import cl.gakuto.kizuna.ui.compose.theme.OzTheme

/** Single Compose host. Legacy Views remain in source while their replacements are validated. */
class MainActivity : ComponentActivity() {
    private var lastLightSystemBars: Boolean = false
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it.isNotBlank() }?.let { pendingRoute = it }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (GamepadInputBus.onGenericMotionEvent(event)) return true
        return super.onGenericMotionEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveSystemBars(lastLightSystemBars)
        }
    }

    private fun applyImmersiveSystemBars(lightBars: Boolean) {
        lastLightSystemBars = lightBars
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute = intent.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it.isNotBlank() }
        applyImmersiveSystemBars(lightBars = false)
        setContent {
            val model: OzViewModel = viewModel(factory = OzViewModel.factory(application as OzApplication))
            val themeMode by model.appThemeMode.collectAsStateWithLifecycle()
            val themePreset by model.appThemePreset.collectAsStateWithLifecycle()
            val orientationMode by model.appOrientationMode.collectAsStateWithLifecycle()
            androidx.compose.runtime.SideEffect {
                requestedOrientation = when (orientationMode) {
                    AppOrientationMode.AUTOMATIC -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    AppOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    AppOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
                val isSystemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
                val effectiveLight = themeMode == AppThemeMode.LIGHT || (themeMode == AppThemeMode.SYSTEM && !isSystemDark)
                applyImmersiveSystemBars(lightBars = effectiveLight)
            }
            OzTheme(themeMode = themeMode, themePreset = themePreset) {
                OzApp(
                    viewModel = model,
                    requestedRoute = pendingRoute,
                    onRequestedRouteConsumed = { pendingRoute = null },
                )
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "oz.open.route"
    }
}
