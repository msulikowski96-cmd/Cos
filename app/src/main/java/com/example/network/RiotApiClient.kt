package com.example.network

import com.example.BuildConfig
import com.example.data.static.ChampionCatalog
import com.example.engine.MatchAnalyzer
import com.example.engine.StatsUtils
import com.example.engine.TeamCoachEngine
import com.example.model.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class RiotApiException(val statusCode: Int, message: String) : Exception(message)

@Serializable
private data class ActiveShardDto(
    val puuid: String = "",
    val game: String = "lol",
    @SerialName("activeRegion") val activeRegion: String = ""
)

object RiotApiClient {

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
            requestTimeoutMillis = 20_000L
            connectTimeoutMillis = 12_000L
            socketTimeoutMillis = 20_000L
        }
    }

    private data class CacheEntry(val value: Any, val expiresAt: Long)
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private const val TTL_SHORT = 2 * 60 * 1000L
    private const val TTL_MEDIUM = 10 * 60 * 1000L
    private const val TTL_LONG = 60 * 60 * 1000L

    private val scoutSemaphore = Semaphore(3)

    fun hasApiKey(): Boolean {
        val key = BuildConfig.RIOT_API_KEY.trim()
        return key.isNotEmpty() && key != "RIOT_API_KEY_DEFAULT_VALUE"
    }

    private fun requireApiKey(): String {
        val key = BuildConfig.RIOT_API_KEY.trim()
        if (key.isEmpty() || key == "RIOT_API_KEY_DEFAULT_VALUE") {
            throw RiotApiException(
                401,
                "Brak klucza Riot API. Dodaj RIOT_API_KEY w panelu Secrets w AI Studio."
            )
        }
        return key
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <T : Any> getCached(key: String): T? {
        val entry = cache[key] ?: return null
        if (System.currentTimeMillis() > entry.expiresAt) {
            cache.remove(key)
            return null
        }
        return entry.value as? T
    }

    private fun putCache(key: String, value: Any, ttlMs: Long) {
        if (cache.size > 400) {
            val now = System.currentTimeMillis()
            cache.entries.removeIf { it.value.expiresAt < now }
        }
        cache[key] = CacheEntry(value, System.currentTimeMillis() + ttlMs)
    }

    private fun encodeSegment(raw: String): String =
        URLEncoder.encode(raw.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20")

    private suspend inline fun <reified T : Any> riotGet(
        url: String,
        cacheKey: String? = null,
        ttlMs: Long = TTL_MEDIUM
    ): T {
        if (cacheKey != null) {
            getCached<T>(cacheKey)?.let { return it }
        }
        val apiKey = requireApiKey()
        var lastError: Throwable? = null
        for (attempt in 0..2) {
            try {
                val response: HttpResponse = client.get(url) {
                    header("X-Riot-Token", apiKey)
                }
                when (response.status) {
                    HttpStatusCode.OK -> {
                        val parsed: T = response.body()
                        if (cacheKey != null) putCache(cacheKey, parsed, ttlMs)
                        return parsed
                    }
                    HttpStatusCode.TooManyRequests -> {
                        val retrySec = response.headers["Retry-After"]?.toLongOrNull() ?: 2L
                        if (attempt < 2) {
                            delay(min(retrySec, 6L) * 1000L)
                            continue
                        }
                        throw RiotApiException(429, "Limit zapytań Riot API (429). Spróbuj za chwilę.")
                    }
                    HttpStatusCode.NotFound ->
                        throw RiotApiException(404, "Nie znaleziono zasobu w Riot API.")
                    HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden ->
                        throw RiotApiException(
                            response.status.value,
                            "Nieprawidłowy lub wygasły klucz Riot API (${response.status.value}). Zaktualizuj RIOT_API_KEY w panelu Secrets."
                        )
                    else -> {
                        if (response.status.value >= 500 && attempt < 2) {
                            delay(700L * (attempt + 1))
                            continue
                        }
                        throw RiotApiException(
                            response.status.value,
                            "Błąd Riot API (${response.status.value})."
                        )
                    }
                }
            } catch (e: RiotApiException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) delay(500L * (attempt + 1))
            }
        }
        throw RiotApiException(503, lastError?.message ?: "Błąd połączenia z serwerem Riot Games.")
    }

    suspend fun fetchAccountByRiotId(
        gameName: String,
        tagLine: String,
        preferredRegion: String
    ): Pair<AccountDto, String> {
        val cleanName = encodeSegment(gameName)
        val cleanTag = encodeSegment(tagLine.removePrefix("#"))
        val primaryCluster = LoLRegion.clusterFor(preferredRegion)
        val clusters = listOf(primaryCluster, "europe", "americas", "asia").distinct()
        var lastException: RiotApiException? = null

        for (cluster in clusters) {
            val url = "https://$cluster.api.riotgames.com/riot/account/v1/accounts/by-riot-id/$cleanName/$cleanTag"
            try {
                val account = riotGet<AccountDto>(url, cacheKey = "acc:$cluster:$cleanName:$cleanTag", ttlMs = TTL_MEDIUM)
                val detectedRegion = fetchActivePlatform(account.puuid, cluster, preferredRegion)
                return account to detectedRegion
            } catch (e: RiotApiException) {
                if (e.statusCode != 404) throw e
                lastException = e
            }
        }
        throw lastException ?: RiotApiException(404, "Nie znaleziono gracza $gameName#$tagLine.")
    }

    private suspend fun fetchActivePlatform(
        puuid: String,
        cluster: String,
        fallbackRegion: String
    ): String {
        val key = "shard:$puuid"
        getCached<String>(key)?.let { return it }
        return try {
            val url = "https://$cluster.api.riotgames.com/riot/account/v1/active-shards/by-game/lol/by-puuid/$puuid"
            val res = riotGet<ActiveShardDto>(url, cacheKey = "shardDto:$puuid", ttlMs = TTL_LONG)
            val region = res.activeRegion.uppercase().ifBlank { fallbackRegion.uppercase() }
            putCache(key, region, TTL_LONG)
            region
        } catch (_: Exception) {
            fallbackRegion.uppercase()
        }
    }

    suspend fun fetchSummonerProfile(
        gameName: String,
        tagLine: String,
        regionCode: String
    ): SummonerProfile {
        val (account, detectedRegion) = fetchAccountByRiotId(gameName, tagLine, regionCode)
        val platform = detectedRegion.lowercase()
        val sumUrl = "https://$platform.api.riotgames.com/lol/summoner/v4/summoners/by-puuid/${account.puuid}"
        val summoner = try {
            riotGet<SummonerDto>(sumUrl, cacheKey = "sum:$platform:${account.puuid}", ttlMs = TTL_MEDIUM)
        } catch (e: RiotApiException) {
            if (e.statusCode == 404 && !detectedRegion.equals(regionCode, ignoreCase = true)) {
                val fb = regionCode.lowercase()
                riotGet(
                    "https://$fb.api.riotgames.com/lol/summoner/v4/summoners/by-puuid/${account.puuid}",
                    cacheKey = "sum:$fb:${account.puuid}",
                    ttlMs = TTL_MEDIUM
                )
            } else throw e
        }
        return SummonerProfile(
            puuid = account.puuid,
            gameName = account.gameName.ifBlank { gameName },
            tagLine = account.tagLine.ifBlank { tagLine },
            summonerId = summoner.id,
            summonerLevel = summoner.summonerLevel,
            profileIconId = summoner.profileIconId,
            region = detectedRegion
        )
    }

    suspend fun fetchRanked(puuid: String, summonerId: String, regionCode: String): List<RankedSummary> {
        val platform = regionCode.lowercase()
        val entries: List<LeagueEntryDto> = try {
            riotGet(
                "https://$platform.api.riotgames.com/lol/league/v4/entries/by-puuid/$puuid",
                cacheKey = "ranked:$platform:$puuid",
                ttlMs = TTL_SHORT
            )
        } catch (e: RiotApiException) {
            if (summonerId.isNotBlank()) {
                riotGet(
                    "https://$platform.api.riotgames.com/lol/league/v4/entries/by-summoner/$summonerId",
                    cacheKey = "rankedSum:$platform:$summonerId",
                    ttlMs = TTL_SHORT
                )
            } else emptyList()
        }
        return entries.map {
            RankedSummary(
                queueType = it.queueType,
                tier = it.tier,
                division = it.rank,
                lp = it.leaguePoints,
                wins = it.wins,
                losses = it.losses,
                hotStreak = it.hotStreak
            )
        }
    }

    suspend fun fetchMasteries(puuid: String, regionCode: String, topCount: Int = 20): List<ChampionMasteryItem> {
        val platform = regionCode.lowercase()
        val raw: List<MasteryDto> = riotGet(
            "https://$platform.api.riotgames.com/lol/champion-mastery/v4/champion-masteries/by-puuid/$puuid/top?count=$topCount",
            cacheKey = "mastery:$platform:$puuid:$topCount",
            ttlMs = TTL_MEDIUM
        )
        return raw.map { m ->
            val champId = ChampionCatalog.CHAMP_ID_BY_KEY[m.championId] ?: "Champion${m.championId}"
            ChampionMasteryItem(
                championId = m.championId,
                championName = champId,
                championLevel = m.championLevel,
                championPoints = m.championPoints,
                lastPlayTime = m.lastPlayTime
            )
        }
    }

    suspend fun fetchMatchIds(puuid: String, regionCode: String, count: Int = 20, start: Int = 0): List<String> {
        val cluster = LoLRegion.clusterFor(regionCode)
        return riotGet(
            "https://$cluster.api.riotgames.com/lol/match/v5/matches/by-puuid/$puuid/ids?start=$start&count=$count",
            cacheKey = "matchIds:$cluster:$puuid:$start:$count",
            ttlMs = TTL_SHORT
        )
    }

    suspend fun fetchRawMatch(matchId: String, regionCode: String): RiotMatchDto {
        val cluster = LoLRegion.clusterFor(regionCode)
        return riotGet(
            "https://$cluster.api.riotgames.com/lol/match/v5/matches/$matchId",
            cacheKey = "match:$matchId",
            ttlMs = TTL_LONG
        )
    }

    suspend fun fetchMatchesWithRaw(
        puuid: String,
        regionCode: String,
        count: Int = 20,
        start: Int = 0
    ): Pair<List<MatchSummary>, List<RiotMatchDto>> = coroutineScope {
        val ids = fetchMatchIds(puuid, regionCode, count, start)
        val rawMatches = ids.chunked(5).flatMap { chunk ->
            chunk.map { id ->
                async {
                    try {
                        fetchRawMatch(id, regionCode)
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
        val summaries = rawMatches.mapNotNull { match -> toMatchSummary(match, puuid) }
        summaries to rawMatches
    }

    private fun toMatchSummary(match: RiotMatchDto, puuid: String): MatchSummary? {
        val info = match.info
        val participants = info.participants
        val me = participants.firstOrNull { it.puuid == puuid } ?: return null
        val durationMin = max(1.0, info.gameDuration / 60.0)

        fun calcOpScore(p: MatchParticipantDto): Double {
            val teamKills = max(1, participants.filter { it.teamId == p.teamId }.sumOf { it.kills })
            val cs = p.totalMinionsKilled + p.neutralMinionsKilled
            return StatsUtils.computeOpScore(
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                cs = cs,
                gameDuration = info.gameDuration,
                totalDamageDealt = p.totalDamageDealtToChampions,
                teamKills = teamKills,
                win = p.win
            )
        }

        val myRole = me.teamPosition.ifBlank { me.individualPosition }
        val opp = participants.firstOrNull {
            it.teamId != me.teamId &&
                (myRole.isNotBlank() && (it.teamPosition == myRole || it.individualPosition == myRole))
        }

        val primaryStyle = me.perks?.styles?.getOrNull(0)?.style ?: 0
        val subStyle = me.perks?.styles?.getOrNull(1)?.style ?: 0

        return MatchSummary(
            matchId = match.metadata.matchId,
            gameMode = info.gameMode,
            gameDuration = info.gameDuration,
            gameEndTimestamp = info.gameEndTimestamp,
            win = me.win,
            championName = ChampionCatalog.normalizeChampionId(me.championName),
            championId = me.championId,
            kills = me.kills,
            deaths = me.deaths,
            assists = me.assists,
            totalDamageDealt = me.totalDamageDealtToChampions,
            goldEarned = me.goldEarned,
            cs = me.totalMinionsKilled + me.neutralMinionsKilled,
            visionScore = me.visionScore,
            items = listOf(me.item0, me.item1, me.item2, me.item3, me.item4, me.item5, me.item6),
            summoner1Id = me.summoner1Id,
            summoner2Id = me.summoner2Id,
            primaryStyleId = primaryStyle,
            subStyleId = subStyle,
            opScore = calcOpScore(me),
            opponent = opp?.let {
                MatchOpponentSummary(
                    championName = ChampionCatalog.normalizeChampionId(it.championName),
                    kills = it.kills,
                    deaths = it.deaths,
                    assists = it.assists
                )
            },
            participants = participants.map { p ->
                MatchParticipantSummary(
                    summonerName = p.riotIdGameName ?: p.summonerName ?: p.championName,
                    puuid = p.puuid,
                    championName = ChampionCatalog.normalizeChampionId(p.championName),
                    kills = p.kills,
                    deaths = p.deaths,
                    assists = p.assists,
                    cs = p.totalMinionsKilled + p.neutralMinionsKilled,
                    totalDamageDealt = p.totalDamageDealtToChampions,
                    goldEarned = p.goldEarned,
                    win = p.win,
                    teamId = p.teamId,
                    items = listOf(p.item0, p.item1, p.item2, p.item3, p.item4, p.item5, p.item6),
                    opScore = calcOpScore(p)
                )
            }
        )
    }

    suspend fun fetchDetailedMatch(matchId: String, regionCode: String): DetailedMatch {
        val raw = fetchRawMatch(matchId, regionCode)
        val info = raw.info
        val durationMin = max(1.0, info.gameDuration / 60.0)
        val teamKillsMap = info.participants.groupBy { it.teamId }.mapValues { (_, list) ->
            max(1, list.sumOf { it.kills })
        }
        val teamDmgMap = info.participants.groupBy { it.teamId }.mapValues { (_, list) ->
            max(1, list.sumOf { it.totalDamageDealtToChampions })
        }

        val initialParticipants = info.participants.map { p ->
            val cs = p.totalMinionsKilled + p.neutralMinionsKilled
            val csPerMin = StatsUtils.r1(cs / durationMin)
            val tKills = teamKillsMap[p.teamId] ?: 1
            val tDmg = teamDmgMap[p.teamId] ?: 1
            val kp = StatsUtils.r1((p.kills + p.assists).toDouble() / tKills * 100.0)
            val dmgShare = StatsUtils.r1(p.totalDamageDealtToChampions.toDouble() / tDmg * 100.0)
            val pos = p.teamPosition.ifBlank { p.individualPosition }
            val kda = if (p.deaths == 0) (p.kills + p.assists).toDouble() else StatsUtils.r2((p.kills + p.assists).toDouble() / p.deaths)
            val perfScore = MatchAnalyzer.computePlayerScore(
                teamPosition = pos,
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                killParticipation = kp,
                csPerMin = csPerMin,
                visionScore = p.visionScore,
                controlWardsPlaced = p.detectorWardsPlaced,
                win = p.win,
                doubleKills = p.doubleKills,
                tripleKills = p.tripleKills,
                quadraKills = p.quadraKills,
                pentaKills = p.pentaKills
            )
            DetailedParticipant(
                puuid = p.puuid,
                summonerName = p.riotIdGameName ?: p.summonerName ?: p.championName,
                tagLine = p.riotIdTagline ?: "",
                championName = ChampionCatalog.normalizeChampionId(p.championName),
                championId = p.championId,
                teamId = p.teamId,
                win = p.win,
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                kda = kda,
                cs = cs,
                csPerMin = csPerMin,
                totalDamageDealt = p.totalDamageDealtToChampions,
                damageTaken = p.totalDamageTaken,
                damageShare = dmgShare,
                killParticipation = kp,
                goldEarned = p.goldEarned,
                goldPerMin = (p.goldEarned / durationMin).roundToInt(),
                dmgPerGold = if (p.goldEarned > 0) StatsUtils.r2(p.totalDamageDealtToChampions.toDouble() / p.goldEarned) else 0.0,
                visionScore = p.visionScore,
                wardsPlaced = p.wardsPlaced,
                wardsKilled = p.wardsKilled,
                controlWardsPlaced = p.detectorWardsPlaced,
                timeCCingOthers = p.timeCCingOthers,
                totalHeal = p.totalHeal,
                totalHealsOnTeammates = p.totalHealsOnTeammates,
                damageSelfMitigated = p.damageSelfMitigated,
                objectivesStolen = p.objectivesStolen,
                turretKills = p.turretKills,
                largestKillingSpree = p.largestKillingSpree,
                bountyLevel = p.bountyLevel,
                items = listOf(p.item0, p.item1, p.item2, p.item3, p.item4, p.item5, p.item6),
                summoner1Id = p.summoner1Id,
                summoner2Id = p.summoner2Id,
                teamPosition = pos,
                primaryStyleId = p.perks?.styles?.getOrNull(0)?.style ?: 0,
                subStyleId = p.perks?.styles?.getOrNull(1)?.style ?: 0,
                firstBloodKill = p.firstBloodKill,
                doubleKills = p.doubleKills,
                tripleKills = p.tripleKills,
                quadraKills = p.quadraKills,
                pentaKills = p.pentaKills,
                perfScore = perfScore,
                insights = emptyList()
            )
        }

        val enriched = initialParticipants.map { dp ->
            dp.copy(insights = MatchAnalyzer.analyzePlayer(dp, initialParticipants))
        }

        val teams = info.teams.map { t ->
            DetailedTeam(
                teamId = t.teamId,
                win = t.win,
                baron = t.objectives?.baron?.kills ?: 0,
                dragon = t.objectives?.dragon?.kills ?: 0,
                tower = t.objectives?.tower?.kills ?: 0,
                inhibitor = t.objectives?.inhibitor?.kills ?: 0,
                riftHerald = t.objectives?.riftHerald?.kills ?: 0,
                bans = t.bans.filter { it.championId > 0 }.map { b ->
                    LiveBan(
                        championId = b.championId,
                        championName = ChampionCatalog.CHAMP_ID_BY_KEY[b.championId] ?: "",
                        teamId = t.teamId,
                        pickTurn = b.pickTurn
                    )
                }
            )
        }

        return DetailedMatch(
            matchId = raw.metadata.matchId,
            gameMode = info.gameMode,
            gameType = info.gameType,
            gameDuration = info.gameDuration,
            gameEndTimestamp = info.gameEndTimestamp,
            participants = enriched,
            teams = teams,
            mvp = MatchAnalyzer.computeMVP(enriched),
            weakLink = MatchAnalyzer.computeWeakLink(enriched),
            gameInsights = MatchAnalyzer.generateGameInsights(enriched, teams, info.gameDuration)
        )
    }

    fun buildChampionDetailStats(
        championName: String,
        puuid: String,
        regionCode: String,
        rawMatches: List<RiotMatchDto>
    ): ChampionDetailStats? {
        val targetId = ChampionCatalog.normalizeChampionId(championName)
        val filtered = rawMatches.mapNotNull { match ->
            val p = match.info.participants.firstOrNull {
                it.puuid == puuid && ChampionCatalog.normalizeChampionId(it.championName).equals(targetId, ignoreCase = true)
            } ?: return@mapNotNull null
            match to p
        }
        if (filtered.isEmpty()) return null

        val itemCounts = mutableMapOf<Int, Int>()
        val roleCounts = mutableMapOf<String, Int>()
        val matchupMap = mutableMapOf<String, MutableList<Pair<Boolean, Double>>>()

        val entries = filtered.map { (match, p) ->
            val durMin = max(1.0, match.info.gameDuration / 60.0)
            val cs = p.totalMinionsKilled + p.neutralMinionsKilled
            val csPerMin = StatsUtils.r1(cs / durMin)
            val teamKills = max(1, match.info.participants.filter { it.teamId == p.teamId }.sumOf { it.kills })
            val opScore = StatsUtils.computeOpScore(
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                cs = cs,
                gameDuration = match.info.gameDuration,
                totalDamageDealt = p.totalDamageDealtToChampions,
                teamKills = teamKills,
                win = p.win
            )
            val pos = p.teamPosition.ifBlank { p.individualPosition }
            if (pos.isNotBlank()) roleCounts[pos] = (roleCounts[pos] ?: 0) + 1

            val opp = match.info.participants.firstOrNull {
                it.teamId != p.teamId && pos.isNotBlank() && (it.teamPosition == pos || it.individualPosition == pos)
            }
            val oppName = opp?.let { ChampionCatalog.normalizeChampionId(it.championName) }
            val kda = (p.kills + p.assists).toDouble() / max(1, p.deaths)
            if (oppName != null) {
                matchupMap.getOrPut(oppName) { mutableListOf() }.add(p.win to kda)
            }

            listOf(p.item0, p.item1, p.item2, p.item3, p.item4, p.item5).filter { it > 0 }.forEach { itemId ->
                itemCounts[itemId] = (itemCounts[itemId] ?: 0) + 1
            }

            ChampionMatchEntry(
                matchId = match.metadata.matchId,
                win = p.win,
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                cs = cs,
                csPerMin = csPerMin,
                totalDamage = p.totalDamageDealtToChampions,
                goldEarned = p.goldEarned,
                visionScore = p.visionScore,
                gameDuration = match.info.gameDuration,
                gameEndTimestamp = match.info.gameEndTimestamp,
                items = listOf(p.item0, p.item1, p.item2, p.item3, p.item4, p.item5, p.item6),
                opScore = opScore,
                teamPosition = pos,
                opponentChampion = oppName
            )
        }

        val total = entries.size
        val wins = entries.count { it.win }
        val sumK = entries.sumOf { it.kills }
        val sumD = entries.sumOf { it.deaths }
        val sumA = entries.sumOf { it.assists }
        val avgKda = StatsUtils.r2((sumK + sumA).toDouble() / max(1, sumD))
        val best = entries.maxByOrNull { it.opScore }
        val worst = entries.minByOrNull { it.opScore }

        return ChampionDetailStats(
            championName = targetId,
            puuid = puuid,
            region = regionCode,
            totalGames = total,
            wins = wins,
            losses = total - wins,
            winRate = StatsUtils.r1(wins.toDouble() / total * 100.0),
            avgKda = avgKda,
            avgKills = StatsUtils.r1(sumK.toDouble() / total),
            avgDeaths = StatsUtils.r1(sumD.toDouble() / total),
            avgAssists = StatsUtils.r1(sumA.toDouble() / total),
            avgCsPerMin = StatsUtils.r1(entries.map { it.csPerMin }.average()),
            avgDamage = entries.map { it.totalDamage }.average().roundToInt(),
            avgGold = entries.map { it.goldEarned }.average().roundToInt(),
            avgVisionScore = StatsUtils.r1(entries.map { it.visionScore }.average()),
            avgGameDuration = entries.map { it.gameDuration }.average().roundToInt(),
            performanceScore = StatsUtils.r1(entries.map { it.opScore }.average()),
            commonItems = itemCounts.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value },
            matches = entries,
            matchups = matchupMap.entries
                .sortedByDescending { it.value.size }
                .take(8)
                .map { (champ, gamesList) ->
                    val w = gamesList.count { it.first }
                    ChampionMatchup(
                        championName = champ,
                        games = gamesList.size,
                        wins = w,
                        losses = gamesList.size - w,
                        winRate = StatsUtils.r1(w.toDouble() / gamesList.size * 100.0),
                        avgKdaVs = StatsUtils.r2(gamesList.map { it.second }.average())
                    )
                },
            roleDistribution = roleCounts,
            bestGame = best?.let {
                ChampionGameHighlight(
                    matchId = it.matchId,
                    win = it.win,
                    kills = it.kills,
                    deaths = it.deaths,
                    assists = it.assists,
                    kda = StatsUtils.r2((it.kills + it.assists).toDouble() / max(1, it.deaths)),
                    totalDamage = it.totalDamage,
                    gameDuration = it.gameDuration,
                    gameEndTimestamp = it.gameEndTimestamp,
                    opScore = it.opScore
                )
            },
            worstGame = worst?.let {
                ChampionGameHighlight(
                    matchId = it.matchId,
                    win = it.win,
                    kills = it.kills,
                    deaths = it.deaths,
                    assists = it.assists,
                    kda = StatsUtils.r2((it.kills + it.assists).toDouble() / max(1, it.deaths)),
                    totalDamage = it.totalDamage,
                    gameDuration = it.gameDuration,
                    gameEndTimestamp = it.gameEndTimestamp,
                    opScore = it.opScore
                )
            }
        )
    }

    suspend fun fetchLiveSpectator(puuid: String, regionCode: String): Pair<SpectatorGameDto, String>? {
        val shards = LoLRegion.shardGroupFor(regionCode)
        for (shard in shards) {
            try {
                val dto: SpectatorGameDto = riotGet(
                    "https://$shard.api.riotgames.com/lol/spectator/v5/active-games/by-summoner/$puuid",
                    cacheKey = null
                )
                return dto to shard.uppercase()
            } catch (e: RiotApiException) {
                if (e.statusCode != 404) throw e
            }
        }
        return null
    }

    suspend fun fetchLiveGameInfo(puuid: String, regionCode: String): LiveGameInfo? = coroutineScope {
        val (game, activeShard) = fetchLiveSpectator(puuid, regionCode) ?: return@coroutineScope null
        val enriched = game.participants.map { p ->
            async {
                val rank = p.puuid?.takeIf { it.isNotBlank() }?.let { pid ->
                    try {
                        fetchRanked(pid, "", activeShard)
                            .firstOrNull { it.queueType == "RANKED_SOLO_5x5" }
                    } catch (_: Exception) {
                        null
                    }
                }
                val champId = ChampionCatalog.CHAMP_ID_BY_KEY[p.championId] ?: "Champion${p.championId}"
                LiveParticipant(
                    puuid = p.puuid.orEmpty(),
                    summonerName = p.riotId ?: p.summonerName ?: "Gracz",
                    championId = p.championId,
                    championName = champId,
                    teamId = p.teamId,
                    spell1Id = p.spell1Id,
                    spell2Id = p.spell2Id,
                    rankedTier = rank?.tier ?: "UNRANKED",
                    rankedDivision = rank?.division ?: "",
                    rankedLP = rank?.lp ?: 0,
                    rankedWins = rank?.wins ?: 0,
                    rankedLosses = rank?.losses ?: 0,
                    perkIds = p.perks?.perkIds ?: emptyList(),
                    perkStyle = p.perks?.perkStyle ?: 0,
                    perkSubStyle = p.perks?.perkSubStyle ?: 0
                )
            }
        }.awaitAll()

        LiveGameInfo(
            gameId = game.gameId,
            gameMode = game.gameMode,
            gameType = game.gameType,
            gameLength = game.gameLength,
            mapId = game.mapId,
            queueConfigId = game.gameQueueConfigId,
            participants = enriched,
            bans = game.bannedChampions.filter { it.championId > 0 }.map { b ->
                LiveBan(
                    championId = b.championId,
                    championName = ChampionCatalog.CHAMP_ID_BY_KEY[b.championId] ?: "",
                    teamId = 0,
                    pickTurn = b.pickTurn
                )
            }
        )
    }

    suspend fun fetchTeamPlayerReport(
        gameName: String,
        tagLine: String,
        regionCode: String,
        gamesCount: Int = 20
    ): PlayerReport = scoutSemaphore.withPermit {
        delay(120L)
        val (account, detectedRegion) = fetchAccountByRiotId(gameName, tagLine, regionCode)
        val platform = detectedRegion.lowercase()
        val entries: List<LeagueEntryDto> = try {
            riotGet(
                "https://$platform.api.riotgames.com/lol/league/v4/entries/by-puuid/${account.puuid}",
                cacheKey = "rankedDto:$platform:${account.puuid}",
                ttlMs = TTL_SHORT
            )
        } catch (_: Exception) {
            emptyList()
        }
        val masteries: List<MasteryDto> = try {
            riotGet(
                "https://$platform.api.riotgames.com/lol/champion-mastery/v4/champion-masteries/by-puuid/${account.puuid}/top?count=20",
                cacheKey = "masteryDto:$platform:${account.puuid}",
                ttlMs = TTL_MEDIUM
            )
        } catch (_: Exception) {
            emptyList()
        }
        val matchIds = fetchMatchIds(account.puuid, detectedRegion, count = gamesCount, start = 0)
        val matches = coroutineScope {
            matchIds.chunked(4).flatMap { chunk ->
                chunk.map { id ->
                    async {
                        try {
                            fetchRawMatch(id, detectedRegion)
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        }
        val compact = matches.map { TeamCoachEngine.compactMatch(it) }
        TeamCoachEngine.summarizePlayer(
            puuid = account.puuid,
            gameName = account.gameName.ifBlank { gameName },
            tagLine = account.tagLine.ifBlank { tagLine },
            region = detectedRegion,
            matches = compact,
            masteryList = masteries,
            entries = entries,
            requested = gamesCount
        )
    }
}
