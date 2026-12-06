package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.static.ChampionCatalog
import com.example.model.*
import com.example.network.RiotApiClient
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState
import com.example.viewmodel.ProfileUiState
import com.example.viewmodel.SummonerBundle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: ProfileUiState,
    userEmail: String?,
    userName: String?,
    authLoading: Boolean,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onUpdateInputs: (String?, String?, String?) -> Unit,
    onSearch: () -> Unit,
    onQuickSearch: (String, String, String) -> Unit,
    onSelectSubTab: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onLoadMoreMatches: () -> Unit,
    onOpenMatchDetail: (String) -> Unit,
    onOpenChampionDetail: (String) -> Unit,
    onCheckLiveGame: () -> Unit,
    onGenerateLiveInsights: () -> Unit,
    onGenerateAiReport: () -> Unit,
    onNavigateToDraft: () -> Unit
) {
    val colors = LocalNexusColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "Baner Nexus Draft",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.bgTop.copy(alpha = 0.25f),
                                    colors.bgBottom.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "NEXUS DRAFT",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.goldBright
                    )
                    Text(
                        text = "Analityka przywoływaczy, analiza V2, Live Game i Trener AI",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Google Sign-In / Cloud Sync Card
        item {
            GoogleAuthBannerOrChip(
                userEmail = userEmail,
                userName = userName,
                isLoading = authLoading,
                onSignInClick = onSignInClick,
                onSignOutClick = onSignOutClick
            )
        }

        // Riot API Key Notice if missing
        if (!RiotApiClient.hasApiKey()) {
            item {
                NexusCard(
                    borderColor = colors.warning.copy(alpha = 0.55f),
                    containerColor = colors.warningBg
                ) {
                    Text(
                        text = "Brak klucza Riot API (RIOT_API_KEY)",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.warning
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Aby pobierać prawdziwe profile i mecze z serwerów Riot Games, ustaw RIOT_API_KEY w panelu Secrets w AI Studio. Draft, Buildy, Seria Fearless, Meta Pro i Poradnik działają bez klucza Riot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Search Box
        item {
            SummonerSearchCard(
                gameName = state.gameNameInput,
                tagLine = state.tagLineInput,
                region = state.regionInput,
                onUpdateInputs = onUpdateInputs,
                onSearch = onSearch,
                isLoading = state.bundleState is AsyncState.Loading
            )
        }

        // Cloud Favorites & Recent Searches
        if (state.cloudFavorites.isNotEmpty() || state.recentSearches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.cloudFavorites.isNotEmpty()) {
                        Text(
                            text = "Ulubieni gracze (Chmura)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.goldBright
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.cloudFavorites.forEach { fav ->
                                AssistChip(
                                    onClick = { onQuickSearch(fav.gameName, fav.tagLine, fav.region) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = colors.gold, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("${fav.gameName}#${fav.tagLine} · ${LoLRegion.fromCode(fav.region).label}") },
                                    modifier = Modifier.testTag("favorite_chip_${fav.gameName}")
                                )
                            }
                        }
                    }
                    if (state.recentSearches.isNotEmpty()) {
                        Text(
                            text = "Ostatnio wyszukiwani",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.recentSearches.forEach { rec ->
                                SuggestionChip(
                                    onClick = { onQuickSearch(rec.gameName, rec.tagLine, rec.region) },
                                    label = { Text("${rec.gameName}#${rec.tagLine} (${LoLRegion.fromCode(rec.region).label})") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Favorite message toast banner
        if (state.favoriteMessage != null) {
            item {
                NexusCard(borderColor = colors.gold.copy(alpha = 0.5f)) {
                    Text(state.favoriteMessage, style = MaterialTheme.typography.bodySmall, color = colors.goldBright)
                }
            }
        }

        // Bundle State Rendering
        when (val bs = state.bundleState) {
            AsyncState.Idle -> {
                item {
                    NexusCard {
                        Text("Wpisz Riot ID powyżej, aby rozpocząć", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pobierzesz aktualną rangę Solo/Flex, mistrzostwo bohaterów, historię gier z OP-Score, głęboką analizę V2 porównującą Cię do norm EUW oraz raport Trenera AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onNavigateToDraft,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_open_draft_btn")
                        ) {
                            Text("Przejdź do Analizatora Draftu 5v5")
                        }
                    }
                }
            }
            AsyncState.Loading -> {
                item {
                    NexusCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = colors.gold)
                            Column {
                                Text("Pobieranie profilu i ostatnich 20 meczów...", style = MaterialTheme.typography.titleSmall)
                                Text("Analizujemy dane Riot API oraz normy rangowe.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            is AsyncState.Error -> {
                item {
                    ErrorBanner(message = bs.message, onRetry = onSearch)
                }
            }
            is AsyncState.Success -> {
                val bundle = bs.data
                val isFav = state.cloudFavorites.any {
                    it.gameName.equals(bundle.profile.gameName, ignoreCase = true) &&
                        it.tagLine.equals(bundle.profile.tagLine, ignoreCase = true)
                }

                // Summoner Header + Ranked
                item {
                    SummonerHeaderCard(
                        bundle = bundle,
                        isFavorite = isFav,
                        onToggleFavorite = onToggleFavorite
                    )
                }

                // Sub-tabs: Przegląd | Analiza V2 | Na żywo | Trener AI
                item {
                    val tabs = listOf("Przegląd", "Analiza V2", "Na żywo", "Trener AI")
                    SecondaryTabRow(selectedTabIndex = state.activeSubTab) {
                        tabs.forEachIndexed { idx, label ->
                            Tab(
                                selected = state.activeSubTab == idx,
                                onClick = { onSelectSubTab(idx) },
                                text = {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier.testTag("home_subtab_$idx")
                            )
                        }
                    }
                }

                when (state.activeSubTab) {
                    0 -> {
                        // Overview: Ranked + Mastery + Matches
                        item {
                            RankedAndMasterySection(
                                ranked = bundle.ranked,
                                mastery = bundle.mastery,
                                onOpenChampionDetail = onOpenChampionDetail
                            )
                        }
                        item {
                            Text(
                                text = "Ostatnie mecze (${bundle.matches.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.goldBright
                            )
                        }
                        items(bundle.matches, key = { it.matchId }) { match ->
                            MatchSummaryCard(
                                match = match,
                                onClick = { onOpenMatchDetail(match.matchId) },
                                onChampClick = { onOpenChampionDetail(match.championName) }
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = onLoadMoreMatches,
                                enabled = !state.isLoadingMore,
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("load_more_matches_btn")
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Załaduj starsze mecze")
                                }
                            }
                        }
                    }
                    1 -> {
                        item {
                            AnalysisV2TabContent(
                                analysis = bundle.analysis,
                                rawStats = bundle.rawStats,
                                onOpenChampionDetail = onOpenChampionDetail,
                                onOpenMatchDetail = onOpenMatchDetail
                            )
                        }
                    }
                    2 -> {
                        item {
                            LiveGameTabContent(
                                liveGameState = state.liveGameState,
                                liveInsightsState = state.liveInsightsState,
                                onRefreshLive = onCheckLiveGame,
                                onGenerateInsights = onGenerateLiveInsights
                            )
                        }
                    }
                    3 -> {
                        item {
                            AiCoachV3TabContent(
                                aiReportState = state.aiReportState,
                                onGenerateReport = onGenerateAiReport
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummonerSearchCard(
    gameName: String,
    tagLine: String,
    region: String,
    onUpdateInputs: (String?, String?, String?) -> Unit,
    onSearch: () -> Unit,
    isLoading: Boolean
) {
    var regionExpanded by remember { mutableStateOf(false) }

    NexusCard {
        Text("Wyszukaj przywoływacza", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = gameName,
                onValueChange = { onUpdateInputs(it, null, null) },
                label = { Text("Riot ID") },
                placeholder = { Text("np. Caps") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.weight(1.4f).testTag("summoner_name_input")
            )
            OutlinedTextField(
                value = tagLine,
                onValueChange = { onUpdateInputs(null, it, null) },
                label = { Text("Tag") },
                placeholder = { Text("EUW") },
                prefix = { Text("#") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(0.9f).testTag("summoner_tag_input")
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                OutlinedButton(
                    onClick = { regionExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("region_selector_btn")
                ) {
                    Text(LoLRegion.fromCode(region).label)
                }
                DropdownMenu(expanded = regionExpanded, onDismissRequest = { regionExpanded = false }) {
                    LoLRegion.entries.forEach { r ->
                        DropdownMenuItem(
                            text = { Text("${r.label} (${r.code})") },
                            onClick = {
                                onUpdateInputs(null, null, r.code)
                                regionExpanded = false
                            }
                        )
                    }
                }
            }
            Button(
                onClick = onSearch,
                enabled = !isLoading,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("summoner_search_button")
            ) {
                Icon(Icons.Default.Search, contentDescription = "Szukaj", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Analizuj gracza")
            }
        }
    }
}

@Composable
private fun SummonerHeaderCard(
    bundle: SummonerBundle,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit
) {
    val colors = LocalNexusColors.current
    val p = bundle.profile
    NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                AsyncImage(
                    model = ChampionCatalog.profileIconUrl(p.profileIconId),
                    contentDescription = "Ikona profilu ${p.gameName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .border(2.dp, colors.gold, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.dp, colors.gold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("${p.summonerLevel}", style = MaterialTheme.typography.labelSmall, color = colors.goldBright)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${p.gameName} #${p.tagLine}",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${LoLRegion.fromCode(p.region).label} · ${bundle.analysis.primaryRole} · ${bundle.rawStats.totalGames} gier (${bundle.rawStats.winRate}% WR)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GradeChip(grade = bundle.analysis.overallRating)
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("toggle_favorite_btn")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isFavorite) "Usuń z ulubionych" else "Dodaj do ulubionych",
                    tint = if (isFavorite) colors.gold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RankedAndMasterySection(
    ranked: List<RankedSummary>,
    mastery: List<ChampionMasteryItem>,
    onOpenChampionDetail: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Ranked queues
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val solo = ranked.firstOrNull { it.queueType == "RANKED_SOLO_5x5" }
            val flex = ranked.firstOrNull { it.queueType == "RANKED_FLEX_SR" }
            RankCard(title = "Solo / Duo", entry = solo, modifier = Modifier.weight(1f))
            RankCard(title = "Flex 5v5", entry = flex, modifier = Modifier.weight(1f))
        }

        if (mastery.isNotEmpty()) {
            NexusCard {
                Text("Mistrzostwo bohaterów (kliknij po szczegóły)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    mastery.take(10).forEach { m ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenChampionDetail(m.championName) }
                                .padding(4.dp)
                        ) {
                            ChampAvatar(championId = m.championName, size = 48.dp, borderColor = LocalNexusColors.current.gold.copy(alpha = 0.6f))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ChampionCatalog.champDisplayName(m.championName),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                            Text(
                                text = "${m.championPoints / 1000}k · M${m.championLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalNexusColors.current.goldBright
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankCard(title: String, entry: RankedSummary?, modifier: Modifier = Modifier) {
    val colors = LocalNexusColors.current
    NexusCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        if (entry == null) {
            Text("Unranked", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Brak rozegranych gier", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val col = tierColor(entry.tier)
            val total = entry.wins + entry.losses
            val wr = if (total > 0) (entry.wins * 100.0 / total).roundToInt() else 0
            Text(
                text = "${ChampionCatalog.tierLabel(entry.tier)} ${entry.division}",
                style = MaterialTheme.typography.titleMedium,
                color = col,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${entry.lp} LP · ${entry.wins}W ${entry.losses}L ($wr%)",
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.hotStreak) colors.goldBright else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MatchSummaryCard(
    match: MatchSummary,
    onClick: () -> Unit,
    onChampClick: () -> Unit
) {
    val colors = LocalNexusColors.current
    val accent = if (match.win) colors.win else colors.loss
    val bg = if (match.win) colors.winBg else colors.lossBg
    val mins = match.gameDuration / 60
    val secs = match.gameDuration % 60
    val csMin = if (match.gameDuration > 0) match.cs / (match.gameDuration / 60.0) else 0.0

    NexusCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("match_card_${match.matchId}"),
        borderColor = accent.copy(alpha = 0.4f),
        containerColor = bg
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChampAvatar(
                championId = match.championName,
                size = 50.dp,
                borderColor = accent,
                modifier = Modifier.clickable(onClick = onChampClick)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (match.win) "ZWYCIĘSTWO" else "PORAŻKA",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "· ${mins}:${"%02d".format(secs)} · ${match.gameMode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${match.kills} / ${match.deaths} / ${match.assists}  ·  ${match.cs} CS (${"%.1f".format(csMin)}/m)  ·  Wizja ${match.visionScore}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpellIcon(match.summoner1Id, size = 20.dp)
                    SpellIcon(match.summoner2Id, size = 20.dp)
                    Spacer(Modifier.width(4.dp))
                    match.items.take(6).forEach { itemId ->
                        ItemIcon(itemId = itemId, size = 22.dp)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "OP ${"%.1f".format(match.opScore)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.goldBright
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Szczegóły meczu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
