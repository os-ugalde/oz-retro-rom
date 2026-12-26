package cl.gakuto.kizuna.ui.compose.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OzDownloadCopyTest {

    @Test
    fun `isTechnicalSourceText detects sources, metadata, servers, schemes and hostnames`() {
        val technical = listOf(
            "Descargando desde myrient.erista.me",
            "Reanudando desde ia800100.us.archive.org",
            "Descargando (4 servidores)",
            "Descargando (1 servidor)",
            "Obteniendo metadatos del torrent…",
            "Obteniendo metadatos del torrent (MiNERVA)…",
            "Internet Archive",
            "Fuente: ROMgi",
            "Conectando a peers (3 pares)",
            "https://cdn.example.com/rom.chd",
            "ftp://mirror.example.org/file",
            "magnet:?xt=urn:btih:1234",
            "cdn.example.net",
        )
        technical.forEach { raw ->
            assertTrue("Expected technical text for: $raw", OzDownloadCopy.isTechnicalSourceText(raw))
        }
    }

    @Test
    fun `isTechnicalSourceText allows friendly player copy and archive sizes`() {
        val friendly = listOf(
            "Preparando tu juego…",
            "Verificando tu copia…",
            "Alistando archivos…",
            "Reanudando descarga…",
            "En pausa · listo para continuar",
            "¡Listo para jugar!",
            "12.5 MB / 48 MB",
            "juego.chd",
        )
        friendly.forEach { raw ->
            assertFalse("Did not expect technical text for: $raw", OzDownloadCopy.isTechnicalSourceText(raw))
        }
    }

    @Test
    fun `friendlyStage hides hosts, server counts and torrent metadata`() {
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage(""))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("   "))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Descargando desde myrient.erista.me"))
        assertEquals("Reanudando descarga…", OzDownloadCopy.friendlyStage("Reanudando desde ia800100.us.archive.org"))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Descargando (4 servidores)"))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Descargando (1 servidor)"))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Obteniendo metadatos del torrent…"))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Obteniendo metadatos del torrent (MiNERVA)…"))
        assertEquals("Preparando tu juego…", OzDownloadCopy.friendlyStage("Descargando torrent…"))
    }

    @Test
    fun `friendlyStage maps lifecycle stages and preserves errors and neutral copy`() {
        assertEquals("Verificando tu copia…", OzDownloadCopy.friendlyStage("Verificando hash SHA-1…"))
        assertEquals("Alistando archivos…", OzDownloadCopy.friendlyStage("Extrayendo archivo.7z"))
        assertEquals("En pausa · listo para continuar", OzDownloadCopy.friendlyStage("Descarga pausada"))
        assertEquals("Preparación cancelada", OzDownloadCopy.friendlyStage("Cancelada por el usuario"))
        assertEquals("¡Listo para jugar!", OzDownloadCopy.friendlyStage("Completada"))
        assertEquals("Localizando tu juego…", OzDownloadCopy.friendlyStage("Buscando enlace…"))
        assertEquals("Error al guardar la ROM", OzDownloadCopy.friendlyStage("Error al guardar la ROM"))
        assertEquals("Reanudando descarga…", OzDownloadCopy.friendlyStage("Reanudando descarga…"))
        assertEquals("Probando una mejor conexión…", OzDownloadCopy.friendlyStage("Probando una mejor conexión…"))
        assertEquals(
            "Conexión lenta · probando una alternativa (lo bajado se guarda)…",
            OzDownloadCopy.friendlyStage("Conexión lenta · probando una alternativa (lo bajado se guarda)…"),
        )
        assertEquals("Conexión lenta · probando alternativa…", OzDownloadCopy.friendlyStage("Conexión lenta · probando alternativa…"))
        assertEquals("Sin respuesta · probando alternativa…", OzDownloadCopy.friendlyStage("Sin respuesta · probando alternativa…"))
    }
}
