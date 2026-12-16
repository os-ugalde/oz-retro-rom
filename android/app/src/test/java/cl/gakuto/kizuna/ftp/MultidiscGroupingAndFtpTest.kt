package cl.gakuto.kizuna.ftp

import cl.gakuto.kizuna.catalog.CatalogSearchItem
import cl.gakuto.kizuna.catalog.VaultCatalogSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MultidiscGroupingAndFtpTest {

    @Test
    fun `groups Final Fantasy IX multi-disc entries into 1 card keeping highest revision per disc`() {
        val raw = listOf(
            CatalogSearchItem(
                id = "ff9-d1",
                title = "Final Fantasy IX",
                edition = "USA Disc 1",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 1).chd",
                size = 479_600_000L,
                provider = "MiNERVA",
            ),
            CatalogSearchItem(
                id = "ff9-d1-r1",
                title = "Final Fantasy IX",
                edition = "USA Disc 1 Rev 1",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 1) (Rev 1).chd",
                size = 479_600_000L,
                provider = "MiNERVA",
            ),
            CatalogSearchItem(
                id = "ff9-d2",
                title = "Final Fantasy IX",
                edition = "USA Disc 2",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 2).chd",
                size = 411_900_000L,
                provider = "MiNERVA",
            ),
            CatalogSearchItem(
                id = "ff9-d2-r1",
                title = "Final Fantasy IX",
                edition = "USA Disc 2 Rev 1",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 2) (Rev 1).chd",
                size = 411_900_000L,
                provider = "MiNERVA",
            ),
            CatalogSearchItem(
                id = "ff9-d3-r1",
                title = "Final Fantasy IX",
                edition = "USA Disc 3 Rev 1",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 3) (Rev 1).chd",
                size = 443_800_000L,
                provider = "MiNERVA",
            ),
            CatalogSearchItem(
                id = "ff9-d4-r1",
                title = "Final Fantasy IX",
                edition = "USA Disc 4 Rev 1",
                platform = "ps1",
                filename = "Final Fantasy IX (USA) (Disc 4) (Rev 1).chd",
                size = 420_000_000L,
                provider = "MiNERVA",
            ),
        )

        val grouped = VaultCatalogSearchEngine.deduplicateAndPrioritizeDirect(raw)
        assertEquals(1, grouped.size)
        val card = grouped.first()
        assertEquals("Final Fantasy IX", card.title)
        assertEquals(4, card.discItems.size)
        assertEquals("ff9-d1-r1", card.discItems[0].id)
        assertEquals("ff9-d2-r1", card.discItems[1].id)
        assertEquals("ff9-d3-r1", card.discItems[2].id)
        assertEquals("ff9-d4-r1", card.discItems[3].id)
        assertEquals("USA · 4 discos", card.edition)
    }

    @Test
    fun `FTP PASV NAT fallback, EPSV port parser and multi-disc upload ordering work properly`() {
        val pasvNat = parsePasvReply("227 Entering Passive Mode (0,0,0,0,8,45)", "192.168.1.50")
        assertNotNull(pasvNat)
        assertEquals("192.168.1.50", pasvNat!!.first)
        assertEquals((8 shl 8) or 45, pasvNat.second)

        val epsvPort = parseEpsvPort("229 Entering Extended Passive Mode (|||21210|)")
        assertEquals(21210, epsvPort)

        val ordered = orderMultiDiscUploadNames(
            listOf("Final Fantasy IX (USA).m3u", "Final Fantasy IX (USA) (Disc 2).chd", "Final Fantasy IX (USA) (Disc 1).chd"),
        )
        assertEquals("Final Fantasy IX (USA).m3u", ordered.last())
        assertEquals("415.0 MB", formatFtpBytes((415.0 * 1024.0 * 1024.0).toLong()))
    }
}
