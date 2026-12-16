package cl.gakuto.kizuna.catalog.background

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogPreparationButtonLabelTest {
    private fun snapshot(status: CatalogPreparationStatus, complete: Boolean = true) = CatalogPreparationSnapshot(
        status = status,
        systemIds = List(44) { "s$it" },
        completeCatalog = complete,
        stage = "",
        currentSystem = "",
        processedSystems = 40,
        totalTargets = 44,
        readyTargets = 40,
        failedCount = 0,
        error = null,
        startedAt = 0L,
        updatedAt = 0L,
    )

    @Test fun noTaskSaysPrepare() = assertEquals("Preparar catálogo", catalogPreparationButtonLabel(null))

    @Test fun stoppedTaskSaysContinueWithProgress() =
        assertEquals("Continuar · 40/44", catalogPreparationButtonLabel(snapshot(CatalogPreparationStatus.SUSPENDED)))

    @Test fun runningTaskShowsProgress() =
        assertEquals("Preparando · 40/44", catalogPreparationButtonLabel(snapshot(CatalogPreparationStatus.RUNNING)))

    @Test fun finishedTaskSaysPrepareAgain() =
        assertEquals("Preparar catálogo", catalogPreparationButtonLabel(snapshot(CatalogPreparationStatus.SUCCESS)))

    @Test fun stoppedPartialTaskDoesNotClaimThisButtonResumesIt() =
        assertEquals(
            "Preparar catálogo",
            catalogPreparationButtonLabel(snapshot(CatalogPreparationStatus.SUSPENDED, complete = false)),
        )
}
