package com.example.model

data class AiCoachingTip(
    val title: String,
    val description: String,
    val priority: String, // "high" | "medium" | "low"
    val category: String  // "macro" | "micro" | "mental" | "vision" | "champion_pool"
)

data class AiChampionRec(
    val champion: String,
    val reason: String,
    val synergy: String
)

data class AiPerformanceRadar(
    val makro: Int,
    val mikro: Int,
    val wizja: Int,
    val konsekwencja: Int,
    val teamfight: Int,
    val laning: Int
)

data class AiImprovementPriority(
    val rank: Int,
    val area: String,
    val current: String,
    val target: String,
    val description: String,
    val lpGainEstimate: Int
)

data class AiWeaknessDetail(
    val title: String,
    val stat: String,
    val impact: String,
    val fix: String
)

data class AiReport(
    val executiveSummary: String,
    val overallRating: String,
    val overallScore: Int,
    val formAssessment: String,
    val playstyleArchetype: String,
    val playstyleDescription: String,
    val championPoolAnalysis: String,
    val macroAnalysis: String,
    val microAnalysis: String,
    val lanePhaseAnalysis: String,
    val teamfightAnalysis: String,
    val deathAnalysis: String,
    val visionAnalysis: String,
    val mentalGame: String,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val coachingTips: List<AiCoachingTip>,
    val championRecommendations: List<AiChampionRec>,
    val rankPrediction: String,
    val consistencyScore: Int,
    val consistencyComment: String,
    val motivationQuote: String,
    val performanceRadar: AiPerformanceRadar,
    val improvementPriorities: List<AiImprovementPriority>,
    val keyWeaknessesDetailed: List<AiWeaknessDetail>,
    val biggestMistakePattern: String,
    val bestHabit: String,
    val model: String = "",
    val mode: String = "model" // "model" | "deterministic-fallback"
)

data class LiveThreat(
    val champion: String,
    val threat: String,
    val counter: String
)

data class LivePowerSpikes(
    val early: String,
    val mid: String,
    val late: String
)

data class LivePredictionSide(
    val avgRankScore: Int,
    val avgWr: Double,
    val avgGames: Int,
    val rankVariance: Int
)

data class LivePrediction(
    val blueWinPct: Int,
    val redWinPct: Int,
    val myWinPct: Int,
    val mySide: Side,
    val confidence: String, // "high" | "medium" | "low"
    val blueBreakdown: LivePredictionSide,
    val redBreakdown: LivePredictionSide
)

data class LiveInsightsResult(
    val prediction: LivePrediction,
    val teamArchetype: String,
    val enemyArchetype: String,
    val gamePlan: String,
    val winConditions: List<String>,
    val threats: List<LiveThreat>,
    val powerSpikes: LivePowerSpikes,
    val keyObjective: String,
    val mvpPick: String,
    val model: String
)
