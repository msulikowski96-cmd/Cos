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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.static.ChampionCatalog
import com.example.engine.TeamCoachEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState
import com.example.viewmodel.SlotScoutState
import com.example.viewmodel.TeamCoachUiState
import kotlin.math.roundToInt

private val ROLE_LABELS = mapOf(
    "T" to "Top",
    "J" to "Jungle",
    "M" to "Mid",
    "A" to "ADC",
    "S" to "Support"
)

@Composable
fun TeamCoachScreen(
    state: TeamCoachUiState,
    defaultRegion: String,
    onSelectSubTab: (Int) -> Unit,
    onSetOpponent: (Int, String, String, String) -> Unit,
    onClearOpponent: (Int) -> Unit,
    onScoutSlot: (Int) -> Unit,
    onScoutAll: () -> Unit,
    onSetSeriesFormat: (Int) -> Unit,
    onSetFearlessMode: (FearlessMode) -> Unit,
    onSelectGameIndex: (Int) -> Unit,
    onAddNextGame: () -> Unit,
    onSetGameOurSide: (Int, Side) -> Unit,
    onSetGameResult: (Int, SeriesGameResult) -> Unit,
    onSetGamePick: (Int, Side, Int, String?) -> Unit,
    onResetSeries: () -> Unit,
    onSendDraftToAnalyzer: () -> Unit,
    onLoadLeagueMeta: (String, Boolean) -> Unit,
    onSelectProTeam: (String?) -> Unit
) {
    val colors = LocalNexusColors.current
    val subTabs = listOf("Scouting", "Seria Fearless", "Meta Pro")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = state.activeSubTab.coerceIn(0, subTabs.lastIndex),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = colors.goldBright
        ) {
            subTabs.forEachIndexed { idx, title ->
                Tab(
                    selected = state.activeSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("team_subtab_$idx")
                )
            }
        }

        when (state.activeSubTab) {
            0 -> ScoutingTabContent(
                state = state,
                defaultRegion = defaultRegion,
                onSetOpponent = onSetOpponent,
                onClearOpponent = onClearOpponent,
                onScoutSlot = onScoutSlot,
                onScoutAll = onScoutAll
            )
            1 -> FearlessSeriesTabContent(
                state = state,
                onSetSeriesFormat = onSetSeriesFormat,
                onSetFearlessMode = onSetFearlessMode,
                onSelectGameIndex = onSelectGameIndex,
                onAddNextGame = onAddNextGame,
                onSetGameOurSide = onSetGameOurSide,
                onSetGameResult = onSetGameResult,
                onSetGamePick = onSetGamePick,
                onResetSeries = onResetSeries,
                onSendDraftToAnalyzer = onSendDraftToAnalyzer
            )
            else -> ProMetaTabContent(
                state = state,
                onLoadLeagueMeta = onLoadLeagueMeta,
                onSelectProTeam = onSelectProTeam
            )
        }
    }
}

