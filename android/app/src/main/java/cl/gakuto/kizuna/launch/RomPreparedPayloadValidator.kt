package cl.gakuto.kizuna.launch

import java.io.File

/**
 * Validates the shape of the final payload before it reaches native emulator code.
 *
 * Binary ROMs must be large enough not to be bridge descriptors or truncated downloads. An M3U
 * playlist is intentionally tiny, so it is validated by structure and by checking every sibling
 * disc instead of applying the binary-size threshold to the playlist itself.
 */
object RomPreparedPayloadValidator {
    fun validate(file: File, systemId: String? = null) {
        when {
            file.extension.equals("m3u", ignoreCase = true) -> validateMultiDiscPlaylist(file, systemId)
            file.extension.equals("cue", ignoreCase = true) -> validateCueDescriptor(file, systemId)
            else -> {
                require(RomPayloadPolicy.isPlausibleSize(systemId, file.length(), file.extension)) {
                    "El archivo preparado está vacío o incompleto."
                }
            }
        }
    }

    private fun validateCueDescriptor(cueFile: File, systemId: String?) {
        require(cueFile.length() in 1..MAX_PLAYLIST_BYTES) {
            "El descriptor CUE está vacío o tiene un tamaño inválido."
        }
        val trackNames = RomArchivePreparer.parseCueReferencedFiles(cueFile.readText(Charsets.UTF_8))
        require(trackNames.isNotEmpty()) {
            "El descriptor CUE no referencia ninguna pista de datos."
        }
        val folder = cueFile.parentFile
            ?: error("El descriptor CUE no tiene una carpeta de trabajo válida.")
        trackNames.forEachIndexed { index, trackName ->
            require(isSafeSiblingName(trackName)) {
                "La pista ${index + 1} referenciada por el CUE no es un nombre relativo seguro."
            }
            val track = File(folder, trackName)
            require(track.isFile && track.canRead()) {
                "No se encontró la pista ${index + 1} ($trackName) junto al archivo CUE."
            }
            require(RomPayloadPolicy.isPlausibleSize(systemId, track.length(), track.extension)) {
                "La pista ${index + 1} ($trackName) está vacía o incompleta."
            }
        }
    }

    private fun validateMultiDiscPlaylist(playlist: File, systemId: String?) {
        require(playlist.length() in 1..MAX_PLAYLIST_BYTES) {
            "La lista multidisco está vacía o tiene un tamaño inválido."
        }
        val discNames = playlist.useLines { lines ->
            lines.map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith('#') }
                .toList()
        }
        require(discNames.size >= 2) {
            "La lista multidisco no contiene al menos dos discos."
        }
        require(discNames.distinct().size == discNames.size) {
            "La lista multidisco contiene discos duplicados."
        }

        val folder = playlist.parentFile
            ?: error("La lista multidisco no tiene una carpeta de trabajo válida.")
        discNames.forEachIndexed { index, discName ->
            require(isSafeSiblingName(discName)) {
                "La entrada ${index + 1} de la lista multidisco no es un nombre relativo seguro."
            }
            val disc = File(folder, discName)
            require(disc.isFile && disc.canRead()) {
                "No se encontró el disco ${index + 1} junto a la lista multidisco."
            }
            require(RomPayloadPolicy.isPlausibleSize(systemId, disc.length(), disc.extension)) {
                "El disco ${index + 1} está vacío o incompleto."
            }
        }
    }

    private fun isSafeSiblingName(value: String): Boolean =
        value.isNotBlank() &&
            !File(value).isAbsolute &&
            '/' !in value &&
            '\\' !in value &&
            ':' !in value &&
            value != "." &&
            value != ".."

    private const val MAX_PLAYLIST_BYTES = 64L * 1_024L
}
