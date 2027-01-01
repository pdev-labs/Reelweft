package com.reelweft.data

private val RECOMMENDATION_WHITESPACE = Regex("\\s+")

fun normalizeRecommendationTitle(title: String): String =
    title.trim().lowercase().replace(RECOMMENDATION_WHITESPACE, " ")

fun selectPlayerRecommendations(
    results: List<CatalogItem>,
    currentProvider: String?,
    currentMediaId: String?,
    currentTitle: String,
    limit: Int = 18,
): List<CatalogItem> {
    if (limit <= 0) return emptyList()
    val currentTitleKey = normalizeRecommendationTitle(currentTitle)
    return results.asSequence()
        .filterNot { item ->
            currentProvider != null &&
                currentMediaId != null &&
                item.id.provider == currentProvider &&
                item.id.value == currentMediaId
        }
        .filterNot { item ->
            currentTitleKey.isNotEmpty() && normalizeRecommendationTitle(item.title) == currentTitleKey
        }
        .distinctBy { "${it.id.provider}:${it.id.value}" }
        .take(limit)
        .toList()
}
