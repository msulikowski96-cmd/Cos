package com.example.data.static

import com.example.model.AnalysisRole
import com.example.model.DerivedMatch
import com.example.model.RoleTargets
import com.example.model.TierMeans
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class BenchGroup { BRONZE, SILVER, GOLD, PLATINUM, EMERALD, DIAMOND, MASTER_PLUS }

data class RankModelRoleParams(
    val mu: List<Double>,
    val sd: List<Double>,
    val coef: List<Double>,
    val intercept: Double
)

data class RankEstimate(
    val tier: String,
    val index: Double,
    val games: Int
)

object ProfileBenchmarksData {
    const val BENCH_MATCHES = 289
    const val SKILLSHOT_TARGET = 70.49
    const val VALIDATION_WITHIN1_PCT = 68

    private const val CAL_MX = 3.842
    private const val CAL_MY = 4.0
    private const val CAL_K = 2.022

    private val TIER_BY_INDEX = listOf("IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER")

    private val ROLE_TARGETS = mapOf(
        AnalysisRole.TOP to RoleTargets(3.0, 7.67, 1023.0, 26.25, 44.13, 0.92, 454.0, 1.47, 4.9, 3.0, 38.87, 2.42, 4.0, 8.07),
        AnalysisRole.JUNGLE to RoleTargets(4.77, 7.52, 905.0, 23.19, 58.79, 1.06, 497.0, 1.16, 5.68, 2.0, 32.39, 3.44, 2.4, 5.78),
        AnalysisRole.MIDDLE to RoleTargets(4.0, 7.73, 1084.0, 27.34, 54.17, 0.88, 466.0, 1.39, 5.55, 2.41, 34.2, 2.95, 4.0, 7.3),
        AnalysisRole.BOTTOM to RoleTargets(3.6, 8.06, 1107.0, 27.67, 56.97, 0.81, 535.0, 1.57, 5.3, 3.0, 26.55, 3.24, 2.05, 7.53),
        AnalysisRole.UTILITY to RoleTargets(4.33, 1.53, 561.0, 15.38, 63.99, 2.87, 350.0, 1.45, 18.83, 1.0, 15.75, 6.63, 0.35, 5.8)
    )

