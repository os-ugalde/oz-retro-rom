package cl.gakuto.kizuna.launch

import java.util.Locale

/** What `PersistentRomLibrary.deleteDownloaded` did. */
sealed interface StoredGameDeleteResult {
    /** Everything Oz saved is gone (or was already gone). */
    data class Deleted(val files: Int, val folderRemoved: Boolean) : StoredGameDeleteResult

    /** The game left the library, but [remaining] files could not be removed. */
    data class Partial(val files: Int, val remaining: Int) : StoredGameDeleteResult

    /** The descriptor/playlist could not be removed: the record stays so the user can retry. */
    data class Kept(val files: Int, val remaining: Int) : StoredGameDeleteResult

    /** Oz cannot prove it saved these files, so it touched nothing. */
    data object NoProof : StoredGameDeleteResult
}

/**
 * The closed list of what deleting a stored game may remove. Pure: it only reasons about names,
 * so everything it refuses is testable without a file provider. Whatever it does not allow stays.
 */
object StoredGameDeletePlan {
    // N64 and GameCube saves (eep, mpk, sra, fla, rtc, gci, raw) are never part of a game's own files.
    private val saveExtension = Regex("""(srm|sav|state\d*|auto|mcd|mcr|mc2|ps2|dsv|eep|mpk|sra|fla|rtc|gci|raw)""")

    /** True for save games and memory cards, which Oz never deletes (D-12). */
    fun isProtectedName(name: String): Boolean =
        name.lowercase(Locale.ROOT).split('.').drop(1).any { saveExtension.matches(it) }

    /** Plain file name inside the game's folder: no path, no `..`, not a save. */
    fun isSafeTrackName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." &&
            '/' !in name && '\\' !in name && !isProtectedName(name)

    /**
     * Proof that Oz wrote these files: its own mark, or a multi-disc record whose every disc
     * carries the hash Oz computed when saving.
     */
    fun hasOwnershipProof(
        ownership: PersistentRomLibrary.LocalReleaseOwnership,
        members: List<PersistentRomLibrary.StoredRomMember>,
    ): Boolean = isPhysicalDeletionAuthorized(ownership) ||
        (members.isNotEmpty() && members.all { it.sha256.isNotBlank() })

    /**
     * Track names a deleted `.cue` may take with it: the ones it names, minus saves, unsafe
     * names, and anything another `.cue`/`.m3u` (or another game) still uses.
     */
    fun tracksToDelete(named: List<String>, usedByOthers: Set<String>): List<String> {
        val others = usedByOthers.map { it.lowercase(Locale.ROOT) }.toSet()
        return named.filter(::isSafeTrackName)
            .filter { it.lowercase(Locale.ROOT) !in others }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    /** The folder may be removed only when its name is one Oz itself would have given it. */
    fun isOwnFolderName(folderName: String, candidates: List<String>): Boolean =
        candidates.any { it.equals(folderName, ignoreCase = true) }

    /** Witness before the last delete: the listing shows exactly that one file and nothing else. */
    fun witnessesLastFile(listing: List<String>, lastFile: String): Boolean =
        listing.size == 1 && listing.single().equals(lastFile, ignoreCase = true)
}
