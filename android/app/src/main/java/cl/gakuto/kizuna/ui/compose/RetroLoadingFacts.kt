package cl.gakuto.kizuna.ui.compose

import java.util.Locale

/** How a console's games physically shipped — drives the loading animation (disc vs cartridge). */
enum class RetroMediaKind { DISC, CARTRIDGE }

/**
 * Static, offline content for the launch screen's rotating "¿Sabías que…?" cards.
 *
 * Every console fact here is a widely documented hardware/release fact (no scores, no sales
 * guesses beyond published totals). Keep each line short enough for two lines on a phone.
 * Consoles without an entry simply show no console facts — never a made-up one.
 */
object RetroLoadingFacts {

    private val DISC_SYSTEMS = setOf(
        "ps1", "psx", "ps2", "psp", "saturn", "dc", "dreamcast", "segacd", "sega-cd",
        "pc-engine-cd", "pc-fx", "gc", "gamecube", "wii", "wiiu", "n64dd", "fds", "3do", "ps3", "ps4",
    )

    fun mediaKind(systemId: String): RetroMediaKind =
        if (normalize(systemId) in DISC_SYSTEMS) RetroMediaKind.DISC else RetroMediaKind.CARTRIDGE

    /** Real OZ features only (overlay pill, save slots, shader cycling, gamepad tabs). */
    val OZ_TIPS: List<String> = listOf(
        "En partida, abre la píldora flotante de OZ para guardar o cargar en 4 slots.",
        "Desde la píldora flotante puedes pasar al shader siguiente o al anterior.",
        "Para volver a OZ sin perder el avance, guarda en un slot y elige \"Salir a Oz\".",
        "En OZ, L1 y R1 cambian de sección; L2 y R2 cambian de pestaña.",
    )

    private val ARCADE = listOf(
        "Placas como la CPS-2 de Capcom y la Neo Geo MVS tenían hardware dedicado a mover muchos sprites a la vez.",
        "Un mueble Neo Geo MVS podía llevar hasta 6 juegos y el jugador elegía cuál jugar.",
        "La CPS-2 cifraba sus juegos para dificultar las copias piratas.",
    )
    private val PS1 = listOf(
        "PlayStation salió en Japón en 1994 y popularizó el CD-ROM en las consolas.",
        "PlayStation vendió más de 102 millones de consolas.",
        "Una memory card de PlayStation guardaba 128 KB, divididos en 15 bloques.",
        "El DualShock, con dos sticks y vibración, llegó en 1997.",
    )
    private val GENESIS = listOf(
        "Se llamó Mega Drive en Japón y Europa, y Genesis en Norteamérica.",
        "Combinaba un Motorola 68000 con el chip de sonido FM Yamaha YM2612.",
        "Un Zilog Z80 manejaba el sonido y permitía correr juegos de Master System con un adaptador.",
        "Sonic the Hedgehog (1991) se volvió la mascota de Sega en esta consola.",
    )
    private val DREAMCAST = listOf(
        "Dreamcast salió en Japón en 1998 y fue la última consola de Sega.",
        "Traía módem de serie para jugar en línea.",
        "La tarjeta de memoria VMU tenía su propia pantalla y botones.",
        "Sus juegos venían en discos GD-ROM de cerca de 1 GB.",
    )
    private val GAMECUBE = listOf(
        "GameCube salió en 2001 y usaba mini discos de 8 cm y 1,5 GB.",
        "Su procesador era un PowerPC de IBM llamado Gekko.",
        "Con el Game Boy Player se podían jugar juegos de Game Boy Advance en la TV.",
    )
    private val SEGA_CD = listOf(
        "Sega CD (Mega-CD en Japón y Europa) era un accesorio que daba lectura de CD a la Mega Drive.",
        "Su espacio en CD permitió juegos con video real, como Night Trap.",
    )
    private val SEGA_32X = listOf(
        "El 32X se conectaba encima de la Genesis para llevarla a 32 bits.",
        "Usaba dos procesadores Hitachi SH-2, los mismos de Sega Saturn.",
    )
    private val PCE = listOf(
        "PC Engine (TurboGrafx-16 en Norteamérica) es de NEC y Hudson Soft; salió en Japón en 1987.",
        "Sus juegos venían en HuCards, tarjetas del tamaño de una tarjeta de crédito.",
    )
    private val ATARI_2600 = listOf(
        "Atari 2600 salió en 1977.",
        "Tenía solo 128 bytes de RAM.",
    )
    private val NGP = listOf(
        "Neo Geo Pocket Color es de SNK, la empresa detrás de Neo Geo y The King of Fighters.",
        "Su palanca con microinterruptores era muy precisa para juegos de pelea.",
    )

