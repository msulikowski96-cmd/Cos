package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Article
import com.example.model.ArticleCategory
import com.example.ui.components.NexusCard
import com.example.ui.theme.LocalNexusColors
import com.example.viewmodel.GuideUiState

@Composable
fun GuideScreen(
    state: GuideUiState,
    onSelectCategory: (ArticleCategory?) -> Unit,
    onUpdateSearch: (String) -> Unit,
    onOpenArticle: (String) -> Unit
) {
    val colors = LocalNexusColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusCard(borderColor = colors.gold.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = colors.goldBright)
                    Text("PORADNIK I BAZA WIEDZY EUW", style = MaterialTheme.typography.headlineSmall, color = colors.goldBright)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "17 autorskich opracowań: twarde mediany EUW, teoria draftu, zarządzanie falami, cele i metryki",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onUpdateSearch,
                    placeholder = { Text("Szukaj poradnika lub hasła (np. CS, fala, draft)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("guide_search_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Wszystkie") },
                        modifier = Modifier.testTag("guide_cat_all")
                    )
                    ArticleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("guide_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (state.articles.isEmpty()) {
            item {
                NexusCard {
                    Text("Brak artykułów pasujących do filtra.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            items(state.articles, key = { it.slug }) { article ->
                ArticleListCard(
                    article = article,
                    onClick = { onOpenArticle(article.slug) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ArticleListCard(
    article: Article,
    onClick: () -> Unit
) {
    val colors = LocalNexusColors.current
    NexusCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("article_card_${article.slug}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = article.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.gold
                    )
                    Text(
                        text = "• ${article.updated}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = article.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Czytaj ${article.title}",
                tint = colors.gold
            )
        }
    }
}
