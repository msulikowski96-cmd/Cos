package com.example.model

import kotlinx.serialization.Serializable

@Serializable
data class TeamPlayerRef(
    val gameName: String = "",
    val tagLine: String = "",
    val region: String = "EUW1",
    val puuid: String = ""
)

@Serializable
data class RosterSlot(
    val role: String = "T", // T, J, M, A, S
    val player: TeamPlayerRef? = null
)

data class PoolLine(
    val id: String,
    val games: Int,
    val wins: Int,
    val lastPlayed: Long,
    val masteryPoints: Long?
)

data class ScoutedPlayer(
    val name: String,
    val champions: List<PoolLine>
)

data class BanReason(
    val player: String,
    val games: Int,
    val winRate: Int,
    val masteryPoints: Long?
)

data class BanSuggestion(
    val id: String,
    val score: Double,
    val reasons: List<BanReason>
)

data class RankInfo(
    val queue: String, // "solo" | "flex"
    val tier: String,
    val division: String,
    val lp: Int,
    val wins: Int,
    val losses: Int
)

data class ChampionLine(
    val id: String,
    val games: Int,
    val wins: Int,
    val winRate: Double,
    val kda: Double,
    val csPerMin: Double,
    val role: Role?,
    val lastPlayed: Long,
    val masteryPoints: Long?
)

data class MasteryTopEntry(
    val id: String,
    val points: Long,
    val level: Int,
    val lastPlayed: Long
)

data class PlayerReport(
    val accountGameName: String,
    val accountTagLine: String,
    val region: String,
    val ranks: List<RankInfo>,
    val games: Int,
    val wins: Int,
    val winRate: Double,
    val roles: Map<Role, Int>,
    val mainRole: Role?,
    val form: List<String>, // "W" | "L"
    val kda: Double,
    val csPerMin: Double,
    val damagePerMin: Int,
    val killParticipation: Double,
    val visionPerMin: Double,
    val champions: List<ChampionLine>,
    val newPicks: List<String>,
    val masteryTop: List<MasteryTopEntry>,
    val lastGameAt: Long?,
    val sampleNote: String
)

enum class FearlessMode(val label: String) {
    OFF("Bez limitu"),
    HARD("Hard Fearless"),
    SOFT("Soft Fearless")
}

enum class SeriesGameResult { WIN, LOSS, NONE }

data class SeriesGame(
    val ourSide: Side = Side.BLUE,
    val draft: Draft = Draft(),
    val result: SeriesGameResult = SeriesGameResult.NONE
)

data class FearlessConflict(
    val gameIndex: Int,
    val side: Side,
    val champId: String,
    val reason: String
)

// Pro Meta (Leaguepedia)
data class LeagueDef(
    val id: String,
    val label: String,
    val league: String,
    val region: String
)

data class ProSide(
    val team: String,
    val picks: List<String>,
    val bans: List<String>
)

data class ProGame(
    val id: String,
    val date: Long,
    val league: String,
    val tournament: String,
    val patch: String,
    val blue: ProSide,
    val red: ProSide,
    val winner: Side?
)

data class ChampionMetaRow(
    val id: String,
    val picks: Int,
    val bans: Int,
    val wins: Int,
    val presence: Double,
    val winRate: Double,
    val blueWinRate: Double?,
    val redWinRate: Double?,
    val roles: Map<Role, Int>
)

data class MetaReport(
    val games: Int,
    val from: Long?,
    val to: Long?,
    val patches: List<String>,
    val blueWinRate: Double,
    val champions: List<ChampionMetaRow>
)

data class CountLine(
    val id: String,
    val games: Int,
    val wins: Int
)

data class ProSideRecord(
    val games: Int,
    val wins: Int
)

data class ProRecentMatch(
    val date: Long,
    val tournament: String,
    val opponent: String,
    val side: Side,
    val win: Boolean?,
    val picks: List<String>,
    val bans: List<String>,
    val opponentPicks: List<String>
)

data class ProTeamProfile(
    val team: String,
    val games: Int,
    val wins: Int,
    val blue: ProSideRecord,
    val red: ProSideRecord,
    val picksByRole: Map<Role, List<CountLine>>,
    val bansBy: List<Pair<String, Int>>,
    val bansAgainst: List<Pair<String, Int>>,
    val recent: List<ProRecentMatch>
)