    private val WSC = listOf(
        "WonderSwan Color salió en Japón en 2000 y lee los juegos de la WonderSwan original.",
        "Final Fantasy y Final Fantasy II tuvieron versiones mejoradas en WonderSwan Color.",
        "WonderSwan Color solo se vendió en Japón.",
    )
    private val C64 = listOf(
        "Commodore 64 salió en 1982 y es el computador de un solo modelo más vendido de la historia.",
        "Su chip de sonido SID sigue siendo famoso en la música chiptune.",
        "Tenía 64 KB de RAM, de ahí su nombre.",
    )

    private val CONSOLE_FACTS: Map<String, List<String>> = mapOf(
        "nes" to listOf(
            "Famicom salió en Japón en 1983; en occidente llegó como NES en 1985.",
            "El chip 10NES bloqueaba los cartuchos sin licencia de Nintendo.",
            "Muchos cartuchos traían chips extra, como el MMC3, para tener más memoria y efectos.",
            "NES mostraba como máximo 8 sprites por línea; por eso algunos parpadean.",
        ),
        "fds" to listOf(
            "Famicom Disk System usaba disquetes y solo salió en Japón.",
            "The Legend of Zelda salió primero en Famicom Disk System, en 1986.",
        ),
        "snes" to listOf(
            "Super Famicom salió en Japón en 1990 y en Norteamérica en 1991.",
            "El Modo 7 rota y escala un fondo: así se ven las pistas de F-Zero y Super Mario Kart.",
            "Algunos cartuchos traían un chip propio, como el Super FX de Star Fox.",
            "Su chip de sonido SPC700 fue diseñado por Ken Kutaragi, luego creador de PlayStation.",
            "Vendió unos 49 millones de consolas.",
        ),
        "n64" to listOf(
            "Nintendo 64 salió en 1996 en Japón y Norteamérica.",
            "Su control popularizó el stick analógico, y el Rumble Pak sumó la vibración.",
            "El Expansion Pak agregaba 4 MB de RAM; Donkey Kong 64 y Majora's Mask lo necesitaban.",
            "Traía 4 puertos de control de fábrica.",
        ),
        "n64dd" to listOf(
            "El 64DD fue un lector de discos magnéticos para Nintendo 64 que solo salió en Japón.",
        ),
        "gb" to listOf(
            "Game Boy salió en 1989 y su pantalla mostraba 4 tonos.",
            "En occidente, Tetris venía incluido con la consola.",
            "Funcionaba con 4 pilas AA.",
        ),
        "gbc" to listOf(
            "Game Boy Color salió en 1998 y también lee casi todos los juegos de Game Boy.",
            "Tenía un puerto infrarrojo para comunicarse con otra consola.",
        ),
        "gba" to listOf(
            "Game Boy Advance salió en 2001 y lee juegos de Game Boy y Game Boy Color.",
            "Usaba un procesador ARM7 de 32 bits.",
            "La pantalla del primer modelo no tenía luz propia.",
            "El modelo SP de 2003 trajo pantalla iluminada y batería recargable.",
        ),
        "nds" to listOf(
            "Nintendo DS salió en 2004 con dos pantallas; la de abajo es táctil.",
            "Vendió más de 154 millones de unidades.",
            "Traía micrófono, que algunos juegos usaban para soplar o hablar.",
        ),
        "dsi" to listOf(
            "Nintendo DSi sumó dos cámaras y la tienda digital DSiWare.",
        ),
        "3ds" to listOf(
            "Nintendo 3DS salió en 2011.",
            "Muestra 3D sin lentes gracias a una pantalla con barrera de paralaje.",
        ),
        "virtual-boy" to listOf(
            "Virtual Boy salió en 1995 y mostraba gráficos en rojo y negro con efecto 3D.",
            "Fue diseñado por Gunpei Yokoi, el creador de Game Boy.",
        ),
        "gc" to GAMECUBE,
        "gamecube" to GAMECUBE,
        "wii" to listOf(
            "Wii salió en 2006 y vendió más de 101 millones de consolas.",
            "Los primeros modelos de Wii leen discos de GameCube.",
        ),
        "ps1" to PS1,
        "psx" to PS1,
        "ps2" to listOf(
            "PlayStation 2 salió en Japón en 2000.",
            "Es la consola más vendida de la historia, con más de 155 millones de unidades.",
            "Lee juegos de la primera PlayStation.",
            "También funcionaba como reproductor de DVD.",
        ),
        "psp" to listOf(
            "PSP salió en Japón en 2004.",
            "Sus juegos venían en discos UMD de hasta 1,8 GB.",
            "Su pantalla panorámica era de 4,3 pulgadas.",
        ),
        "genesis" to GENESIS,
        "md" to GENESIS,
        "master-system" to listOf(
            "Master System salió en occidente en 1986; en Brasil se siguió vendiendo durante décadas.",
            "Algunos modelos traían juegos en memoria, como Alex Kidd in Miracle World.",
        ),
        "sms" to listOf(
            "Master System salió en occidente en 1986; en Brasil se siguió vendiendo durante décadas.",
            "Algunos modelos traían juegos en memoria, como Alex Kidd in Miracle World.",
        ),
        "game-gear" to listOf(
            "Game Gear salió en 1990 con pantalla a color iluminada.",
            "Usaba 6 pilas AA, que duraban pocas horas.",
        ),
        "gg" to listOf(
            "Game Gear salió en 1990 con pantalla a color iluminada.",
            "Usaba 6 pilas AA, que duraban pocas horas.",
        ),
        "segacd" to SEGA_CD,
        "sega-cd" to SEGA_CD,
        "sega32x" to SEGA_32X,
        "sega-32x" to SEGA_32X,
        "saturn" to listOf(
            "Sega Saturn salió en Japón en 1994 con dos procesadores Hitachi SH-2.",
            "En Japón le fue mucho mejor que en occidente.",
            "Algunos juegos usaban cartuchos de RAM extra de 1 MB o 4 MB.",
        ),
        "dc" to DREAMCAST,
        "dreamcast" to DREAMCAST,
        "pce" to PCE,
        "pc-engine" to PCE,
        "pc-engine-cd" to listOf(
            "El CD-ROM² de PC Engine salió en 1988: de los primeros lectores de CD en una consola.",
        ),
        "pc-fx" to listOf(
            "PC-FX de NEC salió en 1994 como sucesora de PC Engine y solo se vendió en Japón.",
        ),
        "ngp" to NGP,
        "ngpc" to NGP,
        "wonderswan" to listOf(
            "WonderSwan fue diseñada por Gunpei Yokoi, el creador de Game Boy.",
            "Se podía jugar en vertical u horizontal.",
            "Funcionaba con una sola pila AA.",
        ),
        "atari-lynx" to listOf(
            "Atari Lynx salió en 1989 y fue la primera portátil con pantalla a color.",
            "Se podía dar vuelta para jugar con la mano izquierda.",
        ),
        "2600" to ATARI_2600,
        "atari-2600" to ATARI_2600,
        "5200" to listOf("Atari 5200 salió en 1982 y su control traía teclado numérico."),
        "atari-5200" to listOf("Atari 5200 salió en 1982 y su control traía teclado numérico."),
        "7800" to listOf("Atari 7800 salió en 1986 y lee casi todos los juegos de Atari 2600."),
        "atari-7800" to listOf("Atari 7800 salió en 1986 y lee casi todos los juegos de Atari 2600."),
        "atari-jaguar" to listOf(
            "Atari Jaguar salió en 1993 y se promocionó como la primera consola de 64 bits.",
            "Su control tenía teclado numérico con plantillas distintas para cada juego.",
        ),
        "arcade" to ARCADE,
        "fbneo" to ARCADE,
        "arcade-fbneo" to ARCADE,
        "mame" to ARCADE,
        "msx" to listOf(
            "MSX fue un estándar de computador de 1983 impulsado por Microsoft y ASCII.",
            "Metal Gear debutó en MSX2 en 1987.",
        ),
        "wonderswan-color" to WSC,
        "wsc" to WSC,
        "colecovision" to listOf(
            "ColecoVision salió en 1982 y traía Donkey Kong incluido.",
            "Con un módulo extra podía usar cartuchos de Atari 2600.",
        ),
        "commodore-64" to C64,
        "c64" to C64,
        "amiga" to listOf(
            "Amiga salió en 1985 con chips dedicados a gráficos y sonido.",
            "El Amiga 500, de 1987, fue el modelo más popular.",
        ),
        "pokemon-mini" to listOf(
            "Pokémon mini salió en 2001 y es la consola de cartuchos más pequeña de Nintendo.",
            "Traía vibración, sensor de golpes y puerto infrarrojo en la propia consola.",
        ),
        "neogeo" to listOf(
            "Neo Geo AES era la versión casera de la placa arcade MVS: los mismos juegos, sin recortes.",
            "Sus cartuchos estaban entre los más grandes y caros de su época.",
        ),
        "intellivision" to listOf(
            "Intellivision, de Mattel, salió en 1979; su control tenía un disco de 16 direcciones.",
        ),
        "3do" to listOf(
            "3DO salió en 1993 con juegos en CD.",
            "No era de una sola marca: Panasonic, Goldstar y Sanyo fabricaron sus propios modelos.",
        ),
        "ps3" to listOf(
            "PlayStation 3 salió en 2006 con lector Blu-ray.",
            "Usaba el procesador Cell, creado por Sony, Toshiba e IBM.",
        ),
        "ps4" to listOf(
            "PlayStation 4 salió en 2013 y vendió más de 117 millones de consolas.",
        ),
        "psvita" to listOf(
            "PS Vita salió en Japón en 2011; el primer modelo tenía pantalla OLED de 5 pulgadas.",
            "Además de la pantalla táctil, tenía un panel táctil en la parte trasera.",
        ),
        "switch" to listOf(
            "Nintendo Switch salió en 2017 y se juega en la TV o como portátil.",
            "Sus juegos vienen en tarjetas de cartucho.",
        ),
        "wiiu" to listOf(
            "Wii U salió en 2012; su control traía una pantalla táctil de 6,2 pulgadas.",
            "Wii U lee discos de Wii.",
        ),
        "scummvm" to listOf(
            "ScummVM recrea el motor SCUMM de LucasArts, nacido con Maniac Mansion en 1987.",
        ),
    )

    /** Keys without dashes ("atarilynx" → "atari-lynx"), so Hub and Android ids both match. */
    private val COMPACT_KEYS: Map<String, String> = CONSOLE_FACTS.keys.associateBy { it.replace("-", "") }

    fun consoleFacts(systemId: String): List<String> {
        val key = normalize(systemId)
        return CONSOLE_FACTS[key]
            ?: COMPACT_KEYS[key.replace("-", "").replace("_", "")]?.let { CONSOLE_FACTS[it] }
            ?: emptyList()
    }

    /** For the review document and tests. */
    fun allConsoleFacts(): Map<String, List<String>> = CONSOLE_FACTS

    private fun normalize(systemId: String) = systemId.trim().lowercase(Locale.ROOT)
}
