package cl.gakuto.kizuna.ui.compose.domain

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.gakuto.kizuna.OzApplication
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.GameEntity
import cl.gakuto.kizuna.data.LibraryRepository
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.hub.GameVaultHubClient
import cl.gakuto.kizuna.sagas.SagaAiAuditEngine
import cl.gakuto.kizuna.sagas.SagaAiAuditReport
import cl.gakuto.kizuna.sagas.SagaSnapshot
import cl.gakuto.kizuna.sagas.SagaSummaryRef
import cl.gakuto.kizuna.sagas.SagasRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cohesive domain holder for Sagas timelines, and chronological auditing. */
class SagasDomainHolder(
    private val application: Application,
    private val scope: CoroutineScope,
    private val repository: LibraryRepository,
    private val preferences: AppPreferences,
    private val messages: MutableSharedFlow<String>,
) {
    private val catalogSyncPulse = MutableStateFlow(0L)

    val sagas: StateFlow<List<SagaSnapshot>> = combine(
        repository.catalogRevisionPulse(),
        repository.localSignaturePulse().distinctUntilChanged(),
        repository.lastPlayedPulse().distinctUntilChanged(),
        catalogSyncPulse,
    ) { _, _, _, _ -> Unit }
        .conflate()
        .map { SagasRepository.buildSagas(repository.sagaCandidatesOnce()) }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Eagerly, SagasRepository.cachedSagasOrPreload())

    fun refreshSagas() {
        catalogSyncPulse.value = catalogSyncPulse.value + 1L
    }

    private val _sagaAuditReport = MutableStateFlow<SagaAiAuditReport?>(null)
    val sagaAuditReport: StateFlow<SagaAiAuditReport?> = _sagaAuditReport

    private val _isAuditingSaga = MutableStateFlow(false)
    val isAuditingSaga: StateFlow<Boolean> = _isAuditingSaga

    fun clearSagaAudit() {
        _sagaAuditReport.value = null
    }

    fun auditSagaWithAi(saga: SagaSnapshot) {
        if (_isAuditingSaga.value) return
        scope.launch {
            _isAuditingSaga.value = true
            runCatching {
                SagaAiAuditEngine.audit(saga, preferences)
            }.onSuccess { report ->
                _sagaAuditReport.value = report
            }.onFailure { err ->
                _sagaAuditReport.value = SagaAiAuditEngine.localAudit(saga)
                messages.emit(err.message ?: "Auditoría completada en modo local")
            }
            _isAuditingSaga.value = false
        }
    }

    fun sagaForGame(game: GameEntity?): SagaSummaryRef? {
        game ?: return null
        return SagasRepository.findSagaForGame(game, sagas.value)
    }

    suspend fun syncCatalogFromHub(baseUrl: String): Int {
        val rawJson = GameVaultHubClient.fetchSagasCatalog(baseUrl)
        val count = SagasRepository.reloadFromJson(rawJson)
        if (count > 0) {
            catalogSyncPulse.value = catalogSyncPulse.value + 1L
        }
        return count
    }

}

class SagasViewModel(application: Application) : AndroidViewModel(application) {
    private val db = (application as? OzApplication)?.database ?: OzDatabase.get(application)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val domain = SagasDomainHolder(
        application = application,
        scope = viewModelScope,
        repository = LibraryRepository(db),
        preferences = AppPreferences(application),
        messages = messages,
    )

    val sagas: StateFlow<List<SagaSnapshot>> = domain.sagas
    val sagaAuditReport: StateFlow<SagaAiAuditReport?> = domain.sagaAuditReport
    val isAuditingSaga: StateFlow<Boolean> = domain.isAuditingSaga

    fun clearSagaAudit() = domain.clearSagaAudit()
    fun auditSagaWithAi(saga: SagaSnapshot) = domain.auditSagaWithAi(saga)
    fun sagaForGame(game: GameEntity?) = domain.sagaForGame(game)

    companion object {
        fun factory(application: OzApplication): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SagasViewModel(application) as T
        }
    }
}
