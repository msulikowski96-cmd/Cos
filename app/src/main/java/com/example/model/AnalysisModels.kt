package com.example.model

enum class AnalysisRole(val key: String, val label: String) {
    TOP("TOP", "Top"),
    JUNGLE("JUNGLE", "Jungler"),
    MIDDLE("MIDDLE", "Mid"),
    BOTTOM("BOTTOM", "ADC"),
    UTILITY("UTILITY", "Support"),
    UNKNOWN("", "Nieznana");

    companion object {
        fun fromRaw(raw: String?): AnalysisRole {
            return when (raw?.uppercase()) {
                "TOP" -> TOP
                "JUNGLE" -> JUNGLE
                "MIDDLE" -> MIDDLE
                "BOTTOM" -> BOTTOM
                "UTILITY" -> UTILITY
                else -> UNKNOWN
            }
        }
    }
}

enum class ComponentKey(val label: String) {
    COMBAT("Wpływ bojowy"),
    ECONOMY("Ekonomia roli"),
    TEAMPLAY("Gra zespołowa"),
    VISION("Kontrola informacji"),
    SURVIVAL("Zarządzanie ryzykiem"),
    OBJECTIVES("Konwersja obiektów"),
    LANE("Presja we wczesnej grze")
}

data class MatchDataV2(
    val matchId: String,
    val gameMode: String,
    val gameDuration: Double,
    val gameEndTimestamp: Long,
    val win: Boolean,
    val championName: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val totalDamageDealt: Int,
    val goldEarned: Int,
    val cs: Int,
    val visionScore: Int,
    val teamKills: Int,
    val teamDamageDealt: Int,
    val doubleKills: Int,
    val tripleKills: Int,
    val quadraKills: Int,
    val pentaKills: Int,
    val wardsPlaced: Int,
    val wardsKilled: Int,
    val controlWardsPlaced: Int,
    val damageTaken: Int,
    val selfMitigatedDamage: Int,
    val soloKills: Int,
    val turretKills: Int,
    val firstBloodKill: Boolean,
    val firstBloodAssist: Boolean,
    val objectivesStolen: Int,
    val teamPosition: String,
    val physicalDamage: Int,
    val magicDamage: Int,
    val trueDamage: Int,
    val timeSpentDead: Int,
    val longestTimeAlive: Int,
    val dragonKills: Int,
    val inhibitorKills: Int,
    val bountyGold: Double,
    val maxCsAdvantage: Double,
    val skillshotsLanded: Int,
    val skillshotsDodged: Int,
    val teamDamagePct: Double,
    val enemyMissedCS: Int,
    val goldPerMinute: Double,
    val teamTurretKills: Int,
    val teamObjectivesStolen: Int,
    val hadAfkTeammate: Boolean,
    val wasAfk: Boolean
)

data class RoleTargets(
    val kda: Double,
    val csPerMin: Double,
    val damagePerMin: Double,
    val damageShare: Double,
    val killParticipation: Double,
    val visionPerMin: Double,
    val goldPerMin: Double,
    val deathsPer10: Double,
    val wardScorePer10: Double,
    val objectiveActions: Double,
    val lanePressure: Double,
    val assistsPer10: Double,
    val soloImpact: Double,
    val timeDeadPct: Double
)

data class TierMeans(
    val kda: Double,
    val csPerMin: Double,
    val visionPerMin: Double,
    val damagePerMin: Double,
    val killParticipation: Double,
    val deathsPer10: Double
)

data class DerivedMatch(
    val source: MatchDataV2,
    val role: AnalysisRole,
    val minutes: Double,
    val kda: Double,
    val csPerMin: Double,
    val damagePerMin: Double,
    val damageShare: Double,
    val kp: Double,
    val visionPerMin: Double,
    val goldPerMin: Double,
    val deathsPer10: Double,
    val timeDeadPct: Double,
    val wardScorePer10: Double,
    val objectiveActions: Double,
    val lanePressure: Double,
    val components: Map<ComponentKey, Double>,
    val score: Double
)

data class AnalysisMetric(
    val name: String,
    val value: Int,
    val maxValue: Int = 100,
    val rating: String,
    val description: String
)

data class ChampionBreakdownItem(
    val championName: String,
    val gamesPlayed: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val avgKills: Double,
    val avgDeaths: Double,
    val avgAssists: Double,
    val avgCs: Int,
    val avgCsPerMin: Double,
    val avgDamage: Int,
    val avgGold: Int,
    val avgVisionScore: Double,
    val kda: Double,
    val killParticipation: Double,
    val damageShare: Double,
    val performanceScore: Int,
    val adjustedWinRate: Double,
    val winRateLowerBound: Double
)

data class FormTrend(
    val recentWinRate: Double,
    val overallWinRate: Double,
    val recentKda: Double,
    val overallKda: Double,
    val trend: String,
    val trendDescription: String,
    val recentGames: Int
)

data class MatchHighlightItem(
    val matchId: String,
    val championName: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val kda: Double,
    val totalDamageDealt: Int,
    val gameDuration: Int,
    val performanceScore: Int,
    val gameEndTimestamp: Long,
    val win: Boolean
)

data class LengthPerf(
    val label: String,
    val gamesPlayed: Int,
    val winRate: Double,
    val avgKda: Double,
    val avgCsPerMin: Double
)

data class PerformanceByLength(
    val short: LengthPerf,
    val medium: LengthPerf,
    val long: LengthPerf
)

data class DamageTypeBreakdown(
    val physicalPct: Double,
    val magicPct: Double,
    val truePct: Double
)

data class PredictedTier(
    val tier: String,
    val division: String = "",
    val lp: Int = 0,
    val confidence: String,
    val description: String
)

