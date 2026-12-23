package cl.gakuto.kizuna.catalog

import java.util.Locale

/** The one list of release regions OZ knows, and the broad group each one belongs to. */
object RegionNames {
    const val USA = "USA"
    const val EUROPE = "Europe"
    const val JAPAN = "Japan"
    const val WORLD = "World"
    const val ASIA = "Asia"
    const val OTHER = "Other"

    private val GROUPS: Map<String, List<String>> = linkedMapOf(
        USA to listOf(USA),
        EUROPE to listOf(
            EUROPE, "Spain", "France", "Germany", "Italy", "United Kingdom", "UK", "Netherlands",
            "Portugal", "Sweden", "Norway", "Denmark", "Finland", "Scandinavia", "Poland", "Russia",
            "Greece", "Belgium", "Austria", "Switzerland",
        ),
        JAPAN to listOf(JAPAN),
        WORLD to listOf(WORLD),
        ASIA to listOf(ASIA, "Korea", "Taiwan", "China", "Hong Kong"),
        OTHER to listOf("Australia", "Brazil", "Canada", "Mexico", "Latin America", "India", "South Africa"),
    )
    private val BY_KEY: Map<String, String> = GROUPS.values.flatten().associateBy { it.lowercase(Locale.ROOT) }
    private val GROUP_OF: Map<String, String> = GROUPS
        .flatMap { (group, names) -> names.map { it.lowercase(Locale.ROOT) to group } }
        .toMap()
    private val TAG = Regex("""\(([^()]*)\)""")
    private val WORDS = Regex(
        BY_KEY.keys.sortedByDescending(String::length).joinToString("|", """\b(?:""", """)\b""") { Regex.escape(it) },
        RegexOption.IGNORE_CASE,
    )

    /** Every name of one group, in lower case. */
    fun namesIn(group: String): List<String> = GROUPS[group].orEmpty().map { it.lowercase(Locale.ROOT) }

    /**
     * Regions of the first tag made entirely of region names, so "(En,Fr)" or "(Demo)" never
     * count. Empty when the name states none.
     */
    fun fromFileName(name: String): List<String> = TAG.findAll(name)
        .map { tag -> tag.groupValues[1].split(',').map(::nameOf) }
        .firstOrNull { parts -> parts.all { it != null } }
        ?.filterNotNull()
        ?.distinct()
        .orEmpty()

    /** Regions named as whole words anywhere in a short label such as a catalog edition. */
    fun fromText(text: String): List<String> = WORDS.findAll(text).mapNotNull { nameOf(it.value) }.distinct().toList()

    /** Group of "Germany" or "Spain, Portugal"; null when unknown or when the list mixes groups. */
    fun groupOf(region: String): String? = region.split(',')
        .map { GROUP_OF[it.trim().lowercase(Locale.ROOT)] }
        .distinct()
        .singleOrNull()

    private fun nameOf(value: String): String? = BY_KEY[value.trim().lowercase(Locale.ROOT)]
}
