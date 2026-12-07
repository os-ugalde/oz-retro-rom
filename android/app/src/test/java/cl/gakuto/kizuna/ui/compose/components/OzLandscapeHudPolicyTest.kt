package cl.gakuto.kizuna.ui.compose.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OzLandscapeHudPolicyTest {
    @Test
    fun shoulderShowsBarBrieflyTouchKeepsItLonger() {
        assertEquals(1_500L, OzLandscapeHudPolicy.autoHideDelayMs(OzHudTrigger.SHOULDER))
        assertEquals(4_000L, OzLandscapeHudPolicy.autoHideDelayMs(OzHudTrigger.TOUCH))
        assertTrue(OzLandscapeHudPolicy.autoHideDelayMs(OzHudTrigger.SHOULDER) < OzLandscapeHudPolicy.autoHideDelayMs(OzHudTrigger.TOUCH))
    }
}
