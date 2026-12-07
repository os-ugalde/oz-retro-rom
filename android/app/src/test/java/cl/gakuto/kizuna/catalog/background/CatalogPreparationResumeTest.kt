package cl.gakuto.kizuna.catalog.background

import android.app.Application
import android.app.job.JobParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CatalogPreparationResumeTest {
    private val targets = (1..44).map { CatalogPreparationTarget("system-$it", "Sistema $it") }
    private val ids = targets.map { it.id }

    @Test
    fun stopAfterTenthSystemThenContinueStartsAtEleventh() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val store = CatalogPreparationTaskStore(context)
        store.create(ids, completeCatalog = true)
        store.markQueued()
        val firstRun = store.markRunning()!!
        val ready = mutableSetOf<String>()
        val indexedFirst = mutableListOf<String>()

        // First attempt: systems 1..10 finish, the user closes Oz while system 11 is indexing.
        val stopped = runCatching {
            runCatalogPreparation(
                targets = targets,
                completedSystemIds = firstRun.completedSystemIds.toSet(),
                previousFailures = firstRun.failedCount,
                needsIndex = { it !in ready },
                index = { id, _ ->
                    indexedFirst += id
                    if (id == "system-11") throw CancellationException("user closed Oz")
                    ready += id
                    Result.success(100)
                },
                onSystemFinished = { id, isReady -> store.markSystemFinished(id, isReady, firstRun.attempt) },
                onProgress = { store.updateProgress(it, firstRun.attempt) },
            )
        }
        assertTrue(stopped.exceptionOrNull() is CancellationException)
        store.markSuspended(
            JobParameters.STOP_REASON_USER,
            catalogPreparationSuspendedMessage(JobParameters.STOP_REASON_USER, willRetry = false),
        )

        // The checkpoint survives a new process (fresh store reading the committed prefs).
        val suspended = CatalogPreparationTaskStore(context).get()!!
        assertEquals(CatalogPreparationStatus.SUSPENDED, suspended.status)
        assertEquals(ids.take(10), suspended.completedSystemIds)
        assertEquals(10, suspended.processedSystems)
        assertEquals(10, suspended.readyTargets)
        assertEquals("Se detuvo porque cerraste OZ. Pulsa Continuar.", suspended.stage)

        // Continuar: the same task is reused and resumes from system 11.
        val resumedStore = CatalogPreparationTaskStore(context)
        assertEquals(ids.take(10), resumedStore.create(ids, completeCatalog = true).completedSystemIds)
        resumedStore.markQueued()
        val secondRun = resumedStore.markRunning()!!
        val visited = mutableListOf<String>()
        val summary = runCatalogPreparation(
            targets = targets,
            completedSystemIds = secondRun.completedSystemIds.toSet(),
            previousFailures = secondRun.failedCount,
            needsIndex = { id -> id !in ready },
            index = { id, _ ->
                visited += id
                ready += id
                Result.success(100)
            },
            onSystemFinished = { id, isReady -> resumedStore.markSystemFinished(id, isReady, secondRun.attempt) },
            onProgress = { resumedStore.updateProgress(it, secondRun.attempt) },
        )

        assertEquals("system-11", visited.first())
        assertEquals(ids.drop(10), visited)
        assertEquals(44, summary.processedSystems)
        assertEquals(44, summary.readyTargets)
        val finished = resumedStore.markResult(summary, secondRun.attempt)!!
        assertEquals(CatalogPreparationStatus.SUCCESS, finished.status)
        assertEquals(ids, finished.completedSystemIds)
    }

    @Test
    fun failedSystemIsCheckpointedAndNotRetriedOnContinue() = runBlocking {
        val small = targets.take(3)
        val finished = mutableListOf<Pair<String, Boolean>>()
        val ready = mutableSetOf<String>()
        val summary = runCatalogPreparation(
            targets = small,
            completedSystemIds = emptySet(),
            previousFailures = 0,
            needsIndex = { it !in ready },
            index = { id, _ ->
                if (id == "system-1") {
                    Result.failure(IllegalStateException("HTTP 500"))
                } else {
                    ready += id
                    Result.success(1)
                }
            },
            onSystemFinished = { id, ready -> finished += id to ready },
            onProgress = {},
        )
        assertEquals(listOf("system-1" to false, "system-2" to true, "system-3" to true), finished)
        assertEquals(1, summary.failedCount)
    }

    @Test
    fun otherStopReasonsKeepADescriptiveMessage() {
        val message = catalogPreparationSuspendedMessage(JobParameters.STOP_REASON_TIMEOUT, willRetry = true)
        assertTrue(message.contains("límite temporal de Android"))
        assertTrue(message.contains("Continuar"))
    }
}
