package cl.gakuto.kizuna.launch

import cl.gakuto.kizuna.catalog.sourceindex.SourceIndexCatalogs
import cl.gakuto.kizuna.catalog.sourceindex.UnresolvedGameSourceRoute
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.data.GameEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSourceChainTest {
    @Test fun firstSourceThatAnswersWinsAndLaterOnesAreNotAsked() = runBlocking {
        val asked = mutableListOf<String>()
        val chain = GameSourceChain(
            listOf(
                fake("A", asked) { null },
                fake("B", asked) { candidate("B", "https://b.example/game.ws") },
                fake("C", asked) { candidate("C", "https://c.example/game.ws") },
            ),
        )
        val result = chain.resolve(game("wonderswan"), torrentsEnabled = true)
        assertEquals("B", result.first?.provider)
        assertEquals(listOf("A", "B"), asked)
    }

    @Test fun aFailingSourceNeverAbortsTheChain() = runBlocking {
        val chain = GameSourceChain(
            listOf(
                fake("IA") { error("HTTP 503") },
                fake("MiNERVA") { candidate("MiNERVA", "https://m.example/game.zip") },
            ),
        )
        assertEquals("MiNERVA", chain.resolve(game("msx"), torrentsEnabled = true).first?.provider)
    }

    @Test fun collectingModeKeepsEverySourceInOrderForFailover() = runBlocking {
        val chain = GameSourceChain(
            listOf(
                fake("IA") { candidate("IA", "https://ia.example/a.zip") },
                fake("MiNERVA") { candidate("MiNERVA", "https://m.example/a.zip") },
            ),
        )
        val all = chain.resolve(game("gb"), torrentsEnabled = true, stopAtFirst = false).candidates
        assertEquals(listOf("IA", "MiNERVA"), all.map { it.provider })
    }

    @Test fun torrentOnlySourcesAreSkippedWhenTorrentsAreOffAndTheMissSaysSo() = runBlocking {
        val asked = mutableListOf<String>()
        val chain = GameSourceChain(
            listOf(
                fake("IA", asked) { null },
                fake("MiNERVA", asked, needsTorrents = true) { candidate("MiNERVA", "https://m.example/a.zip") },
            ),
        )
        val result = chain.resolve(game("amiga"), torrentsEnabled = false)
        assertNull(result.first)
        assertEquals(listOf("IA"), asked)
        assertEquals(GameSourceMiss.TORRENTS_DISABLED, result.miss)
    }

    @Test fun nothingFoundIsAPlainMissWhenNoSourceWasSkipped() = runBlocking {
        val result = GameSourceChain(listOf(fake("IA") { null })).resolve(game("ngp"), torrentsEnabled = true)
        assertEquals(GameSourceMiss.NOT_FOUND, result.miss)
    }

    @Test fun romgiIsOnlyTheLastResortForConsolesItKnows() {
        assertTrue(GameSourceChain.romgiApplies("snes"))
        assertTrue(GameSourceChain.romgiApplies("ps1"))
        listOf("wonderswan", "wonderswan-color", "commodore-64", "amiga", "msx", "msx2", "ngp", "ngpc", "scummvm")
            .forEach { assertFalse(it, GameSourceChain.romgiApplies(it)) }
    }

    @Test fun consolesRomgiDoesNotKnowStillTakeTheAutomaticRoute() {
        listOf("wonderswan", "commodore-64", "amiga", "msx", "ngpc", "scummvm").forEach { system ->
            assertEquals(
                system,
                UnresolvedGameSourceRoute.AUTOMATIC,
                SourceIndexCatalogs.unresolvedSourceRoute(game(system), autoEnabled = true),
            )
        }
        assertEquals(
            UnresolvedGameSourceRoute.SOURCE_REQUIRED,
            SourceIndexCatalogs.unresolvedSourceRoute(game("wonderswan"), autoEnabled = false),
        )
    }

    private fun fake(
        provider: String,
        asked: MutableList<String> = mutableListOf(),
        needsTorrents: Boolean = false,
        answer: () -> GameSourceCandidate?,
    ) = GameSourceChain.step(provider, needsTorrents) { asked += provider; answer() }

    private fun candidate(provider: String, url: String): GameSourceCandidate {
        val source = AuthorizedSource(value = url, expectedFileName = url.substringAfterLast('/'), expectedSize = 1_048_576L)
        return GameSourceCandidate(
            provider = provider,
            sourcePlan = DownloadSourcePlan.single(
                LogicalDownloadIdentity.forTask("game", "USA", source.expectedFileName, source.expectedSize),
                source,
            ),
            region = "USA",
            title = "Game",
        )
    }

    private fun game(systemId: String) = GameEntity(
        id = "$systemId-game",
        title = "Game (USA)",
        normalizedTitle = "game",
        platform = systemId,
        systemId = systemId,
        year = null,
        region = "USA",
        thumbnailRepo = null,
        source = "libretro",
        launchValidated = false,
        coreId = null,
        virtualExtension = "zip",
    )
}
