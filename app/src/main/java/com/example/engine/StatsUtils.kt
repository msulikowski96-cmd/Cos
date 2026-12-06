package com.example.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

object StatsUtils {
    fun clamp(value: Double, minVal: Double, maxVal: Double): Double =
        max(minVal, min(maxVal, value))

    fun clamp(value: Int, minVal: Int, maxVal: Int): Int =
        max(minVal, min(maxVal, value))

    fun mean(values: List<Double>): Double =
        if (values.isEmpty()) 0.0 else values.sum() / values.size

    fun stdDev(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val m = mean(values)
        return sqrt(values.sumOf { (it - m) * (it - m) } / values.size)
    }

    /** Exponentially weighted moving average with weight on most recent sample (index 0). */
    fun ewma(values: List<Double>, alpha: Double = 0.25): Double {
        if (values.isEmpty()) return 0.0
        val reversed = values.asReversed()
        var s = reversed[0]
        for (i in 1 until reversed.size) {
            s = alpha * reversed[i] + (1.0 - alpha) * s
        }
        return s
    }

    /** Beta-Binomial posterior mean shrinking observed win rate toward a prior. */
    fun shrinkWinRate(
        wins: Int,
        games: Int,
        priorWR: Double = 0.5,
        priorGames: Int = 12
    ): Double {
        if (games <= 0) return priorWR
        return (wins + priorWR * priorGames) / (games + priorGames)
    }

    /** Wilson score lower bound of a proportion at z confidence (default 95%). */
    fun wilsonLowerBound(
        wins: Int,
        games: Int,
        z: Double = 1.96
    ): Double {
        if (games <= 0) return 0.0
        val p = wins.toDouble() / games
        val z2 = z * z
        val denom = 1.0 + z2 / games
        val centre = p + z2 / (2.0 * games)
        val margin = z * sqrt((p * (1.0 - p) + z2 / (4.0 * games)) / games)
        return (centre - margin) / denom
    }

    fun gradeFromScore(score: Double): String = when {
        score >= 88.0 -> "S+"
        score >= 78.0 -> "S"
        score >= 68.0 -> "A"
        score >= 55.0 -> "B"
        score >= 42.0 -> "C"
        score >= 28.0 -> "D"
        else -> "F"
    }

    fun r1(value: Double): Double = round(value * 10.0) / 10.0
    fun r2(value: Double): Double = round(value * 100.0) / 100.0
    fun safeDiv(a: Double, b: Double): Double = if (b > 0.0) a / b else 0.0

    fun computeOpScore(
        kills: Int,
        deaths: Int,
        assists: Int,
        cs: Int,
        gameDuration: Long,
        totalDamageDealt: Int,
        teamKills: Int,
        win: Boolean
    ): Double {
        val kda = if (deaths == 0) (kills + assists).toDouble() else (kills + assists).toDouble() / deaths
        val csPerMin = if (gameDuration > 0) (cs.toDouble() / gameDuration) * 60.0 else 0.0
        val kp = if (teamKills > 0) ((kills + assists).toDouble() / teamKills) * 100.0 else 0.0
        val winBonus = if (win) 15.0 else 0.0
        val raw =
            (kotlin.math.ln(kda + 1.0) / kotlin.math.ln(2.0)) * 30.0 * 0.35 +
                min((csPerMin / 10.0) * 100.0, 100.0) * 0.15 +
                min((kp / 70.0) * 100.0, 100.0) * 0.2 +
                min((totalDamageDealt / 15000.0) * 100.0, 100.0) * 0.15 +
                min(100.0 - deaths * 12.0, 100.0) * 0.15 +
                winBonus
        return round(max(0.0, min(100.0, raw))) / 10.0
    }
}
