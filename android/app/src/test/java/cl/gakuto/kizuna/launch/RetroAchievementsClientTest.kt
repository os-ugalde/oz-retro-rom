package cl.gakuto.kizuna.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroAchievementsClientTest {

    @Test
    fun `maps known console ids to official RetroAchievements console ids`() {
        assertEquals(3, RetroAchievementsClient.mapSystemIdToRaConsoleId("snes"))
        assertEquals(7, RetroAchievementsClient.mapSystemIdToRaConsoleId("nes"))
        assertEquals(12, RetroAchievementsClient.mapSystemIdToRaConsoleId("ps1"))
        assertEquals(5, RetroAchievementsClient.mapSystemIdToRaConsoleId("gba"))
        assertEquals(1, RetroAchievementsClient.mapSystemIdToRaConsoleId("megadrive"))
        assertNull(RetroAchievementsClient.mapSystemIdToRaConsoleId("unknown_system"))
    }

    @Test
    fun `matches local ROM title ignoring region tags`() {
        val raList = listOf(
            228 to "Super Mario World",
            229 to "Super Mario Kart",
            310 to "Chrono Trigger",
        )
        val matched = RetroAchievementsClient.findBestMatchingRaGameId(
            "Super Mario World (USA) [!]",
            raList,
        )
        assertNotNull(matched)
        assertEquals(228, matched!!.first)
    }

    @Test
    fun `parses real achievements and puts unlocked badges first`() {
        val sampleJson = """
            {
              "Title": "Super Mario World",
              "Achievements": {
                "101": {
                  "ID": "101",
                  "Title": "Yoshi's Island 1",
                  "Description": "Clear Yoshi's Island 1",
                  "Points": 5,
                  "BadgeName": "00101",
                  "DateEarnedHardcore": "2026-11-20 18:10:00"
                },
                "102": {
                  "ID": "102",
                  "Title": "Bowser Defeated",
                  "Description": "Defeat Bowser",
                  "Points": 25,
                  "BadgeName": "00102"
                }
              }
            }
        """.trimIndent()

        val progress = RetroAchievementsClient.parseGameProgressJson(228, "Super Mario World", sampleJson)
        assertEquals(2, progress.totalAchievements)
        assertEquals(1, progress.unlockedCount)
        assertEquals(5, progress.earnedPoints)
        assertEquals(30, progress.totalPoints)
        assertTrue(progress.achievements.first().isUnlocked)
        assertEquals("https://media.retroachievements.org/Badge/00101.png", progress.achievements.first().badgeUrl)
    }
}