data class PlaystyleRadar(
    val aggression: Int,
    val farming: Int,
    val vision: Int,
    val teamfighting: Int,
    val carry: Int
)

data class LanePhaseStats(
    val firstBloodRate: Double,
    val avgEarlyKills: Double,
    val avgCsAdvantage: Double,
    val earlyPressureScore: Int,
    val grade: String,
    val description: String
)

data class ObjectiveStats(
    val avgTurretKills: Double,
    val avgDragonKills: Double,
    val avgObjectivesStolen: Double,
    val avgInhibitorKills: Double,
    val objectiveControlScore: Int,
    val grade: String,
    val description: String
)

data class DeathAnalysis(
    val avgDeaths: Double,
    val avgTimeDeadPct: Double,
    val deathSpikeGames: Int,
    val deathSpikeRate: Double,
    val mostDeathsInGame: Int,
    val avgBountyGold: Int,
    val deathScore: Int,
    val grade: String,
    val description: String
)

data class TiltIndicator(
    val score: Int,
    val description: String,
    val lossStreakKdaDrop: Double,
    val isTilted: Boolean
)

data class WinConditionFactor(
    val factor: String,
    val winAvg: Double,
    val lossAvg: Double,
    val impact: Int,
    val description: String
)

data class WinConditionsSummary(
    val factors: List<WinConditionFactor>,
    val summary: String
)

data class PowerCurvePhase(
    val phase: String,
    val label: String,
    val winRate: Double,
    val avgKda: Double,
    val avgPerformance: Double,
    val gamesPlayed: Int
)

data class PowerCurveSummary(
    val phases: List<PowerCurvePhase>,
    val strongestPhase: String,
    val description: String
)

data class RankBenchmarkRow(
    val stat: String,
    val playerValue: Double,
    val tierAvg: Double,
    val unit: String,
    val higherBetter: Boolean,
    val pctDiff: Double
)

data class ImprovementRoadmapItem(
    val priority: Int,
    val area: String,
    val currentValue: String,
    val targetValue: String,
    val estimatedLpGain: Int,
    val tip: String
)

data class ComebackAnalysis(
    val comebackWinRate: Double,
    val snowballWinRate: Double,
    val evenWinRate: Double,
    val comebackGames: Int,
    val snowballGames: Int,
    val evenGames: Int,
    val description: String
)

data class SkillshotStats(
    val avgLanded: Double,
    val avgDodged: Double,
    val hitRate: Double,
    val grade: String,
    val description: String
)

data class MatchTimelineItem(
    val matchIndex: Int,
    val matchId: String,
    val championName: String,
    val win: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val kda: Double,
    val performanceScore: Int,
    val csPerMin: Double,
    val gameDuration: Int,
    val gameEndTimestamp: Long
)

data class ScoreConfidence(
    val value: Int,
    val label: String
)

data class ScoreBreakdown(
    val role: String = "",
    val rawPerformance: Double = 0.0,
    val stabilizedPerformance: Double = 0.0,
    val recentFormScore: Double = 0.0,
    val consistencyScore: Double = 0.0,
    val shrunkWinRate: Double = 0.0,
    val roleStability: Double = 0.0,
    val sampleReliability: Double = 0.0,
    val components: Map<ComponentKey, Double> = emptyMap()
)

data class RoleInsight(
    val area: String,
    val score: Int,
    val interpretation: String
)

data class ChampionRecommendationItem(
    val championName: String,
    val reason: String,
    val playstyleMatch: String
)

data class PlayerAnalysisV2(
    val overallScore: Int,
    val overallRating: String,
    val totalGamesAnalyzed: Int,
    val winRate: Double,
    val metrics: List<AnalysisMetric>,
    val championBreakdown: List<ChampionBreakdownItem>,
    val formTrend: FormTrend,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val playstyleArchetype: String,
    val playstyleDescription: String,
    val criticalMistakes: List<String>,
    val gameplayPatterns: List<String>,
    val primaryRole: String,
    val roleDistribution: Map<String, Double>,
    val streakType: String,
    val streakCount: Int,
    val bestGame: MatchHighlightItem?,
    val worstGame: MatchHighlightItem?,
    val coachingTips: List<String>,
    val championRecommendations: List<ChampionRecommendationItem>,
    val performanceByGameLength: PerformanceByLength,
    val damageTypeBreakdown: DamageTypeBreakdown,
    val predictedTier: PredictedTier,
    val playstyleRadar: PlaystyleRadar,
    val lanePhaseStats: LanePhaseStats,
    val objectiveStats: ObjectiveStats,
    val deathAnalysis: DeathAnalysis,
    val tiltIndicator: TiltIndicator,
    val winConditions: WinConditionsSummary,
    val powerCurve: PowerCurveSummary,
    val rankBenchmarks: List<RankBenchmarkRow>,
    val benchmarkTier: String?,
    val benchmarkSource: String,
    val improvementRoadmap: List<ImprovementRoadmapItem>,
    val comebackAnalysis: ComebackAnalysis,
    val skillshotStats: SkillshotStats,
    val matchTimeline: List<MatchTimelineItem>,
    val algorithmVersion: String,
    val scoreConfidence: ScoreConfidence,
    val scoreBreakdown: ScoreBreakdown,
    val roleInsights: List<RoleInsight>
)

data class RawPlayerStats(
    val totalGames: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val avgKda: Double,
    val avgCsPerMin: Double,
    val avgVisionScore: Double,
    val avgControlWards: Double,
    val avgKillParticipation: Double,
    val avgDeaths: Double,
    val primaryRole: String
)
