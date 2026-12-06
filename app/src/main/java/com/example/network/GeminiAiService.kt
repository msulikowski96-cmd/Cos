package com.example.network

import android.util.Log
import com.example.engine.DraftEngine
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object GeminiAiService {

    private const val TAG = "GeminiAiService"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int,
        systemInstruction: Content? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): Pair<String, String> {
        suspend fun runModel(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            return buffer.toString()
        }

        try {
            val out = withTimeout(PRIMARY_TIMEOUT_MS) { runModel(primary) }
            if (out.isNotBlank()) return out to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
        }

        val fallbackOut = withTimeout(FALLBACK_TIMEOUT_MS) { runModel(fallback) }
        if (fallbackOut.isBlank()) {
            throw IllegalStateException("Model AI zwrócił pustą odpowiedź.")
        }
        return fallbackOut to FALLBACK_MODEL
    }

    // --- 1. Summoner AI Report ---
    private val summonerReportSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "executiveSummary" to Schema.string("Krótkie podsumowanie gry po polsku (2-4 zdania)"),
                "overallRating" to Schema.string("Ocena literowa np. S, A, B+, C"),
                "overallScore" to Schema.integer("Wynik 0-100"),
                "formAssessment" to Schema.string("Ocena aktualnej formy z ostatnich gier"),
                "playstyleArchetype" to Schema.string("Nazwa archetypu stylu gry po polsku"),
                "playstyleDescription" to Schema.string("Opis stylu gry gracza"),
                "championPoolAnalysis" to Schema.string("Ocena puli bohaterów"),
                "macroAnalysis" to Schema.string("Analiza decyzji makro"),
                "microAnalysis" to Schema.string("Analiza mechaniki i walk"),
                "lanePhaseAnalysis" to Schema.string("Analiza wczesnej fazy gry i CS"),
                "teamfightAnalysis" to Schema.string("Analiza walk drużynowych"),
                "deathAnalysis" to Schema.string("Analiza zgonów i czasu poza mapą"),
                "visionAnalysis" to Schema.string("Analiza wizji i Control Wardów"),
                "mentalGame" to Schema.string("Ocena mentalu i tiltu"),
                "strengths" to Schema.array(Schema.string()),
                "weaknesses" to Schema.array(Schema.string()),
                "coachingTips" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "title" to Schema.string(),
                            "description" to Schema.string(),
                            "priority" to Schema.string("high, medium lub low"),
                            "category" to Schema.string("macro, micro, mental, vision lub champion_pool")
                        )
                    )
                ),
                "championRecommendations" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "champion" to Schema.string(),
                            "reason" to Schema.string(),
                            "synergy" to Schema.string()
                        )
                    )
                ),
                "rankPrediction" to Schema.string(),
                "consistencyScore" to Schema.integer(),
                "consistencyComment" to Schema.string(),
                "motivationQuote" to Schema.string(),
                "performanceRadar" to Schema.obj(
                    mapOf(
                        "makro" to Schema.integer(),
                        "mikro" to Schema.integer(),
                        "wizja" to Schema.integer(),
                        "konsekwencja" to Schema.integer(),
                        "teamfight" to Schema.integer(),
                        "laning" to Schema.integer()
                    )
                ),
                "improvementPriorities" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "rank" to Schema.integer(),
                            "area" to Schema.string(),
                            "current" to Schema.string(),
                            "target" to Schema.string(),
                            "description" to Schema.string(),
                            "lpGainEstimate" to Schema.integer()
                        )
                    )
                ),
                "keyWeaknessesDetailed" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "title" to Schema.string(),
                            "stat" to Schema.string(),
                            "impact" to Schema.string(),
                            "fix" to Schema.string()
                        )
                    )
                ),
                "biggestMistakePattern" to Schema.string(),
                "bestHabit" to Schema.string()
            )
        )
    }

    private val primaryReportModel by lazy {
        buildModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            summonerReportSchema,
            8192,
            content { text("Jesteś elitarnym trenerem League of Legends. Odpowiadaj wyłącznie po polsku, konkretnie i rzeczowo w oparciu o podane liczby.") }
        )
    }
    private val fallbackReportModel by lazy {
        buildModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            summonerReportSchema,
            8192,
            content { text("Jesteś elitarnym trenerem League of Legends. Odpowiadaj wyłącznie po polsku, konkretnie i rzeczowo w oparciu o podane liczby.") }
        )
    }

    suspend fun generateSummonerReport(
        profile: SummonerProfile,
        ranked: List<RankedSummary>,
        analysis: PlayerAnalysisV2,
        rawStats: RawPlayerStats,
        mastery: List<ChampionMasteryItem>
    ): AiReport {
        val solo = ranked.firstOrNull { it.queueType == "RANKED_SOLO_5x5" }
        val rankStr = solo?.let { "${it.tier} ${it.division} (${it.lp} LP, ${it.wins}W/${it.losses}L)" } ?: "Unranked"
        val topChamps = analysis.championBreakdown.take(5).joinToString("; ") {
            "${it.championName}: ${it.gamesPlayed}g, ${it.winRate}% WR, ${it.kda} KDA, ${it.avgCsPerMin} CS/m"
        }
        val topMastery = mastery.take(5).joinToString(", ") { "${it.championName} (${it.championPoints / 1000}k)" }
        val prompt = """
            Przygotuj głęboki raport trenerski AI dla gracza League of Legends:
            Gracz: ${profile.gameName}#${profile.tagLine} (${profile.region}), Ranga: $rankStr
            Rola główna: ${analysis.primaryRole}, Mecze: ${rawStats.totalGames}, Winrate: ${rawStats.winRate}%
            Ocena Nexus Draft: ${analysis.overallRating} (${analysis.overallScore}/100), Szacowana ranga: ${analysis.predictedTier.tier}
            KDA: ${rawStats.avgKda}, CS/min: ${rawStats.avgCsPerMin}, Zgony/mecz: ${rawStats.avgDeaths}, KP: ${rawStats.avgKillParticipation}%
            Wizja/mecz: ${rawStats.avgVisionScore}, Control Wardy/mecz: ${rawStats.avgControlWards}
            Trend formy: ${analysis.formTrend.trend} (ostatnio ${analysis.formTrend.recentWinRate}% WR vs ${analysis.formTrend.overallWinRate}%)
            Wskaźnik tiltu: ${analysis.tiltIndicator.score}/100 (${analysis.tiltIndicator.description})
            Comeback WR: ${analysis.comebackAnalysis.comebackWinRate}%, Snowball WR: ${analysis.comebackAnalysis.snowballWinRate}%
            Najlepsi bohaterowie: $topChamps
            Top mistrzostwa: $topMastery
            Najważniejsze słabe strony: ${analysis.weaknesses.joinToString("; ")}
            Najważniejsze zalety: ${analysis.strengths.joinToString("; ")}
        """.trimIndent()

        val (jsonStr, modelUsed) = streamJsonWithFallback(primaryReportModel, fallbackReportModel, prompt)
        val j = JSONObject(jsonStr)

        val tips = mutableListOf<AiCoachingTip>()
        val tipsArr = j.optJSONArray("coachingTips") ?: JSONArray()
        for (i in 0 until tipsArr.length()) {
            val o = tipsArr.getJSONObject(i)
            tips += AiCoachingTip(
                title = o.optString("title"),
                description = o.optString("description"),
                priority = o.optString("priority", "medium"),
                category = o.optString("category", "macro")
            )
        }

        val recs = mutableListOf<AiChampionRec>()
        val recsArr = j.optJSONArray("championRecommendations") ?: JSONArray()
        for (i in 0 until recsArr.length()) {
            val o = recsArr.getJSONObject(i)
            recs += AiChampionRec(
                champion = o.optString("champion"),
                reason = o.optString("reason"),
                synergy = o.optString("synergy")
            )
        }

        val radarObj = j.optJSONObject("performanceRadar") ?: JSONObject()
        val priorities = mutableListOf<AiImprovementPriority>()
        val prioArr = j.optJSONArray("improvementPriorities") ?: JSONArray()
        for (i in 0 until prioArr.length()) {
            val o = prioArr.getJSONObject(i)
            priorities += AiImprovementPriority(
                rank = o.optInt("rank", i + 1),
                area = o.optString("area"),
                current = o.optString("current"),
                target = o.optString("target"),
                description = o.optString("description"),
                lpGainEstimate = o.optInt("lpGainEstimate", 40)
            )
        }

        val weakDetails = mutableListOf<AiWeaknessDetail>()
        val weakArr = j.optJSONArray("keyWeaknessesDetailed") ?: JSONArray()
        for (i in 0 until weakArr.length()) {
            val o = weakArr.getJSONObject(i)
            weakDetails += AiWeaknessDetail(
                title = o.optString("title"),
                stat = o.optString("stat"),
                impact = o.optString("impact"),
                fix = o.optString("fix")
            )
        }

        return AiReport(
            executiveSummary = j.optString("executiveSummary"),
            overallRating = j.optString("overallRating", analysis.overallRating),
            overallScore = j.optInt("overallScore", analysis.overallScore),
            formAssessment = j.optString("formAssessment"),
            playstyleArchetype = j.optString("playstyleArchetype", analysis.playstyleArchetype),
            playstyleDescription = j.optString("playstyleDescription"),
            championPoolAnalysis = j.optString("championPoolAnalysis"),
            macroAnalysis = j.optString("macroAnalysis"),
            microAnalysis = j.optString("microAnalysis"),
            lanePhaseAnalysis = j.optString("lanePhaseAnalysis"),
            teamfightAnalysis = j.optString("teamfightAnalysis"),
            deathAnalysis = j.optString("deathAnalysis"),
            visionAnalysis = j.optString("visionAnalysis"),
            mentalGame = j.optString("mentalGame"),
            strengths = jsonStringList(j.optJSONArray("strengths")),
            weaknesses = jsonStringList(j.optJSONArray("weaknesses")),
            coachingTips = tips,
            championRecommendations = recs,
            rankPrediction = j.optString("rankPrediction"),
            consistencyScore = j.optInt("consistencyScore", 65),
            consistencyComment = j.optString("consistencyComment"),
            motivationQuote = j.optString("motivationQuote"),
            performanceRadar = AiPerformanceRadar(
                makro = radarObj.optInt("makro", 60),
                mikro = radarObj.optInt("mikro", 60),
                wizja = radarObj.optInt("wizja", 60),
                konsekwencja = radarObj.optInt("konsekwencja", 60),
                teamfight = radarObj.optInt("teamfight", 60),
                laning = radarObj.optInt("laning", 60)
            ),
            improvementPriorities = priorities,
            keyWeaknessesDetailed = weakDetails,
            biggestMistakePattern = j.optString("biggestMistakePattern"),
            bestHabit = j.optString("bestHabit"),
            model = modelUsed,
            mode = "model"
        )
    }

    // --- 2. Draft Coach AI ---
    private val draftCoachSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Podsumowanie draftu w 2-3 zdaniach"),
                "winCondition" to Schema.string("Główny warunek zwycięstwa"),
                "lanes" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "role" to Schema.string(),
                            "ally" to Schema.string(),
                            "enemy" to Schema.string(),
                            "tip" to Schema.string()
                        )
                    )
                ),
                "threats" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "champion" to Schema.string(),
                            "answer" to Schema.string()
                        )
                    )
                ),
                "teamfight" to Schema.string(),
                "powerSpikes" to Schema.string(),
                "firstMinutes" to Schema.string()
            )
        )
    }

    private val primaryDraftModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, draftCoachSchema, 4096)
    }
    private val fallbackDraftModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, draftCoachSchema, 4096)
    }

    suspend fun generateDraftCoach(
        draft: Draft,
        side: Side,
        myChampion: String? = null
    ): DraftCoachReport {
        val (sys, userPrompt) = DraftEngine.buildCoachPrompt(draft, side, myChampion)
        val combinedPrompt = "$sys\n\n$userPrompt"
        val (jsonStr, _) = streamJsonWithFallback(primaryDraftModel, fallbackDraftModel, combinedPrompt)
        val j = JSONObject(jsonStr)

        val lanes = mutableListOf<DraftCoachLaneTip>()
        val lArr = j.optJSONArray("lanes") ?: JSONArray()
        for (i in 0 until lArr.length()) {
            val o = lArr.getJSONObject(i)
            lanes += DraftCoachLaneTip(
                role = o.optString("role"),
                ally = o.optString("ally"),
                enemy = o.optString("enemy"),
                tip = o.optString("tip")
            )
        }
        val threats = mutableListOf<DraftCoachThreat>()
        val tArr = j.optJSONArray("threats") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val o = tArr.getJSONObject(i)
            threats += DraftCoachThreat(
                champion = o.optString("champion"),
                answer = o.optString("answer")
            )
        }

        return DraftCoachReport(
            summary = j.optString("summary"),
            winCondition = j.optString("winCondition"),
            lanes = lanes,
            threats = threats,
            teamfight = j.optString("teamfight"),
            powerSpikes = j.optString("powerSpikes"),
            firstMinutes = j.optString("firstMinutes")
        )
    }

    // --- 3. Build Optimizer AI ---
    private val buildOptimizerSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Krótkie podsumowanie taktyki buildu"),
                "summoners" to Schema.obj(
                    mapOf(
                        "primary" to Schema.string(),
                        "secondary" to Schema.string(),
                        "reason" to Schema.string()
                    )
                ),
                "runes" to Schema.obj(
                    mapOf(
                        "primaryPath" to Schema.string(),
                        "primaryKeystone" to Schema.string(),
                        "primaryRunes" to Schema.array(Schema.string()),
                        "secondaryPath" to Schema.string(),
                        "secondaryRunes" to Schema.array(Schema.string()),
                        "shards" to Schema.array(Schema.string()),
                        "reason" to Schema.string()
                    )
                ),
                "build" to Schema.obj(
                    mapOf(
                        "boots" to Schema.string(),
                        "bootsReason" to Schema.string(),
                        "coreItems" to Schema.array(
                            Schema.obj(
                                mapOf(
                                    "name" to Schema.string(),
                                    "reason" to Schema.string()
                                )
                            )
                        ),
                        "situationalItems" to Schema.array(
                            Schema.obj(
                                mapOf(
                                    "name" to Schema.string(),
                                    "reason" to Schema.string()
                                )
                            )
                        )
                    )
                ),
                "matchupTips" to Schema.array(Schema.string()),
                "spikeTiming" to Schema.string(),
                "winCondition" to Schema.string()
            )
        )
    }

    private val primaryBuildModel by lazy {
        buildModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            buildOptimizerSchema,
            4096,
            content { text("Jesteś trenerem taktycznym League of Legends. Odpowiadaj po polsku, używając oficjalnych nazw przedmiotów i run (np. Teleport, Flash, Conqueror, Plated Steelcaps).") }
        )
    }
    private val fallbackBuildModel by lazy {
        buildModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            buildOptimizerSchema,
            4096,
            content { text("Jesteś trenerem taktycznym League of Legends. Odpowiadaj po polsku, używając oficjalnych nazw przedmiotów i run.") }
        )
    }

    suspend fun generateAiBuildOptimization(
        championName: String,
        lane: OptimizerLane,
        enemies: List<String>,
        baseBuild: BuildResult
    ): AiOptimizerResult {
        val prompt = """
            Zoptymalizuj build, runy i czary przywoływacza dla bohatera: $championName
            Linia: ${lane.label}
            Przeciwnicy: ${enemies.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Nieznani" }}
            Analiza wroga: AP=${baseBuild.teamAnalysis.apThreat}, AD=${baseBuild.teamAnalysis.adThreat}, Tanki=${baseBuild.teamAnalysis.tankCount}, Zabójcy=${baseBuild.teamAnalysis.assassinCount}, Leczenie=${baseBuild.teamAnalysis.healingPresence}, Ciężkie CC=${baseBuild.teamAnalysis.heavyCC}
            Sugerowany build bazowy:
            - Buty: ${baseBuild.boots.name}
            - Core: ${baseBuild.coreItems.joinToString(", ") { it.name }}
            - Sytuacyjne: ${baseBuild.situationalItems.joinToString(", ") { it.name }}
            - Runy bazowe: ${baseBuild.runes.keystone.name} (${baseBuild.runes.primaryPath.name} + ${baseBuild.runes.secondaryPath.name})
            Dopracuj ten zestaw specjalnie pod ten skład wroga, podaj 3 konkretne wskazówki matchupowe i moment power spike'a.
        """.trimIndent()

        val (jsonStr, modelUsed) = streamJsonWithFallback(primaryBuildModel, fallbackBuildModel, prompt)
        val j = JSONObject(jsonStr)
        val sum = j.optJSONObject("summoners") ?: JSONObject()
        val run = j.optJSONObject("runes") ?: JSONObject()
        val bld = j.optJSONObject("build") ?: JSONObject()

        fun parseItems(arr: JSONArray?): List<AiOptimizerItem> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AiOptimizerItem(o.optString("name"), o.optString("reason"))
            }
        }

        return AiOptimizerResult(
            myChampion = championName,
            lane = lane.label,
            summary = j.optString("summary"),
            summoners = AiOptimizerSummoners(
                primary = sum.optString("primary", "Flash"),
                secondary = sum.optString("secondary", "Ignite"),
                reason = sum.optString("reason")
            ),
            runes = AiOptimizerRunes(
                primaryPath = run.optString("primaryPath", baseBuild.runes.primaryPath.name),
                primaryKeystone = run.optString("primaryKeystone", baseBuild.runes.keystone.name),
                primaryRunes = jsonStringList(run.optJSONArray("primaryRunes")),
                secondaryPath = run.optString("secondaryPath", baseBuild.runes.secondaryPath.name),
                secondaryRunes = jsonStringList(run.optJSONArray("secondaryRunes")),
                shards = jsonStringList(run.optJSONArray("shards")),
                reason = run.optString("reason")
            ),
            build = AiOptimizerBuild(
                boots = bld.optString("boots", baseBuild.boots.name),
                bootsReason = bld.optString("bootsReason"),
                coreItems = parseItems(bld.optJSONArray("coreItems")),
                situationalItems = parseItems(bld.optJSONArray("situationalItems"))
            ),
            matchupTips = jsonStringList(j.optJSONArray("matchupTips")),
            spikeTiming = j.optString("spikeTiming"),
            winCondition = j.optString("winCondition"),
            model = modelUsed
        )
    }

    // --- 4. Live Game Pre-match Insights AI ---
    private val liveInsightsSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "teamArchetype" to Schema.string(),
                "enemyArchetype" to Schema.string(),
                "gamePlan" to Schema.string(),
                "winConditions" to Schema.array(Schema.string()),
                "threats" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "champion" to Schema.string(),
                            "threat" to Schema.string(),
                            "counter" to Schema.string()
                        )
                    )
                ),
                "powerSpikes" to Schema.obj(
                    mapOf(
                        "early" to Schema.string(),
                        "mid" to Schema.string(),
                        "late" to Schema.string()
                    )
                ),
                "keyObjective" to Schema.string(),
                "mvpPick" to Schema.string()
            )
        )
    }

    private val primaryLiveModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, liveInsightsSchema, 4096)
    }
    private val fallbackLiveModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, liveInsightsSchema, 4096)
    }

    fun computeLivePrediction(game: LiveGameInfo, myPuuid: String): LivePrediction {
        val tierScores = mapOf(
            "IRON" to 100, "BRONZE" to 200, "SILVER" to 300, "GOLD" to 400,
            "PLATINUM" to 500, "EMERALD" to 600, "DIAMOND" to 700,
            "MASTER" to 820, "GRANDMASTER" to 920, "CHALLENGER" to 1000
        )
        val divOffset = mapOf("IV" to 0, "III" to 25, "II" to 50, "I" to 75)

        fun sideStats(teamId: Int): LivePredictionSide {
            val players = game.participants.filter { it.teamId == teamId }
            val scores = players.mapNotNull { p ->
                val base = tierScores[p.rankedTier.uppercase()] ?: return@mapNotNull null
                base + (divOffset[p.rankedDivision.uppercase()] ?: 0) + min(99, p.rankedLP / 2)
            }
            val wrs = players.mapNotNull { p ->
                val total = p.rankedWins + p.rankedLosses
                if (total > 0) p.rankedWins.toDouble() / total * 100.0 else null
            }
            val gamesCounts = players.map { it.rankedWins + it.rankedLosses }.filter { it > 0 }
            val avgScore = if (scores.isNotEmpty()) scores.average().roundToInt() else 400
            val variance = if (scores.size >= 2) (scores.max() - scores.min()) else 0
            return LivePredictionSide(
                avgRankScore = avgScore,
                avgWr = if (wrs.isNotEmpty()) ((wrs.average() * 10).roundToInt() / 10.0) else 50.0,
                avgGames = if (gamesCounts.isNotEmpty()) gamesCounts.average().roundToInt() else 0,
                rankVariance = variance
            )
        }

        val blueStats = sideStats(100)
        val redStats = sideStats(200)
        val diffScore = (blueStats.avgRankScore - redStats.avgRankScore) / 60.0 +
            (blueStats.avgWr - redStats.avgWr) * 0.12
        val bluePct = (100.0 / (1.0 + kotlin.math.exp(-diffScore))).roundToInt().coerceIn(30, 70)
        val redPct = 100 - bluePct
        val me = game.participants.firstOrNull { it.puuid == myPuuid }
        val mySide = if (me?.teamId == 200) Side.RED else Side.BLUE
        val myWinPct = if (mySide == Side.BLUE) bluePct else redPct
        val confidence = when {
            abs(bluePct - 50) >= 10 -> "high"
            abs(bluePct - 50) >= 5 -> "medium"
            else -> "low"
        }
        return LivePrediction(
            blueWinPct = bluePct,
            redWinPct = redPct,
            myWinPct = myWinPct,
            mySide = mySide,
            confidence = confidence,
            blueBreakdown = blueStats,
            redBreakdown = redStats
        )
    }

    suspend fun generateLiveInsights(
        game: LiveGameInfo,
        myPuuid: String
    ): LiveInsightsResult {
        val prediction = computeLivePrediction(game, myPuuid)
        val me = game.participants.firstOrNull { it.puuid == myPuuid }
        val myTeamId = me?.teamId ?: 100
        val allies = game.participants.filter { it.teamId == myTeamId }
        val enemies = game.participants.filter { it.teamId != myTeamId }

        val prompt = """
            Analiza meczu na żywo League of Legends (ekran ładowania) po polsku:
            Mój bohater: ${me?.championName ?: "Nieznany"} (${prediction.mySide.labelPl})
            Szansa statystyczna mojej drużyny (wg rang): ${prediction.myWinPct}%
            Nasz skład: ${allies.joinToString(", ") { "${it.championName} (${it.rankedTier} ${it.rankedDivision})" }}
            Skład przeciwnika: ${enemies.joinToString(", ") { "${it.championName} (${it.rankedTier} ${it.rankedDivision})" }}
            Podaj archetypy obu drużyn, zwięzły plan gry, 3 warunki zwycięstwa, największe zagrożenia i power spiki early/mid/late.
        """.trimIndent()

        val (jsonStr, modelUsed) = streamJsonWithFallback(primaryLiveModel, fallbackLiveModel, prompt)
        val j = JSONObject(jsonStr)
        val ps = j.optJSONObject("powerSpikes") ?: JSONObject()
        val thArr = j.optJSONArray("threats") ?: JSONArray()
        val threats = (0 until thArr.length()).map { i ->
            val o = thArr.getJSONObject(i)
            LiveThreat(o.optString("champion"), o.optString("threat"), o.optString("counter"))
        }

        return LiveInsightsResult(
            prediction = prediction,
            teamArchetype = j.optString("teamArchetype"),
            enemyArchetype = j.optString("enemyArchetype"),
            gamePlan = j.optString("gamePlan"),
            winConditions = jsonStringList(j.optJSONArray("winConditions")),
            threats = threats,
            powerSpikes = LivePowerSpikes(
                early = ps.optString("early"),
                mid = ps.optString("mid"),
                late = ps.optString("late")
            ),
            keyObjective = j.optString("keyObjective"),
            mvpPick = j.optString("mvpPick"),
            model = modelUsed
        )
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
