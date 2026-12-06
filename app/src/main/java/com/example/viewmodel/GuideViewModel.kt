package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.static.GuideArticlesRepository
import com.example.model.Article
import com.example.model.ArticleCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GuideUiState(
    val selectedCategory: ArticleCategory? = null,
    val searchQuery: String = "",
    val articles: List<Article> = GuideArticlesRepository.allArticles
)

class GuideViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GuideUiState())
    val uiState: StateFlow<GuideUiState> = _uiState.asStateFlow()

    fun selectCategory(category: ArticleCategory?) {
        _uiState.update { st ->
            val next = if (st.selectedCategory == category) null else category
            st.copy(
                selectedCategory = next,
                articles = GuideArticlesRepository.filterBy(next, st.searchQuery)
            )
        }
    }

    fun updateSearch(query: String) {
        _uiState.update { st ->
            st.copy(
                searchQuery = query,
                articles = GuideArticlesRepository.filterBy(st.selectedCategory, query)
            )
        }
    }
}
