package cl.gakuto.kizuna.ui.compose.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectedControllerTest {
    @Test
    fun knownVendorsMapToFamilyUnknownStaysUnbranded() {
        assertEquals(ControllerFamily.XBOX, ControllerFamily.fromVendorId(0x045E))
        assertEquals(ControllerFamily.PLAYSTATION, ControllerFamily.fromVendorId(0x054C))
        assertEquals(ControllerFamily.NINTENDO, ControllerFamily.fromVendorId(0x057E))
        assertEquals(ControllerFamily.UNKNOWN, ControllerFamily.fromVendorId(0x1234))
        assertEquals(ControllerFamily.UNKNOWN, ControllerFamily.fromVendorId(0))
    }

    @Test
    fun summaryUsesAndroidNameAndIdsWithoutInventingBrand() {
        val generic = ConnectedController("USB Gamepad", 0x0079, 0x0011, external = true)
        assertEquals("USB Gamepad · 0079:0011", generic.summary)
        val pad = ConnectedController("Xbox Wireless Controller", 0x045E, 0x0B13, external = true)
        assertEquals("Xbox Wireless Controller · Xbox · 045E:0B13", pad.summary)
        val builtIn = ConnectedController("gpio-keys", 0, 0, external = false)
        assertEquals("gpio-keys", builtIn.summary)
    }
}
