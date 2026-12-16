package cl.gakuto.kizuna.ui.compose.screens

import cl.gakuto.kizuna.sagas.SagaEntryItem

/** One dot of a saga's chronology strip. */
data class SagaChronologyDot(val order: Int, val year: Int?, val owned: Boolean)

/**
 * A saga read as a story through time, built only from the catalog's real entries: main games
 * (extras left out) in chronological order, which ones are in the vault, and the first/last year
 * when the catalog has them.
 */
data class SagaChronology(
    val dots: List<SagaChronologyDot>,
    val firstYear: Int?,
    val lastYear: Int?,
) {
    val ownedCount: Int get() = dots.count { it.owned }
    val isComplete: Boolean get() = dots.isNotEmpty() && dots.all { it.owned }

    companion object {
        fun of(entries: List<SagaEntryItem>): SagaChronology {
            val main = mainline(entries)
            val years = main.mapNotNull { it.year }
            return SagaChronology(
                dots = main.map { SagaChronologyDot(it.order, it.year, it.localOwned) },
                firstYear = years.minOrNull(),
                lastYear = years.maxOrNull(),
            )
        }

        /**
         * "Siguiente en la cronología": the first main game, in order, that isn't in the vault.
         * Null when every main game is owned (or the saga has none).
         */
        fun nextMissing(entries: List<SagaEntryItem>): SagaEntryItem? =
            mainline(entries).firstOrNull { !it.localOwned }

        private fun mainline(entries: List<SagaEntryItem>): List<SagaEntryItem> =
            entries.filter { !it.isExtra }.sortedWith(compareBy({ it.order }, { it.year ?: Int.MAX_VALUE }))
    }
}

/**
 * Squeezes a long chronology into at most [max] dots for a small card. Every bucket shows as
 * owned if any of its games is owned, so the strip never hides progress.
 */
fun SagaChronology.compressed(max: Int): List<SagaChronologyDot> {
    if (dots.size <= max || max <= 0) return dots
    return List(max) { i ->
        val from = i * dots.size / max
        val to = ((i + 1) * dots.size / max).coerceAtLeast(from + 1)
        val bucket = dots.subList(from, to)
        SagaChronologyDot(order = bucket.first().order, year = bucket.first().year, owned = bucket.any { it.owned })
    }
}
