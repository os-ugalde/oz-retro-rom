package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.data.EngineMode
import cl.gakuto.kizuna.launch.ExternalEntryChooser.Choice
import cl.gakuto.kizuna.launch.ExternalEntryChooser.Disc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalEntryChooserTest {
    private val noM3u = setOf("iso", "chd", "cso", "gz", "bin")
    private fun disc(n: Int, index: Int, name: String = "Game (Disc $n).chd") = Disc(index, "Disco $n", name)

    @Test fun firstDiscPicksLowestNumberWhenListIsOutOfOrder() {
        assertEquals(1, ExternalEntryChooser.firstDisc(listOf(disc(2, 1), disc(1, 2)))?.let { it.label.last().digitToInt() })
    }

    @Test fun equalDiscNumbersKeepListOrder() {
        val a = disc(1, 1, "A.chd")
        val b = disc(1, 2, "B.chd")
        assertEquals("A.chd", ExternalEntryChooser.firstDisc(listOf(b, a))?.name)
    }

    @Test fun emptyListHasNoFirstDiscAndKeepsThePlaylist() {
        assertNull(ExternalEntryChooser.firstDisc(emptyList()))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps1", "g.m3u", EngineMode.AUTO, noM3u, emptyList()))
    }

    @Test fun playlistOpensFirstDiscWhenEmulatorReadsNoPlaylists() {
        val choice = ExternalEntryChooser.choose("ps1", "g.m3u", EngineMode.AUTO, noM3u, listOf(disc(2, 1), disc(1, 2)))
        assertEquals(Choice.OpenDisc(disc(1, 2)), choice)
    }

    @Test fun playlistIsKeptWhenEmulatorReadsPlaylistsOrRetroArchIsChosen() {
        val discs = listOf(disc(1, 1))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps1", "g.m3u", EngineMode.AUTO, noM3u + "m3u", discs))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps1", "g.m3u", EngineMode.RETROARCH, noM3u, discs))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps1", "g.m3u", EngineMode.AUTO, null, discs))
    }

    @Test fun ps2CueAlwaysGoesToItsBinTrack() {
        assertEquals(Choice.CueTrack(null), ExternalEntryChooser.choose("ps2", "g.cue", EngineMode.EXTERNAL, noM3u, emptyList()))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps2", "g.cue", EngineMode.RETROARCH, noM3u, emptyList()))
        assertEquals(Choice.Keep, ExternalEntryChooser.choose("ps1", "g.cue", EngineMode.AUTO, noM3u, emptyList()))
    }

    @Test fun ps2PlaylistWhoseFirstDiscIsCueUsesItsTrack() {
        val cue = disc(1, 1, "Game (Disc 1).cue")
        assertEquals(Choice.CueTrack(cue), ExternalEntryChooser.choose("ps2", "g.m3u", EngineMode.AUTO, noM3u, listOf(cue)))
    }

    @Test fun gzBlockedWithoutReadyExternalEmulator() {
        assertTrue(ExternalEntryChooser.blocksGz("ps2", "juego.iso.gz", EngineMode.AUTO, externalReady = false))
        assertTrue(ExternalEntryChooser.blocksGz("ps2", "JUEGO.GZ", EngineMode.EXTERNAL, externalReady = false))
    }

    @Test fun gzOpensWhenExternalReadyUnlessRetroArchIsForced() {
        for (mode in listOf(EngineMode.AUTO, EngineMode.EXTERNAL, EngineMode.ASK)) {
            assertFalse(ExternalEntryChooser.blocksGz("ps2", "juego.iso.gz", mode, externalReady = true))
        }
        assertTrue(ExternalEntryChooser.blocksGz("ps2", "juego.iso.gz", EngineMode.RETROARCH, externalReady = true))
    }

    @Test fun otherFilesKeepTodaysPath() {
        assertFalse(ExternalEntryChooser.blocksGz("ps2", "juego.iso", EngineMode.AUTO, false))
        assertFalse(ExternalEntryChooser.blocksGz("ps2", "juego", EngineMode.AUTO, false))
        assertFalse(ExternalEntryChooser.blocksGz("ps2", "", EngineMode.AUTO, false))
        assertFalse(ExternalEntryChooser.blocksGz("ps1", "juego.gz", EngineMode.AUTO, false))
    }

    @Test fun askDialogOffersEveryReadyPs2Emulator() {
        val apps = EmulatorProfiles.forSystem("ps2")!!.externalApps
        val both = ExternalEntryChooser.readyApps(apps, "iso") { it.name == "ARMSX2" || it.name == "NetherSX2" }
        assertEquals(listOf("ARMSX2", "NetherSX2"), both.map { it.name })
        val onlyNether = ExternalEntryChooser.readyApps(apps, "ISO") { it.name == "NetherSX2" }
        assertEquals(listOf("NetherSX2"), onlyNether.map { it.name })
        assertEquals(emptyList<String>(), ExternalEntryChooser.readyApps(apps, "iso") { false }.map { it.name })
    }

    @Test fun retroArchFormatBlockStopsUnsupportedFormatBeforeOpening() {
        val exts = EmulatorProfiles.forSystem("3ds")!!.acceptedExtensions
        assertTrue(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.RETROARCH, externalReady = false, prefersExternal = true, exts))
        assertTrue(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.AUTO, externalReady = false, prefersExternal = true, exts))
        assertTrue(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.AUTO, externalReady = true, prefersExternal = false, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.AUTO, externalReady = true, prefersExternal = true, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.EXTERNAL, externalReady = false, prefersExternal = true, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.ASK, externalReady = false, prefersExternal = true, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego.3ds", EngineMode.RETROARCH, externalReady = false, prefersExternal = false, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego", EngineMode.RETROARCH, externalReady = false, prefersExternal = false, exts))
        assertFalse(ExternalEntryChooser.retroArchFormatBlock("Juego.cia", EngineMode.RETROARCH, externalReady = false, prefersExternal = false, null))
    }
}
