package cl.gakuto.kizuna.data

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SteamGridKeyPersistenceTest {

    @Test
    fun `saved SteamGridDB key reads back trimmed, survives a new instance and can be cleared`() {
        val app: Application = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(app)

        prefs.steamGridDbApiKey = "  0123456789abcdef0123456789abcdef  "
        assertEquals("0123456789abcdef0123456789abcdef", prefs.steamGridDbApiKey)

        runBlocking { prefs.settingsStore.flush() }
        assertEquals("0123456789abcdef0123456789abcdef", AppPreferences(app).steamGridDbApiKey)

        prefs.steamGridDbApiKey = ""
        assertEquals("", prefs.steamGridDbApiKey)
    }
}
