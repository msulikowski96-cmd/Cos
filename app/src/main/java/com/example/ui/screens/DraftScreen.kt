package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.static.ChampionCatalog
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.AsyncState
import com.example.viewmodel.DraftUiState
import kotlin.math.roundToInt

@Composable
fun DraftScreen(
    state: DraftUiState,
    defaultRegion: String,
    onOpenPicker: (Side, Boolean, Int) -> Unit,
    onSelectSlotOnly: (Side, Boolean, Int) -> Unit,
    onClosePicker: () -> Unit,
    onAssignChamp: (String?) -> Unit,
    onClearSlot: (Side, Boolean, Int) -> Unit,
    onSetMySide: (Side) -> Unit,
    onRandomDraft: () -> Unit,
    onClearDraft: () -> Unit,
    onImportFromRiot: (String, String, String) -> Unit,
    onRunAiCoach: () -> Unit
) {
    val colors = LocalNexusColors.current
    var importName by remember { mutableStateOf("") }
    var importTag by remember { mutableStateOf("") }
    var importRegion by remember { mutableStateOf(defaultRegion) }

    val usedInDraft = remember(state.draft) {
        (state.draft.blue + state.draft.red + state.draft.blueBans + state.draft.redBans)
            .filterNotNull()
            .toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Banner + Quick Controls
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_draft_board),
                    contentDescription = "Analizator Draftu 5v5",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(colors.bgTop.copy(alpha = 0.2f), colors.bgBottom.copy(alpha = 0.92f))))
                )
                Row(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("ANALIZATOR DRAFTU 5v5", style = MaterialTheme.typography.headlineSmall, color = colors.goldBright)
                        Text("Ocena składu, krzywa siły 0–40 min i podpowiedzi picków", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRandomDraft,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("draft_random_btn")
                ) {
                    Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Losowy draft")
                }
                OutlinedButton(
                    onClick = onClearDraft,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("draft_clear_btn")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Wyczyść")
                }
            }
        }

        // Riot Live & Pool Importer
        item {
            NexusCard {
                Text("Wczytaj mecz na żywo / pulę bohatera z Riot ID", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importName,
                        onValueChange = { importName = it },
                        label = { Text("Nick") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = importTag,
                        onValueChange = { importTag = it },
                        label = { Text("Tag") },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    Button(
                        onClick = { onImportFromRiot(importName, importTag, importRegion) },
                        enabled = !state.liveLoading,
                        modifier = Modifier.align(Alignment.CenterVertically).minimumInteractiveComponentSize().testTag("draft_riot_import_btn")
                    ) {
                        if (state.liveLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = "Wczytaj")
                        }
                    }
                }
                state.liveStatusMessage?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.goldBright)
                }
                state.poolOwnerLabel?.let { owner ->
                    Text("Aktywna pula gracza: $owner (${state.playerPool.size} bohaterów)", style = MaterialTheme.typography.labelSmall, color = colors.blueSide)
                }
            }
        }

        // Win Probability Gauge
        item {
            val bluePct = (state.analysis.blueWin * 100.0).roundToInt()
            val redPct = 100 - bluePct
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Niebiescy · ${state.analysis.blue.score}/96", style = MaterialTheme.typography.labelLarge, color = colors.blueSide)
                        Text("$bluePct%", style = MaterialTheme.typography.headlineMedium, color = colors.blueSide)
                    }
                    Text("SZANSA DRAFTU", style = MaterialTheme.typography.labelSmall, color = colors.goldBright)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Czerwoni · ${state.analysis.red.score}/96", style = MaterialTheme.typography.labelLarge, color = colors.redSide)
                        Text("$redPct%", style = MaterialTheme.typography.headlineMedium, color = colors.redSide)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.redSide)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(bluePct / 100f)
                            .background(colors.blueSide)
                    )
                }
            }
        }

        // Bans Row
        item {
            NexusCard {
                Text("Bany", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.draft.blueBans.forEachIndexed { idx, cid ->
                            ChampAvatar(
                                championId = cid,
                                size = 30.dp,
                                borderColor = colors.blueSide.copy(alpha = 0.6f),
                                modifier = Modifier.clickable { onOpenPicker(Side.BLUE, true, idx) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.draft.redBans.forEachIndexed { idx, cid ->
                            ChampAvatar(
                                championId = cid,
                                size = 30.dp,
                                borderColor = colors.redSide.copy(alpha = 0.6f),
                                modifier = Modifier.clickable { onOpenPicker(Side.RED, true, idx) }
                            )
                        }
                    }
                }
            }
        }

        // 5v5 Board (Blue vs Red Role Rows)
        item {
            NexusCard {
                Text("Składy 5v5 (dotknij slotu, aby wybrać bohatera)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Role.ALL.forEachIndexed { idx, role ->
                        val blueId = state.draft.blue[idx]
                        val redId = state.draft.red[idx]
                        val blueSelected = state.activeSlot?.let { !it.isBan && it.side == Side.BLUE && it.index == idx } == true
                        val redSelected = state.activeSlot?.let { !it.isBan && it.side == Side.RED && it.index == idx } == true

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DraftPickSlotChip(
                                champId = blueId,
                                side = Side.BLUE,
                                isSelected = blueSelected,
                                onClick = { onOpenPicker(Side.BLUE, false, idx) },
                                onClear = if (blueId != null) ({ onClearSlot(Side.BLUE, false, idx) }) else null,
                                modifier = Modifier.weight(1f).testTag("draft_blue_slot_$idx")
                            )
                            Text(
                                text = role.code,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.goldBright,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            DraftPickSlotChip(
                                champId = redId,
                                side = Side.RED,
                                isSelected = redSelected,
                                onClick = { onOpenPicker(Side.RED, false, idx) },
                                onClear = if (redId != null) ({ onClearSlot(Side.RED, false, idx) }) else null,
                                modifier = Modifier.weight(1f).testTag("draft_red_slot_$idx")
                            )
                        }
                    }
                }
            }
        }

        // Top Pick Suggestions for Active Empty/Pick Slot
        if (state.suggestions.isNotEmpty()) {
            item {
                val slot = state.activeSlot
                val roleLabel = slot?.let { Role.ALL.getOrNull(it.index)?.label } ?: ""
                val sideLabel = slot?.side?.labelPl ?: ""
                NexusCard(borderColor = colors.gold.copy(alpha = 0.4f)) {
                    Text(
                        text = "Podpowiedzi dla: $sideLabel · $roleLabel",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.goldBright
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.suggestions.forEach { sug ->
                            Column(
                                modifier = Modifier
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(
                                        1.dp,
                                        if (sug.inPool) colors.gold else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        if (slot != null) {
                                            onSelectSlotOnly(slot.side, false, slot.index)
                                            onAssignChamp(sug.champ.id)
                                        }
                                    }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ChampAvatar(championId = sug.champ.id, size = 32.dp)
                                    Column {
                                        Text(sug.champ.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${if (sug.delta >= 0) "+" else ""}${"%.1f".format(sug.delta)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sug.delta >= 0) colors.win else colors.loss
                                        )
                                    }
                                }
                                Text(
                                    text = sug.reasons.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7-Axis Radar Comparison
        item {
            NexusCard {
                Text("Profil składów (Niebiescy vs Czerwoni)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                val axes = RadarKey.entries.map { key ->
                    RadarAxisData(
                        label = key.label,
                        primaryValue = (state.analysis.blue.radar[key] ?: 0).toFloat(),
                        secondaryValue = (state.analysis.red.radar[key] ?: 0).toFloat()
                    )
                }
                RadarChartCanvas(axes = axes, primaryColor = colors.blueSide, secondaryColor = colors.redSide)
            }
        }

        // Power Curve 0-40 min + Archetypes
        item {
            NexusCard {
                Text("Krzywa siły w czasie (0–40 min)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                PowerCurveChartCanvas(points = state.powerCurve)
                Spacer(Modifier.height(10.dp))
                val blueTopArch = state.analysis.blue.archetypes.firstOrNull()
                val redTopArch = state.analysis.red.archetypes.firstOrNull()
                if (blueTopArch != null && redTopArch != null) {
                    Text(
                        text = "Niebiescy: ${blueTopArch.name} (${blueTopArch.score}) vs Czerwoni: ${redTopArch.name} (${redTopArch.score})",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.goldBright
                    )
                }
            }
        }

        // Side Switcher + Plan Gry + Notes
        item {
            val shownSide = state.mySide
            val shownPlan = if (shownSide == Side.BLUE) state.bluePlan else state.redPlan
            val shownNotes = if (shownSide == Side.BLUE) state.blueNotes else state.redNotes

            NexusCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Plan gry i diagnostyka", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = shownSide == Side.BLUE,
                            onClick = { onSetMySide(Side.BLUE) },
                            label = { Text("Niebiescy") }
                        )
                        FilterChip(
                            selected = shownSide == Side.RED,
                            onClick = { onSetMySide(Side.RED) },
                            label = { Text("Czerwoni") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                shownPlan.forEach { ph ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(10.dp)
                    ) {
                        Text("${ph.label} (${ph.range})", style = MaterialTheme.typography.labelLarge, color = colors.goldBright)
                        Text(ph.text, style = MaterialTheme.typography.bodySmall)
                        Text("Cel: ${ph.objective}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                if (shownNotes.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    shownNotes.forEach { note ->
                        val col = when (note.tone) {
                            NoteTone.GOOD -> colors.win
                            NoteTone.WARN -> colors.warning
                            NoteTone.BAD -> colors.loss
                        }
                        Text("• ${note.title}: ${note.text}", style = MaterialTheme.typography.bodySmall, color = col, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }

        // Gemini AI Draft Coach
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Button(
                    onClick = onRunAiCoach,
                    enabled = state.coachState !is AsyncState.Loading,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("draft_ai_coach_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Analiza Trenera AI (${state.mySide.labelPl})")
                }

                when (val cs = state.coachState) {
                    AsyncState.Idle -> Unit
                    AsyncState.Loading -> {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = colors.gold)
                            Text("Gemini przygotowuje plan na draft...")
                        }
                    }
                    is AsyncState.Error -> {
                        Spacer(Modifier.height(10.dp))
                        ErrorBanner(message = cs.message, onRetry = onRunAiCoach)
                    }
                    is AsyncState.Success -> {
                        val rep = cs.data
                        Spacer(Modifier.height(10.dp))
                        Text(rep.summary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("Warunek zwycięstwa: ${rep.winCondition}", style = MaterialTheme.typography.bodySmall, color = colors.goldBright)
                        if (rep.firstMinutes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Pierwsze minuty: ${rep.firstMinutes}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (rep.lanes.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            rep.lanes.forEach { l ->
                                Text("• ${l.role} (${l.ally} vs ${l.enemy}): ${l.tip}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (rep.threats.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            rep.threats.forEach { t ->
                                Text("Zagrożenie ${t.champion}: ${t.answer}", style = MaterialTheme.typography.bodySmall, color = colors.redSide)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.pickerVisible && state.activeSlot != null) {
        val slot = state.activeSlot
        val initialRole = if (!slot.isBan) Role.ALL.getOrNull(slot.index) else null
        ChampionPickerDialog(
            title = if (slot.isBan) "Wybierz ban (${slot.side.labelPl})" else "Wybierz bohatera (${initialRole?.label ?: ""})",
            excludedIds = usedInDraft,
            initialRoleFilter = initialRole,
            poolHighlightIds = state.playerPool.keys,
            onSelect = { onAssignChamp(it.id) },
            onClear = {
                onClearSlot(slot.side, slot.isBan, slot.index)
                onClosePicker()
            },
            onDismiss = onClosePicker
        )
    }
}

@Composable
private fun DraftPickSlotChip(
    champId: String?,
    side: Side,
    isSelected: Boolean,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = LocalNexusColors.current
    val sideCol = if (side == Side.BLUE) colors.blueSide else colors.redSide
    Surface(
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) sideCol.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, if (isSelected) colors.gold else sideCol.copy(alpha = 0.45f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChampAvatar(championId = champId, size = 34.dp, borderColor = sideCol)
            Text(
                text = champId?.let { ChampionCatalog.champDisplayName(it) } ?: "Wybierz...",
                style = MaterialTheme.typography.labelMedium,
                color = if (champId != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onClear != null) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Usuń",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).clickable { onClear() }
                )
            }
        }
    }
}
