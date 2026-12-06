package com.example.engine

import com.example.data.static.ProfileBenchmarksData
import com.example.engine.StatsUtils.clamp
import com.example.engine.StatsUtils.ewma
import com.example.engine.StatsUtils.gradeFromScore
import com.example.engine.StatsUtils.mean
import com.example.engine.StatsUtils.r1
import com.example.engine.StatsUtils.r2
import com.example.engine.StatsUtils.safeDiv
import com.example.engine.StatsUtils.shrinkWinRate
import com.example.engine.StatsUtils.stdDev
import com.example.engine.StatsUtils.wilsonLowerBound
import com.example.model.*
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object AnalysisEngineV2 {
    private data class RoleConfig(
        val label: String,
        val targets: RoleTargets,
        val weights: Map<ComponentKey, Int>
    )

    private val ROLES: Map<AnalysisRole, RoleConfig> = mapOf(
        AnalysisRole.TOP to RoleConfig(
            "Top",
            ProfileBenchmarksData.targetsFor(AnalysisRole.TOP),
            mapOf(
                ComponentKey.COMBAT to 21,
                ComponentKey.ECONOMY to 20,
                ComponentKey.TEAMPLAY to 8,
                ComponentKey.VISION to 5,
                ComponentKey.SURVIVAL to 15,
                ComponentKey.OBJECTIVES to 13,
                ComponentKey.LANE to 18
            )
        ),
        AnalysisRole.JUNGLE to RoleConfig(
            "Jungler",
            ProfileBenchmarksData.targetsFor(AnalysisRole.JUNGLE),
            mapOf(
                ComponentKey.COMBAT to 13,
                ComponentKey.ECONOMY to 10,
                ComponentKey.TEAMPLAY to 19,
                ComponentKey.VISION to 12,
                ComponentKey.SURVIVAL to 11,
                ComponentKey.OBJECTIVES to 24,
                ComponentKey.LANE to 11
            )
        ),
        AnalysisRole.MIDDLE to RoleConfig(
            "Mid",
            ProfileBenchmarksData.targetsFor(AnalysisRole.MIDDLE),
            mapOf(
                ComponentKey.COMBAT to 25,
                ComponentKey.ECONOMY to 19,
                ComponentKey.TEAMPLAY to 13,
                ComponentKey.VISION to 6,
                ComponentKey.SURVIVAL to 12,
                ComponentKey.OBJECTIVES to 8,
                ComponentKey.LANE to 17
            )
        ),
        AnalysisRole.BOTTOM to RoleConfig(
            "ADC",
            ProfileBenchmarksData.targetsFor(AnalysisRole.BOTTOM),
            mapOf(
                ComponentKey.COMBAT to 29,
                ComponentKey.ECONOMY to 23,
                ComponentKey.TEAMPLAY to 12,
                ComponentKey.VISION to 3,
                ComponentKey.SURVIVAL to 18,
                ComponentKey.OBJECTIVES to 5,
                ComponentKey.LANE to 10
            )
        ),
        AnalysisRole.UTILITY to RoleConfig(
            "Support",
            ProfileBenchmarksData.targetsFor(AnalysisRole.UTILITY),
            mapOf(
                ComponentKey.COMBAT to 8,
                ComponentKey.ECONOMY to 6,
                ComponentKey.TEAMPLAY to 24,
                ComponentKey.VISION to 27,
                ComponentKey.SURVIVAL to 14,
                ComponentKey.OBJECTIVES to 15,
                ComponentKey.LANE to 6
            )
        ),
        AnalysisRole.UNKNOWN to RoleConfig(
            "Nieznana",
            ProfileBenchmarksData.targetsFor(AnalysisRole.UNKNOWN),
            mapOf(
                ComponentKey.COMBAT to 20,
                ComponentKey.ECONOMY to 16,
                ComponentKey.TEAMPLAY to 15,
                ComponentKey.VISION to 10,
                ComponentKey.SURVIVAL to 15,
                ComponentKey.OBJECTIVES to 12,
                ComponentKey.LANE to 12
            )
        )
    )

    fun toMatchDataV2(match: RiotMatchDto, puuid: String): MatchDataV2? {
        if (match.info.gameMode == "CHERRY") return null
        val p = match.info.participants.firstOrNull { it.puuid == puuid } ?: return null
        val gameDuration = match.info.gameDuration.toDouble()
        val teamParticipants = match.info.participants.filter { it.teamId == p.teamId }
        val afkTeammate = teamParticipants.any {
            it.puuid != puuid && (if (it.timePlayed > 0) it.timePlayed.toDouble() else gameDuration) < gameDuration * 0.5
        }
        val wasAfk = (if (p.timePlayed > 0) p.timePlayed.toDouble() else gameDuration) < gameDuration * 0.5
        val teamPosition = p.teamPosition.ifBlank { p.individualPosition }
        val ch = p.challenges

        return MatchDataV2(
            matchId = match.metadata.matchId,
            gameMode = match.info.gameMode,
            gameDuration = gameDuration,
            gameEndTimestamp = match.info.gameEndTimestamp,
            win = p.win,
            championName = p.championName.ifBlank { "Unknown" },
            kills = p.kills,
            deaths = p.deaths,
            assists = p.assists,
            totalDamageDealt = p.totalDamageDealtToChampions,
            goldEarned = p.goldEarned,
            cs = p.totalMinionsKilled + p.neutralMinionsKilled,
            visionScore = p.visionScore,
            teamKills = teamParticipants.sumOf { it.kills },
            teamDamageDealt = teamParticipants.sumOf { it.totalDamageDealtToChampions },
            doubleKills = p.doubleKills,
            tripleKills = p.tripleKills,
            quadraKills = p.quadraKills,
            pentaKills = p.pentaKills,
            wardsPlaced = p.wardsPlaced,
            wardsKilled = p.wardsKilled,
            controlWardsPlaced = p.detectorWardsPlaced,
            damageTaken = p.totalDamageTaken,
            selfMitigatedDamage = p.damageSelfMitigated,
            soloKills = ch?.soloKills ?: 0,
            turretKills = p.turretKills,
            firstBloodKill = p.firstBloodKill,
            firstBloodAssist = p.firstBloodAssist,
            objectivesStolen = p.objectivesStolen,
            teamPosition = teamPosition,
            physicalDamage = p.physicalDamageDealtToChampions,
            magicDamage = p.magicDamageDealtToChampions,
            trueDamage = p.trueDamageDealtToChampions,
            timeSpentDead = p.totalTimeSpentDead,
            longestTimeAlive = p.longestTimeSpentLiving,
            dragonKills = ch?.dragonKills ?: 0,
            inhibitorKills = p.inhibitorKills,
            bountyGold = if (p.bountyLevel > 0) p.bountyLevel * 150.0 else (ch?.bountyGold ?: 0.0),
            maxCsAdvantage = ch?.maxCsAdvantageOnLaneOpponent ?: 0.0,
            skillshotsLanded = ch?.skillshotsHit ?: 0,
            skillshotsDodged = ch?.skillshotsDodged ?: 0,
            teamDamagePct = (ch?.teamDamagePercentage ?: 0.0) * 100.0,
            enemyMissedCS = ch?.enemyMissedCS ?: 0,
            goldPerMinute = ch?.goldPerMinute ?: if (gameDuration > 0) p.goldEarned / gameDuration * 60.0 else 0.0,
            teamTurretKills = teamParticipants.sumOf { it.turretKills },
            teamObjectivesStolen = teamParticipants.sumOf { it.objectivesStolen },
            hadAfkTeammate = afkTeammate,
            wasAfk = wasAfk
        )
    }

    private fun weighted(values: List<Double>, weights: List<Double>): Double {
        val totalWeight = weights.sum()
        if (totalWeight <= 0.0) return mean(values)
        var acc = 0.0
        for (i in values.indices) {
            acc += values[i] * (weights.getOrNull(i) ?: 0.0)
        }
        return acc / totalWeight
    }

    private fun highScore(value: Double, target: Double): Double {
        if (target <= 0.0 || value <= 0.0) return 0.0
        val ratio = value / target
        return if (ratio <= 1.0) {
            clamp(80.0 * ratio.pow(0.72), 0.0, 80.0)
        } else {
            clamp(80.0 + 20.0 * (1.0 - exp(-1.8 * (ratio - 1.0))), 0.0, 100.0)
        }
    }

    private fun lowScore(value: Double, target: Double): Double {
        if (target <= 0.0) return 50.0
        return if (value <= target) {
            clamp(80.0 + 20.0 * (1.0 - exp(-1.5 * ((target - value) / target))), 0.0, 100.0)
        } else {
            clamp(80.0 * exp(-1.65 * ((value - target) / target)), 0.0, 100.0)
        }
    }

    private fun rating(score: Double): String = when {
        score >= 88.0 -> "Elitarny"
        score >= 76.0 -> "Bardzo mocny"
        score >= 64.0 -> "Dobry"
        score >= 50.0 -> "Stabilny"
        score >= 36.0 -> "Nierówny"
        else -> "Do poprawy"
    }

    fun derive(match: MatchDataV2): DerivedMatch {
        val role = AnalysisRole.fromRaw(match.teamPosition)
        val config = ROLES.getValue(role)
        val minutes = max(match.gameDuration / 60.0, 1.0)
        val kda = (match.kills + match.assists).toDouble() / max(match.deaths, 1)
        val csPerMin = match.cs / minutes
        val damagePerMin = match.totalDamageDealt / minutes
        val damageShare = safeDiv(match.totalDamageDealt.toDouble(), match.teamDamageDealt.toDouble()) * 100.0
        val kp = safeDiv((match.kills + match.assists).toDouble(), match.teamKills.toDouble()) * 100.0
        val visionPerMin = match.visionScore / minutes
        val goldPerMin = if (match.goldPerMinute > 0.0) match.goldPerMinute else match.goldEarned / minutes
        val deathsPer10 = match.deaths / minutes * 10.0
        val timeDeadPct = safeDiv(match.timeSpentDead.toDouble(), match.gameDuration) * 100.0
        val wardScorePer10 = (match.wardsPlaced + match.wardsKilled * 1.5 + match.controlWardsPlaced * 2.0) / minutes * 10.0
        val objectiveActions = match.turretKills +
            match.inhibitorKills * 1.5 +
            match.dragonKills * 1.5 +
            match.objectivesStolen * 2.2 +
            if (match.firstBloodKill || match.firstBloodAssist) 0.4 else 0.0
        val assistsPer10 = match.assists / minutes * 10.0
        val multi = match.doubleKills + match.tripleKills * 2.0 + match.quadraKills * 4.0 + match.pentaKills * 7.0
        val lanePressure = if (role == AnalysisRole.UTILITY) {
            kp * 0.12 + visionPerMin * 2.5 + if (match.firstBloodKill || match.firstBloodAssist) 5.0 else 0.0
        } else {
            max(match.maxCsAdvantage, 0.0) * 0.45 +
                match.soloKills * 5.0 +
                (if (match.firstBloodKill || match.firstBloodAssist) 5.0 else 0.0) +
                max(match.enemyMissedCS, 0) * 0.08
        }

        val t = config.targets
        val combat = if (role == AnalysisRole.UTILITY) {
            highScore(kda, t.kda) * 0.34 +
                highScore(kp, t.killParticipation) * 0.36 +
                highScore(damagePerMin, t.damagePerMin) * 0.18 +
                highScore(assistsPer10, t.assistsPer10) * 0.12
        } else {
            highScore(kda, t.kda) * 0.32 +
                highScore(damagePerMin, t.damagePerMin) * 0.32 +
                highScore(damageShare, t.damageShare) * 0.22 +
                highScore(match.soloKills + multi * 0.35, t.soloImpact) * 0.14
        }
        val economy = if (role == AnalysisRole.UTILITY) {
            highScore(goldPerMin, t.goldPerMin) * 0.55 + highScore(assistsPer10, t.assistsPer10) * 0.45
        } else {
            highScore(csPerMin, t.csPerMin) * 0.62 + highScore(goldPerMin, t.goldPerMin) * 0.38
        }
        val teamplay = highScore(kp, t.killParticipation) * 0.68 + highScore(assistsPer10, t.assistsPer10) * 0.32
        val vision = highScore(visionPerMin, t.visionPerMin) * 0.62 + highScore(wardScorePer10, t.wardScorePer10) * 0.38
        val survival = lowScore(deathsPer10, t.deathsPer10) * 0.68 + lowScore(timeDeadPct, t.timeDeadPct) * 0.32
        val objectives = highScore(objectiveActions, t.objectiveActions) * 0.74 +
            highScore(match.teamObjectivesStolen + match.teamTurretKills * 0.12, 1.1) * 0.26
        val lane = highScore(lanePressure, t.lanePressure)

        val components = mapOf(
            ComponentKey.COMBAT to combat,
            ComponentKey.ECONOMY to economy,
            ComponentKey.TEAMPLAY to teamplay,
            ComponentKey.VISION to vision,
            ComponentKey.SURVIVAL to survival,
            ComponentKey.OBJECTIVES to objectives,
            ComponentKey.LANE to lane
        )
        val weightedSum = components.entries.sumOf { (k, v) -> v * (config.weights[k] ?: 0) } / 100.0
        val winAdj = if (match.win) 2.5 else -1.5
        val afkAdj = if (match.hadAfkTeammate && !match.win) 1.5 else 0.0
        val score = clamp(weightedSum + winAdj + afkAdj, 0.0, 100.0)

        return DerivedMatch(
            source = match,
            role = role,
            minutes = minutes,
            kda = kda,
            csPerMin = csPerMin,
            damagePerMin = damagePerMin,
            damageShare = damageShare,
            kp = kp,
            visionPerMin = visionPerMin,
            goldPerMin = goldPerMin,
            deathsPer10 = deathsPer10,
            timeDeadPct = timeDeadPct,
            wardScorePer10 = wardScorePer10,
            objectiveActions = objectiveActions,
            lanePressure = lanePressure,
            components = components,
            score = score
        )
    }

    private fun emptyAnalysis() = PlayerAnalysisV2(
        overallScore = 0,
        overallRating = "Niewystarczające dane",
        totalGamesAnalyzed = 0,
        winRate = 0.0,
        metrics = emptyList(),
        championBreakdown = emptyList(),
        formTrend = FormTrend(0.0, 0.0, 0.0, 0.0, "stable", "Za mało danych", 0),
        strengths = emptyList(),
        weaknesses = emptyList(),
        playstyleArchetype = "Nieznany",
        playstyleDescription = "Za mało danych do zbudowania profilu V2.",
        criticalMistakes = emptyList(),
        gameplayPatterns = emptyList(),
        primaryRole = "Nieznana",
        roleDistribution = emptyMap(),
        streakType = "loss",
        streakCount = 0,
        bestGame = null,
        worstGame = null,
        coachingTips = emptyList(),
        championRecommendations = emptyList(),
        performanceByGameLength = PerformanceByLength(
            LengthPerf("< 25 min", 0, 0.0, 0.0, 0.0),
            LengthPerf("25-35 min", 0, 0.0, 0.0, 0.0),
            LengthPerf("> 35 min", 0, 0.0, 0.0, 0.0)
        ),
        damageTypeBreakdown = DamageTypeBreakdown(0.0, 0.0, 0.0),
        predictedTier = PredictedTier("UNRANKED", "", 0, "Niska", "Za mało danych."),
        playstyleRadar = PlaystyleRadar(0, 0, 0, 0, 0),
        lanePhaseStats = LanePhaseStats(0.0, 0.0, 0.0, 0, "F", "Za mało danych."),
        objectiveStats = ObjectiveStats(0.0, 0.0, 0.0, 0.0, 0, "F", "Za mało danych."),
        deathAnalysis = DeathAnalysis(0.0, 0.0, 0, 0.0, 0, 0, 0, "F", "Za mało danych."),
        tiltIndicator = TiltIndicator(0, "Za mało danych.", 0.0, false),
        winConditions = WinConditionsSummary(emptyList(), "Za mało danych."),
        powerCurve = PowerCurveSummary(emptyList(), "unknown", "Za mało danych."),
        rankBenchmarks = emptyList(),
        benchmarkTier = null,
        benchmarkSource = "none",
        improvementRoadmap = emptyList(),
        comebackAnalysis = ComebackAnalysis(0.0, 0.0, 0.0, 0, 0, 0, "Za mało danych."),
        skillshotStats = SkillshotStats(0.0, 0.0, 0.0, "F", "Za mało danych."),
        matchTimeline = emptyList(),
        algorithmVersion = "2.2-calibrated",
        scoreConfidence = ScoreConfidence(0, "Niska"),
        scoreBreakdown = ScoreBreakdown(),
        roleInsights = emptyList()
    )

    private fun archetype(role: AnalysisRole, scores: Map<ComponentKey, Double>): Pair<String, String> = when (role) {
        AnalysisRole.JUNGLE -> when {
            (scores[ComponentKey.OBJECTIVES] ?: 0.0) >= 72 && (scores[ComponentKey.VISION] ?: 0.0) >= 60 ->
                "Kontroler tempa i obiektów" to "Buduje przewagę przez ścieżkę, informację i szybką konwersję akcji na cele mapy."
            (scores[ComponentKey.TEAMPLAY] ?: 0.0) >= 72 ->
                "Gankujący rozgrywający" to "Największą wartość daje przez wczesne łączenie linii i przewagę liczebną."
            else ->
                "Elastyczny jungler" to "Łączy farmę, ganki i cele bez jednego skrajnego priorytetu."
        }
        AnalysisRole.UTILITY -> when {
            (scores[ComponentKey.VISION] ?: 0.0) >= 76 ->
                "Kontroler mapy" to "Wygrywa przez przygotowanie terenu, informację i bezpieczne ustawianie drużyny przed celami."
            (scores[ComponentKey.TEAMPLAY] ?: 0.0) >= 75 ->
                "Roamingowy playmaker" to "Tworzy przewagę liczebną i rozpoczyna akcje dla drużyny."
            else ->
                "Uniwersalny support" to "Łączy wizję, ochronę i inicjację."
        }
        AnalysisRole.BOTTOM -> when {
            (scores[ComponentKey.ECONOMY] ?: 0.0) >= 76 && (scores[ComponentKey.COMBAT] ?: 0.0) >= 72 ->
                "Hiperskalujący carry" to "Buduje przewagę ekonomiczną i zamienia ją w stały DPS."
            (scores[ComponentKey.LANE] ?: 0.0) >= 72 ->
                "Agresywny lane carry" to "Szukając przewagi od początku, chce przejąć kontrolę nad botem przed grą o cele."
            else ->
                "Pozycyjny strzelec" to "Najlepiej działa w uporządkowanych walkach z bezpiecznej pozycji."
        }
        AnalysisRole.MIDDLE -> when {
            (scores[ComponentKey.LANE] ?: 0.0) >= 72 && (scores[ComponentKey.TEAMPLAY] ?: 0.0) >= 68 ->
                "Roamingowy playmaker" to "Tworzy tempo przez presję środka i rotacje."
            (scores[ComponentKey.COMBAT] ?: 0.0) >= 76 ->
                "Burst carry" to "Karze błędne ustawienie i buduje wpływ przez przewagę mechaniczną."
            else ->
                "Wszechstronny midlaner" to "Łączy farmę, presję linii i udział w walkach."
        }
        AnalysisRole.TOP -> when {
            (scores[ComponentKey.LANE] ?: 0.0) >= 74 && (scores[ComponentKey.ECONOMY] ?: 0.0) >= 68 ->
                "Carry bocznej alei" to "Buduje samodzielną przewagę i wymusza reakcję na side lane."
            (scores[ComponentKey.SURVIVAL] ?: 0.0) >= 72 ->
                "Stabilny weakside" to "Ogranicza straty i pozostaje użyteczny bez dużej liczby zasobów."
            else ->
                "Elastyczny toplaner" to "Potrafi grać przez linię i walki drużynowe."
        }
        AnalysisRole.UNKNOWN ->
            "Wszechstronny gracz" to "Próbka obejmuje kilka ról, więc profil nie ma jednego specjalistycznego wzorca."
    }

    private fun recommendations(role: AnalysisRole, style: String): List<ChampionRecommendationItem> {
        val champs = when (role) {
            AnalysisRole.TOP -> listOf("Jax", "Ornn", "Gwen")
            AnalysisRole.JUNGLE -> listOf("Jarvan IV", "Vi", "Nocturne")
            AnalysisRole.MIDDLE -> listOf("Orianna", "Ahri", "Viktor")
            AnalysisRole.BOTTOM -> listOf("Jinx", "Kai'Sa", "Ashe")
            AnalysisRole.UTILITY -> listOf("Nautilus", "Lulu", "Bard")
            AnalysisRole.UNKNOWN -> listOf("Garen", "Annie", "Ashe")
        }
        val roleLabel = ROLES.getValue(role).label
        return champs.map { name ->
            ChampionRecommendationItem(
                championName = name,
                reason = "Bohater pasuje do wymagań roli $roleLabel i pozwala ćwiczyć wykryte priorytety.",
                playstyleMatch = style
            )
        }
    }

    fun computeIndependentAnalysisV2(
        rawMatches: List<MatchDataV2>,
        tier: String? = null
    ): PlayerAnalysisV2 {
        val valid = rawMatches.filter { !it.wasAfk && it.gameDuration > 300.0 && it.gameMode != "CHERRY" }
        if (valid.isEmpty()) return emptyAnalysis()

        val matches = valid.map(::derive)
        val n = matches.size
        val wins = matches.count { it.source.win }
        val winRate = wins.toDouble() / n * 100.0

        val roleCounts = mutableMapOf<AnalysisRole, Int>()
        matches.forEach { roleCounts[it.role] = (roleCounts[it.role] ?: 0) + 1 }
        val roleEntries = roleCounts.entries.sortedByDescending { it.value }
        val primaryRole = roleEntries.firstOrNull()?.key ?: AnalysisRole.UNKNOWN
        val roleShare = (roleEntries.firstOrNull()?.value ?: 0).toDouble() / n * 100.0
        val config = ROLES.getValue(primaryRole)
        val roleDistribution = roleEntries.associate { (role, count) ->
            ROLES.getValue(role).label to r1(count.toDouble() / n * 100.0)
        }

        val recency = matches.indices.map { exp(-it / 7.0) }
        val componentScores = ComponentKey.entries.associateWith { key ->
            weighted(matches.map { it.components.getValue(key) }, recency)
        }

        val matchScores = matches.map { it.score }
        val rawPerformance = weighted(matchScores, recency)
        val reliability = n.toDouble() / (n + 8.0)
        val scoreStdDev = stdDev(matchScores)
        val consistency = clamp(100.0 - scoreStdDev * 2.35, 0.0, 100.0)
        val recentForm = ewma(matchScores, 0.34)
        val shrunkWinRate = shrinkWinRate(wins, n, 0.5, 10) * 100.0
        val stabilized = 55.0 + (rawPerformance - 55.0) * reliability
        val overallScore = clamp(
            stabilized * 0.77 + shrunkWinRate * 0.08 + consistency * 0.09 + roleShare * 0.06,
            0.0,
            100.0
        ).roundToInt()

        val confidenceValue = clamp(n / 20.0 * 65.0 + roleShare * 0.25 + min(n, 10), 0.0, 100.0).roundToInt()
        val confidenceLabel = when {
            confidenceValue >= 78 -> "Wysoka"
            confidenceValue >= 52 -> "Średnia"
            else -> "Niska"
        }

        val avgKda = mean(matches.map { it.kda })
        val avgKills = mean(matches.map { it.source.kills.toDouble() })
        val avgDeaths = mean(matches.map { it.source.deaths.toDouble() })
        val avgAssists = mean(matches.map { it.source.assists.toDouble() })
        val avgCs = mean(matches.map { it.csPerMin })
        val avgDpm = mean(matches.map { it.damagePerMin })
        val avgDmgShare = mean(matches.map { it.damageShare })
        val avgKp = mean(matches.map { it.kp })
        val avgVision = mean(matches.map { it.visionPerMin })
        val avgGold = mean(matches.map { it.goldPerMin })
        val avgDead = mean(matches.map { it.timeDeadPct })
        val avgWards = mean(matches.map { it.wardScorePer10 })
        val avgObjectives = mean(matches.map { it.objectiveActions })
        val avgCsAdvantage = mean(matches.map { it.source.maxCsAdvantage })
        val avgSoloKills = mean(matches.map { it.source.soloKills.toDouble() })
        val firstBloodRate = matches.count { it.source.firstBloodKill || it.source.firstBloodAssist }.toDouble() / n * 100.0

        val descriptions = mapOf(
            ComponentKey.COMBAT to "${avgDpm.roundToInt()} obrażeń/min, ${"%.1f".format(avgDmgShare)}% udziału w obrażeniach i KDA ${"%.2f".format(avgKda)}",
            ComponentKey.ECONOMY to if (primaryRole == AnalysisRole.UTILITY) {
                "${avgGold.roundToInt()} złota/min i ${"%.1f".format(avgAssists)} asysty/mecz — ekonomia supporta"
            } else {
                "${"%.1f".format(avgCs)} CS/min i ${avgGold.roundToInt()} złota/min"
            },
            ComponentKey.TEAMPLAY to "${"%.1f".format(avgKp)}% KP i ${"%.1f".format(avgAssists)} asysty/mecz",
            ComponentKey.VISION to "${"%.2f".format(avgVision)} wizji/min i ${"%.1f".format(avgWards)} punktów wardów/10 min",
            ComponentKey.SURVIVAL to "${"%.1f".format(avgDeaths)} śmierci/mecz i ${"%.1f".format(avgDead)}% czasu poza grą",
            ComponentKey.OBJECTIVES to "${"%.2f".format(avgObjectives)} akcji przy celach/mecz",
            ComponentKey.LANE to "${"%.1f".format(avgCsAdvantage)} przewagi CS, ${"%.1f".format(avgSoloKills)} solo killa i ${"%.0f".format(firstBloodRate)}% udziału w first blood"
        )

        val metrics = ComponentKey.entries.map { key ->
            val v = componentScores.getValue(key)
            AnalysisMetric(key.label, v.roundToInt(), 100, rating(v), descriptions.getValue(key))
        }.toMutableList()
        metrics += AnalysisMetric(
            "Konsekwencja wykonania",
            consistency.roundToInt(),
            100,
            rating(consistency),
            "Odchylenie wyników meczowych ${"%.1f".format(scoreStdDev)} pkt."
        )
        metrics += AnalysisMetric(
            "Aktualna forma",
            recentForm.roundToInt(),
            100,
            rating(recentForm),
            "EWMA ${"%.1f".format(recentForm)} vs średnia ${"%.1f".format(mean(matchScores))}."
        )

        val rankedKeys = ComponentKey.entries.sortedByDescending { componentScores.getValue(it) }
        val strengths = rankedKeys
            .filter { componentScores.getValue(it) >= 66.0 }
            .take(4)
            .map { "${it.label} (${config.label}): ${descriptions.getValue(it)}." }
            .ifEmpty {
                listOf("Największym atutem jest ${rankedKeys.first().label.lowercase()}, choć nie tworzy jeszcze wyraźnej przewagi dla roli ${config.label}.")
            }

        val weaknesses = rankedKeys.asReversed()
            .filter { componentScores.getValue(it) < 58.0 }
            .take(4)
            .map { "${it.label} (${config.label}): ${descriptions.getValue(it)} — wynik poniżej celu tej roli." }
            .ifEmpty {
                listOf("Brak jednego krytycznego deficytu; największa rezerwa leży w szybszej konwersji małych przewag.")
            }

        val (styleName, styleDescription) = archetype(primaryRole, componentScores)
        val resultType = if (matches[0].source.win) "win" else "loss"
        var streak = 0
        for (m in matches) {
            if ((if (m.source.win) "win" else "loss") != resultType) break
            streak++
        }

        val recentCount = min(5, n)
        val recent = matches.take(recentCount)
        val older = matches.drop(recentCount)
        val recentScore = mean(recent.map { it.score })
        val oldScore = if (older.isNotEmpty()) mean(older.map { it.score }) else mean(matchScores)
        val delta = recentScore - oldScore
        val trend = when {
            delta >= 8.0 -> "hot"
            delta >= 3.0 -> "improving"
            delta <= -8.0 -> "cold"
            delta <= -3.0 -> "declining"
            else -> "stable"
        }
        val trendDescription = when {
            delta > 0.0 -> "Ostatnie $recentCount gier jest o ${"%.1f".format(delta)} pkt lepsze od wcześniejszej bazy."
            delta < 0.0 -> "Ostatnie $recentCount gier jest o ${"%.1f".format(abs(delta))} pkt słabsze od wcześniejszej bazy."
            else -> "Forma pozostaje stabilna."
        }

        val championBreakdown = matches.groupBy { it.source.championName }.map { (champ, games) ->
            val champWins = games.count { it.source.win }
            val sampleWeight = games.size.toDouble() / (games.size + 4.0)
            ChampionBreakdownItem(
                championName = champ,
                gamesPlayed = games.size,
                wins = champWins,
                losses = games.size - champWins,
                winRate = r1(champWins.toDouble() / games.size * 100.0),
                avgKills = r1(mean(games.map { it.source.kills.toDouble() })),
                avgDeaths = r1(mean(games.map { it.source.deaths.toDouble() })),
                avgAssists = r1(mean(games.map { it.source.assists.toDouble() })),
                avgCs = mean(games.map { it.source.cs.toDouble() }).roundToInt(),
                avgCsPerMin = r1(mean(games.map { it.csPerMin })),
                avgDamage = mean(games.map { it.source.totalDamageDealt.toDouble() }).roundToInt(),
                avgGold = mean(games.map { it.source.goldEarned.toDouble() }).roundToInt(),
                avgVisionScore = r1(mean(games.map { it.source.visionScore.toDouble() })),
                kda = r2(mean(games.map { it.kda })),
                killParticipation = r1(mean(games.map { it.kp })),
                damageShare = r1(mean(games.map { it.damageShare })),
                performanceScore = (overallScore + (mean(games.map { it.score }) - overallScore) * sampleWeight).roundToInt(),
                adjustedWinRate = r1(shrinkWinRate(champWins, games.size, winRate / 100.0, 8) * 100.0),
                winRateLowerBound = r1(wilsonLowerBound(champWins, games.size) * 100.0)
            )
        }.sortedWith(compareByDescending<ChampionBreakdownItem> { it.gamesPlayed }.thenByDescending { it.performanceScore })

        fun highlight(m: DerivedMatch?): MatchHighlightItem? = m?.let {
            MatchHighlightItem(
                matchId = it.source.matchId,
                championName = it.source.championName,
                kills = it.source.kills,
                deaths = it.source.deaths,
                assists = it.source.assists,
                kda = r2(it.kda),
                totalDamageDealt = it.source.totalDamageDealt,
                gameDuration = it.source.gameDuration.roundToInt(),
                performanceScore = it.score.roundToInt(),
                gameEndTimestamp = it.source.gameEndTimestamp,
                win = it.source.win
            )
        }

        val ordered = matches.sortedByDescending { it.score }

        fun lengthGroup(list: List<DerivedMatch>, label: String) = LengthPerf(
            label = label,
            gamesPlayed = list.size,
            winRate = r1(safeDiv(list.count { it.source.win }.toDouble(), list.size.toDouble()) * 100.0),
            avgKda = r2(mean(list.map { it.kda })),
            avgCsPerMin = r1(mean(list.map { it.csPerMin }))
        )

        val short = matches.filter { it.minutes < 25.0 }
        val medium = matches.filter { it.minutes in 25.0..35.0 }
        val long = matches.filter { it.minutes > 35.0 }

        val totalPhysical = matches.sumOf { it.source.physicalDamage.toDouble() }
        val totalMagic = matches.sumOf { it.source.magicDamage.toDouble() }
        val totalTrue = matches.sumOf { it.source.trueDamage.toDouble() }
        val totalTyped = totalPhysical + totalMagic + totalTrue

        val t = config.targets
        val targetText = mapOf(
            ComponentKey.COMBAT to "${t.damagePerMin.roundToInt()}+ DMG/min i KDA ${"%.1f".format(t.kda)}+",
            ComponentKey.ECONOMY to if (primaryRole == AnalysisRole.UTILITY) {
                "${t.goldPerMin.roundToInt()}+ gold/min bez zabierania farmy carry"
            } else {
                "${"%.1f".format(t.csPerMin)}+ CS/min"
            },
            ComponentKey.TEAMPLAY to "${"%.0f".format(t.killParticipation)}%+ KP",
            ComponentKey.VISION to "${"%.2f".format(t.visionPerMin)}+ wizji/min",
            ComponentKey.SURVIVAL to "≤ ${"%.1f".format(t.deathsPer10 * 3)} śmierci w 30 min",
            ComponentKey.OBJECTIVES to "${"%.2f".format(t.objectiveActions)}+ akcji/mecz",
            ComponentKey.LANE to "${"%.0f".format(t.lanePressure)} pkt presji"
        )
        val currentText = mapOf(
            ComponentKey.COMBAT to "${avgDpm.roundToInt()} DMG/min, KDA ${"%.2f".format(avgKda)}",
            ComponentKey.ECONOMY to if (primaryRole == AnalysisRole.UTILITY) "${avgGold.roundToInt()} gold/min" else "${"%.1f".format(avgCs)} CS/min",
            ComponentKey.TEAMPLAY to "${"%.0f".format(avgKp)}% KP",
            ComponentKey.VISION to "${"%.2f".format(avgVision)} wizji/min",
            ComponentKey.SURVIVAL to "${"%.1f".format(avgDeaths)} śmierci, ${"%.1f".format(avgDead)}% czasu martwy",
            ComponentKey.OBJECTIVES to "${"%.2f".format(avgObjectives)} akcji/mecz",
            ComponentKey.LANE to "${"%.1f".format(avgCsAdvantage)} przewagi CS, ${"%.0f".format(firstBloodRate)}% FB"
        )
        val tips = mapOf(
            ComponentKey.COMBAT to "Przed walką określ główny cel i zachowaj kluczową umiejętność na jego wejście.",
            ComponentKey.ECONOMY to if (primaryRole == AnalysisRole.UTILITY) {
                "Łącz powroty z odświeżeniem wardów i szukaj bezpiecznych asyst."
            } else {
                "Po każdej akcji sprawdź najbliższą bezpieczną falę i nie czekaj bezczynnie na walkę."
            },
            ComponentKey.TEAMPLAY to "Rotuj z pierwszeństwem fali, zanim walka już się rozpocznie.",
            ComponentKey.VISION to "Ustaw pierwszą warstwę wizji 75–90 sekund przed celem i wróć po odświeżenie wardów.",
            ComponentKey.SURVIVAL to "Przed wejściem sprawdź, kto może Cię natychmiast ukarać i czy drużyna może kontynuować akcję.",
            ComponentKey.OBJECTIVES to "Po wygranej walce wskaż jeden konkretny zysk: wieża, smok, Baron albo głęboka wizja.",
            ComponentKey.LANE to if (primaryRole == AnalysisRole.UTILITY) {
                "Roamuj po wypchnięciu fali i wracaj, zanim ADC straci dostęp do farmy."
            } else {
                "Kontroluj falę: szybki push przed rotacją i reset po wprowadzeniu jej pod wieżę."
            }
        )

        val improvementRoadmap = rankedKeys.asReversed().take(4).mapIndexed { index, key ->
            ImprovementRoadmapItem(
                priority = index + 1,
                area = key.label,
                currentValue = currentText.getValue(key),
                targetValue = targetText.getValue(key),
                estimatedLpGain = clamp((68.0 - componentScores.getValue(key)) * 0.45 + (4 - index) * 2, 4.0, 24.0).roundToInt(),
                tip = tips.getValue(key)
            )
        }

        val avgTurrets = mean(matches.map { it.source.turretKills.toDouble() })
        val avgDragons = mean(matches.map { it.source.dragonKills.toDouble() })
        val avgSteals = mean(matches.map { it.source.objectivesStolen.toDouble() })
        val avgInhibitors = mean(matches.map { it.source.inhibitorKills.toDouble() })
        val avgBounty = mean(matches.map { it.source.bountyGold })
        val deathThreshold = max(7.0, avgDeaths + 2.5)
        val deathSpikes = matches.count { it.source.deaths >= deathThreshold }
        val worstDeaths = matches.maxOf { it.source.deaths }

        val criticalMistakes = weaknesses.take(3).toMutableList()
        if (deathSpikes > 0) {
            criticalMistakes.add(0, "$deathSpikes/$n meczów miało skok liczby śmierci, co zwykle oznacza dalsze wymuszanie akcji po utracie tempa.")
        }

        val winsList = matches.filter { it.source.win }
        val lossesList = matches.filter { !it.source.win }
        val gameplayPatterns = listOf(
            "W zwycięstwach KDA wynosi ${"%.2f".format(mean(winsList.map { it.kda }))}, a w porażkach ${"%.2f".format(mean(lossesList.map { it.kda }))}.",
            "Konwersja celów: ${"%.2f".format(mean(winsList.map { it.objectiveActions }))} w wygranych vs ${"%.2f".format(mean(lossesList.map { it.objectiveActions }))} w porażkach."
        )

        data class FactorTuple(val name: String, val winAvg: Double, val lossAvg: Double, val higher: Boolean)
        val winFactors = listOf(
            FactorTuple("KDA", mean(winsList.map { it.kda }), mean(lossesList.map { it.kda }), true),
            FactorTuple("Śmierci", mean(winsList.map { it.source.deaths.toDouble() }), mean(lossesList.map { it.source.deaths.toDouble() }), false),
            FactorTuple("KP%", mean(winsList.map { it.kp }), mean(lossesList.map { it.kp }), true),
            FactorTuple("Akcje przy celach", mean(winsList.map { it.objectiveActions }), mean(lossesList.map { it.objectiveActions }), true)
        ).map { (factor, winAvg, lossAvg, higher) ->
            val diff = if (higher) winAvg - lossAvg else lossAvg - winAvg
            val denom = max(max(abs(winAvg), abs(lossAvg)), 1.0)
            WinConditionFactor(
                factor = factor,
                winAvg = r2(winAvg),
                lossAvg = r2(lossAvg),
                impact = clamp(safeDiv(diff, denom) * 100.0, -100.0, 100.0).roundToInt(),
                description = "Wpływ wyliczony z różnicy między wygranymi i przegranymi."
            )
        }.sortedByDescending { it.impact }

        fun curvePhase(phaseName: String, label: String, list: List<DerivedMatch>) = PowerCurvePhase(
            phase = phaseName,
            label = label,
            winRate = r1(safeDiv(list.count { it.source.win }.toDouble(), list.size.toDouble()) * 100.0),
            avgKda = r2(mean(list.map { it.kda })),
            avgPerformance = r1(mean(list.map { it.score })),
            gamesPlayed = list.size
        )

        val phases = listOf(
            curvePhase("early", "Krótka gra", short),
            curvePhase("mid", "Środkowa długość", medium),
            curvePhase("late", "Długa gra", long)
        )
        val strongestPhase = phases.filter { it.gamesPlayed > 0 }.maxByOrNull { it.avgPerformance }?.phase ?: "unknown"

        val snowball = matches.filter {
            it.source.firstBloodKill || it.source.firstBloodAssist || it.source.soloKills >= 2 || it.source.maxCsAdvantage >= 15.0
        }
        val comeback = matches.filter {
            it.source.maxCsAdvantage < 0.0 || (it.source.deaths >= 3 && it.minutes > 28.0)
        }
        val classified = (snowball + comeback).map { it.source.matchId }.toSet()
        val even = matches.filter { it.source.matchId !in classified }
        fun groupWr(list: List<DerivedMatch>) = r1(safeDiv(list.count { it.source.win }.toDouble(), list.size.toDouble()) * 100.0)

        val landed = mean(matches.map { it.source.skillshotsLanded.toDouble() })
        val dodged = mean(matches.map { it.source.skillshotsDodged.toDouble() })
        val skillTotal = matches.sumOf { it.source.skillshotsLanded + it.source.skillshotsDodged }
        val hitRate = if (skillTotal > 0) matches.sumOf { it.source.skillshotsLanded }.toDouble() / skillTotal * 100.0 else 0.0

        val recentThree = matches.take(min(3, n))
        val tiltScore = clamp(
            (mean(matchScores) - mean(recentThree.map { it.score })) * 4.0 +
                (if (resultType == "loss") streak * 9.0 else 0.0) +
                deathSpikes * 3.0,
            0.0,
            100.0
        )
        val isTilted = tiltScore >= 58.0 && resultType == "loss"

        val rank = ProfileBenchmarksData.estimateRank(matches)
        val rankConfidence = if (rank == null || rank.games < 10 || roleShare < 50.0) "Niska" else "Średnia"
        val validationText = " Na prawdziwych profilach spoza próbki uczącej szacunek mieścił się w granicach ±1 rangi w ${ProfileBenchmarksData.VALIDATION_WITHIN1_PCT}% przypadków."
        val predictedTier = if (rank != null) {
            PredictedTier(
                tier = rank.tier,
                division = "",
                lp = 0,
                confidence = rankConfidence,
                description = "Orientacyjny szacunek ze statystyk ostatnich gier (model dopasowany do ${ProfileBenchmarksData.BENCH_MATCHES} prawdziwych meczów rankingowych z EUW). Może się mylić o rangę lub więcej.$validationText"
            )
        } else {
            PredictedTier(
                tier = "UNRANKED",
                division = "",
                lp = 0,
                confidence = "Niska",
                description = "Za mało gier z rozpoznaną rolą, żeby oszacować rangę."
            )
        }

        val actualGroup = ProfileBenchmarksData.benchGroupForTier(tier)
        val benchGroup = actualGroup ?: ProfileBenchmarksData.benchGroupForTier(predictedTier.tier) ?: com.example.data.static.BenchGroup.GOLD
        val benchmarkSource = when {
            actualGroup != null -> "actual"
            rank != null -> "estimated"
            else -> "default"
        }
        val benchmarkTier = when {
            actualGroup != null -> tier!!.uppercase()
            rank != null -> rank.tier
            else -> "GOLD"
        }
        val means = ProfileBenchmarksData.tierMeansFor(primaryRole, benchGroup)
        val avgDeathsPer10 = mean(matches.map { it.deathsPer10 })

        data class BenchSpec(val stat: String, val p: Double, val m: Double, val unit: String, val higher: Boolean)
        val rankBenchmarks = listOf(
            BenchSpec("KDA", r2(avgKda), r2(means.kda), "", true),
            BenchSpec(
                if (primaryRole == AnalysisRole.UTILITY) "Wizja/min" else "CS/min",
                r2(if (primaryRole == AnalysisRole.UTILITY) avgVision else avgCs),
                r2(if (primaryRole == AnalysisRole.UTILITY) means.visionPerMin else means.csPerMin),
                "/min",
                true
            ),
            BenchSpec("Obrażenia/min", avgDpm.roundToInt().toDouble(), means.damagePerMin.roundToInt().toDouble(), "/min", true),
            BenchSpec("KP", r1(avgKp), r1(means.killParticipation), "%", true),
            BenchSpec("Śmierci/10 min", r2(avgDeathsPer10), r2(means.deathsPer10), "/10 min", false)
        ).map { spec ->
            val diff = if (spec.higher) spec.p - spec.m else spec.m - spec.p
            RankBenchmarkRow(
                stat = spec.stat,
                playerValue = spec.p,
                tierAvg = spec.m,
                unit = spec.unit,
                higherBetter = spec.higher,
                pctDiff = r1(safeDiv(diff, spec.m) * 100.0)
            )
        }

        val radarCombat = componentScores.getValue(ComponentKey.COMBAT)
        val radarLane = componentScores.getValue(ComponentKey.LANE)
        val radarEco = componentScores.getValue(ComponentKey.ECONOMY)
        val radarVision = componentScores.getValue(ComponentKey.VISION)
        val radarTeam = componentScores.getValue(ComponentKey.TEAMPLAY)
        val radarSurv = componentScores.getValue(ComponentKey.SURVIVAL)

        return PlayerAnalysisV2(
            overallScore = overallScore,
            overallRating = gradeFromScore(overallScore.toDouble()),
            totalGamesAnalyzed = n,
            winRate = r1(winRate),
            metrics = metrics,
            championBreakdown = championBreakdown,
            formTrend = FormTrend(
                recentWinRate = r1(recent.count { it.source.win }.toDouble() / recent.size * 100.0),
                overallWinRate = r1(winRate),
                recentKda = r2(mean(recent.map { it.kda })),
                overallKda = r2(avgKda),
                trend = trend,
                trendDescription = trendDescription,
                recentGames = recentCount
            ),
            strengths = strengths,
            weaknesses = weaknesses,
            playstyleArchetype = styleName,
            playstyleDescription = styleDescription,
            criticalMistakes = criticalMistakes,
            gameplayPatterns = gameplayPatterns,
            primaryRole = config.label,
            roleDistribution = roleDistribution,
            streakType = resultType,
            streakCount = streak,
            bestGame = highlight(ordered.firstOrNull()),
            worstGame = highlight(ordered.lastOrNull()),
            coachingTips = improvementRoadmap.take(3).map { "${it.priority}. ${it.area}: ${it.tip}" },
            championRecommendations = recommendations(primaryRole, styleName),
            performanceByGameLength = PerformanceByLength(
                short = lengthGroup(short, "< 25 min"),
                medium = lengthGroup(medium, "25-35 min"),
                long = lengthGroup(long, "> 35 min")
            ),
            damageTypeBreakdown = DamageTypeBreakdown(
                physicalPct = r1(safeDiv(totalPhysical, totalTyped) * 100.0),
                magicPct = r1(safeDiv(totalMagic, totalTyped) * 100.0),
                truePct = r1(safeDiv(totalTrue, totalTyped) * 100.0)
            ),
            predictedTier = predictedTier,
            playstyleRadar = PlaystyleRadar(
                aggression = ((radarCombat + radarLane) / 2.0).roundToInt(),
                farming = radarEco.roundToInt(),
                vision = radarVision.roundToInt(),
                teamfighting = ((radarTeam + radarCombat) / 2.0).roundToInt(),
                carry = ((radarCombat + radarEco + radarSurv) / 3.0).roundToInt()
            ),
            lanePhaseStats = LanePhaseStats(
                firstBloodRate = r1(firstBloodRate),
                avgEarlyKills = r1(avgKills),
                avgCsAdvantage = r1(avgCsAdvantage),
                earlyPressureScore = radarLane.roundToInt(),
                grade = gradeFromScore(radarLane),
                description = descriptions.getValue(ComponentKey.LANE)
            ),
            objectiveStats = ObjectiveStats(
                avgTurretKills = r1(avgTurrets),
                avgDragonKills = r1(avgDragons),
                avgObjectivesStolen = r2(avgSteals),
                avgInhibitorKills = r1(avgInhibitors),
                objectiveControlScore = componentScores.getValue(ComponentKey.OBJECTIVES).roundToInt(),
                grade = gradeFromScore(componentScores.getValue(ComponentKey.OBJECTIVES)),
                description = "Średnio ${"%.2f".format(avgObjectives)} akcji przy celach/mecz."
            ),
            deathAnalysis = DeathAnalysis(
                avgDeaths = r1(avgDeaths),
                avgTimeDeadPct = r1(avgDead),
                deathSpikeGames = deathSpikes,
                deathSpikeRate = r1(deathSpikes.toDouble() / n * 100.0),
                mostDeathsInGame = worstDeaths,
                avgBountyGold = avgBounty.roundToInt(),
                deathScore = radarSurv.roundToInt(),
                grade = gradeFromScore(radarSurv),
                description = "$deathSpikes meczów przekroczyło indywidualny próg skoku śmierci; średnio ${"%.1f".format(avgDead)}% czasu poza mapą."
            ),
            tiltIndicator = TiltIndicator(
                score = tiltScore.roundToInt(),
                description = if (isTilted) "Wykryto serię $streak porażek połączoną ze spadkiem jakości gry." else "Brak mocnego sygnału tiltu w ostatniej próbce.",
                lossStreakKdaDrop = r2(max(0.0, avgKda - mean(recentThree.map { it.kda }))),
                isTilted = isTilted
            ),
            winConditions = WinConditionsSummary(
                factors = winFactors,
                summary = winFactors.firstOrNull()?.let { "Najsilniejszy wykryty warunek zwycięstwa: ${it.factor}." } ?: "Za mało danych."
            ),
            powerCurve = PowerCurveSummary(
                phases = phases,
                strongestPhase = strongestPhase,
                description = if (strongestPhase == "unknown") "Za mało danych." else "Najwyższa jakość wykonania występuje w fazie $strongestPhase."
            ),
            rankBenchmarks = rankBenchmarks,
            benchmarkTier = benchmarkTier,
            benchmarkSource = benchmarkSource,
            improvementRoadmap = improvementRoadmap,
            comebackAnalysis = ComebackAnalysis(
                comebackWinRate = groupWr(comeback),
                snowballWinRate = groupWr(snowball),
                evenWinRate = groupWr(even),
                comebackGames = comeback.size,
                snowballGames = snowball.size,
                evenGames = even.size,
                description = "Klasyfikacja wykorzystuje proxy wczesnej przewagi: first blood, solo kille i przewagę CS."
            ),
            skillshotStats = SkillshotStats(
                avgLanded = r1(landed),
                avgDodged = r1(dodged),
                hitRate = r1(hitRate),
                grade = if (skillTotal > 0) gradeFromScore(highScore(hitRate, ProfileBenchmarksData.SKILLSHOT_TARGET)) else "N/D",
                description = if (skillTotal > 0) "Wskaźnik trafień do trafień + uników: ${"%.1f".format(hitRate)}%." else "Riot nie zwrócił wystarczających danych challenges."
            ),
            matchTimeline = matches.mapIndexed { index, m ->
                MatchTimelineItem(
                    matchIndex = index + 1,
                    matchId = m.source.matchId,
                    championName = m.source.championName,
                    win = m.source.win,
                    kills = m.source.kills,
                    deaths = m.source.deaths,
                    assists = m.source.assists,
                    kda = r2(m.kda),
                    performanceScore = m.score.roundToInt(),
                    csPerMin = r1(m.csPerMin),
                    gameDuration = m.source.gameDuration.roundToInt(),
                    gameEndTimestamp = m.source.gameEndTimestamp
                )
            },
            algorithmVersion = "2.2-calibrated",
            scoreConfidence = ScoreConfidence(confidenceValue, confidenceLabel),
            scoreBreakdown = ScoreBreakdown(
                role = config.label,
                rawPerformance = r1(rawPerformance),
                stabilizedPerformance = r1(stabilized),
                recentFormScore = r1(recentForm),
                consistencyScore = r1(consistency),
                shrunkWinRate = r1(shrunkWinRate),
                roleStability = r1(roleShare),
                sampleReliability = r1(reliability * 100.0),
                components = componentScores.mapValues { r1(it.value) }
            ),
            roleInsights = rankedKeys.take(3).map { key ->
                RoleInsight(
                    area = key.label,
                    score = componentScores.getValue(key).roundToInt(),
                    interpretation = "${key.label} (${config.label}): ${descriptions.getValue(key)}."
                )
            }
        )
    }

    fun computeRawStats(matches: List<MatchDataV2>, analysis: PlayerAnalysisV2): RawPlayerStats {
        val total = matches.size
        val wins = matches.count { it.win }
        val avgKda = mean(matches.map { (it.kills + it.assists).toDouble() / max(it.deaths, 1) })
        val avgCs = mean(matches.map { it.cs / max(it.gameDuration / 60.0, 1.0) })
        val avgVision = mean(matches.map { it.visionScore.toDouble() })
        val avgControlWards = mean(matches.map { it.controlWardsPlaced.toDouble() })
        val avgKp = mean(matches.map {
            if (it.teamKills > 0) (it.kills + it.assists).toDouble() / it.teamKills * 100.0 else 0.0
        })
        val avgDeaths = mean(matches.map { it.deaths.toDouble() })
        return RawPlayerStats(
            totalGames = total,
            wins = wins,
            losses = total - wins,
            winRate = if (total > 0) r1(wins.toDouble() / total * 100.0) else 0.0,
            avgKda = r2(avgKda),
            avgCsPerMin = r1(avgCs),
            avgVisionScore = r1(avgVision),
            avgControlWards = r1(avgControlWards),
            avgKillParticipation = r1(avgKp),
            avgDeaths = r1(avgDeaths),
            primaryRole = analysis.primaryRole
        )
    }
}
