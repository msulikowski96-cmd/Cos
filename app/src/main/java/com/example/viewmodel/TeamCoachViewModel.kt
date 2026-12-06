package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalPrefsStore
import com.example.data.static.ChampionCatalog
import com.example.engine.TeamCoachEngine
import com.example.model.*
import com.example.network.LeaguepediaClient
import com.example.network.RiotApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SlotScoutState(
    val loading: Boolean = false,
    val error: String? = null,
    val report: PlayerReport? = null
)

data class TeamCoachUiState(
    val activeSubTab: Int = 0, // 0 = Scouting, 1 = Seria Fearless, 2 = Meta Pro
    val opponentSlots: List<RosterSlot> = listOf("T", "J", "M", "A", "S").map { RosterSlot(it, null) },
    val slotStates: Map<Int, SlotScoutState> = emptyMap(),
    val scoutingAll: Boolean = false,
    val banSuggestions: List<BanSuggestion> = emptyList(),

    // Fearless Series
    val seriesFormat: Int = 3, // 1, 3, 5
    val fearlessMode: FearlessMode = FearlessMode.HARD,
    val games: List<SeriesGame> = listOf(SeriesGame()),
    val activeGameIdx: Int = 0,
    val conflicts: List<FearlessConflict> = emptyList(),

    // Pro Meta
    val selectedLeagueId: String = ChampionCatalog.LEAGUES.first().id,
    val leagueGamesState: AsyncState<List<ProGame>> = AsyncState.Idle,
    val metaReport: MetaReport? = null,
    val teams: List<Pair<String, Int>> = emptyList(),
    val selectedTeamName: String? = null,
    val teamProfile: ProTeamProfile? = null
)

class TeamCoachViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val prefs = LocalPrefsStore(application)

    private val _uiState = MutableStateFlow(
        TeamCoachUiState(opponentSlots = prefs.getRosterSlots("team_opponents"))
    )
    val uiState: StateFlow<TeamCoachUiState> = _uiState.asStateFlow()

    fun selectSubTab(idx: Int) {
        _uiState.update { it.copy(activeSubTab = idx) }
        if (idx == 2 && _uiState.value.leagueGamesState is AsyncState.Idle) {
            loadLeagueMeta(_uiState.value.selectedLeagueId)
        }
    }

    // --- Scouting ---

    fun setOpponentPlayer(slotIdx: Int, gameName: String, tagLine: String, region: String) {
        if (slotIdx !in 0..4) return
        val cleanName = gameName.trim()
        val cleanTag = tagLine.trim().removePrefix("#")
        val updated = _uiState.value.opponentSlots.toMutableList()
        val player = if (cleanName.isBlank()) null else TeamPlayerRef(
            gameName = cleanName,
            tagLine = cleanTag.ifBlank { LoLRegion.fromCode(region).label },
            region = region
        )
        updated[slotIdx] = updated[slotIdx].copy(player = player)
        prefs.saveRosterSlots("team_opponents", updated)
        _uiState.update { it.copy(opponentSlots = updated) }
    }

    fun clearOpponentSlot(slotIdx: Int) {
        if (slotIdx !in 0..4) return
        val updated = _uiState.value.opponentSlots.toMutableList()
        updated[slotIdx] = updated[slotIdx].copy(player = null)
        prefs.saveRosterSlots("team_opponents", updated)
        val states = _uiState.value.slotStates.toMutableMap().apply { remove(slotIdx) }
        _uiState.update {
            it.copy(
                opponentSlots = updated,
                slotStates = states,
                banSuggestions = computeBans(updated, states)
            )
        }
    }

    fun scoutSlot(slotIdx: Int) {
        val slot = _uiState.value.opponentSlots.getOrNull(slotIdx) ?: return
        val player = slot.player ?: return
        viewModelScope.launch {
            scoutSingleInternal(slotIdx, player)
        }
    }

    fun scoutAll() {
        if (_uiState.value.scoutingAll) return
        val filled = _uiState.value.opponentSlots.mapIndexedNotNull { idx, slot ->
            slot.player?.let { idx to it }
        }
        if (filled.isEmpty()) return

        _uiState.update { it.copy(scoutingAll = true) }
        viewModelScope.launch {
            try {
                for ((idx, player) in filled) {
                    scoutSingleInternal(idx, player)
                }
            } finally {
                _uiState.update { it.copy(scoutingAll = false) }
            }
        }
    }

    private suspend fun scoutSingleInternal(slotIdx: Int, player: TeamPlayerRef) {
        _uiState.update { st ->
            st.copy(slotStates = st.slotStates + (slotIdx to SlotScoutState(loading = true)))
        }
        try {
            val report = RiotApiClient.fetchTeamPlayerReport(
                gameName = player.gameName,
                tagLine = player.tagLine,
                regionCode = player.region,
                gamesCount = 20
            )
            _uiState.update { st ->
                val newStates = st.slotStates + (slotIdx to SlotScoutState(loading = false, report = report))
                st.copy(
                    slotStates = newStates,
                    banSuggestions = computeBans(st.opponentSlots, newStates)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { st ->
                st.copy(
                    slotStates = st.slotStates + (slotIdx to SlotScoutState(
                        loading = false,
                        error = e.message ?: "Błąd scouting'u"
                    ))
                )
            }
        }
    }

    private fun computeBans(
        slots: List<RosterSlot>,
        states: Map<Int, SlotScoutState>
    ): List<BanSuggestion> {
        val scouted = slots.mapIndexedNotNull { idx, slot ->
            val rep = states[idx]?.report ?: return@mapIndexedNotNull null
            ScoutedPlayer(
                name = "${rep.accountGameName}#${rep.accountTagLine} (${slot.role})",
                champions = rep.champions.map { c ->
                    PoolLine(
                        id = c.id,
                        games = c.games,
                        wins = c.wins,
                        lastPlayed = c.lastPlayed,
                        masteryPoints = c.masteryPoints
                    )
                }
            )
        }
        return if (scouted.isEmpty()) emptyList() else TeamCoachEngine.suggestBans(scouted, limit = 10)
    }

    // --- Fearless Series ---

    fun setSeriesFormat(format: Int) {
        _uiState.update { st ->
            val trimmed = st.games.take(format).ifEmpty { listOf(SeriesGame()) }
            val active = st.activeGameIdx.coerceIn(0, trimmed.lastIndex)
            st.copy(
                seriesFormat = format,
                games = trimmed,
                activeGameIdx = active,
                conflicts = TeamCoachEngine.fearlessConflicts(trimmed, st.fearlessMode)
            )
        }
    }

    fun setFearlessMode(mode: FearlessMode) {
        _uiState.update { st ->
            st.copy(
                fearlessMode = mode,
                conflicts = TeamCoachEngine.fearlessConflicts(st.games, mode)
            )
        }
    }

    fun selectGameIndex(index: Int) {
        if (index in _uiState.value.games.indices) {
            _uiState.update { it.copy(activeGameIdx = index) }
        }
    }

    fun addNextSeriesGame() {
        _uiState.update { st ->
            if (st.games.size >= st.seriesFormat || TeamCoachEngine.seriesOver(st.games, st.seriesFormat)) {
                return@update st
            }
            val nextSide = st.games.lastOrNull()?.let { TeamCoachEngine.nextOurSide(it) } ?: Side.BLUE
            val nextList = st.games + SeriesGame(ourSide = nextSide)
            st.copy(
                games = nextList,
                activeGameIdx = nextList.lastIndex,
                conflicts = TeamCoachEngine.fearlessConflicts(nextList, st.fearlessMode)
            )
        }
    }

    fun setGameOurSide(index: Int, side: Side) {
        _uiState.update { st ->
            val list = st.games.toMutableList()
            if (index !in list.indices) return@update st
            list[index] = list[index].copy(ourSide = side)
            st.copy(
                games = list,
                conflicts = TeamCoachEngine.fearlessConflicts(list, st.fearlessMode)
            )
        }
    }

    fun setGameResult(index: Int, result: SeriesGameResult) {
        _uiState.update { st ->
            val list = st.games.toMutableList()
            if (index !in list.indices) return@update st
            list[index] = list[index].copy(result = result)
            st.copy(games = list)
        }
    }

    fun setGameDraftPick(index: Int, side: Side, roleSlot: Int, champId: String?) {
        _uiState.update { st ->
            val list = st.games.toMutableList()
            if (index !in list.indices) return@update st
            list[index] = list[index].copy(draft = list[index].draft.withPick(side, roleSlot, champId))
            st.copy(
                games = list,
                conflicts = TeamCoachEngine.fearlessConflicts(list, st.fearlessMode)
            )
        }
    }

    fun syncDraftFromCurrentGame(onSend: (Draft) -> Unit) {
        val g = _uiState.value.games.getOrNull(_uiState.value.activeGameIdx) ?: return
        onSend(g.draft)
    }

    fun resetSeries() {
        _uiState.update {
            it.copy(
                games = listOf(SeriesGame()),
                activeGameIdx = 0,
                conflicts = emptyList()
            )
        }
    }

    // --- Pro Meta (Leaguepedia) ---

    fun loadLeagueMeta(leagueId: String, forceRefresh: Boolean = false) {
        _uiState.update {
            it.copy(
                selectedLeagueId = leagueId,
                leagueGamesState = AsyncState.Loading,
                selectedTeamName = null,
                teamProfile = null
            )
        }
        viewModelScope.launch {
            try {
                val games = LeaguepediaClient.fetchLeagueGames(leagueId, forceRefresh)
                val report = TeamCoachEngine.aggregateMeta(games)
                val teams = TeamCoachEngine.teamsIn(games)
                _uiState.update {
                    it.copy(
                        leagueGamesState = AsyncState.Success(games),
                        metaReport = report,
                        teams = teams
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        leagueGamesState = AsyncState.Error(e.message ?: "Błąd pobierania mety Leaguepedia.")
                    )
                }
            }
        }
    }

    fun selectProTeam(teamName: String?) {
        val games = (_uiState.value.leagueGamesState as? AsyncState.Success)?.data ?: return
        if (teamName.isNullOrBlank()) {
            _uiState.update { it.copy(selectedTeamName = null, teamProfile = null) }
        } else {
            val profile = TeamCoachEngine.teamProfile(games, teamName)
            _uiState.update { it.copy(selectedTeamName = teamName, teamProfile = profile) }
        }
    }
}