    private val TIER_MEANS: Map<AnalysisRole, Map<BenchGroup, TierMeans>> = mapOf(
        AnalysisRole.TOP to mapOf(
            BenchGroup.BRONZE to TierMeans(2.67, 6.11, 0.76, 877.0, 36.5, 2.33),
            BenchGroup.SILVER to TierMeans(2.65, 6.34, 0.76, 859.0, 35.9, 2.28),
            BenchGroup.GOLD to TierMeans(2.63, 6.56, 0.77, 842.0, 35.4, 2.23),
            BenchGroup.PLATINUM to TierMeans(2.61, 6.79, 0.78, 824.0, 34.8, 2.18),
            BenchGroup.EMERALD to TierMeans(2.59, 7.02, 0.79, 806.0, 34.3, 2.13),
            BenchGroup.DIAMOND to TierMeans(2.57, 7.25, 0.8, 789.0, 33.7, 2.09),
            BenchGroup.MASTER_PLUS to TierMeans(2.55, 7.48, 0.81, 771.0, 33.2, 2.04)
        ),
        AnalysisRole.JUNGLE to mapOf(
            BenchGroup.BRONZE to TierMeans(3.41, 6.29, 0.85, 732.0, 45.2, 1.99),
            BenchGroup.SILVER to TierMeans(3.65, 6.46, 0.86, 731.0, 46.3, 1.98),
            BenchGroup.GOLD to TierMeans(3.88, 6.63, 0.88, 729.0, 47.4, 1.96),
            BenchGroup.PLATINUM to TierMeans(4.12, 6.79, 0.89, 728.0, 48.6, 1.94),
            BenchGroup.EMERALD to TierMeans(4.36, 6.96, 0.91, 726.0, 49.7, 1.92),
            BenchGroup.DIAMOND to TierMeans(4.59, 7.13, 0.92, 725.0, 50.8, 1.91),
            BenchGroup.MASTER_PLUS to TierMeans(4.83, 7.29, 0.94, 723.0, 51.9, 1.89)
        ),
        AnalysisRole.MIDDLE to mapOf(
            BenchGroup.BRONZE to TierMeans(3.4, 6.08, 0.71, 911.0, 42.4, 2.23),
            BenchGroup.SILVER to TierMeans(3.38, 6.34, 0.72, 900.0, 42.8, 2.2),
            BenchGroup.GOLD to TierMeans(3.36, 6.59, 0.72, 889.0, 43.2, 2.16),
            BenchGroup.PLATINUM to TierMeans(3.34, 6.85, 0.72, 878.0, 43.5, 2.13),
            BenchGroup.EMERALD to TierMeans(3.32, 7.11, 0.72, 867.0, 43.9, 2.1),
            BenchGroup.DIAMOND to TierMeans(3.3, 7.37, 0.72, 855.0, 44.2, 2.06),
            BenchGroup.MASTER_PLUS to TierMeans(3.28, 7.63, 0.72, 844.0, 44.6, 2.03)
        ),
        AnalysisRole.BOTTOM to mapOf(
            BenchGroup.BRONZE to TierMeans(2.87, 6.26, 0.66, 857.0, 45.1, 2.37),
            BenchGroup.SILVER to TierMeans(2.98, 6.56, 0.66, 864.0, 45.6, 2.36),
            BenchGroup.GOLD to TierMeans(3.09, 6.87, 0.66, 872.0, 46.1, 2.35),
            BenchGroup.PLATINUM to TierMeans(3.2, 7.17, 0.66, 879.0, 46.6, 2.34),
            BenchGroup.EMERALD to TierMeans(3.31, 7.48, 0.66, 887.0, 47.1, 2.33),
            BenchGroup.DIAMOND to TierMeans(3.42, 7.78, 0.67, 895.0, 47.6, 2.32),
            BenchGroup.MASTER_PLUS to TierMeans(3.53, 8.09, 0.67, 902.0, 48.1, 2.31)
        ),
        AnalysisRole.UTILITY to mapOf(
            BenchGroup.BRONZE to TierMeans(4.01, 1.42, 1.98, 518.0, 51.3, 2.18),
            BenchGroup.SILVER to TierMeans(4.06, 1.36, 2.11, 495.0, 52.3, 2.18),
            BenchGroup.GOLD to TierMeans(4.12, 1.31, 2.24, 471.0, 53.3, 2.18),
            BenchGroup.PLATINUM to TierMeans(4.18, 1.26, 2.37, 448.0, 54.3, 2.18),
            BenchGroup.EMERALD to TierMeans(4.23, 1.2, 2.51, 425.0, 55.3, 2.18),
            BenchGroup.DIAMOND to TierMeans(4.29, 1.15, 2.64, 401.0, 56.4, 2.18),
            BenchGroup.MASTER_PLUS to TierMeans(4.34, 1.09, 2.77, 378.0, 57.4, 2.18)
        )
    )

    private val RANK_MODEL = mapOf(
        AnalysisRole.TOP to RankModelRoleParams(
            mu = listOf(6.792, 0.78215, 0.45529, 1.0731, 2.18407, 34.81364, 22.1022, 406.62325, 4.18234, 824.02178),
            sd = listOf(1.33948, 0.26094, 1.02113, 0.58901, 1.06364, 14.24058, 7.00171, 69.23196, 1.59631, 321.76457),
            coef = listOf(0.9639, -0.51841, -0.42911, 0.00543, 0.03754, 0.19006, -0.27192, -0.38349, 0.90457, 0.03823),
            intercept = 4.0
        ),
        AnalysisRole.JUNGLE to RankModelRoleParams(
            mu = listOf(6.79434, 0.89335, 1.00155, 1.39476, 1.94233, 48.55715, 19.2669, 451.44292, 4.51597, 727.70729),
            sd = listOf(1.19933, 0.31103, 1.48921, 0.64527, 1.01599, 14.86172, 6.53121, 74.69836, 2.22402, 313.37649),
            coef = listOf(0.75305, -0.03027, 0.15509, -0.0746, 0.31558, 0.53667, -0.22621, 0.06706, 0.17573, -0.24528),
            intercept = 4.0
        ),
        AnalysisRole.MIDDLE to RankModelRoleParams(
            mu = listOf(6.85232, 0.71823, 0.67807, 1.25061, 2.13029, 43.50443, 23.36666, 420.5603, 4.51634, 877.66291),
            sd = listOf(1.30466, 0.27738, 1.16644, 0.6181, 1.0857, 14.97177, 6.5403, 75.18365, 1.89843, 329.26578),
            coef = listOf(0.92879, -0.25178, -0.03395, -0.16209, 0.18899, 0.39943, -0.18981, 0.03489, 0.36223, -0.21895),
            intercept = 4.0
        ),
        AnalysisRole.BOTTOM to RankModelRoleParams(
            mu = listOf(7.17331, 0.66463, 0.4606, 1.22216, 2.34046, 46.58398, 23.31794, 475.18001, 4.46015, 879.40721),
            sd = listOf(1.33144, 0.26841, 1.09711, 0.59867, 1.08716, 14.73268, 8.03557, 96.33059, 2.03967, 383.47662),
            coef = listOf(1.08615, -0.81389, -0.39285, 0.10673, 0.47677, 0.08029, 0.01614, -0.08818, 1.22419, -0.24971),
            intercept = 4.0
        ),
        AnalysisRole.UTILITY to RankModelRoleParams(
            mu = listOf(1.2562, 2.37271, 3.9013, 1.39782, 2.17965, 54.32508, 11.9463, 317.67512, 15.21001, 447.84041),
            sd = listOf(0.64768, 0.694, 3.62002, 0.642, 1.05598, 13.25936, 5.5753, 49.40165, 5.84521, 246.38536),
            coef = listOf(-0.26908, -0.37868, -0.87231, -0.07598, 0.04282, 0.14506, 0.4098, 0.14866, 1.97809, -0.60387),
            intercept = 4.0
        )
    )

