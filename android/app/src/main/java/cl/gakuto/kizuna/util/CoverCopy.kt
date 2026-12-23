package cl.gakuto.kizuna.util

import cl.gakuto.kizuna.catalog.RegionNames
import cl.gakuto.kizuna.launch.CueBundleLocator
import java.net.URLDecoder

/**
 * The exact copy of a game, as far as its cover is concerned: the name its file carries in the
 * preservation sets (which is also how libretro names its images) and the regions it states.
 */
data class CoverCopy(
    /** File name without extension, tags included; null when only the region is known. */
    val stem: String?,
    /** Regions of the copy. "World" is left out: it says nothing about which cover to prefer. */
    val regions: List<String>,
    val isPlaylist: Boolean = false,
) {
    companion object {
        private val EXTENSION = Regex("""\.[A-Za-z0-9]{1,4}$""")
        private val TAG = Regex("""\([^()]+\)""")

        /** A name without tags in parentheses identifies no copy in particular. */
        fun fromFileName(fileName: String?, catalogRegion: String? = null): CoverCopy? {
            val name = fileName.orEmpty().trim().substringAfterLast('/').substringAfterLast('\\')
            return fromStem(
                stem = CueBundleLocator.stripOzSuffix(EXTENSION.replace(name, "").trim()),
                isPlaylist = name.endsWith(".m3u", ignoreCase = true),
                catalogRegion = catalogRegion,
            )
        }

        /** Same, for a title that still carries its tags: "Tekken 3 (Europe)". */
        fun fromTitle(title: String): CoverCopy? = fromStem(title.trim(), isPlaylist = false, catalogRegion = null)

        fun fromRegion(region: String?): CoverCopy? =
            concrete(RegionNames.fromText(region.orEmpty())).takeIf { it.isNotEmpty() }?.let { CoverCopy(null, it) }

        fun fromContentUri(contentUri: String?, catalogRegion: String? = null): CoverCopy? =
            fromFileName(fileNameOf(contentUri), catalogRegion)

        /** A catalog row: its file name, and the region of the row when the name states none. */
        fun of(fileName: String?, catalogRegion: String?): CoverCopy? =
            fromFileName(fileName, catalogRegion) ?: fromRegion(catalogRegion)

        /** Display name inside a path-like content or file URI; null when the URI carries none. */
        private fun fileNameOf(contentUri: String?): String? {
            val raw = contentUri?.substringBefore('?')?.takeIf { it.isNotBlank() } ?: return null
            // URLDecoder is for forms and would read "+" as a space.
            val path = try {
                URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
            } catch (_: IllegalArgumentException) {
                return null
            }
            return path.substringAfterLast('/').substringAfterLast(':')
        }

        private fun fromStem(stem: String, isPlaylist: Boolean, catalogRegion: String?): CoverCopy? {
            if (!TAG.containsMatchIn(stem)) return null
            val named = RegionNames.fromFileName(stem)
            val regions = named.ifEmpty { RegionNames.fromText(catalogRegion.orEmpty()) }
            return CoverCopy(stem, concrete(regions), isPlaylist)
        }

        private fun concrete(regions: List<String>) = regions.filter { it != RegionNames.WORLD }
    }
}
