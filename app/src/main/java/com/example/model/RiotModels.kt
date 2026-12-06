package com.example.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AccountDto(
    val puuid: String = "",
    val gameName: String = "",
    val tagLine: String = ""
)

@Serializable
data class SummonerDto(
    val id: String = "",
    val accountId: String = "",
    val puuid: String = "",
    val profileIconId: Int = 29,
    val summonerLevel: Long = 0L
)

@Serializable
data class LeagueEntryDto(
    val leagueId: String = "",
    val queueType: String = "",
    val tier: String = "UNRANKED",
    val rank: String = "",
    val leaguePoints: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val hotStreak: Boolean = false,
    val veteran: Boolean = false,
    val freshBlood: Boolean = false,
    val inactive: Boolean = false
)

@Serializable
data class MasteryDto(
    val championId: Int = 0,
    val championLevel: Int = 0,
    val championPoints: Long = 0L,
    val lastPlayTime: Long = 0L
)

@Serializable
data class RiotMatchDto(
    val metadata: MatchMetadataDto = MatchMetadataDto(),
    val info: MatchInfoDto = MatchInfoDto()
)

@Serializable
data class MatchMetadataDto(
    val matchId: String = "",
    val participants: List<String> = emptyList()
)

@Serializable
data class MatchInfoDto(
    val gameCreation: Long = 0L,
    val gameDuration: Long = 0L,
    val gameEndTimestamp: Long = 0L,
    val gameMode: String = "CLASSIC",
    val gameType: String = "MATCHED_GAME",
    val gameVersion: String = "",
    val queueId: Int = 420,
    val participants: List<MatchParticipantDto> = emptyList(),
    val teams: List<MatchTeamDto> = emptyList()
)

@Serializable
data class MatchParticipantDto(
    val puuid: String = "",
    val riotIdGameName: String? = null,
    val riotIdTagline: String? = null,
    val summonerName: String? = null,
    val championId: Int = 0,
    val championName: String = "",
    val teamId: Int = 100,
    val teamPosition: String = "",
    val individualPosition: String = "",
    val win: Boolean = false,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    val totalMinionsKilled: Int = 0,
    val neutralMinionsKilled: Int = 0,
    val totalDamageDealtToChampions: Int = 0,
    val physicalDamageDealtToChampions: Int = 0,
    val magicDamageDealtToChampions: Int = 0,
    val trueDamageDealtToChampions: Int = 0,
    val totalDamageTaken: Int = 0,
    val damageSelfMitigated: Int = 0,
    val goldEarned: Int = 0,
    val visionScore: Int = 0,
    val wardsPlaced: Int = 0,
    val wardsKilled: Int = 0,
    val detectorWardsPlaced: Int = 0,
    val timeCCingOthers: Int = 0,
    val totalHeal: Int = 0,
    val totalHealsOnTeammates: Int = 0,
    val objectivesStolen: Int = 0,
    val turretKills: Int = 0,
    val inhibitorKills: Int = 0,
    val largestKillingSpree: Int = 0,
    val bountyLevel: Int = 0,
    val doubleKills: Int = 0,
    val tripleKills: Int = 0,
    val quadraKills: Int = 0,
    val pentaKills: Int = 0,
    val firstBloodKill: Boolean = false,
    val firstBloodAssist: Boolean = false,
    val totalTimeSpentDead: Int = 0,
    val longestTimeSpentLiving: Int = 0,
    val timePlayed: Int = 0,
    val gameEndedInEarlySurrender: Boolean = false,
    val item0: Int = 0,
    val item1: Int = 0,
    val item2: Int = 0,
    val item3: Int = 0,
    val item4: Int = 0,
    val item5: Int = 0,
    val item6: Int = 0,
    val summoner1Id: Int = 0,
    val summoner2Id: Int = 0,
    val perks: MatchPerksDto? = null,
    val challenges: MatchChallengesDto? = null
)

@Serializable
data class MatchPerksDto(
    val styles: List<MatchPerkStyleDto> = emptyList()
)

@Serializable
data class MatchPerkStyleDto(
    val style: Int = 0
)

@Serializable
data class MatchChallengesDto(
    val soloKills: Int? = null,
    val dragonKills: Int? = null,
    val bountyGold: Double? = null,
    val maxCsAdvantageOnLaneOpponent: Double? = null,
    val skillshotsHit: Int? = null,
    val skillshotsDodged: Int? = null,
    val teamDamagePercentage: Double? = null,
    val enemyMissedCS: Int? = null,
    val goldPerMinute: Double? = null
)

@Serializable
data class MatchTeamDto(
    val teamId: Int = 100,
    val win: Boolean = false,
    val objectives: MatchTeamObjectivesDto? = null,
    val bans: List<MatchBanDto> = emptyList()
)