    fun benchGroupForTier(tier: String?): BenchGroup? = when (tier?.uppercase()) {
        "IRON", "BRONZE" -> BenchGroup.BRONZE
        "SILVER" -> BenchGroup.SILVER
        "GOLD" -> BenchGroup.GOLD
        "PLATINUM" -> BenchGroup.PLATINUM
        "EMERALD" -> BenchGroup.EMERALD
        "DIAMOND" -> BenchGroup.DIAMOND
        "MASTER", "GRANDMASTER", "CHALLENGER" -> BenchGroup.MASTER_PLUS
        else -> null
    }

    fun targetsFor(role: AnalysisRole): RoleTargets {
        ROLE_TARGETS[role]?.let { return it }
        val vals = ROLE_TARGETS.values
        val n = vals.size.toDouble()
        return RoleTargets(
            kda = vals.sumOf { it.kda } / n,
            csPerMin = vals.sumOf { it.csPerMin } / n,
            damagePerMin = vals.sumOf { it.damagePerMin } / n,
            damageShare = vals.sumOf { it.damageShare } / n,
            killParticipation = vals.sumOf { it.killParticipation } / n,
            visionPerMin = vals.sumOf { it.visionPerMin } / n,
            goldPerMin = vals.sumOf { it.goldPerMin } / n,
            deathsPer10 = vals.sumOf { it.deathsPer10 } / n,
            wardScorePer10 = vals.sumOf { it.wardScorePer10 } / n,
            objectiveActions = vals.sumOf { it.objectiveActions } / n,
            lanePressure = vals.sumOf { it.lanePressure } / n,
            assistsPer10 = vals.sumOf { it.assistsPer10 } / n,
            soloImpact = vals.sumOf { it.soloImpact } / n,
            timeDeadPct = vals.sumOf { it.timeDeadPct } / n
        )
    }

    fun tierMeansFor(role: AnalysisRole, group: BenchGroup): TierMeans {
        TIER_MEANS[role]?.get(group)?.let { return it }
        val vals = TIER_MEANS.values.mapNotNull { it[group] }
        val n = vals.size.toDouble()
        return TierMeans(
            kda = vals.sumOf { it.kda } / n,
            csPerMin = vals.sumOf { it.csPerMin } / n,
            visionPerMin = vals.sumOf { it.visionPerMin } / n,
            damagePerMin = vals.sumOf { it.damagePerMin } / n,
            killParticipation = vals.sumOf { it.killParticipation } / n,
            deathsPer10 = vals.sumOf { it.deathsPer10 } / n
        )
    }

    fun estimateRank(matches: List<DerivedMatch>): RankEstimate? {
        val preds = mutableListOf<Double>()
        for (m in matches) {
            val model = RANK_MODEL[m.role] ?: continue
            val x = listOf(
                m.csPerMin,
                m.visionPerMin,
                m.source.controlWardsPlaced.toDouble(),
                ln(1.0 + m.kda),
                m.deathsPer10,
                m.kp,
                m.damageShare,
                m.goldPerMin,
                m.wardScorePer10,
                m.damagePerMin
            )
            var pred = model.intercept
            for (j in x.indices) {
                pred += (model.coef[j] * (x[j] - model.mu[j])) / model.sd[j]
            }
            preds += pred
        }
        if (preds.isEmpty()) return null
        val raw = preds.average()
        val index = min(7.0, max(1.0, CAL_MY + CAL_K * (raw - CAL_MX)))
        return RankEstimate(
            tier = TIER_BY_INDEX[index.roundToInt()],
            index = index,
            games = preds.size
        )
    }
}
