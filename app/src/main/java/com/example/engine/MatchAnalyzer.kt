package com.example.engine

import com.example.model.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object MatchAnalyzer {

    fun computePlayerScore(
        teamPosition: String,
        kills: Int,
        deaths: Int,
        assists: Int,
        killParticipation: Double,
        csPerMin: Double,
        visionScore: Int,
        controlWardsPlaced: Int,
        win: Boolean,
        doubleKills: Int,
        tripleKills: Int,
        quadraKills: Int,
        pentaKills: Int
    ): Int {
        val sup = teamPosition == "UTILITY"
        val jung = teamPosition == "JUNGLE"
        val kda = if (deaths == 0) (kills + assists) * 1.3 else (kills + assists).toDouble() / deaths
        val kdaScore = min(30.0, (kda / (kda + 1.5)) * 38.0)
        val kpScore = min(18.0, (killParticipation / 100.0) * 20.0)
        val csScore = if (!sup) {
            val target = if (jung) 5.5 else 7.5
            min(18.0, (csPerMin / target) * 18.0)
        } else {
            9.0
        }
        val visionTarget = if (sup) 55.0 else 20.0
        val vScore = min(14.0, (visionScore / visionTarget) * 14.0)
        val cwScore = min(5.0, controlWardsPlaced * 1.2)
        val deathPenalty = min(15.0, max(0.0, (deaths - 2) * 2.8))
        val winBonus = if (win) 7.0 else 0.0
        val multikillBonus = min(
            4.0,
            pentaKills * 4.0 + quadraKills * 3.0 + tripleKills * 2.0 + doubleKills * 0.5
        )
        val raw = kdaScore + kpScore + csScore + vScore + cwScore - deathPenalty + winBonus + multikillBonus
        return max(0.0, min(100.0, raw)).roundToInt()
    }

    fun scoreToGrade(score: Int): String = when {
        score >= 90 -> "S+"
        score >= 80 -> "S"
        score >= 70 -> "A"
        score >= 58 -> "B"
        score >= 45 -> "C"
        score >= 30 -> "D"
        else -> "F"
    }

    private fun fmt1(n: Double): String = "%.1f".format(n)
    private fun fmtK(n: Number): String {
        val d = n.toDouble()
        return if (d >= 1000.0) "${"%.1f".format(d / 1000.0)}k" else n.toInt().toString()
    }

    fun analyzePlayer(
        p: DetailedParticipant,
        allPlayers: List<DetailedParticipant>
    ): List<PlayerInsight> {
        val ins = mutableListOf<PlayerInsight>()
        val sup = p.teamPosition == "UTILITY"
        val jung = p.teamPosition == "JUNGLE"
        val top = p.teamPosition == "TOP"

        val gameDmgAvg = allPlayers.map { it.totalDamageDealt.toDouble() }.average().takeIf { !it.isNaN() } ?: 0.0
        val gameGpmAvg = allPlayers.map { it.goldPerMin.toDouble() }.average().takeIf { !it.isNaN() } ?: 0.0
        val gameVisionAvg = allPlayers.map { it.visionScore.toDouble() }.average().takeIf { !it.isNaN() } ?: 0.0
        val avgGameDeaths = allPlayers.map { it.deaths.toDouble() }.average().takeIf { !it.isNaN() } ?: 0.0

        // Highlights
        when {
            p.pentaKills > 0 -> ins += PlayerInsight("PENTA KILL! Kompletne zdominowanie teamfightu — absolutne wyróżnienie meczu.", InsightType.POSITIVE)
            p.quadraKills > 0 -> ins += PlayerInsight("Quadra Kill — eliminacja 4 przeciwników w jednej sekwencji walk.", InsightType.POSITIVE)
            p.tripleKills > 0 -> ins += PlayerInsight("Triple Kill — skuteczna dominacja w teamfighcie.", InsightType.POSITIVE)
            p.doubleKills >= 3 -> ins += PlayerInsight("${p.doubleKills}× Double Kill — wielokrotna efektywność w walkach 1v2.", InsightType.POSITIVE)
        }
        if (p.firstBloodKill) {
            ins += PlayerInsight("First Blood — agresywny start lany, psychologiczna i złotna przewaga od pierwszych minut.", InsightType.POSITIVE)
        }
        if (p.largestKillingSpree >= 8) {
            ins += PlayerInsight("Killing spree x${p.largestKillingSpree} — przez długi czas gracz był nieuchwytny i stanowił zagrożenie dla całej mapy.", InsightType.POSITIVE)
        } else if (p.largestKillingSpree >= 5) {
            ins += PlayerInsight("Killing spree x${p.largestKillingSpree} — ciągła efektywność bez śmierci.", InsightType.POSITIVE)
        }
        if (p.objectivesStolen > 0) {
            ins += PlayerInsight("${p.objectivesStolen} skradzion${if (p.objectivesStolen == 1) "y" else "e"} obiektyw${if (p.objectivesStolen == 1) "" else "y"} — ryzykowny play, który zmienił bieg gry.", InsightType.POSITIVE)
        }
        if (p.turretKills >= 3) {
            ins += PlayerInsight("${p.turretKills} zniszczone wieże — gracz aktywnie konwertował przewagę na obiektywy strukturalne.", InsightType.POSITIVE)
        } else if (p.turretKills >= 2 && (top || jung)) {
            ins += PlayerInsight("${p.turretKills} wieże — dobra presja na struktury mapy.", InsightType.POSITIVE)
        }

        // Deaths
        when {
            p.deaths >= 12 -> ins += PlayerInsight("Krytyczna liczba śmierci (${p.deaths}) — gracz spędził ogromną część gry poza mapą, przekazując ${p.deaths} bounty killerowi. Priorytet: pozycjonowanie i ocena ryzyka.", InsightType.NEGATIVE)
            p.deaths >= 8 -> ins += PlayerInsight("Bardzo wysoka liczba śmierci (${p.deaths}, średnia meczu: ${fmt1(avgGameDeaths)}) — każda śmierć to darmowe złoto i czas dla przeciwników.", InsightType.NEGATIVE)
            p.deaths >= 6 -> ins += PlayerInsight("Podwyższona liczba śmierci (${p.deaths} vs śr. meczu ${fmt1(avgGameDeaths)}) — warto ograniczyć ryzykowne single-walki.", InsightType.NEGATIVE)
            p.deaths == 0 -> ins += PlayerInsight("Bezbłędna gra — zero śmierci. Doskonałe pozycjonowanie przez cały mecz.", InsightType.POSITIVE)
            p.deaths == 1 -> ins += PlayerInsight("Tylko 1 śmierć — wyjątkowa przeżywalność (śr. meczu: ${fmt1(avgGameDeaths)}).", InsightType.POSITIVE)
        }

        // CS
        if (!sup) {
            val normTarget = if (jung) 5.5 else 7.5
            val goodTarget = if (jung) 6.5 else 8.5
            val eliteTarget = if (jung) 7.5 else 9.5
            val badTarget = if (jung) 3.5 else 5.0
            val veryBad = if (jung) 2.5 else 3.5
            val roleLabel = if (jung) "junglerów" else "linerów"
            when {
                p.csPerMin >= eliteTarget -> ins += PlayerInsight("Elitarne farmienie (${p.csPerMin} CS/min) — najwyższy próg wśród $roleLabel — gracz generował złoto bardzo efektywnie.", InsightType.POSITIVE)
                p.csPerMin >= goodTarget -> ins += PlayerInsight("Dobre farmienie (${p.csPerMin} CS/min) — powyżej normy ${fmt1(normTarget)} dla tej roli.", InsightType.POSITIVE)
                p.csPerMin < veryBad -> {
                    val lostGold = ((normTarget - p.csPerMin) * 20.0 * (1.0 / 60.0) * 30.0 * 20.0).roundToInt()
                    ins += PlayerInsight("Bardzo słabe farmienie (${p.csPerMin} CS/min vs norma ${fmt1(normTarget)}) — stracono ok. $lostGold złota wartości w CS.", InsightType.NEGATIVE)
                }
                p.csPerMin < badTarget -> ins += PlayerInsight("Farmienie poniżej normy (${p.csPerMin} CS/min, norma ${fmt1(normTarget)}) — regularne last-hity to najszybszy sposób wzrostu siły postaci.", InsightType.NEGATIVE)
            }
        }

        // Vision & Wards
        if (sup) {
            when {
                p.visionScore >= 70 -> ins += PlayerInsight("Wzorowa kontrola wzroku (${p.visionScore}) — support dominował wizją, znacznie powyżej średniej meczu (${fmt1(gameVisionAvg)}).", InsightType.POSITIVE)
                p.visionScore >= 45 -> ins += PlayerInsight("Dobry wynik wizji dla supporta (${p.visionScore}).", InsightType.POSITIVE)
                p.visionScore < 18 -> ins += PlayerInsight("Niski wynik wizji dla supporta (${p.visionScore} vs śr. ${fmt1(gameVisionAvg)}) — support powinien dominować wizją mapy.", InsightType.NEGATIVE)
                p.visionScore < 30 -> ins += PlayerInsight("Wynik wizji poniżej oczekiwań (${p.visionScore}) — więcej wardów i sweepowania po walkach.", InsightType.NEGATIVE)
            }
            when {
                p.controlWardsPlaced == 0 -> ins += PlayerInsight("Brak control wardów (pink wardów) — kosztują 75g każdy i eliminują ukryte wardy przeciwnika. Niezbędne jako support.", InsightType.NEGATIVE)
                p.controlWardsPlaced >= 5 -> ins += PlayerInsight("${p.controlWardsPlaced} control wardów — aktywne eliminowanie wzroku przeciwnika i ochrona własnych miejsc.", InsightType.POSITIVE)
                p.controlWardsPlaced <= 2 -> ins += PlayerInsight("Tylko ${p.controlWardsPlaced} control ward${if (p.controlWardsPlaced == 1) "" else "y"} — przy minimum 1 co rotację, ta wartość powinna być wyższa.", InsightType.NEGATIVE)
            }
            if (p.timeCCingOthers >= 60) {
                ins += PlayerInsight("${fmt1(p.timeCCingOthers / 60.0)} minut CC nałożonego na przeciwników — support aktywnie ograniczał ruchy wrogów.", InsightType.POSITIVE)
            } else if (p.timeCCingOthers < 10) {
                ins += PlayerInsight("Bardzo mało CC (${fmt1(p.timeCCingOthers.toDouble())}s) — postać miała potencjał kontroli tłumu, który nie był wykorzystany.", InsightType.NEGATIVE)
            }
            if (p.totalHealsOnTeammates >= 8000) {
                ins += PlayerInsight("Wyleczono ${fmtK(p.totalHealsOnTeammates)} HP sojuszników — healing support znacząco przedłużał życie drużyny w walkach.", InsightType.POSITIVE)
            }
        } else {
            when {
                p.visionScore >= 35 -> ins += PlayerInsight("Wyróżniający wynik wizji (${p.visionScore} vs śr. meczu ${fmt1(gameVisionAvg)}) — gracz aktywnie mapował informacje dla drużyny.", InsightType.POSITIVE)
                p.visionScore < 5 -> ins += PlayerInsight("Brak wardów (wynik wzroku: ${p.visionScore}) — bez wizji każdy ruch po mapie to zgadywanie pozycji przeciwników.", InsightType.NEGATIVE)
                p.visionScore < gameVisionAvg * 0.5 -> ins += PlayerInsight("Niski wynik wizji (${p.visionScore} vs śr. meczu ${fmt1(gameVisionAvg)}) — nawet 2-3 wardy na rotację zwiększają bezpieczeństwo i udział w walkach.", InsightType.NEGATIVE)
            }
            if (p.controlWardsPlaced == 0) {
                ins += PlayerInsight("Zero control wardów (pink wardów) — kosztują 75g i eliminują wszelką ukrytą wizję przeciwnika w kluczowych miejscach.", InsightType.NEGATIVE)
            }
            if (p.wardsKilled >= 5) {
                ins += PlayerInsight("${p.wardsKilled} wardów przeciwnika zniszczonych — aktywne sweepowanie mapy.", InsightType.POSITIVE)
            }
        }

        // KP
        val kpNum = p.killParticipation
        when {
            kpNum >= 85.0 -> ins += PlayerInsight("Wyjątkowy udział w walkach (${fmt1(kpNum)}%) — gracz był obecny przy niemal każdym zabójstwie drużyny.", InsightType.POSITIVE)
            kpNum >= 70.0 -> ins += PlayerInsight("Wysoki udział w walkach drużyny (${fmt1(kpNum)}%) — aktywna obecność na mapie.", InsightType.POSITIVE)
            !sup && kpNum < 35.0 && p.deaths < 5 -> ins += PlayerInsight("Bardzo niski KP (${fmt1(kpNum)}%) — gracz spędził zbyt wiele czasu w izolacji, tracąc wpływ na wynik walk.", InsightType.NEGATIVE)
            !sup && kpNum < 50.0 && p.deaths >= 5 -> ins += PlayerInsight("Niski KP (${fmt1(kpNum)}%) przy ${p.deaths} śmierciach — postać nie miała znaczącego wpływu na przebieg gry.", InsightType.NEGATIVE)
        }

        // Damage
        if (!sup) {
            val dmgK = fmtK(p.totalDamageDealt)
            val gameDmgAvgK = fmtK(gameDmgAvg)
            val dmgRatio = if (gameDmgAvg > 0.0) p.totalDamageDealt / gameDmgAvg else 1.0
            when {
                dmgRatio >= 1.6 -> ins += PlayerInsight("Wiodący damage dealer — $dmgK obrażeń (${((dmgRatio - 1.0) * 100.0).roundToInt()}% powyżej średniej meczu $gameDmgAvgK).", InsightType.POSITIVE)
                dmgRatio >= 1.25 -> ins += PlayerInsight("Solidna siła ognia — $dmgK obrażeń, powyżej średniej meczu ($gameDmgAvgK).", InsightType.POSITIVE)
                dmgRatio < 0.5 && p.deaths < 5 -> ins += PlayerInsight("Bardzo niskie obrażenia ($dmgK vs średnia meczu $gameDmgAvgK) — postać nie wnosiła realnej siły do walk drużynowych.", InsightType.NEGATIVE)
                dmgRatio < 0.65 && p.deaths >= 5 -> ins += PlayerInsight("Niskie obrażenia ($dmgK) w połączeniu z ${p.deaths} śmierciami — postać nie miała wpływu na mecz.", InsightType.NEGATIVE)
            }

            val nonSup = allPlayers.filter { it.teamPosition != "UTILITY" }
            val avgDmgPerGold = if (nonSup.isNotEmpty()) nonSup.map { it.dmgPerGold }.average() else 0.0
            if (avgDmgPerGold > 0.0) {
                if (p.dmgPerGold >= avgDmgPerGold * 1.4) {
                    ins += PlayerInsight("Wysoka efektywność złota (${fmt1(p.dmgPerGold)} DMG/G vs śr. ${fmt1(avgDmgPerGold)}) — postać robiła więcej za każde zarobione złoto.", InsightType.POSITIVE)
                } else if (p.dmgPerGold < avgDmgPerGold * 0.6 && p.totalDamageDealt < gameDmgAvg) {
                    ins += PlayerInsight("Niska efektywność złota (${fmt1(p.dmgPerGold)} DMG/G vs śr. ${fmt1(avgDmgPerGold)}) — zarobione złoto nie przekładało się na wpływ w walkach.", InsightType.NEGATIVE)
                }
            }
        }

        // Tank stats
        if (top || jung) {
            if (p.damageTaken >= 25000 && p.deaths <= 5) {
                ins += PlayerInsight("Wyjątkowy tank (${fmtK(p.damageTaken)} absorb.) — gracz przyjął ogień na siebie, chroniąc sojuszników w walkach.", InsightType.POSITIVE)
            }
            if (p.damageSelfMitigated >= 15000) {
                ins += PlayerInsight("${fmtK(p.damageSelfMitigated)} obrażeń zmitigowanych — skuteczne korzystanie z tarcz i redukcji obrażeń.", InsightType.POSITIVE)
            }
        }

        // Gold per min
        if (!sup) {
            val gpmDiff = p.goldPerMin - gameGpmAvg
            if (gpmDiff >= 100.0) {
                ins += PlayerInsight("Świetne tempo zarobku złota (${p.goldPerMin} G/min vs śr. meczu ${gameGpmAvg.roundToInt()}) — stały nacisk na farmienie i walki.", InsightType.POSITIVE)
            } else if (gpmDiff <= -120.0 && !jung) {
                ins += PlayerInsight("Niskie tempo złota (${p.goldPerMin} G/min vs śr. ${gameGpmAvg.roundToInt()}) — stracono znaczną część potencjalnej przewagi ekonomicznej.", InsightType.NEGATIVE)
            }
        }

        // KDA
        if (p.deaths > 0 && p.kda >= 8.0) {
            ins += PlayerInsight("Znakomite KDA (${p.kda}) — eliminacje i asysty przy minimalnych stratach własnych.", InsightType.POSITIVE)
        } else if (p.deaths > 0 && p.kda < 0.8 && p.deaths >= 6) {
            ins += PlayerInsight("Negatywne KDA (${p.kda}) — liczba zabójstw i asyst (${p.kills + p.assists}) nie rekompensuje ${p.deaths} śmierci.", InsightType.NEGATIVE)
        }

        return ins
    }

    fun computeMVP(participants: List<DetailedParticipant>): DetailedParticipant? =
        participants.maxByOrNull { p ->
            (p.kills * 3.5 + p.assists * 1.5 - p.deaths * 2.5) +
                (p.damageShare / 4.0) +
                (p.visionScore / 4.0) +
                p.objectivesStolen * 5.0 +
                p.turretKills * 2.0 +
                p.largestKillingSpree * 1.5
        }

    fun computeWeakLink(participants: List<DetailedParticipant>): DetailedParticipant? =
        participants.minByOrNull { p ->
            (p.kills + p.assists) - p.deaths * 3.0 +
                p.csPerMin * 0.5 +
                p.killParticipation / 10.0
        }

    fun generateGameInsights(
        participants: List<DetailedParticipant>,
        teams: List<DetailedTeam>,
        durationSec: Long
    ): List<String> {
        val ins = mutableListOf<String>()
        val team1 = participants.filter { it.teamId == 100 }
        val team2 = participants.filter { it.teamId == 200 }
        val t1 = teams.firstOrNull { it.teamId == 100 }
        val t2 = teams.firstOrNull { it.teamId == 200 }
        val durationMin = durationSec / 60.0

        when {
            durationMin < 20 -> ins += "Błyskawiczny mecz (${durationMin.roundToInt()}min) — jedna drużyna zdominowała early game i nie dała rywalom wrócić do gry."
            durationMin < 27 -> ins += "Szybkie rozstrzygnięcie (${durationMin.roundToInt()}min) — przewaga z early/mid game skutecznie skonwertowana."
            durationMin > 42 -> ins += "Bardzo długi mecz (${durationMin.roundToInt()}min) — wyrównana gra; skalowanie i late game obiektywy zadecydowały."
            durationMin > 33 -> ins += "Długi mecz (${durationMin.roundToInt()}min) — żadna drużyna nie przełamała early game, rozstrzygnięcie w late game."
        }

        val t1Kills = team1.sumOf { it.kills }
        val t2Kills = team2.sumOf { it.kills }
        val totalKills = t1Kills + t2Kills
        val killRatio = max(t1Kills, t2Kills).toDouble() / max(min(t1Kills, t2Kills), 1)
        if (killRatio >= 3.0) {
            val dom = if (t1Kills > t2Kills) "Niebieska" else "Czerwona"
            ins += "Drużyna $dom zmiażdżyła kill-by-kill (${max(t1Kills, t2Kills)}:${min(t1Kills, t2Kills)}) — całkowita dominacja walki."
        } else if (killRatio >= 2.0) {
            val dom = if (t1Kills > t2Kills) "Niebieska" else "Czerwona"
            ins += "Drużyna $dom wyraźnie wygrała walki (${max(t1Kills, t2Kills)}:${min(t1Kills, t2Kills)} zabójstw)."
        }

        val t1Gold = team1.sumOf { it.goldEarned }
        val t2Gold = team2.sumOf { it.goldEarned }
        val goldDiff = kotlin.math.abs(t1Gold - t2Gold)
        if (goldDiff >= 12000) {
            val richTeam = if (t1Gold > t2Gold) "Niebieska" else "Czerwona"
            ins += "Drużyna $richTeam zakończyła grę z przewagą ${fmtK(goldDiff)} złota — ogromna dysproporcja ekonomiczna."
        }

        if (t1 != null && t2 != null) {
            val winT = if (t1.win) t1 else t2
            val loseT = if (t1.win) t2 else t1
            val dragonDiff = winT.dragon - loseT.dragon
            val baronDiff = winT.baron - loseT.baron
            val towerDiff = winT.tower - loseT.tower
            if (baronDiff >= 2) {
                ins += "Wygrywająca drużyna wzięła ${winT.baron} Baron${if (winT.baron > 1) "ów" else "a"} (rywal: ${loseT.baron}) — kluczowa kontrola late-game."
            } else if (baronDiff == 1 && durationMin > 30) {
                ins += "Baron zadecydował o wyniku — wygrywająca drużyna sięgnęła po Barona jako kluczowy buff."
            }
            if (dragonDiff >= 3) {
                ins += "Dominacja smoków: ${winT.dragon} vs ${loseT.dragon} — permanentne buffy statystyczne przez cały mecz."
            }
            if (towerDiff >= 5) {
                ins += "Miażdżąca przewaga wieżowa (${winT.tower} vs ${loseT.tower}) — pełna kontrola strukturalna mapy."
            }
        }

        val stolenTotal = participants.sumOf { it.objectivesStolen }
        if (stolenTotal >= 2) {
            ins += "W tym meczu skradziono łącznie $stolenTotal obiektywy — dramatyczne zwroty akcji przy smoku/baronie."
        }

        val highDeathCount = participants.count { it.deaths >= 7 }
        if (highDeathCount >= 3) {
            ins += "$highDeathCount graczy zginęło 7+ razy — bardzo chaotyczny, otwarty styl gry z licznymi błędami pozycjonowania."
        } else if (totalKills >= 50) {
            ins += "$totalKills łącznych zabójstw — wyjątkowo agresywny mecz z ciągłymi teamfightami na całej mapie."
        }

        val zeroDeath = participants.filter { it.deaths == 0 }
        if (zeroDeath.size >= 2) {
            ins += "${zeroDeath.joinToString(" i ") { it.summonerName }} zakończyli mecz bez ani jednej śmierci."
        } else if (zeroDeath.size == 1) {
            ins += "${zeroDeath[0].summonerName} (${zeroDeath[0].championName}) bezbłędnie — zero śmierci przez cały mecz."
        }

        val t1Vision = team1.sumOf { it.visionScore }
        val t2Vision = team2.sumOf { it.visionScore }
        val visionDiff = kotlin.math.abs(t1Vision - t2Vision)
        if (visionDiff >= 40) {
            val betterVision = if (t1Vision > t2Vision) "Niebieska" else "Czerwona"
            ins += "Drużyna $betterVision wygrała \"wojnę wizji\" (${max(t1Vision, t2Vision)} vs ${min(t1Vision, t2Vision)}) — przewaga informacyjna na mapie."
        }

        return ins
    }
}
