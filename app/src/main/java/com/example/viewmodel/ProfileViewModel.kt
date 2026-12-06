package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudFavorite
import com.example.data.FirestoreRepository
import com.example.data.LocalPrefsStore
import com.example.data.LocalRecentSearch
import com.example.engine.AnalysisEngineV2
import com.example.model.*
import com.example.network.GeminiAiService
import com.example.network.RiotApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

data class SummonerBundle(
    val profile: SummonerProfile,
    val ranked: List<RankedSummary>,
    val mastery: List<ChampionMasteryItem>,
    val matches: List<MatchSummary>,
    val rawMatches: List<RiotMatchDto>,
    val analysis: PlayerAnalysisV2,
    val rawStats: RawPlayerStats
)

data class ProfileUiState(
    val gameNameInput: String = "",
    val tagLineInput: String = "",
    val regionInput: String = "EUW1",
    val activeSubTab: Int = 0, // 0 = Przeglad, 1 = Analiza V2, 2 = Na zywo, 3 = Trener AI
    val recentSearches: List<LocalRecentSearch> = emptyList(),
    val cloudFavorites: List<CloudFavorite> = emptyList(),
    val bundleState: AsyncState<SummonerBundle> = AsyncState.Idle,
    val isLoadingMore: Boolean = false,
    val liveGameState: AsyncState<LiveGameInfo?> = AsyncState.Idle,
    val liveInsightsState: AsyncState<LiveInsightsResult> = AsyncState.Idle,
    val aiReportState: AsyncState<AiReport> = AsyncState.Idle,
    val matchDetailState: AsyncState<DetailedMatch> = AsyncState.Idle,
    val championDetail: ChampionDetailStats? = null,
    val favoriteMessage: String? = null
)

class ProfileViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val prefs = LocalPrefsStore(application)
    private val firestore = FirestoreRepository(application)

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            regionInput = prefs.getPreferredRegion(),
            recentSearches = prefs.getRecentSearches()
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var favoritesJob: Job? = null

    fun bindAuthenticatedUser(uid: String?) {
        favoritesJob?.cancel()
        if (uid.isNullOrBlank()) {
            _uiState.update { it.copy(cloudFavorites = emptyList()) }
            return
        }
        favoritesJob = viewModelScope.launch {
            firestore.syncUserProfile()
            firestore.observeFavorites(uid).collect { res ->
                res.onSuccess { list ->
                    _uiState.update { it.copy(cloudFavorites = list) }
                }
            }
        }
    }

    fun updateInputs(gameName: String? = null, tagLine: String? = null, region: String? = null) {
        if (region != null) prefs.setPreferredRegion(region)
        _uiState.update {
            it.copy(
                gameNameInput = gameName ?: it.gameNameInput,
                tagLineInput = tagLine ?: it.tagLineInput,
                regionInput = region ?: it.regionInput
            )
        }
    }

    fun selectSubTab(idx: Int) {
        _uiState.update { it.copy(activeSubTab = idx) }
    }

    fun searchSummoner(
        gameName: String = _uiState.value.gameNameInput,
        tagLine: String = _uiState.value.tagLineInput,
        region: String = _uiState.value.regionInput
    ) {
        val cleanName = gameName.trim()
        val cleanTag = tagLine.trim().removePrefix("#").ifBlank { LoLRegion.fromCode(region).label }
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(bundleState = AsyncState.Error("Podaj Riot ID (np. Nick i Tag).")) }
            return
        }

        _uiState.update {
            it.copy(
                gameNameInput = cleanName,
                tagLineInput = cleanTag,
                regionInput = region,
                bundleState = AsyncState.Loading,
                liveGameState = AsyncState.Idle,
                liveInsightsState = AsyncState.Idle,
                aiReportState = AsyncState.Idle
            )
        }

        viewModelScope.launch {
            try {
                val profile = RiotApiClient.fetchSummonerProfile(cleanName, cleanTag, region)
                val recent = prefs.addRecentSearch(profile.gameName, profile.tagLine, profile.region)
                _uiState.update { it.copy(recentSearches = recent) }

                val rankedDeferred = async { RiotApiClient.fetchRanked(profile.puuid, profile.summonerId, profile.region) }
                val masteryDeferred = async { RiotApiClient.fetchMasteries(profile.puuid, profile.region) }
                val matchesDeferred = async { RiotApiClient.fetchMatchesWithRaw(profile.puuid, profile.region, count = 20, start = 0) }

                val ranked = rankedDeferred.await()
                val mastery = masteryDeferred.await()
                val (matches, rawMatches) = matchesDeferred.await()

                val soloTier = ranked.firstOrNull { it.queueType == "RANKED_SOLO_5x5" }?.tier
                val v2Inputs = rawMatches.mapNotNull { AnalysisEngineV2.toMatchDataV2(it, profile.puuid) }
                val analysis = AnalysisEngineV2.computeIndependentAnalysisV2(v2Inputs, soloTier)
                val rawStats = AnalysisEngineV2.computeRawStats(v2Inputs, analysis)

                val bundle = SummonerBundle(
                    profile = profile,
                    ranked = ranked,
                    mastery = mastery,
                    matches = matches,
                    rawMatches = rawMatches,
                    analysis = analysis,
                    rawStats = rawStats
                )
                _uiState.update { it.copy(bundleState = AsyncState.Success(bundle)) }
                checkLiveGame(profile.puuid, profile.region)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(bundleState = AsyncState.Error(e.message ?: "Nie udało się pobrać danych przywoływacza."))
                }
            }
        }
    }

    fun loadMoreMatches() {
        val current = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        if (_uiState.value.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            try {
                val start = current.matches.size
                val (extraMatches, extraRaw) = RiotApiClient.fetchMatchesWithRaw(
                    puuid = current.profile.puuid,
                    regionCode = current.profile.region,
                    count = 15,
                    start = start
                )
                val combinedSummaries = (current.matches + extraMatches).distinctBy { it.matchId }
                val combinedRaw = (current.rawMatches + extraRaw).distinctBy { it.metadata.matchId }
                val soloTier = current.ranked.firstOrNull { it.queueType == "RANKED_SOLO_5x5" }?.tier
                val v2Inputs = combinedRaw.mapNotNull { AnalysisEngineV2.toMatchDataV2(it, current.profile.puuid) }
                val analysis = AnalysisEngineV2.computeIndependentAnalysisV2(v2Inputs, soloTier)
                val rawStats = AnalysisEngineV2.computeRawStats(v2Inputs, analysis)

                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        bundleState = AsyncState.Success(
                            current.copy(
                                matches = combinedSummaries,
                                rawMatches = combinedRaw,
                                analysis = analysis,
                                rawStats = rawStats
                            )
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun checkLiveGame(puuid: String? = null, region: String? = null) {
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data
        val targetPuuid = puuid ?: bundle?.profile?.puuid ?: return
        val targetRegion = region ?: bundle?.profile?.region ?: return
        _uiState.update { it.copy(liveGameState = AsyncState.Loading) }

        viewModelScope.launch {
            try {
                val live = RiotApiClient.fetchLiveGameInfo(targetPuuid, targetRegion)
                _uiState.update { it.copy(liveGameState = AsyncState.Success(live)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(liveGameState = AsyncState.Error(e.message ?: "Błąd sprawdzania gry na żywo."))
                }
            }
        }
    }

    fun generateLiveInsights() {
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        val live = (_uiState.value.liveGameState as? AsyncState.Success)?.data ?: return
        _uiState.update { it.copy(liveInsightsState = AsyncState.Loading) }

        viewModelScope.launch {
            try {
                val res = GeminiAiService.generateLiveInsights(live, bundle.profile.puuid)
                _uiState.update { it.copy(liveInsightsState = AsyncState.Success(res)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(liveInsightsState = AsyncState.Error(e.localizedMessage ?: "Błąd analizy AI meczu na żywo."))
                }
            }
        }
    }

    fun generateAiReport() {
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        _uiState.update { it.copy(aiReportState = AsyncState.Loading) }

        viewModelScope.launch {
            try {
                val report = GeminiAiService.generateSummonerReport(
                    profile = bundle.profile,
                    ranked = bundle.ranked,
                    analysis = bundle.analysis,
                    rawStats = bundle.rawStats,
                    mastery = bundle.mastery
                )
                _uiState.update { it.copy(aiReportState = AsyncState.Success(report)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(aiReportState = AsyncState.Error(e.localizedMessage ?: "Nie udało się wygenerować raportu AI."))
                }
            }
        }
    }

    fun loadMatchDetail(matchId: String) {
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        _uiState.update { it.copy(matchDetailState = AsyncState.Loading) }
        viewModelScope.launch {
            try {
                val detail = RiotApiClient.fetchDetailedMatch(matchId, bundle.profile.region)
                _uiState.update { it.copy(matchDetailState = AsyncState.Success(detail)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(matchDetailState = AsyncState.Error(e.message ?: "Błąd ładowania szczegółów meczu."))
                }
            }
        }
    }

    fun openChampionDetail(championName: String) {
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        val detail = RiotApiClient.buildChampionDetailStats(
            championName = championName,
            puuid = bundle.profile.puuid,
            regionCode = bundle.profile.region,
            rawMatches = bundle.rawMatches
        )
        _uiState.update { it.copy(championDetail = detail) }
    }

    fun toggleFavorite(isSignedIn: Boolean) {
        if (!isSignedIn) {
            _uiState.update { it.copy(favoriteMessage = "Zaloguj się przez Google, aby zapisywać ulubionych graczy w chmurze.") }
            return
        }
        val bundle = (_uiState.value.bundleState as? AsyncState.Success)?.data ?: return
        val p = bundle.profile
        val existing = _uiState.value.cloudFavorites.firstOrNull {
            it.gameName.equals(p.gameName, ignoreCase = true) &&
                it.tagLine.equals(p.tagLine, ignoreCase = true) &&
                it.region.equals(p.region, ignoreCase = true)
        }
        viewModelScope.launch {
            val res = if (existing != null) {
                firestore.removeFavorite(existing.id)
            } else {
                firestore.addFavorite(p.gameName, p.tagLine, p.region)
            }
            res.onSuccess {
                _uiState.update {
                    it.copy(favoriteMessage = if (existing != null) "Usunięto z ulubionych." else "Dodano do ulubionych w chmurze.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(favoriteMessage = err.localizedMessage ?: "Błąd zapisu ulubionego.")
                }
            }
        }
    }

    fun clearFavoriteMessage() {
        _uiState.update { it.copy(favoriteMessage = null) }
    }
}
