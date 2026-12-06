package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.static.ChampionCatalog
import com.example.data.static.GuideArticlesRepository
import com.example.engine.MatchAnalyzer
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    matchDetailState: AsyncState<DetailedMatch>,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalNexusColors.current
    var expandedPuuid by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Szczegóły meczu") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("match_detail_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (matchDetailState) {
            AsyncState.Idle, AsyncState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.gold)
                }
            }
            is AsyncState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    ErrorBanner(message = matchDetailState.message, onRetry = onRetry)
                }
            }
            is AsyncState.Success -> {
                val match = matchDetailState.data
                val mins = match.gameDuration / 60
                val secs = match.gameDuration % 60

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                            Text(
                                text = "${match.gameMode} · ${mins}:${"%02d".format(secs)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.goldBright
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                match.mvp?.let { mvp ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = colors.gold, modifier = Modifier.size(16.dp))
                                        Text("MVP: ${mvp.summonerName} (${mvp.perfScore})", style = MaterialTheme.typography.labelMedium, color = colors.goldBright)
                                    }
                                }
                                match.weakLink?.let { wl ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = colors.loss, modifier = Modifier.size(16.dp))
                                        Text("Słabszy punkt: ${wl.summonerName}", style = MaterialTheme.typography.labelMedium, color = colors.loss)
                                    }
                                }
                            }
                            if (match.gameInsights.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                match.gameInsights.forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                    }

                    // Objectives Summary
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            match.teams.forEach { team ->
                                val sideColor = if (team.teamId == 100) colors.blueSide else colors.redSide
                                val title = if (team.teamId == 100) "Niebieska" else "Czerwona"
                                NexusCard(
                                    modifier = Modifier.weight(1f),
                                    borderColor = sideColor.copy(alpha = 0.45f)
                                ) {
                                    Text(
                                        text = "$title · ${if (team.win) "WIN" else "LOSS"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = sideColor
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Wieże ${team.tower} · Smoki ${team.dragon} · Baron ${team.baron}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // Participants
                    listOf(100 to "Drużyna Niebieska", 200 to "Drużyna Czerwona").forEach { (tid, label) ->
                        val teamColor = if (tid == 100) colors.blueSide else colors.redSide
                        item {
                            Text(label, style = MaterialTheme.typography.titleMedium, color = teamColor)
                        }
                        val players = match.participants.filter { it.teamId == tid }
                        items(players, key = { it.puuid + it.championName }) { p ->
                            val isExpanded = expandedPuuid == p.puuid
                            NexusCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedPuuid = if (isExpanded) null else p.puuid },
                                borderColor = teamColor.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ChampAvatar(championId = p.championName, size = 44.dp, borderColor = teamColor)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.summonerName} · ${ChampionCatalog.champDisplayName(p.championName)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${p.kills}/${p.deaths}/${p.assists} (${p.kda} KDA) · ${p.cs} CS (${p.csPerMin}/m) · ${p.totalDamageDealt / 1000}k DMG",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            p.items.take(6).forEach { id -> ItemIcon(id, size = 20.dp) }
                                        }
                                    }
                                    GradeChip(grade = "${MatchAnalyzer.scoreToGrade(p.perfScore)} (${p.perfScore})")
                                }
                                if (isExpanded && p.insights.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(6.dp))
                                    p.insights.forEach { ins ->
                                        val col = when (ins.type) {
                                            InsightType.POSITIVE -> colors.win
                                            InsightType.NEGATIVE -> colors.loss
                                            InsightType.NEUTRAL -> MaterialTheme.colorScheme.onSurface
                                        }
                                        Text("• ${ins.text}", style = MaterialTheme.typography.bodySmall, color = col, modifier = Modifier.padding(top = 2.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChampionDetailScreen(
    stats: ChampionDetailStats?,
    onOpenMatch: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalNexusColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stats?.let { ChampionCatalog.champDisplayName(it.championName) } ?: "Bohater")
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (stats == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                NexusCard {
                    Text("Brak rozegranych gier tym bohaterem w pobranej historii meczów.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NexusCard(borderColor = colors.gold.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChampAvatar(championId = stats.championName, size = 60.dp, borderColor = colors.gold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ChampionCatalog.champDisplayName(stats.championName), style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    text = "${stats.totalGames} gier · ${stats.wins}W ${stats.losses}L (${stats.winRate}% WR)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (stats.winRate >= 52) colors.win else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Śr. ${stats.avgKills}/${stats.avgDeaths}/${stats.avgAssists} (${stats.avgKda} KDA) · ${stats.avgCsPerMin} CS/m · OP ${stats.performanceScore}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (stats.commonItems.isNotEmpty()) {
                    item {
                        NexusCard {
                            Text("Najczęstsze przedmioty", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                stats.commonItems.take(6).forEach { (itemId, count) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ItemIcon(itemId = itemId, size = 34.dp)
                                        Text("${count}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (stats.matchups.isNotEmpty()) {
                    item {
                        NexusCard {
                            Text("Matchupy na linii", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            stats.matchups.forEach { mu ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ChampAvatar(championId = mu.championName, size = 32.dp)
                                    Text("vs ${ChampionCatalog.champDisplayName(mu.championName)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    Text("${mu.wins}W ${mu.losses}L (${mu.winRate}%)", style = MaterialTheme.typography.labelMedium, color = if (mu.winRate >= 50) colors.win else colors.loss)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Mecze tym bohaterem", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                }

                items(stats.matches, key = { it.matchId }) { m ->
                    val col = if (m.win) colors.win else colors.loss
                    NexusCard(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenMatch(m.matchId) },
                        borderColor = col.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${if (m.win) "Wygrana" else "Porażka"} · ${m.kills}/${m.deaths}/${m.assists} (${m.csPerMin} CS/m)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = col,
                                    fontWeight = FontWeight.SemiBold
                                )
                                m.opponentChampion?.let { opp ->
                                    Text("vs ${ChampionCatalog.champDisplayName(opp)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("OP ${"%.1f".format(m.opScore)}", style = MaterialTheme.typography.labelLarge, color = colors.goldBright)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleDetailScreen(
    slug: String,
    onOpenRelated: (String) -> Unit,
    onCtaNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val article = remember(slug) { GuideArticlesRepository.bySlug(slug) }
    val colors = LocalNexusColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(article?.category?.label ?: "Poradnik") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("article_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (article == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                ErrorBanner(message = "Nie znaleziono artykułu.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${article.category.label.uppercase()} · Aktualizacja ${article.updated}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.gold
                        )
                        Text(article.title, style = MaterialTheme.typography.headlineMedium)
                        Text(article.lead, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                item {
                    MarkdownArticleBody(body = article.body)
                }

                item {
                    Button(
                        onClick = { onCtaNavigate(article.ctaRoute) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("article_cta_btn")
                    ) {
                        Text(article.ctaLabel)
                    }
                }

                val relatedArticles = article.related.mapNotNull { GuideArticlesRepository.bySlug(it) }
                if (relatedArticles.isNotEmpty()) {
                    item {
                        Text("Powiązane artykuły", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                    }
                    items(relatedArticles, key = { it.slug }) { rel ->
                        NexusCard(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenRelated(rel.slug) }
                        ) {
                            Text(rel.category.label, style = MaterialTheme.typography.labelSmall, color = colors.gold)
                            Text(rel.title, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
