package cl.gakuto.kizuna.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLoggerRedactionTest {
    @Test
    fun hidesPrivateLanAddressesEvenInsideUrls() {
        val out = DiagnosticLogger.sanitize("hub http://192.168.100.176:17894/api/x y 10.0.0.5 y 172.20.1.9")
        assertFalse(out.contains("192.168"))
        assertFalse(out.contains("10.0.0.5"))
        assertFalse(out.contains("172.20.1.9"))
        assertTrue(out.contains("<lan-ip>"))
    }

    @Test
    fun keepsPublicAddressesAndVersions() {
        assertTrue(DiagnosticLogger.sanitize("dns 8.8.8.8").contains("8.8.8.8"))
        assertEquals("v1.2.3.4", DiagnosticLogger.sanitize("v1.2.3.4"))
    }

    @Test
    fun hidesUserNamesInPaths() {
        assertFalse(DiagnosticLogger.sanitize("""C:\Users\Osvaldo\AppData\x""").contains("Osvaldo"))
        assertFalse(DiagnosticLogger.sanitize("C:/Users/Osvaldo/x").contains("Osvaldo"))
        assertFalse(DiagnosticLogger.sanitize("/Users/marlene/Documents/x").contains("marlene"))
        assertFalse(DiagnosticLogger.sanitize("open /home/pepito/roms").contains("pepito"))
        assertTrue(DiagnosticLogger.sanitize("""C:\Users\Osvaldo\x""").contains("<user-home>"))
    }

    @Test
    fun hidesDeviceSerials() {
        val out = DiagnosticLogger.sanitize("SERIAL=R4RWNBOZPFVSL765 ro.serialno: ABCDEF123456")
        assertFalse(out.contains("R4RWNBOZPFVSL765"))
        assertFalse(out.contains("ABCDEF123456"))
    }

    @Test
    fun stillRedactsTokensAndBearer() {
        val out = DiagnosticLogger.sanitize("token=abc123 Bearer xyz.789")
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("xyz.789"))
    }
}
