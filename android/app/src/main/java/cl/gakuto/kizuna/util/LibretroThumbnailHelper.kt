package cl.gakuto.kizuna.util

import cl.gakuto.kizuna.catalog.RegionNames
import java.net.URLEncoder
import java.util.Locale

/**
 * Pure-JVM helper for building exact Libretro Thumbnails GitHub raw URLs and resilient fallback
 * chains across untagged titles, region suffixes, ": " -> " - " punctuation, and ", The" articles.
 */
object LibretroThumbnailHelper {
    private const val MAX_REGION_URLS = 4
    private val illegalChars = Regex("[&*/:`<>?\\\\|]")
    private val trailingTags = Regex("""\s*(?:\([^)]*\)|\[[^\]]*\])\s*""")
    private val leadingArticle = Regex("""^the\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val arcadeSystems = setOf("arcade", "arcade-fbneo", "fbneo", "mame")

    fun isArcade(systemId: String): Boolean = systemId.trim().lowercase(Locale.ROOT) in arcadeSystems

    private val systemToRepo = mapOf(
        "nes" to "Nintendo_-_Nintendo_Entertainment_System",
        "fds" to "Nintendo_-_Family_Computer_Disk_System",
        "snes" to "Nintendo_-_Super_Nintendo_Entertainment_System",
        "sfc" to "Nintendo_-_Super_Nintendo_Entertainment_System",
        "n64" to "Nintendo_-_Nintendo_64",
        "gb" to "Nintendo_-_Game_Boy",
        "gbc" to "Nintendo_-_Game_Boy_Color",
        "gba" to "Nintendo_-_Game_Boy_Advance",
        "nds" to "Nintendo_-_Nintendo_DS",
        "dsi" to "Nintendo_-_Nintendo_DSi",
        "3ds" to "Nintendo_-_Nintendo_3DS",
        "gc" to "Nintendo_-_GameCube",
        "gamecube" to "Nintendo_-_GameCube",
        "wii" to "Nintendo_-_Wii",
        "genesis" to "Sega_-_Mega_Drive_-_Genesis",
        "md" to "Sega_-_Mega_Drive_-_Genesis",
        "megadrive" to "Sega_-_Mega_Drive_-_Genesis",
        "sms" to "Sega_-_Master_System_-_Mark_III",
        "master-system" to "Sega_-_Master_System_-_Mark_III",
        "gg" to "Sega_-_Game_Gear",
        "game-gear" to "Sega_-_Game_Gear",
        "segacd" to "Sega_-_Mega-CD_-_Sega_CD",
        "sega-cd" to "Sega_-_Mega-CD_-_Sega_CD",
        "sega32x" to "Sega_-_32X",
        "sega-32x" to "Sega_-_32X",
        "saturn" to "Sega_-_Saturn",
        "dc" to "Sega_-_Dreamcast",
        "dreamcast" to "Sega_-_Dreamcast",
        "ps1" to "Sony_-_PlayStation",
        "psx" to "Sony_-_PlayStation",
        "ps2" to "Sony_-_PlayStation_2",
        "psp" to "Sony_-_PlayStation_Portable",
        "arcade" to "FBNeo_-_Arcade_Games",
        "arcade-fbneo" to "FBNeo_-_Arcade_Games",
        "fbneo" to "FBNeo_-_Arcade_Games",
        "mame" to "MAME",
        "neogeo" to "SNK_-_Neo_Geo",
        "ngp" to "SNK_-_Neo_Geo_Pocket",
        "ngpc" to "SNK_-_Neo_Geo_Pocket_Color",
        "pce" to "NEC_-_PC_Engine_-_TurboGrafx_16",
        "pc-engine" to "NEC_-_PC_Engine_-_TurboGrafx_16",
        "pc-engine-cd" to "NEC_-_PC_Engine_CD_-_TurboGrafx-CD",
        "pc-fx" to "NEC_-_PC-FX",
        "atari-2600" to "Atari_-_2600",
        "atari-5200" to "Atari_-_5200",
        "atari-7800" to "Atari_-_7800",
        "atari-jaguar" to "Atari_-_Jaguar",
        "atari-lynx" to "Atari_-_Lynx",
        "colecovision" to "Coleco_-_ColecoVision",
        "commodore-64" to "Commodore_-_64",
        "amiga" to "Commodore_-_Amiga",
        "msx" to "Microsoft_-_MSX",
        "msx2" to "Microsoft_-_MSX2",
        "scummvm" to "ScummVM",
        "n3ds" to "Nintendo_-_Nintendo_3DS",
        "vb" to "Nintendo_-_Virtual_Boy",
        "virtual-boy" to "Nintendo_-_Virtual_Boy",
        "wonderswan" to "Bandai_-_WonderSwan",
        "wonderswan-color" to "Bandai_-_WonderSwan_Color",
    )

    /** Canonical FBNeo/MAME thumbnail stems for untagged classic arcade titles that require region/date suffixes on libretro-thumbnails. */
    private val arcadeCanonicalStems = mapOf(
        "cadillacs and dinosaurs" to listOf(
            "Cadillacs and Dinosaurs (World 930201)",
            "Cadillacs and Dinosaurs (USA 930201)",
            "Cadillacs and Dinosaurs (Japan 930201)",
        ),
        "alien vs. predator" to listOf("Alien vs. Predator (Euro 940520)", "Alien vs. Predator (USA 940520)"),
        "alien vs predator" to listOf("Alien vs. Predator (Euro 940520)", "Alien vs. Predator (USA 940520)"),
        "captain commando" to listOf("Captain Commando (World 911202)", "Captain Commando (USA 910928)"),
        "final fight" to listOf("Final Fight (World, set 1)", "Final Fight (USA, set 1)"),
        "the punisher" to listOf("The Punisher (World 930422)", "The Punisher (USA 930422)"),
        "punisher" to listOf("The Punisher (World 930422)", "The Punisher (USA 930422)"),
        "metal slug" to listOf("Metal Slug - Super Vehicle-001"),
        "metal slug x" to listOf("Metal Slug X - Super Vehicle-001 (NGM-2500 ~ NGH-2500)"),
        "metal slug 3" to listOf("Metal Slug 3 (NGM-2560)"),
        "street fighter ii" to listOf("Street Fighter II - The World Warrior (World 910522)"),
        "street fighter iii 3rd strike" to listOf("Street Fighter III 3rd Strike - Fight for the Future (Euro 990608)"),
        "marvel vs. capcom" to listOf("Marvel Vs. Capcom - Clash of Super Heroes (Euro 980123)", "Marvel Vs. Capcom - Clash of Super Heroes (USA 980123)"),
        "dungeons & dragons shadow over mystara" to listOf("Dungeons & Dragons - Shadow over Mystara (Euro 960619)"),
        "darkstalkers the night warriors" to listOf("Darkstalkers - The Night Warriors (Euro 940705)"),
    )

    private val defaultRegionSuffixes = listOf(
        "(USA)",
        "(USA) (En,Fr)",
        "(USA) (En,Fr) (Rev 1)",
        "(USA) (Rev 1)",
        "(USA, Europe)",
        "(World)",
        "(Japan, USA)",
        "(Europe)",
        "(Japan)",
        "(USA) (En,Fr,Es)",
    )

    fun repoForSystem(systemId: String?): String? {
        val key = systemId.orEmpty().trim().lowercase(Locale.ROOT)
        return systemToRepo[key]
    }

    fun normalizeRepoName(repo: String): String =
        repo.trim().replace(' ', '_')

    fun sanitizeFileStem(name: String): String =
        illegalChars.replace(name.trim(), "_")

    fun buildUrl(repo: String, folder: String, name: String): String {
        val ghRepo = normalizeRepoName(repo)
        val cleanName = sanitizeFileStem(name) + ".png"
        val encodedRepo = encodeSegment(ghRepo, keepParensAndComma = false)
        val encodedFile = encodeSegment(cleanName, keepParensAndComma = true)
        return "https://raw.githubusercontent.com/libretro-thumbnails/$encodedRepo/master/$folder/$encodedFile"
    }

    /**
     * Images of one exact copy inside [folder]: the one named like its file, then the ones of its
     * region. Empty without a [copy], and for arcade sets, whose file names are not titles.
     */
    fun copyUrls(
        repo: String?,
        systemId: String,
        title: String,
        folder: String,
        copy: CoverCopy?,
    ): List<String> {
        if (copy == null || title.isBlank() || isArcade(systemId)) return emptyList()
        val resolvedRepo = repo?.takeIf { it.isNotBlank() }?.let(::normalizeRepoName)
            ?: repoForSystem(systemId)
            ?: return emptyList()
        fun url(stem: String) = buildUrl(resolvedRepo, folder, stem)
        fun untagged(name: String) = trailingTags.replace(name, " ").replace(Regex("""\s+"""), " ").trim()

        val exact = buildList {
            copy.stem?.let { stem ->
                add(url(stem))
                // libretro names discs, never playlists.
                if (copy.isPlaylist && !stem.contains("(Disc ", ignoreCase = true)) add(url("$stem (Disc 1)"))
            }
        }
        val bases = copy.stem?.let { listOf(untagged(it)) } ?: baseTransforms(untagged(title))
        val regionTags = buildList {
            if (copy.regions.size > 1) add(copy.regions.joinToString(", "))
            addAll(copy.regions)
            addAll(copy.regions.mapNotNull(RegionNames::groupOf).filter { it != RegionNames.OTHER })
        }.distinct()
        val sameRegion = regionTags
            .flatMap { tag -> bases.filter { it.isNotBlank() }.map { url("$it ($tag)") } }
            .distinct()
            .filterNot { it in exact }
            .take(MAX_REGION_URLS)
        return (exact + sameRegion).distinct()
    }

    /** Without a [copy] the list is the generic one; with it, the copy's own images lead. */
    fun candidateUrls(
        repo: String?,
        systemId: String,
        title: String,
        folders: List<String> = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps"),
        maxUrls: Int = 14,
        copy: CoverCopy? = null,
    ): List<String> {
        val resolvedRepo = repo?.takeIf { it.isNotBlank() }?.let(::normalizeRepoName)
            ?: repoForSystem(systemId)
            ?: return emptyList()

        val rawTitle = title.trim()
        if (rawTitle.isBlank()) return emptyList()

        val stems = buildCandidateStems(rawTitle, systemId)
        val urls = LinkedHashSet<String>(maxUrls)
        val boxFolder = folders.firstOrNull() ?: "Named_Boxarts"

        // First try primary stems across Boxarts (highest probability matches)
        for (stem in stems) {
            urls += buildUrl(resolvedRepo, boxFolder, stem)
            if (urls.size >= maxUrls - 2) break
        }
        // Fallback across secondary folders (Titles / Snaps) with top 2 stems
        val topStems = stems.take(2)
        for (folder in folders.drop(1)) {
            for (stem in topStems) {
                urls += buildUrl(resolvedRepo, folder, stem)
                if (urls.size >= maxUrls) break
            }
            if (urls.size >= maxUrls) break
        }
        val own = copyUrls(resolvedRepo, systemId, rawTitle, boxFolder, copy)
        if (own.isEmpty()) return urls.toList()
        // Outside the cap: for PSP the exact screenshot is often the only image there is.
        val exactSecondary = copy?.stem?.let { stem ->
            folders.drop(1).map { folder -> buildUrl(resolvedRepo, folder, stem) }
        }.orEmpty()
        val (primary, secondary) = urls.partition { "/master/$boxFolder/" in it }
        return (own + primary + exactSecondary + secondary).distinct()
    }

    /** Punctuation and leading-article variants of one title, most likely first. */
    private fun baseTransforms(input: String): List<String> {
        val variants = LinkedHashSet<String>()
        val colonToDash = input.replace(Regex("""\s*:\s*"""), " - ").trim()
        variants += colonToDash
        if (colonToDash != input) variants += input
        // Handle leading "The X..." -> "X, The..." and "The X - Sub" -> "X, The - Sub"
        val dashParts = colonToDash.split(" - ", limit = 2)
        val m = leadingArticle.find(dashParts[0].trim())
        if (m != null) {
            val moved = "${m.groupValues[1]}, The"
            variants += if (dashParts.size == 2) "$moved - ${dashParts[1]}" else moved
        }
        return variants.toList()
    }

    private fun buildCandidateStems(rawTitle: String, systemId: String): List<String> {
        val out = LinkedHashSet<String>()
        val hasParenTags = '(' in rawTitle || '[' in rawTitle
        val sys = systemId.trim().lowercase(Locale.ROOT)
        val isArcade = isArcade(sys)

        if (hasParenTags) {
            out.addAll(baseTransforms(rawTitle))
            val stripped = trailingTags.replace(rawTitle, " ").replace(Regex("""\s+"""), " ").trim()
            if (stripped.isNotBlank() && !isArcade) {
                val strippedVariants = baseTransforms(stripped)
                for (stem in strippedVariants.take(2)) {
                    for (suffix in listOf("(USA)", "(USA, Europe)", "(World)")) {
                        out += "$stem $suffix"
                    }
                }
            }
        } else {
            val transforms = baseTransforms(rawTitle)
            if (!isArcade) {
                val suffixes = when (sys) {
                    "ps1", "psx" -> listOf("(USA)", "(USA) (Disc 1)", "(USA) (En,Fr,Es)", "(USA, Europe)", "(Europe)", "(Europe) (En,Fr,De,Es,It)", "(Japan)", "(World)")
                    else -> defaultRegionSuffixes
                }
                for (suffix in suffixes) {
                    for (stem in transforms) {
                        out += "$stem $suffix"
                    }
                }
            } else {
                // Arcade FBNeo/MAME titles on libretro-thumbnails require canonical region/date stems
                val normKey = rawTitle.lowercase(Locale.ROOT).replace(Regex("""[:\-]+"""), " ").replace(Regex("""\s+"""), " ").trim()
                arcadeCanonicalStems[normKey]?.let { out.addAll(it) }
                for (suffix in listOf("(World)", "(USA)", "(Euro)", "(Japan)")) {
                    for (stem in transforms.take(1)) {
                        out += "$stem $suffix"
                    }
                }
            }
            out.addAll(transforms)
        }
        return out.toList()
    }

    private fun encodeSegment(value: String, keepParensAndComma: Boolean): String {
        val encoded = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        return if (!keepParensAndComma) {
            encoded.replace("%2D", "-").replace("%5F", "_")
        } else {
            encoded
                .replace("%28", "(")
                .replace("%29", ")")
                .replace("%2C", ",")
                .replace("%27", "'")
                .replace("%21", "!")
        }
    }
}
