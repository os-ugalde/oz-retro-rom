package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.sagas.SagaEntryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SagaChronologyTest {
    private fun entry(order: Int, year: Int?, owned: Boolean, extra: Boolean = false) = SagaEntryItem(
        order = order, title = "Game $order", matchedTitle = "Game $order", year = year, era = "Era",
        consoleKey = "snes", isExtra = extra, variantCount = 1, localOwned = owned, inCatalog = true,
        gameId = null, game = null, coverUrl = null, minervaQuery = "Game $order",
    )

    @Test
    fun `dots follow chronological order, skip extras and know the year span`() {
        val chronology = SagaChronology.of(
            listOf(entry(3, 1998, false), entry(1, 1986, true), entry(2, null, true), entry(4, 2017, false, extra = true)),
        )
        assertEquals(listOf(1, 2, 3), chronology.dots.map { it.order })
        assertEquals(listOf(true, true, false), chronology.dots.map { it.owned })
        assertEquals(1986, chronology.firstYear)
        assertEquals(1998, chronology.lastYear)
        assertEquals(2, chronology.ownedCount)
        assertFalse(chronology.isComplete)
    }

    @Test
    fun `no years in the catalog means no invented span`() {
        val chronology = SagaChronology.of(listOf(entry(1, null, false), entry(2, null, true)))
        assertNull(chronology.firstYear)
        assertNull(chronology.lastYear)
    }

    @Test
    fun `next missing is the first main game not owned, null when complete`() {
        val entries = listOf(entry(1, 1986, true), entry(3, 1991, false), entry(2, 1987, false), entry(0, 1980, false, extra = true))
        assertEquals(2, SagaChronology.nextMissing(entries)?.order)
        val complete = listOf(entry(1, 1986, true), entry(2, 1987, true))
        assertNull(SagaChronology.nextMissing(complete))
        assertTrue(SagaChronology.of(complete).isComplete)
    }

    @Test
    fun `compressed strip keeps owned progress visible`() {
        val dots = (1..20).map { entry(it, 1990 + it, owned = it == 7) }
        val compressed = SagaChronology.of(dots).compressed(10)
        assertEquals(10, compressed.size)
        assertEquals(1, compressed.count { it.owned })
    }

    @Test
    fun `you-are-here marker lands on the dot that holds the game`() {
        val dots = listOf(1, 4, 7, 10).map { SagaChronologyDot(it, null, false) }
        assertEquals(0, sagaMarkerIndex(dots, 1))
        assertEquals(1, sagaMarkerIndex(dots, 5))
        assertEquals(3, sagaMarkerIndex(dots, 12))
        assertNull(sagaMarkerIndex(dots, 0))
    }
}
