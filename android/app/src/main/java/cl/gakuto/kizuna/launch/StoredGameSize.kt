package cl.gakuto.kizuna.launch

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import cl.gakuto.kizuna.data.AuthorizedSource
import java.util.Locale

/**
 * Pure formatting and helper methods for a game's size/format label on the detail screen.
 */
object StoredGameSize {
    data class Info(val displayName: String, val sizeBytes: Long)

    fun read(resolver: ContentResolver, uri: Uri): Info? = runCatching {
        var name = ""
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = c.getString(nameIdx).orEmpty()
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
            }
        }
        Info(displayName = name, sizeBytes = size)
    }.getOrNull()

    /**
     * Label of a game not on the phone yet: "1.0 GB · RVZ". The size only appears when the
     * remembered source knows it exactly: a magnet or a direct file link with a size. An Internet
     * Archive item page ("/details/") reports the size of the whole item, never of one game, so it
     * shows the format alone; no format and no exact size is "Tamaño sin datos".
     */
    fun beforeDownload(
        virtualExtension: String,
        source: AuthorizedSource?,
        sizeText: (Long) -> String?,
    ): String {
        val format = virtualExtension.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
        val size = source?.takeIf(::hasExactSize)?.expectedSize?.let(sizeText)
        return listOfNotNull(size, format).joinToString(" · ").ifBlank { "Tamaño sin datos" }
    }

    private fun hasExactSize(source: AuthorizedSource): Boolean = source.expectedSize > 0L && when {
        source.isMagnet -> true
        source.isHttp -> !source.value.contains("archive.org/details/", ignoreCase = true)
        else -> false
    }

    /** "669.3 MB · CUE"; whichever half is unknown is left out, and null when both are. */
    fun label(info: Info, sizeText: (Long) -> String?): String? {
        val format = info.displayName.substringAfterLast('.', "")
            .takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) }
            ?.uppercase(Locale.ROOT)
        val size = info.sizeBytes.takeIf { it > 0L }?.let(sizeText)
        return listOfNotNull(size, format).joinToString(" · ").ifBlank { null }
    }

    fun formatBytesCompact(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
        else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
