package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CueBundleLocatorTest {
    @Test fun undoesTheOzRename() {
        assertEquals(
            "Dance Dance Revolution - Disney Mix (USA)",
            CueBundleLocator.stripOzSuffix("Dance Dance Revolution - Disney Mix (USA) (Oz 2)"),
        )
        assertEquals("Game (USA)", CueBundleLocator.stripOzSuffix("Game (USA) (Oz 1796585580853)"))
    }

    @Test fun leavesRealTitlesAlone() =
        assertEquals("Wizard of Oz (USA)", CueBundleLocator.stripOzSuffix("Wizard of Oz (USA)"))

    @Test fun disneyMixLooksInTheOriginalFolderFirst() {
        assertEquals(
            listOf(
                "Dance Dance Revolution - Disney Mix (USA)",
                "Dance Dance Revolution - Disney Mix (USA) (Oz 2)",
                "Dance Dance Revolution - Disney Mix",
            ),
            CueBundleLocator.folderNameCandidates(
                "Dance Dance Revolution - Disney Mix (USA) (Oz 2).cue",
                "Dance Dance Revolution - Disney Mix",
            ),
        )
    }

    @Test fun noDuplicateCandidatesWhenTheCueWasNotRenamed() =
        assertEquals(listOf("Game (USA)", "Game"), CueBundleLocator.folderNameCandidates("Game (USA).cue", "Game"))

    @Test fun parentOfAPathLikeDocumentId() {
        assertEquals(
            "primary:Download/Roms/PlayStation/Game (USA)",
            CueBundleLocator.parentDocumentId("primary:Download/Roms/PlayStation/Game (USA)/Game (USA) (Oz 2).cue"),
        )
        assertNull(CueBundleLocator.parentDocumentId("msf:1234"))
    }
}
