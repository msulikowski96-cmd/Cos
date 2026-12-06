package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.static.ChampionCatalog
import com.example.engine.DraftEngine
import com.example.model.*
import com.example.network.GeminiAiService
import com.example.network.RiotApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DraftSlotSelection(
    val side: Side,
    val isBan: Boolean,
    val index: Int
)

data class DraftUiState(
    val draft: Draft = Draft(),
    val mySide: Side = Side.BLUE,
    val activeSlot: DraftSlotSelection? = DraftSlotSelection(Side.BLUE, false, 0),
    val analysis: DraftResult = DraftEngine.analyzeDraft(Draft()),
    val powerCurve: List<Triple<Int, Double, Double>> = emptyList(),
    val powerWindows: List<PowerWindow> = emptyList(),
    val bluePlan: List<PhasePlan> = emptyList(),
    val redPlan: List<PhasePlan> = emptyList(),
    val blueNotes: List<DraftNote> = emptyList(),
    val redNotes: List<DraftNote> = emptyList(),
    val suggestions: List<PickSuggestion> = emptyList(),
    val playerPool: Map<String, Int> = emptyMap(),
    val poolOwnerLabel: String? = null,
    val myChampion: String? = null,
    val liveStatusMessage: String? = null,
    val liveLoading: Boolean = false,
    val coachState: AsyncState<DraftCoachReport> = AsyncState.Idle,
    val pickerVisible: Boolean = false
)

class DraftViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(recompute(DraftUiState()))
    val uiState: StateFlow<DraftUiState> = _uiState.asStateFlow()

    private fun recompute(state: DraftUiState): DraftUiState {
        val result = DraftEngine.analyzeDraft(state.draft)
        val blueCurve = DraftEngine.teamCurve(result.blue, minutes = 40)
        val redCurve = DraftEngine.teamCurve(result.red, minutes = 40)
        val curve = blueCurve.indices.map { minute ->
            Triple(minute, blueCurve[minute], redCurve[minute])
        }
        val windows = DraftEngine.powerWindows(blueCurve, redCurve)
        val bNotes = DraftEngine.teamNotes(result.blue, result.red)
        val rNotes = DraftEngine.teamNotes(result.red, result.blue)
        val bPlan = DraftEngine.gamePlan(result.blue, result.red)
        val rPlan = DraftEngine.gamePlan(result.red, result.blue)

        val slot = state.activeSlot
        val suggestions = if (slot != null && !slot.isBan) {
            DraftEngine.suggest(
                d = state.draft,
                side = slot.side,
                slot = slot.index,
                limit = 10,
                pool = state.playerPool.takeIf { it.isNotEmpty() }
            )
        } else {
            emptyList()
        }

        return state.copy(
            analysis = result,
            powerCurve = curve,
            powerWindows = windows,
            blueNotes = bNotes,
            redNotes = rNotes,
            bluePlan = bPlan,
            redPlan = rPlan,
            suggestions = suggestions
        )
    }

    fun openPicker(side: Side, isBan: Boolean, index: Int) {
        _uiState.update {
            recompute(it.copy(activeSlot = DraftSlotSelection(side, isBan, index), pickerVisible = true))
        }
    }

    fun selectSlotOnly(side: Side, isBan: Boolean, index: Int) {
        _uiState.update {
            recompute(it.copy(activeSlot = DraftSlotSelection(side, isBan, index)))
        }
    }

    fun closePicker() {
        _uiState.update { it.copy(pickerVisible = false) }
    }

    fun assignChampionToActiveSlot(champId: String?) {
        val slot = _uiState.value.activeSlot ?: return
        val newDraft = if (slot.isBan) {
            _uiState.value.draft.withBan(slot.side, slot.index, champId)
        } else {
            _uiState.value.draft.withPick(slot.side, slot.index, champId)
        }
        _uiState.update {
            recompute(it.copy(draft = newDraft, pickerVisible = false, coachState = AsyncState.Idle))
        }
    }

    fun clearSlot(side: Side, isBan: Boolean, index: Int) {
        val newDraft = if (isBan) {
            _uiState.value.draft.withBan(side, index, null)
        } else {
            _uiState.value.draft.withPick(side, index, null)
        }
        _uiState.update {
            recompute(it.copy(draft = newDraft, coachState = AsyncState.Idle))
        }
    }

    fun setMySide(side: Side) {
        _uiState.update { recompute(it.copy(mySide = side)) }
    }

    fun clearDraft() {
        _uiState.update {
            recompute(
                it.copy(
                    draft = Draft(),
                    liveStatusMessage = null,
                    myChampion = null,
                    coachState = AsyncState.Idle
                )
            )
        }
    }

    fun randomDraft() {
        val used = mutableSetOf<String>()
        fun pickForRole(role: Role): String {
            val pool = ChampionCatalog.CHAMPIONS.filter { role in it.roles && it.id !in used }
            val chosen = (pool.ifEmpty { ChampionCatalog.CHAMPIONS.filter { it.id !in used } }).random()
            used += chosen.id
            return chosen.id
        }
        val blue = Role.ALL.map { pickForRole(it) }
        val red = Role.ALL.map { pickForRole(it) }
        val bans = ChampionCatalog.CHAMPIONS.filter { it.id !in used }.shuffled().take(10).map { it.id }
        val newDraft = Draft(
            blue = blue,
            red = red,
            blueBans = bans.take(5),
            redBans = bans.drop(5).take(5)
        )
        _uiState.update {
            recompute(it.copy(draft = newDraft, liveStatusMessage = null, coachState = AsyncState.Idle))
        }
    }

    fun applyDraft(draft: Draft) {
        _uiState.update {
            recompute(it.copy(draft = draft, coachState = AsyncState.Idle))
        }
    }

    fun importFromRiot(gameName: String, tagLine: String, region: String) {
        val cleanName = gameName.trim()
        val cleanTag = tagLine.trim().removePrefix("#").ifBlank { LoLRegion.fromCode(region).label }
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(liveStatusMessage = "Wpisz Riot ID, aby wczytać mecz na żywo lub pulę.") }
            return
        }
        _uiState.update { it.copy(liveLoading = true, liveStatusMessage = null) }

        viewModelScope.launch {
            try {
                val profile = RiotApiClient.fetchSummonerProfile(cleanName, cleanTag, region)
                val mastery = RiotApiClient.fetchMasteries(profile.puuid, profile.region, topCount = 20)
                val (_, rawMatches) = RiotApiClient.fetchMatchesWithRaw(profile.puuid, profile.region, count = 15)
                val recentCounts = mutableMapOf<String, Int>()
                for (m in rawMatches) {
                    val me = m.info.participants.firstOrNull { it.puuid == profile.puuid } ?: continue
                    val cid = ChampionCatalog.normalizeChampionId(me.championName)
                    recentCounts[cid] = (recentCounts[cid] ?: 0) + 1
                }
                val rankedChamps = (mastery.map { it.championName } + recentCounts.entries
                    .sortedByDescending { it.value }
                    .map { it.key })
                    .distinct()
                val poolMap: Map<String, Int> = rankedChamps.mapIndexed { idx, cid -> cid to idx }.toMap()

                val live = RiotApiClient.fetchLiveSpectator(profile.puuid, profile.region)
                if (live != null) {
                    val converted = DraftEngine.liveGameToDraft(live.first, profile.puuid)
                    _uiState.update {
                        recompute(
                            it.copy(
                                draft = converted.draft,
                                mySide = converted.mySide ?: it.mySide,
                                myChampion = converted.myChampion,
                                playerPool = poolMap,
                                poolOwnerLabel = "${profile.gameName}#${profile.tagLine}",
                                liveLoading = false,
                                liveStatusMessage = "Wczytano mecz na żywo dla ${profile.gameName}#${profile.tagLine} oraz pulę mistrzostw."
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        recompute(
                            it.copy(
                                playerPool = poolMap,
                                poolOwnerLabel = "${profile.gameName}#${profile.tagLine}",
                                liveLoading = false,
                                liveStatusMessage = "Brak trwającego meczu dla ${profile.gameName}#${profile.tagLine}, ale wczytano pulę ${poolMap.size} bohaterów do podpowiedzi."
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        liveLoading = false,
                        liveStatusMessage = e.message ?: "Błąd wczytywania z Riot API."
                    )
                }
            }
        }
    }

    fun runAiCoach() {
        val state = _uiState.value
        if (state.analysis.blue.count == 0 && state.analysis.red.count == 0) {
            _uiState.update { it.copy(coachState = AsyncState.Error("Wybierz najpierw bohaterów w drafcie.")) }
            return
        }
        _uiState.update { it.copy(coachState = AsyncState.Loading) }

        viewModelScope.launch {
            try {
                val report = GeminiAiService.generateDraftCoach(
                    draft = state.draft,
                    side = state.mySide,
                    myChampion = state.myChampion
                )
                _uiState.update { it.copy(coachState = AsyncState.Success(report)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(coachState = AsyncState.Error(e.localizedMessage ?: "Błąd trenera AI draftu."))
                }
            }
        }
    }
}
