package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.data.static.ChampionCatalog
import com.example.model.Champion
import com.example.model.Role
import com.example.ui.theme.LocalNexusColors

@Composable
fun tierColor(tier: String): Color {
    val c = LocalNexusColors.current
    return when (tier.uppercase()) {
        "CHALLENGER", "GOLD" -> c.gold
        "GRANDMASTER" -> c.redSide
        "MASTER" -> MaterialTheme.colorScheme.secondary
        "DIAMOND" -> c.blueSide
        "EMERALD" -> c.win
        "PLATINUM" -> MaterialTheme.colorScheme.secondary
        "SILVER" -> MaterialTheme.colorScheme.onSurfaceVariant
        "BRONZE" -> c.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun ChampAvatar(
    championId: String?,
    size: Dp = 44.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        if (!championId.isNullOrBlank()) {
            AsyncImage(
                model = ChampionCatalog.champIconUrl(championId),
                contentDescription = ChampionCatalog.champDisplayName(championId),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "?",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ItemIcon(
    itemId: Int,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        if (itemId > 0) {
            AsyncImage(
                model = ChampionCatalog.itemIconUrl(itemId),
                contentDescription = "Przedmiot $itemId",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun SpellIcon(spellId: Int, size: Dp = 22.dp) {
    val url = ChampionCatalog.spellIconUrl(spellId)
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = "Czar przywoływacza",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun NexusCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalNexusColors.current.cardBorder,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
fun GradeChip(grade: String, modifier: Modifier = Modifier) {
    val colors = LocalNexusColors.current
    val (bg, fg) = when {
        grade.startsWith("S") -> colors.gold.copy(alpha = 0.2f) to colors.goldBright
        grade.startsWith("A") -> colors.winBg to colors.win
        grade.startsWith("B") -> colors.blueSideBg to colors.blueSide
        grade.startsWith("C") -> colors.warningBg to colors.warning
        else -> colors.lossBg to colors.loss
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = grade,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    val colors = LocalNexusColors.current
    NexusCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = colors.loss.copy(alpha = 0.5f),
        containerColor = colors.lossBg
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = "Błąd",
                tint = colors.loss
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Ponów", color = colors.goldBright)
                }
            }
        }
    }
}

@Composable
fun GoogleAuthBannerOrChip(
    userEmail: String?,
    userName: String?,
    isLoading: Boolean,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNexusColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.AccountCircle,
            contentDescription = "Konto Google",
            tint = if (userEmail != null) colors.gold else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f)) {
            if (userEmail != null) {
                Text(
                    text = userName?.takeIf { it.isNotBlank() } ?: "Zalogowano",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = userEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "Synchronizacja w chmurze",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Zapisuj ulubionych graczy i buildy przez Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (userEmail != null) {
            OutlinedButton(
                onClick = onSignOutClick,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("google_sign_out_button")
            ) {
                Text("Wyloguj")
            }
        } else {
            Button(
                onClick = onSignInClick,
                enabled = !isLoading,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Zaloguj Google")
                }
            }
        }
    }
}

@Composable
fun ChampionPickerDialog(
    title: String,
    excludedIds: Set<String> = emptySet(),
    blockedReasons: Map<String, String> = emptyMap(),
    initialRoleFilter: Role? = null,
    poolHighlightIds: Set<String> = emptySet(),
    onSelect: (Champion) -> Unit,
    onClear: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf(initialRoleFilter) }

    val filtered = remember(query, roleFilter, excludedIds) {
        val q = query.trim().lowercase()
        ChampionCatalog.CHAMPIONS.filter { c ->
            val roleOk = roleFilter == null || roleFilter in c.roles
            val qOk = q.isEmpty() || c.name.lowercase().contains(q) || c.id.lowercase().contains(q)
            roleOk && qOk
        }.sortedWith(
            compareByDescending<Champion> { it.id in poolHighlightIds }
                .thenBy { it.name }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Zamknij")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Szukaj bohatera...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("champion_picker_search")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = roleFilter == null,
                        onClick = { roleFilter = null },
                        label = { Text("Wszystkie") }
                    )
                    Role.ALL.forEach { role ->
                        FilterChip(
                            selected = roleFilter == role,
                            onClick = { roleFilter = if (roleFilter == role) null else role },
                            label = { Text(role.label) }
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { champ ->
                        val isExcluded = champ.id in excludedIds
                        val blockedReason = blockedReasons[champ.id]
                        val disabled = isExcluded || blockedReason != null
                        val isPool = champ.id in poolHighlightIds

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !disabled) { onSelect(champ) }
                                .padding(4.dp)
                        ) {
                            Box {
                                ChampAvatar(
                                    championId = champ.id,
                                    size = 52.dp,
                                    borderColor = when {
                                        disabled -> MaterialTheme.colorScheme.outlineVariant
                                        isPool -> LocalNexusColors.current.gold
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                                if (disabled) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Lock,
                                            contentDescription = blockedReason ?: "Zajęty",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else if (isPool) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = "W puli gracza",
                                        tint = LocalNexusColors.current.gold,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(14.dp)
                                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.75f), CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = champ.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (blockedReason != null) {
                                Text(
                                    text = blockedReason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalNexusColors.current.redSide,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onClear != null) {
                TextButton(onClick = onClear) {
                    Text("Wyczyść slot", color = LocalNexusColors.current.redSide)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}