@Serializable
data class MatchTeamObjectivesDto(
    val baron: ObjectiveCountDto? = null,
    val dragon: ObjectiveCountDto? = null,
    val tower: ObjectiveCountDto? = null,
    val inhibitor: ObjectiveCountDto? = null,
    val riftHerald: ObjectiveCountDto? = null
)

@Serializable
data class ObjectiveCountDto(val kills: Int = 0)

@Serializable
data class MatchBanDto(
    val championId: Int = -1,
    val pickTurn: Int = 0,
    val teamId: Int = 100
)

@Serializable
data class SpectatorGameDto(
    val gameId: Long = 0L,
    val gameQueueConfigId: Long? = null,
    val gameMode: String = "CLASSIC",
    val gameType: String = "MATCHED_GAME",
    val gameLength: Long = 0L,
    val mapId: Long = 11L,
    val participants: List<SpectatorParticipantDto> = emptyList(),
    val bannedChampions: List<MatchBanDto> = emptyList()
)

@Serializable
data class SpectatorParticipantDto(
    val puuid: String? = null,
    val riotId: String? = null,
    val summonerName: String? = null,
    val championId: Int = 0,
    val teamId: Int = 100,
    val spell1Id: Int = 0,
    val spell2Id: Int = 0,
    val perks: SpectatorPerksDto? = null
)

@Serializable
data class SpectatorPerksDto(
    val perkIds: List<Int> = emptyList(),
    val perkStyle: Int = 0,
    val perkSubStyle: Int = 0
)

// --- Domain Models for UI ---

data class SummonerProfile(
    val puuid: String,
    val gameName: String,
    val tagLine: String,
    val summonerId: String,
    val summonerLevel: Long,
    val profileIconId: Int,
    val region: String
)

data class RankedSummary(
    val queueType: String,
    val tier: String,
    val division: String,
    val lp: Int,
    val wins: Int,
    val losses: Int,
    val hotStreak: Boolean
)

data class ChampionMasteryItem(
    val championId: Int,
    val championName: String,
    val championLevel: Int,
    val championPoints: Long,
    val lastPlayTime: Long
)

data class MatchOpponentSummary(
    val championName: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int
)

data class MatchParticipantSummary(
    val summonerName: String,
    val puuid: String,
    val championName: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val cs: Int,
    val totalDamageDealt: Int,
    val goldEarned: Int,
    val win: Boolean,
    val teamId: Int,
    val items: List<Int>,
    val opScore: Double
)

data class MatchSummary(
    val matchId: String,
    val gameMode: String,
    val gameDuration: Long,
    val gameEndTimestamp: Long,
    val win: Boolean,
    val championName: String,
    val championId: Int,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val totalDamageDealt: Int,
    val goldEarned: Int,
    val cs: Int,
    val visionScore: Int,
    val items: List<Int>,
    val summoner1Id: Int,
    val summoner2Id: Int,
    val primaryStyleId: Int,
    val subStyleId: Int,
    val opScore: Double,
    val opponent: MatchOpponentSummary?,
    val participants: List<MatchParticipantSummary>
)

data class LiveParticipant(
    val puuid: String,
    val summonerName: String,
    val championId: Int,
    val championName: String,
    val teamId: Int,
    val spell1Id: Int,
    val spell2Id: Int,
    val rankedTier: String,
    val rankedDivision: String,
    val rankedLP: Int,
    val rankedWins: Int,
    val rankedLosses: Int,
    val perkIds: List<Int>,
    val perkStyle: Int,
    val perkSubStyle: Int
)

data class LiveBan(
    val championId: Int,
    val championName: String,
    val teamId: Int,
    val pickTurn: Int
)

data class LiveGameInfo(
    val gameId: Long,
    val gameMode: String,
    val gameType: String,
    val gameLength: Long,
    val mapId: Long,
    val queueConfigId: Long?,
    val participants: List<LiveParticipant>,
    val bans: List<LiveBan>
)

data class DetailedParticipant(
    val puuid: String,
    val summonerName: String,
    val tagLine: String,
    val championName: String,
    val championId: Int,
    val teamId: Int,
    val win: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val kda: Double,
    val cs: Int,
    val csPerMin: Double,
    val totalDamageDealt: Int,
    val damageTaken: Int,
    val damageShare: Double,
    val killParticipation: Double,
    val goldEarned: Int,
    val goldPerMin: Int,
    val dmgPerGold: Double,
    val visionScore: Int,
    val wardsPlaced: Int,
    val wardsKilled: Int,
    val controlWardsPlaced: Int,
    val timeCCingOthers: Int,
    val totalHeal: Int,
    val totalHealsOnTeammates: Int,
    val damageSelfMitigated: Int,
    val objectivesStolen: Int,
    val turretKills: Int,
    val largestKillingSpree: Int,
    val bountyLevel: Int,
    val items: List<Int>,
    val summoner1Id: Int,
    val summoner2Id: Int,
    val teamPosition: String,
    val primaryStyleId: Int,
    val subStyleId: Int,
    val firstBloodKill: Boolean,
    val doubleKills: Int,
    val tripleKills: Int,
    val quadraKills: Int,
    val pentaKills: Int,
    val perfScore: Int,
    val insights: List<PlayerInsight>
)

