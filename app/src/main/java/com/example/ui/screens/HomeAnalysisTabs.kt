package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.static.ChampionCatalog
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState
import kotlin.math.roundToInt

@Composable
fun AnalysisV2TabContent(
    analysis: PlayerAnalysisV2,
    rawStats: RawPlayerStats,
    onOpenChampionDetail: (String) -> Unit,
    onOpenMatchDetail: (String) -> Unit
) {
    val colors = LocalNexusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Summary + Archetype + Predicted Tier
        NexusCard(borderColor = colors.gold.copy(alpha = 0.4f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ocena V2: ${analysis.overallScore}/100 · ${analysis.playstyleArchetype}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.goldBright
                    )
                    Text(
                        text = analysis.playstyleDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GradeChip(grade = analysis.overallRating)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Szacowana ranga: ${analysis.predictedTier.tier} (${analysis.predictedTier.confidence}) · Pewność próbki: ${analysis.scoreConfidence.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Forma: ${analysis.formTrend.trendDescription} (${analysis.formTrend.recentWinRate}% WR ostatnio vs ${analysis.formTrend.overallWinRate}% ogółem)",
                style = MaterialTheme.typography.bodySmall
            )
        }

        // Playstyle Radar
        NexusCard {
            Text("Radar stylu gry", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            val r = analysis.playstyleRadar
            RadarChartCanvas(
                axes = listOf(
                    RadarAxisData("Agresja", r.aggression.toFloat()),
                    RadarAxisData("Farma", r.farming.toFloat()),
                    RadarAxisData("Wizja", r.vision.toFloat()),
                    RadarAxisData("Walki 5v5", r.teamfighting.toFloat()),
                    RadarAxisData("Carry", r.carry.toFloat())
                ),
                primaryColor = colors.gold
            )
        }

        // Rank Benchmarks Comparison
        if (analysis.rankBenchmarks.isNotEmpty()) {
            NexusCard {
                Text(
                    text = "Porównanie z rangą (${analysis.benchmarkTier ?: "EUW"} · ${analysis.benchmarkSource})",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(8.dp))
                analysis.rankBenchmarks.forEach { row ->
                    val better = if (row.higherBetter) row.pctDiff >= 0 else row.pctDiff <= 0
                    val diffColor = if (better) colors.win else colors.loss
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.stat, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Ty: ${row.playerValue}${row.unit} · Norma: ${row.tierAvg}${row.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${if (row.pctDiff >= 0) "+" else ""}${"%.0f".format(row.pctDiff)}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = diffColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Tilt + Comeback + Deaths
        NexusCard {
            Text("Tilt, Comeback i Zgony", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Wskaźnik tiltu: ${analysis.tiltIndicator.score}/100 — ${analysis.tiltIndicator.description}",
                style = MaterialTheme.typography.bodySmall,
                color = if (analysis.tiltIndicator.isTilted) colors.loss else colors.win
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Snowball WR: ${analysis.comebackAnalysis.snowballWinRate}% (${analysis.comebackAnalysis.snowballGames}g) · Comeback WR: ${analysis.comebackAnalysis.comebackWinRate}% (${analysis.comebackAnalysis.comebackGames}g)",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Analiza śmierci (${analysis.deathAnalysis.grade}): ${analysis.deathAnalysis.description}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Win Conditions & Improvement Roadmap
        if (analysis.winConditions.factors.isNotEmpty() || analysis.improvementRoadmap.isNotEmpty()) {
            NexusCard {
                Text("Warunki zwycięstwa i plan poprawy", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(analysis.winConditions.summary, style = MaterialTheme.typography.bodySmall, color = colors.goldBright)
                analysis.winConditions.factors.take(3).forEach { f ->
                    Text(
                        text = "• ${f.factor}: wygrane ${f.winAvg} vs przegrane ${f.lossAvg} (${f.description})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                if (analysis.improvementRoadmap.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Plan na +LP:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    analysis.improvementRoadmap.take(3).forEach { item ->
                        Text(
                            text = "${item.priority}. ${item.area} (${item.currentValue} -> ${item.targetValue}, ~+${item.estimatedLpGain} LP): ${item.tip}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
            }
        }

        // Champion Breakdown
        if (analysis.championBreakdown.isNotEmpty()) {
            NexusCard {
                Text("Wyniki na bohaterach (kliknij po szczegóły)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                analysis.championBreakdown.take(8).forEach { ch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenChampionDetail(ch.championName) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ChampAvatar(championId = ch.championName, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ChampionCatalog.champDisplayName(ch.championName), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${ch.gamesPlayed} gier · KDA ${ch.kda} · ${ch.avgCsPerMin} CS/m",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${ch.winRate.roundToInt()}% WR",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ch.winRate >= 52.0) colors.win else if (ch.winRate < 48.0) colors.loss else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Best / Worst highlight
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            analysis.bestGame?.let { best ->
                NexusCard(
                    modifier = Modifier.weight(1f).clickable { onOpenMatchDetail(best.matchId) },
                    borderColor = colors.win.copy(alpha = 0.4f)
                ) {
                    Text("Najlepszy mecz", style = MaterialTheme.typography.labelMedium, color = colors.win)
                    Spacer(Modifier.height(4.dp))
                    Text("${ChampionCatalog.champDisplayName(best.championName)} (${best.kills}/${best.deaths}/${best.assists})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("Wynik ${best.performanceScore}/100", style = MaterialTheme.typography.bodySmall)
                }
            }
            analysis.worstGame?.let { worst ->
                NexusCard(
                    modifier = Modifier.weight(1f).clickable { onOpenMatchDetail(worst.matchId) },
                    borderColor = colors.loss.copy(alpha = 0.4f)
                ) {
                    Text("Najtrudniejszy mecz", style = MaterialTheme.typography.labelMedium, color = colors.loss)
                    Spacer(Modifier.height(4.dp))
                    Text("${ChampionCatalog.champDisplayName(worst.championName)} (${worst.kills}/${worst.deaths}/${worst.assists})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("Wynik ${worst.performanceScore}/100", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun LiveGameTabContent(
    liveGameState: AsyncState<LiveGameInfo?>,
    liveInsightsState: AsyncState<LiveInsightsResult>,
    onRefreshLive: () -> Unit,
    onGenerateInsights: () -> Unit
) {
    val colors = LocalNexusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mecz na żywo (Spectator v5)", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(
                onClick = onRefreshLive,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("refresh_live_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sprawdź teraz")
            }
        }

        when (liveGameState) {
            AsyncState.Idle, AsyncState.Loading -> {
                NexusCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Sprawdzanie aktywnej gry na serwerach Riot...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AsyncState.Error -> {
                ErrorBanner(message = liveGameState.message, onRetry = onRefreshLive)
            }
            is AsyncState.Success -> {
                val live = liveGameState.data
                if (live == null) {
                    NexusCard {
                        Text("Gracz nie jest obecnie w trakcie meczu.", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Mecze na żywo są widoczne w API Riot od ekranu ładowania gry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    NexusCard(borderColor = colors.blueSide.copy(alpha = 0.45f)) {
                        Text(
                            text = "Aktywna gra: ${live.gameMode} · ${live.gameLength / 60} min",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.goldBright
                        )
                        Spacer(Modifier.height(10.dp))
                        val blue = live.participants.filter { it.teamId == 100 }
                        val red = live.participants.filter { it.teamId == 200 }
                        Text("Niebieska strona", style = MaterialTheme.typography.labelLarge, color = colors.blueSide)
                        blue.forEach { LiveParticipantRow(it) }
                        Spacer(Modifier.height(8.dp))
                        Text("Czerwona strona", style = MaterialTheme.typography.labelLarge, color = colors.redSide)
                        red.forEach { LiveParticipantRow(it) }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onGenerateInsights,
                            enabled = liveInsightsState !is AsyncState.Loading,
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("live_ai_insights_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Taktyka AI na ten mecz")
                        }
                    }

                    when (liveInsightsState) {
                        AsyncState.Idle -> Unit
                        AsyncState.Loading -> NexusCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                Text("Gemini analizuje składy i rangi...")
                            }
                        }
                        is AsyncState.Error -> ErrorBanner(message = liveInsightsState.message, onRetry = onGenerateInsights)
                        is AsyncState.Success -> {
                            val ins = liveInsightsState.data
                            NexusCard(borderColor = colors.gold.copy(alpha = 0.5f)) {
                                Text(
                                    text = "Szansa Twojej strony: ${ins.prediction.myWinPct}% (Pewność: ${ins.prediction.confidence})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.goldBright
                                )
                                Text(
                                    text = "${ins.teamArchetype} vs ${ins.enemyArchetype}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(ins.gamePlan, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                ins.winConditions.forEach { wc ->
                                    Text("• $wc", style = MaterialTheme.typography.bodySmall)
                                }
                                if (ins.threats.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Zagrożenia:", style = MaterialTheme.typography.labelLarge, color = colors.redSide)
                                    ins.threats.forEach { th ->
                                        Text("${th.champion}: ${th.threat} -> Kontra: ${th.counter}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveParticipantRow(p: LiveParticipant) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChampAvatar(championId = p.championName, size = 34.dp)
        SpellIcon(p.spell1Id, size = 18.dp)
        SpellIcon(p.spell2Id, size = 18.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(p.summonerName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(ChampionCatalog.champDisplayName(p.championName), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val total = p.rankedWins + p.rankedLosses
        val wr = if (total > 0) " (${(p.rankedWins * 100.0 / total).roundToInt()}%)" else ""
        Text(
            text = if (p.rankedTier == "UNRANKED") "Unranked" else "${ChampionCatalog.tierLabel(p.rankedTier)} ${p.rankedDivision}$wr",
            style = MaterialTheme.typography.labelSmall,
            color = tierColor(p.rankedTier)
        )
    }
}

@Composable
fun AiCoachV3TabContent(
    aiReportState: AsyncState<AiReport>,
    onGenerateReport: () -> Unit
) {
    val colors = LocalNexusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onGenerateReport,
            enabled = aiReportState !is AsyncState.Loading,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("generate_ai_report_btn")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Generuj głęboki raport Trenera AI")
        }

        when (aiReportState) {
            AsyncState.Idle -> NexusCard {
                Text("Trener AI Gemini V3", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Kliknij przycisk powyżej, aby przesłać policzone statystyki z Twoich ostatnich gier do modelu Gemini i otrzymać spersonalizowany plan treningowy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AsyncState.Loading -> NexusCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = colors.gold)
                    Text("Trener AI analizuje Twoje nawyki i statystyki...")
                }
            }
            is AsyncState.Error -> ErrorBanner(message = aiReportState.message, onRetry = onGenerateReport)
            is AsyncState.Success -> {
                val rep = aiReportState.data
                NexusCard(borderColor = colors.gold.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(rep.playstyleArchetype, style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                        GradeChip(rep.overallRating)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(rep.executiveSummary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Prognoza rangi: ${rep.rankPrediction} · Konsystencja: ${rep.consistencyScore}/100", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }

                NexusCard {
                    Text("Radar kompetencji AI", style = MaterialTheme.typography.titleSmall)
                    val r = rep.performanceRadar
                    RadarChartCanvas(
                        axes = listOf(
                            RadarAxisData("Makro", r.makro.toFloat()),
                            RadarAxisData("Mikro", r.mikro.toFloat()),
                            RadarAxisData("Wizja", r.wizja.toFloat()),
                            RadarAxisData("Spójność", r.konsekwencja.toFloat()),
                            RadarAxisData("Teamfight", r.teamfight.toFloat()),
                            RadarAxisData("Linia", r.laning.toFloat())
                        ),
                        primaryColor = MaterialTheme.colorScheme.secondary
                    )
                }

                if (rep.coachingTips.isNotEmpty()) {
                    NexusCard {
                        Text("Kluczowe zalecenia trenera", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        rep.coachingTips.forEach { tip ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(10.dp)
                            ) {
                                Text("${tip.title} [${tip.priority.uppercase()}]", style = MaterialTheme.typography.labelLarge, color = colors.goldBright)
                                Text(tip.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (rep.improvementPriorities.isNotEmpty()) {
                    NexusCard {
                        Text("Priorytety na wspinaczkę LP", style = MaterialTheme.typography.titleSmall)
                        rep.improvementPriorities.forEach { pr ->
                            Text(
                                text = "${pr.rank}. ${pr.area} (${pr.current} -> ${pr.target}, +${pr.lpGainEstimate} LP): ${pr.description}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
