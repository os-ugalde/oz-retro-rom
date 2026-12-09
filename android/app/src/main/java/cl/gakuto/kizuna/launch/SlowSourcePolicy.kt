package cl.gakuto.kizuna.launch

/**
 * When a working download is simply slow (not stalled), try the same game from the other kind of
 * source (torrent <-> direct) once, keeping what was already received, and keep whichever is faster.
 */
object SlowSourcePolicy {
    /** Watch this long before judging a source: connections and torrents need a moment to ramp up. */
    const val OBSERVE_MS = 40_000L

    /** Slower than this many seconds left is worth trying the other source. */
    const val SLOW_REMAINING_SECONDS = 8L * 60L

    /** How long the other source gets to prove itself. */
    const val TRIAL_MS = 45_000L

    fun shouldTryAlternative(
        elapsedMs: Long,
        remainingBytes: Long,
        bytesPerSecond: Long,
        hasAlternative: Boolean,
        alreadyTried: Boolean,
        userAsked: Boolean = false,
    ): Boolean {
        if (alreadyTried || !hasAlternative || remainingBytes <= 0L) return false
        if (userAsked) return true
        if (elapsedMs < OBSERVE_MS) return false
        return remainingSeconds(remainingBytes, bytesPerSecond) > SLOW_REMAINING_SECONDS
    }

    /** The trial keeps going only if it is really receiving data at least twice as fast. */
    fun trialWins(originalBytesPerSecond: Long, trialBytesPerSecond: Long, trialDownloaded: Long): Boolean =
        trialDownloaded > 0L && trialBytesPerSecond >= 2L * originalBytesPerSecond.coerceAtLeast(1L)

    fun remainingSeconds(remainingBytes: Long, bytesPerSecond: Long): Long =
        if (bytesPerSecond <= 0L) Long.MAX_VALUE else remainingBytes / bytesPerSecond

    /** "faltan ~26 min" / "faltan ~40 s"; null when the speed is unknown. */
    fun remainingLabel(remainingBytes: Long, bytesPerSecond: Long): String? {
        if (remainingBytes <= 0L || bytesPerSecond <= 0L) return null
        val seconds = remainingSeconds(remainingBytes, bytesPerSecond)
        return when {
            seconds >= 3600L -> "faltan ~${seconds / 3600L} h ${(seconds % 3600L) / 60L} min"
            seconds >= 60L -> "faltan ~${(seconds + 30L) / 60L} min"
            else -> "faltan ~${seconds.coerceAtLeast(1L)} s"
        }
    }
}