@Composable
private fun ScoutingTabContent(
    state: TeamCoachUiState,
    defaultRegion: String,
    onSetOpponent: (Int, String, String, String) -> Unit,
    onClearOpponent: (Int) -> Unit,
    onScoutSlot: (Int) -> Unit,
    onScoutAll: () -> Unit
) {
    val colors = LocalNexusColors.current
    var editingSlotIdx by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("STREFA TRENERA · SCOUTING", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                        Text(
                            text = "Dodaj 5 rywali, przeskanuj ich pule i wykryj ukryte piki",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onScoutAll,
                        enabled = !state.scoutingAll && state.opponentSlots.any { it.player != null },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("team_scout_all_btn")
                    ) {
                        if (state.scoutingAll) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Skanuj skład")
                        }
                    }
                }
            }
        }

        // Smart Ban Suggestions
        if (state.banSuggestions.isNotEmpty()) {
            item {
                NexusCard(borderColor = colors.redSide.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = colors.redSide, modifier = Modifier.size(18.dp))
                        Text("Rekomendowane bany drużynowe", style = MaterialTheme.typography.titleSmall, color = colors.redSide)
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.banSuggestions.take(6).forEach { ban ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.redSideBg)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ChampAvatar(championId = ban.id, size = 38.dp, borderColor = colors.redSide)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ChampionCatalog.champDisplayName(ban.id), style = MaterialTheme.typography.titleSmall)
                                    val reasonText = ban.reasons.take(2).joinToString(" · ") { r ->
                                        "${r.player}: ${r.games}g (${r.winRate}% WR)"
                                    }
                                    Text(reasonText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "Priorytet ${ban.score}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.goldBright
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5 Opponent slots
        items(state.opponentSlots.size) { idx ->
            val slot = state.opponentSlots[idx]
            val slotState = state.slotStates[idx] ?: SlotScoutState()
            OpponentSlotCard(
                slotIdx = idx,
                slot = slot,
                slotState = slotState,
                onEdit = { editingSlotIdx = idx },
                onClear = { onClearOpponent(idx) },
                onScout = { onScoutSlot(idx) }
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    editingSlotIdx?.let { idx ->
        val existing = state.opponentSlots[idx].player
        OpponentEditDialog(
            roleLabel = ROLE_LABELS[state.opponentSlots[idx].role] ?: state.opponentSlots[idx].role,
            initialName = existing?.gameName.orEmpty(),
            initialTag = existing?.tagLine.orEmpty(),
            initialRegion = existing?.region ?: defaultRegion,
            onSave = { name, tag, region ->
                onSetOpponent(idx, name, tag, region)
                editingSlotIdx = null
            },
            onDismiss = { editingSlotIdx = null }
        )
    }
}

@Composable
private fun OpponentSlotCard(
    slotIdx: Int,
    slot: RosterSlot,
    slotState: SlotScoutState,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    onScout: () -> Unit
) {
    val colors = LocalNexusColors.current
    val roleLabel = ROLE_LABELS[slot.role] ?: slot.role
    val player = slot.player

    NexusCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.gold.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(roleLabel, style = MaterialTheme.typography.labelMedium, color = colors.goldBright, fontWeight = FontWeight.Bold)
            }

            if (player == null) {
                Text(
                    text = "Brak przypisanego gracza",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("scout_add_slot_$slotIdx")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Dodaj")
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${player.gameName}#${player.tagLine}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = LoLRegion.fromCode(player.region).label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onScout,
                    enabled = !slotState.loading,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("scout_run_slot_$slotIdx")
                ) {
                    if (slotState.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.gold)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Skanuj slot $roleLabel", tint = colors.blueSide)
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("scout_edit_slot_$slotIdx")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edytuj gracza $roleLabel")
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("scout_clear_slot_$slotIdx")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Usuń gracza $roleLabel", tint = colors.loss)
                }
            }
        }

        slotState.error?.let { err ->
            Spacer(Modifier.height(8.dp))
            ErrorBanner(message = err, onRetry = onScout)
        }

        slotState.report?.let { rep ->
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            val solo = rep.ranks.firstOrNull { it.queue == "solo" } ?: rep.ranks.firstOrNull()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = solo?.let { "${it.tier} ${it.division} (${it.lp} LP)" } ?: "Unranked",
                    style = MaterialTheme.typography.labelLarge,
                    color = solo?.let { tierColor(it.tier) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${rep.games}g · ${rep.winRate}% WR · ${rep.kda} KDA · ${rep.csPerMin} CS/m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (rep.form.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Forma:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    rep.form.take(8).forEach { f ->
                        val win = f == "W"
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (win) colors.winBg else colors.lossBg)
                                .border(1.dp, if (win) colors.win else colors.loss, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = f,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (win) colors.win else colors.loss,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (rep.champions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rep.champions.take(6).forEach { c ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChampAvatar(championId = c.id, size = 28.dp)
                            Column {
                                Text(ChampionCatalog.champDisplayName(c.id), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${c.games}g · ${c.winRate.roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (c.winRate >= 52.0) colors.win else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (rep.newPicks.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Nowe piki (<25k pkt, ost. 14 dni): ${rep.newPicks.joinToString(", ") { ChampionCatalog.champDisplayName(it) }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning
                )
            }
        }
    }
}

@Composable
private fun OpponentEditDialog(
    roleLabel: String,
    initialName: String,
    initialTag: String,
    initialRegion: String,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var tag by remember { mutableStateOf(initialTag) }
    var region by remember { mutableStateOf(initialRegion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gracz — $roleLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Riot ID (Nick)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("scout_dialog_name")
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Tag (np. EUW)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("scout_dialog_tag")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LoLRegion.entries.forEach { reg ->
                        FilterChip(
                            selected = region == reg.code,
                            onClick = { region = reg.code },
                            label = { Text(reg.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, tag, region) }, modifier = Modifier.testTag("scout_dialog_save")) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@Composable
private fun FearlessSeriesTabContent(
    state: TeamCoachUiState,
    onSetSeriesFormat: (Int) -> Unit,
    onSetFearlessMode: (FearlessMode) -> Unit,
    onSelectGameIndex: (Int) -> Unit,
    onAddNextGame: () -> Unit,
    onSetGameOurSide: (Int, Side) -> Unit,
    onSetGameResult: (Int, SeriesGameResult) -> Unit,
    onSetGamePick: (Int, Side, Int, String?) -> Unit,
    onResetSeries: () -> Unit,
    onSendDraftToAnalyzer: () -> Unit
) {
    val colors = LocalNexusColors.current
    val activeIdx = state.activeGameIdx.coerceIn(0, state.games.lastIndex)
    val activeGame = state.games[activeIdx]
    val (wins, losses) = TeamCoachEngine.seriesScore(state.games)
    var pickerTarget by remember { mutableStateOf<Pair<Side, Int>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("SERIA FEARLESS DRAFT", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                        Text("Wynik serii: $wins : $losses (Bo${state.seriesFormat})", style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(
                        onClick = onResetSeries,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("fearless_reset_btn")
                    ) {
                        Text("Resetuj", color = colors.loss)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5).forEach { fmt ->
                        FilterChip(
                            selected = state.seriesFormat == fmt,
                            onClick = { onSetSeriesFormat(fmt) },
                            label = { Text("Bo$fmt") }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FearlessMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.fearlessMode == mode,
                            onClick = { onSetFearlessMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // Game Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.games.forEachIndexed { idx, g ->
                    val badge = when (g.result) {
                        SeriesGameResult.WIN -> " (W)"
                        SeriesGameResult.LOSS -> " (L)"
                        SeriesGameResult.NONE -> ""
                    }
                    FilterChip(
                        selected = idx == activeIdx,
                        onClick = { onSelectGameIndex(idx) },
                        label = { Text("Gra ${idx + 1}$badge") }
                    )
                }
                if (state.games.size < state.seriesFormat && !TeamCoachEngine.seriesOver(state.games, state.seriesFormat)) {
                    OutlinedButton(
                        onClick = onAddNextGame,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("fearless_add_game_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dodaj grę")
                    }
                }
            }
        }

        // Conflicts alert
        if (state.conflicts.isNotEmpty()) {
            item {
                NexusCard(borderColor = colors.loss.copy(alpha = 0.5f), containerColor = colors.lossBg) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = colors.loss, modifier = Modifier.size(18.dp))
                        Text("Konflikty Fearless (${state.conflicts.size})", style = MaterialTheme.typography.titleSmall, color = colors.loss)
                    }
                    Spacer(Modifier.height(4.dp))
                    state.conflicts.forEach { cf ->
                        Text(
                            text = "• Gra ${cf.gameIndex + 1} (${cf.side.labelPl}): ${ChampionCatalog.champDisplayName(cf.champId)} — ${cf.reason}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Active Game Controls + 5v5 Draft Grid
        item {
            NexusCard {
                Text("Gra ${activeIdx + 1} — strona i wynik", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeGame.ourSide == Side.BLUE,
                        onClick = { onSetGameOurSide(activeIdx, Side.BLUE) },
                        label = { Text("Nasza strona: Niebieska") }
                    )
                    FilterChip(
                        selected = activeGame.ourSide == Side.RED,
                        onClick = { onSetGameOurSide(activeIdx, Side.RED) },
                        label = { Text("Nasza strona: Czerwona") }
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeGame.result == SeriesGameResult.WIN,
                        onClick = { onSetGameResult(activeIdx, SeriesGameResult.WIN) },
                        label = { Text("Wygrana") }
                    )
                    FilterChip(
                        selected = activeGame.result == SeriesGameResult.LOSS,
                        onClick = { onSetGameResult(activeIdx, SeriesGameResult.LOSS) },
                        label = { Text("Porażka") }
                    )
                    FilterChip(
                        selected = activeGame.result == SeriesGameResult.NONE,
                        onClick = { onSetGameResult(activeIdx, SeriesGameResult.NONE) },
                        label = { Text("W toku") }
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (activeGame.ourSide == Side.BLUE) "Niebieska (My)" else "Niebieska (Rywal)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.blueSide
                        )
                        Role.ALL.forEachIndexed { roleIdx, role ->
                            SeriesPickSlotRow(
                                roleLabel = role.label,
                                champId = activeGame.draft.blue[roleIdx],
                                accent = colors.blueSide,
                                onClick = { pickerTarget = Side.BLUE to roleIdx }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (activeGame.ourSide == Side.RED) "Czerwona (My)" else "Czerwona (Rywal)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.redSide
                        )
                        Role.ALL.forEachIndexed { roleIdx, role ->
                            SeriesPickSlotRow(
                                roleLabel = role.label,
                                champId = activeGame.draft.red[roleIdx],
                                accent = colors.redSide,
                                onClick = { pickerTarget = Side.RED to roleIdx }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSendDraftToAnalyzer,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("fearless_send_to_draft_btn")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Wyślij grę do Analizatora Draftu 5v5")
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pickerTarget?.let { (side, roleSlot) ->
        val blocked = TeamCoachEngine.fearlessBlocked(state.games, activeIdx, side, state.fearlessMode)
        val alreadyInGame = (activeGame.draft.blue + activeGame.draft.red).filterNotNull().toSet()
        val currentPick = activeGame.draft.picksFor(side)[roleSlot]

        ChampionPickerDialog(
            title = "Gra ${activeIdx + 1} · ${side.labelPl} (${Role.ALL[roleSlot].label})",
            excludedIds = currentPick?.let { alreadyInGame - it } ?: alreadyInGame,
            blockedReasons = blocked,
            initialRoleFilter = Role.ALL[roleSlot],
            onSelect = { champ ->
                onSetGamePick(activeIdx, side, roleSlot, champ.id)
                pickerTarget = null
            },
            onClear = if (currentPick != null) {
                {
                    onSetGamePick(activeIdx, side, roleSlot, null)
                    pickerTarget = null
                }
            } else null,
            onDismiss = { pickerTarget = null }
        )
    }
}

@Composable
private fun SeriesPickSlotRow(
    roleLabel: String,
    champId: String?,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, if (champId != null) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChampAvatar(championId = champId, size = 34.dp, borderColor = accent)
        Column(modifier = Modifier.weight(1f)) {
            Text(roleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = champId?.let { ChampionCatalog.champDisplayName(it) } ?: "Wybierz...",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProMetaTabContent(
    state: TeamCoachUiState,
    onLoadLeagueMeta: (String, Boolean) -> Unit,
    onSelectProTeam: (String?) -> Unit
) {
    val colors = LocalNexusColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("META PRO · LEAGUEPEDIA", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                    IconButton(
                        onClick = { onLoadLeagueMeta(state.selectedLeagueId, true) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("prometa_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Odśwież ligę")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChampionCatalog.LEAGUES.forEach { league ->
                        FilterChip(
                            selected = state.selectedLeagueId == league.id,
                            onClick = { onLoadLeagueMeta(league.id, false) },
                            label = { Text(league.label) }
                        )
                    }
                }
            }
        }

        when (val metaState = state.leagueGamesState) {
            AsyncState.Idle -> {
                item {
                    Button(
                        onClick = { onLoadLeagueMeta(state.selectedLeagueId, false) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text("Wczytaj metę pro dla wybranej ligi")
                    }
                }
            }
            AsyncState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.gold)
                    }
                }
            }
            is AsyncState.Error -> {
                item {
                    ErrorBanner(
                        message = metaState.message,
                        onRetry = { onLoadLeagueMeta(state.selectedLeagueId, true) }
                    )
                }
            }
            is AsyncState.Success -> {
                val report = state.metaReport
                if (report != null) {
                    item {
                        NexusCard {
                            Text(
                                text = "${report.games} gier · Niebieska strona: ${report.blueWinRate}% WR",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.blueSide
                            )
                            if (report.patches.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Patche: ${report.patches.take(5).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (state.teams.isNotEmpty()) {
                        item {
                            NexusCard {
                                Text("Profil drużyny", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = state.selectedTeamName == null,
                                        onClick = { onSelectProTeam(null) },
                                        label = { Text("Cała liga") }
                                    )
                                    state.teams.forEach { (team, gamesCount) ->
                                        FilterChip(
                                            selected = state.selectedTeamName == team,
                                            onClick = { onSelectProTeam(team) },
                                            label = { Text("$team ($gamesCount)") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    state.teamProfile?.let { prof ->
                        item {
                            ProTeamProfileCard(prof)
                        }
                    }

                    item {
                        Text("Najwyższa obecność w mecie (Pick + Ban)", style = MaterialTheme.typography.titleMedium, color = colors.goldBright)
                    }

                    items(report.champions.take(25), key = { it.id }) { row ->
                        NexusCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ChampAvatar(championId = row.id, size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ChampionCatalog.champDisplayName(row.id), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Obecność ${row.presence}% · Picki ${row.picks} · Bany ${row.bans}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${row.winRate}% WR",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (row.winRate >= 52.0) colors.win else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ProTeamProfileCard(profile: ProTeamProfile) {
    val colors = LocalNexusColors.current
    val totalWr = if (profile.games > 0) ((profile.wins.toDouble() / profile.games) * 100.0).roundToInt() else 0

    NexusCard(borderColor = colors.gold.copy(alpha = 0.5f)) {
        Text(profile.team, style = MaterialTheme.typography.headlineSmall, color = colors.goldBright)
        Text(
            text = "${profile.games} gier · ${profile.wins}W ${profile.games - profile.wins}L ($totalWr% WR)",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Niebieska: ${profile.blue.wins}/${profile.blue.games} · Czerwona: ${profile.red.wins}/${profile.red.games}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.blueSide
        )

        if (profile.bansBy.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Najczęstsze bany drużyny", style = MaterialTheme.typography.labelMedium, color = colors.redSide)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                profile.bansBy.take(5).forEach { (id, cnt) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ChampAvatar(championId = id, size = 32.dp)
                        Text("${cnt}x", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (profile.recent.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Ostatnie gry pro", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            profile.recent.take(5).forEach { m ->
                val resLabel = when (m.win) {
                    true -> "Wygrana"
                    false -> "Porażka"
                    null -> "-"
                }
                val resCol = when (m.win) {
                    true -> colors.win
                    false -> colors.loss
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = "• $resLabel vs ${m.opponent} (${m.side.labelPl}) · ${m.tournament}",
                    style = MaterialTheme.typography.bodySmall,
                    color = resCol,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