data class PlayerInsight(
    val text: String,
    val type: InsightType
)

enum class InsightType { POSITIVE, NEGATIVE, NEUTRAL }

data class DetailedTeam(
    val teamId: Int,
    val win: Boolean,
    val baron: Int,
    val dragon: Int,
    val tower: Int,
    val inhibitor: Int,
    val riftHerald: Int,
    val bans: List<LiveBan>
)

data class DetailedMatch(
    val matchId: String,
    val gameMode: String,
    val gameType: String,
    val gameDuration: Long,
    val gameEndTimestamp: Long,
    val participants: List<DetailedParticipant>,
    val teams: List<DetailedTeam>,
    val mvp: DetailedParticipant?,
    val weakLink: DetailedParticipant?,
    val gameInsights: List<String>
)

data class ChampionDetailStats(
    val championName: String,
    val puuid: String,
    val region: String,
    val totalGames: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val avgKda: Double,
    val avgKills: Double,
    val avgDeaths: Double,
    val avgAssists: Double,
    val avgCsPerMin: Double,
    val avgDamage: Int,
    val avgGold: Int,
    val avgVisionScore: Double,
    val avgGameDuration: Int,
    val performanceScore: Double,
    val commonItems: List<Pair<Int, Int>>,
    val matches: List<ChampionMatchEntry>,
    val matchups: List<ChampionMatchup>,
    val roleDistribution: Map<String, Int>,
    val bestGame: ChampionGameHighlight?,
    val worstGame: ChampionGameHighlight?
)

data class ChampionMatchEntry(
    val matchId: String,
    val win: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val cs: Int,
    val csPerMin: Double,
    val totalDamage: Int,
    val goldEarned: Int,
    val visionScore: Int,
    val gameDuration: Long,
    val gameEndTimestamp: Long,
    val items: List<Int>,
    val opScore: Double,
    val teamPosition: String,
    val opponentChampion: String?
)

data class ChampionMatchup(
    val championName: String,
    val games: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val avgKdaVs: Double
)

data class ChampionGameHighlight(
    val matchId: String,
    val win: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val kda: Double,
    val totalDamage: Int,
    val gameDuration: Long,
    val gameEndTimestamp: Long,
    val opScore: Double
)

enum class LoLRegion(val code: String, val label: String, val cluster: String) {
    EUN1("EUN1", "EUNE", "europe"),
    EUW1("EUW1", "EUW", "europe"),
    NA1("NA1", "NA", "americas"),
    KR("KR", "KR", "asia"),
    TR1("TR1", "TR", "europe"),
    BR1("BR1", "BR", "americas"),
    LA1("LA1", "LAN", "americas"),
    LA2("LA2", "LAS", "americas"),
    JP1("JP1", "JP", "asia"),
    OC1("OC1", "OCE", "sea"),
    RU("RU", "RU", "europe");

    companion object {
        fun fromCode(code: String): LoLRegion =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EUW1

        fun clusterFor(code: String): String = when (code.uppercase()) {
            "NA1", "BR1", "LA1", "LA2" -> "americas"
            "KR", "JP1" -> "asia"
            "OC1", "PH2", "SG2", "TH2", "TW2", "VN2" -> "sea"
            else -> "europe"
        }

        fun shardGroupFor(code: String): List<String> = when (code.lowercase()) {
            "euw1" -> listOf("euw1", "eun1", "tr1", "ru")
            "eun1" -> listOf("eun1", "euw1", "tr1", "ru")
            "tr1" -> listOf("tr1", "euw1", "eun1", "ru")
            "ru" -> listOf("ru", "euw1", "eun1", "tr1")
            "na1" -> listOf("na1", "la1", "la2", "br1", "oc1")
            "br1" -> listOf("br1", "na1", "la1", "la2", "oc1")
            "la1" -> listOf("la1", "la2", "na1", "br1", "oc1")
            "la2" -> listOf("la2", "la1", "na1", "br1", "oc1")
            "oc1" -> listOf("oc1", "na1", "la1", "la2", "br1")
            "kr" -> listOf("kr", "jp1")
            "jp1" -> listOf("jp1", "kr")
            else -> listOf(code.lowercase())
        }
    }
}
