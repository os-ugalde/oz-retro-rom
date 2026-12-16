package cl.gakuto.kizuna.launch

import android.content.Context
import cl.gakuto.kizuna.catalog.minerva.MinervaLiveCatalog
import cl.gakuto.kizuna.catalog.sourceindex.InternetArchiveDirectResolver
import cl.gakuto.kizuna.catalog.sourceindex.MinervaExpansionCatalog
import cl.gakuto.kizuna.catalog.sourceindex.SourceIndexCatalogs
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AuthorizedSource
import cl.gakuto.kizuna.data.GameDescriptor
import cl.gakuto.kizuna.data.GameEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** One automatic source found for a game, ready to become a download task. */
internal data class GameSourceCandidate(
    val provider: String,
    val sourcePlan: DownloadSourcePlan,
    val region: String?,
    val title: String?,
) {
    val source: AuthorizedSource get() = sourcePlan.selectedSource
}

/** Why the automatic sources found nothing; drives the message the user sees. */
internal enum class GameSourceMiss {
    /** Every applicable source was asked and none had the game. */
    NOT_FOUND,

    /** Some sources were skipped because torrents are turned off in Settings. */
    TORRENTS_DISABLED,
}

/**
 * The one ordered list of automatic sources OZ asks for any console (own index, Internet Archive,
 * MiNERVA live, MiNERVA offline shard), so opening a game, the inline download and a collection
 * batch all behave the same. ROMgi is not a step here: it is the last resort each caller keeps
 * (editions, BIOS, IA auth), and only for consoles ROMgi knows.
 *
 * A step that fails or exceeds [stepTimeoutMs] never aborts the chain: the next one is asked.
 */
internal class GameSourceChain(
    private val steps: List<Step>,
    private val stepTimeoutMs: Long = DEFAULT_STEP_TIMEOUT_MS,
) {
    interface Step {
        val provider: String

        /** True when this step only works with torrents enabled. */
        val needsTorrents: Boolean get() = false
        suspend fun resolve(game: GameEntity): GameSourceCandidate?
    }

    data class Result(
        val candidates: List<GameSourceCandidate>,
        val skippedForTorrents: List<String>,
        val timedOutProviders: List<String> = emptyList(),
    ) {
        val first: GameSourceCandidate? get() = candidates.firstOrNull()
        val miss: GameSourceMiss
            get() = if (candidates.isEmpty() && skippedForTorrents.isNotEmpty()) {
                GameSourceMiss.TORRENTS_DISABLED
            } else {
                GameSourceMiss.NOT_FOUND
            }
    }

    /**
     * Asks every step in order. With [stopAtFirst] it returns as soon as one source answers (session
     * and batch); without it, it collects every source so the inline download can fail over.
     */
    suspend fun resolve(
        game: GameEntity,
        torrentsEnabled: Boolean,
        stopAtFirst: Boolean = true,
        onStep: suspend (provider: String) -> Unit = {},
    ): Result {
        val found = mutableListOf<GameSourceCandidate>()
        val skipped = mutableListOf<String>()
        val timedOut = mutableListOf<String>()
        for (step in steps) {
            if (step.needsTorrents && !torrentsEnabled) {
                skipped += step.provider
                continue
            }
            onStep(step.provider)
            var didTimeout = false
            val candidate = try {
                if (stepTimeoutMs > 0L) {
                    var completed = false
                    val value = withTimeoutOrNull(stepTimeoutMs) {
                        step.resolve(game).also { completed = true }
                    }
                    if (!completed) didTimeout = true
                    value
                } else {
                    step.resolve(game)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            if (didTimeout) {
                timedOut += step.provider
            }
            if (candidate != null) {
                found += candidate
                if (stopAtFirst) break
            }
        }
        return Result(found, skipped, timedOut)
    }

    companion object {
        const val PROVIDER_SOURCE_INDEX = "Oz Source Index"
        const val PROVIDER_INTERNET_ARCHIVE = "Internet Archive"
        const val PROVIDER_MINERVA = "MiNERVA"
        const val DEFAULT_STEP_TIMEOUT_MS = 18_000L

        /** ROMgi stays the last resort, and only for consoles whose ROMgi route exists. */
        fun romgiApplies(systemId: String): Boolean = GameDescriptor.supports(systemId)

        fun standard(context: Context, preferences: AppPreferences): GameSourceChain {
            val app = context.applicationContext
            return GameSourceChain(
                listOf(
                    step(PROVIDER_SOURCE_INDEX) { game ->
                        SourceIndexCatalogs.acquisitionForProjection(game)?.let { catalog ->
                            val selection = catalog.resolve(app, game, preferences.preferredRegion)
                            GameSourceCandidate(PROVIDER_SOURCE_INDEX, selection.sourcePlan, selection.release.region, game.title)
                        }
                    },
                    step(PROVIDER_INTERNET_ARCHIVE) { game ->
                        InternetArchiveDirectResolver.resolveBest(app, game, preferences.preferredRegion)?.let { ia ->
                            GameSourceCandidate(PROVIDER_INTERNET_ARCHIVE, ia.toSourcePlan(game.id), ia.region, ia.title)
                        }
                    },
                    step(PROVIDER_MINERVA, needsTorrents = true) { game ->
                        // MiNERVA live: single-file consoles, exact No-Intro name only (TTL cached).
                        val live = MinervaLiveCatalog.shared
                        if (!live.supports(game.systemId, game.title)) return@step null
                        // Blocking HTTP: never on the caller's (possibly main) thread.
                        withContext(Dispatchers.IO) { live.resolve(game.systemId, game.title, game.romSet) }?.let { match ->
                            GameSourceCandidate(PROVIDER_MINERVA, match.toSourcePlan(game.id), match.region, match.fileName)
                        }
                    },
                    step(PROVIDER_MINERVA, needsTorrents = true) { game ->
                        if (!MinervaExpansionCatalog.supportsSystem(game.systemId)) return@step null
                        MinervaExpansionCatalog.resolveBest(app, game, preferences.preferredRegion)?.let { entry ->
                            GameSourceCandidate(PROVIDER_MINERVA, entry.toSourcePlan(game.id), entry.detectRegion(), entry.title)
                        }
                    },
                ),
            )
        }

        fun step(
            provider: String,
            needsTorrents: Boolean = false,
            resolve: suspend (GameEntity) -> GameSourceCandidate?,
        ): Step = object : Step {
            override val provider = provider
            override val needsTorrents = needsTorrents
            override suspend fun resolve(game: GameEntity) = resolve(game)
        }
    }
}
