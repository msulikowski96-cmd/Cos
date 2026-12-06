package com.example.network

import com.example.data.static.ChampionCatalog
import com.example.engine.TeamCoachEngine
import com.example.model.ProGame
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class CargoResponseDto(
    val cargoquery: List<CargoItemDto> = emptyList()
)

@Serializable
private data class CargoItemDto(
    val title: CargoRowTitleDto = CargoRowTitleDto()
)

@Serializable
private data class CargoRowTitleDto(
    @SerialName("DateTime UTC") val dateTimeUtc: String? = null,
    @SerialName("League") val league: String? = null,
    @SerialName("Tournament") val tournament: String? = null,
    @SerialName("Patch") val patch: String? = null,
    @SerialName("Team1") val team1: String? = null,
    @SerialName("Team2") val team2: String? = null,
    @SerialName("Team1Picks") val team1Picks: String? = null,
    @SerialName("Team2Picks") val team2Picks: String? = null,
    @SerialName("Team1Bans") val team1Bans: String? = null,
    @SerialName("Team2Bans") val team2Bans: String? = null,
    @SerialName("Winner") val winner: String? = null,
    @SerialName("GameId") val gameId: String? = null
)

object LeaguepediaClient {

    private const val ENDPOINT = "https://lol.fandom.com/api.php"
    private const val PAGE_SIZE = 500
    private const val MAX_GAMES = 2000
    private const val CACHE_TTL_MS = 3 * 60 * 60 * 1000L

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(jsonParser)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 25_000L
            connectTimeoutMillis = 12_000L
            socketTimeoutMillis = 25_000L
        }
    }

    private data class CachedLeagueGames(val games: List<ProGame>, val fetchedAt: Long)
    private val cache = ConcurrentHashMap<String, CachedLeagueGames>()
    private val mutexes = ConcurrentHashMap<String, Mutex>()

    private suspend fun fetchCargoPage(leagueName: String, offset: Int): List<CargoRowTitleDto> {
        var lastErr: Throwable? = null
        for (attempt in 0 until 3) {
            try {
                val response: HttpResponse = client.get(ENDPOINT) {
                    parameter("action", "cargoquery")
                    parameter("format", "json")
                    parameter("tables", "ScoreboardGames=SG")
                    parameter(
                        "fields",
                        "SG.DateTime_UTC,SG.League,SG.Tournament,SG.Patch,SG.Team1,SG.Team2,SG.Team1Picks,SG.Team2Picks,SG.Team1Bans,SG.Team2Bans,SG.Winner,SG.GameId"
                    )
                    parameter("where", "SG.League='$leagueName'")
                    parameter("order_by", "SG.DateTime_UTC DESC")
                    parameter("limit", PAGE_SIZE)
                    parameter("offset", offset)
                }
                if (response.status == HttpStatusCode.OK) {
                    val body: CargoResponseDto = response.body()
                    return body.cargoquery.map { it.title }
                }
                if (response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500) {
                    delay(1500L * (attempt + 1))
                    continue
                }
                throw Exception("Błąd Leaguepedia HTTP ${response.status.value}")
            } catch (e: Exception) {
                lastErr = e
                if (attempt < 2) delay(1500L * (attempt + 1))
            }
        }
        throw lastErr ?: Exception("Nie udało się pobrać danych Leaguepedia.")
    }

    suspend fun fetchLeagueGames(leagueId: String, forceRefresh: Boolean = false): List<ProGame> {
        val def = ChampionCatalog.LEAGUES.firstOrNull { it.id.equals(leagueId, ignoreCase = true) }
            ?: throw IllegalArgumentException("Nieznana liga: $leagueId")

        val mutex = mutexes.getOrPut(def.id) { Mutex() }
        return mutex.withLock {
            if (!forceRefresh) {
                val cached = cache[def.id]
                if (cached != null && System.currentTimeMillis() - cached.fetchedAt < CACHE_TTL_MS) {
                    return@withLock cached.games
                }
            }
            val collected = mutableListOf<ProGame>()
            var offset = 0
            while (collected.size < MAX_GAMES) {
                val rows = fetchCargoPage(def.league, offset)
                if (rows.isEmpty()) break
                for (r in rows) {
                    val rowMap = buildMap {
                        r.dateTimeUtc?.let { put("DateTime UTC", it) }
                        r.league?.let { put("League", it) }
                        r.tournament?.let { put("Tournament", it) }
                        r.patch?.let { put("Patch", it) }
                        r.team1?.let { put("Team1", it) }
                        r.team2?.let { put("Team2", it) }
                        r.team1Picks?.let { put("Team1Picks", it) }
                        r.team2Picks?.let { put("Team2Picks", it) }
                        r.team1Bans?.let { put("Team1Bans", it) }
                        r.team2Bans?.let { put("Team2Bans", it) }
                        r.winner?.let { put("Winner", it) }
                        r.gameId?.let { put("GameId", it) }
                    }
                    val parsed = TeamCoachEngine.gameFromRow(rowMap)
                    if (parsed != null) collected += parsed
                }
                if (rows.size < PAGE_SIZE) break
                offset += PAGE_SIZE
            }
            val result = collected.take(MAX_GAMES)
            cache[def.id] = CachedLeagueGames(result, System.currentTimeMillis())
            result
        }
    }
}
