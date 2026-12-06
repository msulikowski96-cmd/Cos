package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudSavedBuild
import com.example.data.FirestoreRepository
import com.example.data.static.ChampionCatalog
import com.example.engine.BuildAlgorithmEngine
import com.example.model.*
import com.example.network.GeminiAiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OptimizerUiState(
    val selectedChampionId: String = "Jinx",
    val selectedLane: OptimizerLane = OptimizerLane.AUTO,
    val enemies: List<String?> = listOf(null, null, null, null, null),
    val buildResult: BuildResult = BuildAlgorithmEngine.calculateBuild("Jinx", emptyList(), OptimizerLane.AUTO),
    val aiState: AsyncState<AiOptimizerResult> = AsyncState.Idle,
    val savedBuilds: List<CloudSavedBuild> = emptyList(),
    val saveMessage: String? = null
)

class OptimizerViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val firestore = FirestoreRepository(application)

    private val _uiState = MutableStateFlow(OptimizerUiState())
    val uiState: StateFlow<OptimizerUiState> = _uiState.asStateFlow()

    private var buildsJob: Job? = null

    fun bindAuthenticatedUser(uid: String?) {
        buildsJob?.cancel()
        if (uid.isNullOrBlank()) {
            _uiState.update { it.copy(savedBuilds = emptyList()) }
            return
        }
        buildsJob = viewModelScope.launch {
            firestore.observeBuilds(uid).collect { res ->
                res.onSuccess { list ->
                    _uiState.update { it.copy(savedBuilds = list) }
                }
            }
        }
    }

    private fun recalculate(
        champId: String = _uiState.value.selectedChampionId,
        lane: OptimizerLane = _uiState.value.selectedLane,
        enemies: List<String?> = _uiState.value.enemies
    ) {
        val norm = ChampionCatalog.normalizeChampionId(champId)
        val result = BuildAlgorithmEngine.calculateBuild(
            myChampionId = norm,
            enemies = enemies.filterNotNull(),
            lane = lane
        )
        _uiState.update {
            it.copy(
                selectedChampionId = norm,
                selectedLane = lane,
                enemies = enemies,
                buildResult = result,
                aiState = AsyncState.Idle
            )
        }
    }

    fun selectChampion(champId: String) {
        recalculate(champId = champId)
    }

    fun selectLane(lane: OptimizerLane) {
        recalculate(lane = lane)
    }

    fun setEnemy(slot: Int, champId: String?) {
        if (slot !in 0..4) return
        val updated = _uiState.value.enemies.toMutableList()
        updated[slot] = champId
        recalculate(enemies = updated)
    }

    fun clearEnemies() {
        recalculate(enemies = listOf(null, null, null, null, null))
    }

    fun runAiOptimize() {
        val state = _uiState.value
        _uiState.update { it.copy(aiState = AsyncState.Loading) }
        viewModelScope.launch {
            try {
                val res = GeminiAiService.generateAiBuildOptimization(
                    championName = state.selectedChampionId,
                    lane = state.selectedLane,
                    enemies = state.enemies.filterNotNull(),
                    baseBuild = state.buildResult
                )
                _uiState.update { it.copy(aiState = AsyncState.Success(res)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(aiState = AsyncState.Error(e.localizedMessage ?: "Błąd optymalizatora AI."))
                }
            }
        }
    }

    fun saveBuild(isSignedIn: Boolean) {
        if (!isSignedIn) {
            _uiState.update { it.copy(saveMessage = "Zaloguj się przez Google, aby zapisać build w chmurze.") }
            return
        }
        val state = _uiState.value
        val b = state.buildResult
        val enemiesStr = state.enemies.filterNotNull().joinToString(", ").ifBlank { "Brak" }
        val notes = "Buty: ${b.boots.name} | Core: ${b.coreItems.joinToString(", ") { it.name }} | Runa: ${b.runes.keystone.name} | Vs: $enemiesStr"
        viewModelScope.launch {
            val res = firestore.saveBuild(
                championName = state.selectedChampionId,
                role = state.selectedLane.label,
                notes = notes
            )
            res.onSuccess {
                _uiState.update { it.copy(saveMessage = "Build zapisany w chmurze.") }
            }.onFailure { err ->
                _uiState.update { it.copy(saveMessage = err.localizedMessage ?: "Błąd zapisu buildu.") }
            }
        }
    }

    fun deleteSavedBuild(buildId: String) {
        viewModelScope.launch {
            firestore.deleteBuild(buildId)
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveMessage = null) }
    }
}
