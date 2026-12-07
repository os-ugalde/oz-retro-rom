package cl.gakuto.kizuna.launch

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

/**
 * Finds the folder that holds a saved `.cue` and its `.bin` tracks.
 *
 * [PersistentRomLibrary.persist] names the disc folder after the ORIGINAL cue, but the cue itself
 * may be saved as "Game (Oz 2).cue" when a file of that name already existed. Looking the folder up
 * by the saved cue name then misses it ("No se encontró la pista 1 … junto al archivo CUE"). The cue
 * document's real parent is the source of truth; the name guesses are only a fallback.
 */
object CueBundleLocator {
    private val ozSuffix = Regex("""\s\(Oz \d+\)$""")
    private val unsafeFolderChars = Regex("[\\\\/:*?\"<>|]")

    /** "Game (USA) (Oz 2)" -> "Game (USA)": undoes the rename made by `uniqueFileName`. */
    fun stripOzSuffix(stem: String): String = stem.replace(ozSuffix, "")

    /** Parent of a path-like SAF document id ("primary:Roms/PS1/Game/Game.cue" -> ".../Game"). */
    fun parentDocumentId(documentId: String): String? =
        documentId.substringBeforeLast('/', missingDelimiterValue = "").takeIf { it.isNotBlank() }

    /** Folder names to try, most likely first, as `persist` would have written them. */
    fun folderNameCandidates(cueDisplayName: String, gameTitle: String): List<String> {
        val stem = cueDisplayName.substringBeforeLast('.')
        return listOf(stripOzSuffix(stem), stem, gameTitle)
            .map(::safeFolderName)
            .filter { it.isNotBlank() }
            .distinct()
    }

    /**
     * Folders that may hold the cue's tracks: the cue's real parent first, then [baseDirs] children
     * named by [folderNameCandidates], then [baseDirs] themselves.
     */
    fun bundleFolders(
        context: Context,
        treeUri: Uri,
        cueUri: Uri,
        cueDisplayName: String,
        gameTitle: String,
        baseDirs: List<DocumentFile>,
    ): List<DocumentFile> {
        val realParent = runCatching {
            val parentId = parentDocumentId(DocumentsContract.getDocumentId(cueUri)) ?: return@runCatching null
            DocumentFile.fromTreeUri(context, DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId))
                ?.takeIf { it.isDirectory }
        }.getOrNull()
        val names = folderNameCandidates(cueDisplayName, gameTitle)
        val named = baseDirs.flatMap { base ->
            names.mapNotNull { name -> base.findFile(name)?.takeIf { it.isDirectory } }
        }
        return (listOfNotNull(realParent) + named + baseDirs).distinctBy { it.uri }
    }

    /** Same rule as `PersistentRomLibrary.safeFolderName`, so lookups match what was written. */
    private fun safeFolderName(value: String): String = value
        .replace(unsafeFolderChars, "_")
        .trim().take(80)
}
