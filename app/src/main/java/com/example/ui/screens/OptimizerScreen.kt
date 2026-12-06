package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.data.CloudSavedBuild
import com.example.data.static.ChampionCatalog
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState
import com.example.viewmodel.OptimizerUiState

private const val DDRAGON_IMG_BASE = "https://ddragon.leagueoflegends.com/cdn/img/"

@Composable
fun OptimizerScreen(
    state: OptimizerUiState,
    isSignedIn: Boolean,
    onSelectChampion: (String) -> Unit,
    onSelectLane: (OptimizerLane) -> Unit,
    onSetEnemy: (Int, String?) -> Unit,
    onClearEnemies: () -> Unit,
    onRunAiOptimize: () -> Unit,
    onSaveBuild: () -> Unit,
    onDeleteBuild: (String) -> Unit,
    onDismissSaveMessage: () -> Unit
) {
    val colors = LocalNexusColors.current
    var pickingMyChamp by remember { mutableStateOf(false) }
    var pickingEnemySlot by remember { mutableStateOf<Int?>(null) }

    val result = state.buildResult
    val analysis = result.teamAnalysis
    val excludedEnemies = remember(state.selectedChampionId, state.enemies) {
        (state.enemies.filterNotNull() + state.selectedChampionId).toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Text(
                    text = "OPTYMALIZATOR BUILDU I RUN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.goldBright
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Dobór przedmiotów, butów i run pod konkretny matchup oraz zagrożenia drużyny przeciwnej",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                // Champion selector row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, colors.gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable { pickingMyChamp = true }
                        .padding(10.dp)
                        .testTag("optimizer_pick_champion"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChampAvatar(
                        championId = state.selectedChampionId,
                        size = 52.dp,
                        borderColor = colors.gold
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Twój bohater",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ChampionCatalog.champDisplayName(state.selectedChampionId),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.goldBright
                        )
                    }
                    TextButton(
                        onClick = { pickingMyChamp = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Zmień")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Lane override selector
                Text(
                    text = "Linia / rola",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OptimizerLane.entries.forEach { lane ->
                        FilterChip(
                            selected = state.selectedLane == lane,
                            onClick = { onSelectLane(lane) },
                            label = { Text(lane.label) },
                            modifier = Modifier.testTag("optimizer_lane_${lane.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Enemy composition picker
        item {
            NexusCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Skład przeciwnika (opcjonalnie)", style = MaterialTheme.typography.titleSmall)
                    if (state.enemies.any { it != null }) {
                        TextButton(
                            onClick = onClearEnemies,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("optimizer_clear_enemies")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Wyczyść")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    state.enemies.forEachIndexed { idx, enemyId ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { pickingEnemySlot = idx }
                                .padding(4.dp)
                                .testTag("optimizer_enemy_slot_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ChampAvatar(
                                    championId = enemyId,
                                    size = 48.dp,
                                    borderColor = if (enemyId != null) colors.redSide else MaterialTheme.colorScheme.outline
                                )
                                if (enemyId == null) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Dodaj przeciwnika ${idx + 1}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = enemyId?.let { ChampionCatalog.champDisplayName(it) } ?: "Slot ${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (enemyId != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Threat badges when enemies are picked
                if (state.enemies.any { it != null }) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    ThreatBadgesRow(analysis)
                }
            }
        }

        // Core build & Boots
        item {
            NexusCard(borderColor = colors.blueSide.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rdzeń ekwipunku", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                    OutlinedButton(
                        onClick = onSaveBuild,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("optimizer_save_build_btn")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSignedIn) "Zapisz build" else "Zapisz (Google)")
                    }
                }

                state.saveMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismissSaveMessage) { Text("OK") }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Buty", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                ItemRecRow(rec = result.boots, highlightColor = colors.gold)

                Spacer(Modifier.height(12.dp))
                Text("Przedmioty rdzeniowe (Core)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.coreItems.forEachIndexed { idx, item ->
                        ItemRecRow(
                            rec = item,
                            badgeText = "${idx + 1}",
                            highlightColor = colors.blueSide
                        )
                    }
                }

                if (result.situationalItems.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Przedmioty sytuacyjne", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        result.situationalItems.forEach { item ->
                            ItemRecRow(rec = item, highlightColor = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }

        // Runes Card
        item {
            RuneSetupCard(runes = result.runes)
        }

        // Deterministic Reasoning
        if (result.reasoning.isNotEmpty()) {
            item {
                NexusCard {
                    Text("Uzasadnienie algorytmu", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    result.reasoning.forEach { line ->
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Gemini AI Build Optimizer
        item {
            AiOptimizerCard(
                aiState = state.aiState,
                onRunAi = onRunAiOptimize
            )
        }

        // Cloud Saved Builds
        if (state.savedBuilds.isNotEmpty()) {
            item {
                Text(
                    text = "Zapisane buildy w chmurze (${state.savedBuilds.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.goldBright
                )
            }
            items(state.savedBuilds, key = { it.id }) { saved ->
                SavedBuildCard(saved = saved, onDelete = { onDeleteBuild(saved.id) })
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (pickingMyChamp) {
        ChampionPickerDialog(
            title = "Wybierz swojego bohatera",
            onSelect = { champ ->
                onSelectChampion(champ.id)
                pickingMyChamp = false
            },
            onDismiss = { pickingMyChamp = false }
        )
    }

    pickingEnemySlot?.let { slotIdx ->
        ChampionPickerDialog(
            title = "Przeciwnik — slot ${slotIdx + 1}",
            excludedIds = state.enemies[slotIdx]?.let { excludedEnemies - it } ?: excludedEnemies,
            onSelect = { champ ->
                onSetEnemy(slotIdx, champ.id)
                pickingEnemySlot = null
            },
            onClear = if (state.enemies[slotIdx] != null) {
                {
                    onSetEnemy(slotIdx, null)
                    pickingEnemySlot = null
                }
            } else null,
            onDismiss = { pickingEnemySlot = null }
        )
    }
}

@Composable
private fun ThreatBadgesRow(analysis: EnemyTeamBuildAnalysis) {
    val colors = LocalNexusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThreatBadge(label = "AP: ${analysis.apThreat}", active = analysis.apThreat >= 2, activeColor = colors.blueSide)
        ThreatBadge(label = "AD: ${analysis.adThreat}", active = analysis.adThreat >= 2, activeColor = colors.redSide)
        ThreatBadge(label = "Tanki: ${analysis.tankCount}", active = analysis.tankCount >= 2, activeColor = colors.warning)
        if (analysis.healingPresence) ThreatBadge(label = "Leczenie", active = true, activeColor = colors.win)
        if (analysis.heavyCC) ThreatBadge(label = "Ciężkie CC", active = true, activeColor = colors.warning)
        if (analysis.assassinCount > 0) ThreatBadge(label = "Asasyni: ${analysis.assassinCount}", active = true, activeColor = colors.redSide)
        if (analysis.shieldPresence) ThreatBadge(label = "Tarcze", active = true, activeColor = colors.blueSide)
        if (analysis.suppressionPresence) ThreatBadge(label = "Suppression", active = true, activeColor = colors.loss)
    }
}

@Composable
private fun ThreatBadge(
    label: String,
    active: Boolean,
    activeColor: androidx.compose.ui.graphics.Color
) {
    val border = if (active) activeColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
    val fg = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ItemRecRow(
    rec: ItemRec,
    badgeText: String? = null,
    highlightColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, highlightColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box {
            ItemIcon(itemId = rec.id, size = 38.dp)
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(highlightColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = rec.name, style = MaterialTheme.typography.titleSmall)
            if (rec.reason.isNotBlank()) {
                Text(
                    text = rec.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RuneSetupCard(runes: RuneData) {
    val colors = LocalNexusColors.current
    NexusCard(borderColor = colors.gold.copy(alpha = 0.35f)) {
        Text("Konfiguracja run", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = "$DDRAGON_IMG_BASE${runes.keystone.imgPath}",
                contentDescription = runes.keystone.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, colors.gold, CircleShape)
                    .padding(4.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(runes.keystone.name, style = MaterialTheme.typography.titleSmall, color = colors.goldBright)
                Text(runes.keystone.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ścieżka główna: ${runes.primaryPath.name}", style = MaterialTheme.typography.labelMedium, color = colors.blueSide)
                runes.primaryRunes.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AsyncImage(
                            model = "$DDRAGON_IMG_BASE${r.imgPath}",
                            contentDescription = r.name,
                            modifier = Modifier.size(22.dp).clip(CircleShape)
                        )
                        Text(r.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dodatkowa: ${runes.secondaryPath.name}", style = MaterialTheme.typography.labelMedium, color = colors.gold)
                runes.secondaryRunes.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AsyncImage(
                            model = "$DDRAGON_IMG_BASE${r.imgPath}",
                            contentDescription = r.name,
                            modifier = Modifier.size(22.dp).clip(CircleShape)
                        )
                        Text(r.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (runes.shards.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Odłamki: ${runes.shards.joinToString(" · ")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiOptimizerCard(
    aiState: AsyncState<AiOptimizerResult>,
    onRunAi: () -> Unit
) {
    val colors = LocalNexusColors.current
    NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Optymalizator AI (Gemini)", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                Text(
                    text = "Głęboka adaptacja buildu, czarów i warunków wygranej",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onRunAi,
                enabled = aiState !is AsyncState.Loading,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("optimizer_run_ai_btn")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (aiState is AsyncState.Success) "Odśwież AI" else "Analizuj AI")
            }
        }

        when (aiState) {
            AsyncState.Idle -> Unit
            AsyncState.Loading -> {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.gold)
                    Text("Gemini dobiera optymalny build pod matchup...", style = MaterialTheme.typography.bodySmall)
                }
            }
            is AsyncState.Error -> {
                Spacer(Modifier.height(10.dp))
                ErrorBanner(message = aiState.message, onRetry = onRunAi)
            }
            is AsyncState.Success -> {
                val r = aiState.data
                Spacer(Modifier.height(12.dp))
                Text(r.summary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Czary: ${r.summoners.primary} + ${r.summoners.secondary}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.blueSide
                        )
                        if (r.summoners.reason.isNotBlank()) {
                            Text(r.summoners.reason, style = MaterialTheme.typography.bodySmall)
                        }
                        if (r.spikeTiming.isNotBlank()) {
                            Text("Power spike: ${r.spikeTiming}", style = MaterialTheme.typography.labelMedium, color = colors.goldBright)
                        }
                        if (r.winCondition.isNotBlank()) {
                            Text("Warunek zwycięstwa: ${r.winCondition}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (r.build.coreItems.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Komentarz AI do core i run (${r.runes.primaryKeystone})", style = MaterialTheme.typography.labelMedium, color = colors.gold)
                    r.build.coreItems.forEach { item ->
                        Text("• ${item.name}: ${item.reason}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                }

                if (r.matchupTips.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Wskazówki na linię", style = MaterialTheme.typography.labelMedium, color = colors.win)
                    r.matchupTips.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedBuildCard(saved: CloudSavedBuild, onDelete: () -> Unit) {
    NexusCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChampAvatar(championId = saved.championName, size = 42.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(ChampionCatalog.champDisplayName(saved.championName), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = saved.role,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalNexusColors.current.gold
                    )
                }
                Text(
                    text = saved.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_saved_build_${saved.id}")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Usuń build", tint = LocalNexusColors.current.loss)
            }
        }
    }
}
