package com.example.data.static

import com.example.model.Article
import com.example.model.ArticleCategory

object GuideArticlesRepository {

    val allArticles: List<Article> by lazy {
        GuideArticlesData.ARTICLES +
            GuideArticlesTheory.ARTICLES +
            GuideArticlesPractice.ARTICLES
    }

    fun bySlug(slug: String): Article? =
        allArticles.firstOrNull { it.slug == slug }

    fun filterBy(category: ArticleCategory?, query: String): List<Article> {
        val q = query.trim().lowercase()
        return allArticles.filter { article ->
            val catMatch = category == null || article.category == category
            val queryMatch = q.isEmpty() ||
                article.title.lowercase().contains(q) ||
                article.description.lowercase().contains(q) ||
                article.lead.lowercase().contains(q)
            catMatch && queryMatch
        }
    }
}
