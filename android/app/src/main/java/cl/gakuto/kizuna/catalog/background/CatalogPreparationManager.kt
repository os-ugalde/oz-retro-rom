package cl.gakuto.kizuna.catalog.background

import android.content.Context
import cl.gakuto.kizuna.catalog.CatalogIndexProgress
import cl.gakuto.kizuna.catalog.LibretroCatalogRepository
import cl.gakuto.kizuna.data.OzDatabase
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

class CatalogPreparationManager(
    context: Context,
    database: OzDatabase,
) {
    data class Progress(
        val processedSystems: Int,
        val totalTargets: Int,
        val currentSystem: String,
        val stage: String,
        val failedCount: Int,
        val currentPreparedGames: Int = 0,
    )

    data class Summary(
        val processedSystems: Int,
        val totalTargets: Int,
        val readyTargets: Int,
        val remainingSystems: Int,
        val failedCount: Int,
        val errors: List<String>,
    )

    private val catalog = LibretroCatalogRepository(context.applicationContext, database)

    /**
     * Prepares [requestedSystemIds] in catalog order. Systems listed in [completedSystemIds] were
     * already finished by an earlier attempt of the same task and are not visited again, so a
     * resumed task continues from the next pending system. [onSystemFinished] is the per-system
     * checkpoint: it must be persisted before returning.
     */
    suspend fun prepare(
        requestedSystemIds: Collection<String>,
        completedSystemIds: Collection<String> = emptyList(),
        previousFailures: Int = 0,
        onSystemFinished: (systemId: String, ready: Boolean) -> Unit = { _, _ -> },
        onProgress: (Progress) -> Unit,
    ): Summary {
        val requested = requestedSystemIds.toSet()
        val systems = catalog.systems().filter { it.id in requested }
        require(systems.isNotEmpty()) { "No hay sistemas válidos para preparar." }
        val byId = systems.associateBy { it.id }
        return runCatalogPreparation(
            targets = systems.map { CatalogPreparationTarget(it.id, it.name) },
            completedSystemIds = completedSystemIds.toSet(),
            previousFailures = previousFailures,
            needsIndex = { id -> catalog.needsIndex(byId.getValue(id)) },
            index = { id, progress -> catalog.index(byId.getValue(id), progress) },
            onSystemFinished = onSystemFinished,
            onProgress = onProgress,
        )
    }
}

internal data class CatalogPreparationTarget(val id: String, val name: String)

/** Pure preparation loop, kept free of Android types so resume behaviour is unit-testable. */
internal suspend fun runCatalogPreparation(
    targets: List<CatalogPreparationTarget>,
    completedSystemIds: Set<String>,
    previousFailures: Int,
    needsIndex: suspend (systemId: String) -> Boolean,
    index: suspend (systemId: String, progress: (CatalogIndexProgress) -> Unit) -> Result<Int>,
    onSystemFinished: (systemId: String, ready: Boolean) -> Unit,
    onProgress: (CatalogPreparationManager.Progress) -> Unit,
): CatalogPreparationManager.Summary {
    require(targets.isNotEmpty()) { "No hay sistemas válidos para preparar." }
    val total = targets.size
    var processed = targets.count { it.id in completedSystemIds }
    var failures = previousFailures.coerceAtLeast(0)
    val errors = mutableListOf<String>()
    fun report(progress: CatalogPreparationManager.Progress) {
        runCatching { onProgress(progress) }
    }

    targets.forEachIndexed { index, system ->
        if (system.id in completedSystemIds) return@forEachIndexed
        coroutineContext.ensureActive()
        if (!needsIndex(system.id)) {
            processed++
            onSystemFinished(system.id, true)
            report(
                CatalogPreparationManager.Progress(
                    processedSystems = processed,
                    totalTargets = total,
                    currentSystem = system.name,
                    stage = "${system.name}: ya estaba preparado",
                    failedCount = failures,
                ),
            )
            return@forEachIndexed
        }

        report(
            CatalogPreparationManager.Progress(
                processedSystems = processed,
                totalTargets = total,
                currentSystem = system.name,
                stage = "Preparando ${index + 1}/$total: ${system.name}",
                failedCount = failures,
            ),
        )
        val result = index(system.id) { indexProgress ->
            report(
                CatalogPreparationManager.Progress(
                    processedSystems = processed,
                    totalTargets = total,
                    currentSystem = system.name,
                    stage = indexProgress.stage,
                    failedCount = failures,
                    currentPreparedGames = indexProgress.preparedGames,
                ),
            )
        }
        // A cancelled index throws before reaching this point, so an interrupted system is never
        // checkpointed as finished and the next attempt starts with it.
        coroutineContext.ensureActive()
        processed++
        result.exceptionOrNull()?.let { error ->
            failures++
            errors += "${system.name}: ${error.message ?: error.javaClass.simpleName}".take(240)
        }
        onSystemFinished(system.id, result.isSuccess && !needsIndex(system.id))
        report(
            CatalogPreparationManager.Progress(
                processedSystems = processed,
                totalTargets = total,
                currentSystem = system.name,
                stage = if (result.isSuccess) {
                    "${system.name}: preparado"
                } else {
                    "${system.name}: pendiente; continuando con el siguiente"
                },
                failedCount = failures,
            ),
        )
    }

    coroutineContext.ensureActive()
    val readyTargets = targets.count { !needsIndex(it.id) }
    return CatalogPreparationManager.Summary(
        processedSystems = processed,
        totalTargets = total,
        readyTargets = readyTargets,
        remainingSystems = total - readyTargets,
        failedCount = failures,
        errors = errors,
    )
}
