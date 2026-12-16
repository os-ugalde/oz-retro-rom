package cl.gakuto.kizuna.util

import android.content.Context
import cl.gakuto.kizuna.data.AppPreferences
import java.io.File

/**
 * One-time cleanup: saving a SteamGridDB key previously downloaded square community icons
 * (app icons, pixel art) that replaced the real covers on every tile. Those files are an app cache
 * the user never picked, so they are forgotten and deleted. Art the user chose with "Cambiar
 * carátula" (custom artwork) is never touched.
 */
object SteamGridIconCleanup {
    const val ICON_DIR = "steamgriddb-icons"

    /** Returns how many games pointed at an icon; 0 when it already ran. */
    fun runOnce(context: Context, preferences: AppPreferences): Int {
        if (preferences.steamGridIconsCleared) return 0
        val affected = preferences.gamesWithSyncedIcon().size
        preferences.clearAllSyncedGameIcons()
        File(context.filesDir, ICON_DIR).deleteRecursively()
        preferences.steamGridIconsCleared = true
        return affected
    }
}
