package com.example.model

enum class ArticleCategory(val label: String) {
    DANE("Dane"),
    PODSTAWY("Podstawy"),
    DRAFT("Draft"),
    MECHANIKA("Mechanika"),
    NARZEDZIA("Narzędzia")
}

data class Article(
    val slug: String,
    val title: String,
    val description: String,
    val category: ArticleCategory,
    val updated: String,
    val lead: String,
    val body: String,
    val related: List<String>,
    val ctaLabel: String,
    val ctaRoute: String
)
