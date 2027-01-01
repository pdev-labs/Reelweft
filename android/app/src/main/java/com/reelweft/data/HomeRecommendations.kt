package com.reelweft.data

import androidx.compose.runtime.Immutable

private val HOME_RECOMMENDATION_WHITESPACE = Regex("\\s+")

@Immutable
data class RecommendationSeed(
    val query: String,
    val provider: String?,
    val mediaId: String?,
    val reason: String,
)

@Immutable
data class HomeRecommendationRow(
    val key: String,
    val title: String,
    val items: List<CatalogItem>,
)

private fun cleanSeedQuery(raw: String): String =
    raw.trim().replace(HOME_RECOMMENDATION_WHITESPACE, " ")

/**
 * Builds a small list of search seeds from the user's on-device consumption:
 * recent watch history first, then watchlist saves and playlist additions.
 * Offline history still contributes a title seed, but its synthetic provider
 * is never sent to a provider search.
 */
fun selectHomeRecommendationSeeds(
    history: List<WatchHistoryEntry>,
    watchlist: List<WatchlistItem>,
    playlists: List<Playlist>,
    limit: Int = 3,
): List<RecommendationSeed> {
    if (limit <= 0) return emptyList()
    val seeds = ArrayList<RecommendationSeed>(limit)
    val seen = HashSet<String>()

    fun add(query: String, provider: String?, mediaId: String?, reason: String) {
        if (seeds.size >= limit) return
        val clean = cleanSeedQuery(query)
        if (clean.isEmpty()) return
        val key = normalizeRecommendationTitle(clean)
        if (!seen.add(key)) return
        val searchable = !provider.isNullOrBlank() &&
            !mediaId.isNullOrBlank() &&
            provider != "offline"
        seeds += RecommendationSeed(
            query = clean,
            provider = if (searchable) provider else null,
            mediaId = if (searchable) mediaId else null,
            reason = reason,
        )
    }

    history.sortedByDescending { it.updatedAt }.forEach { entry ->
        add(entry.title, entry.provider, entry.mediaId, "Because you watched")
    }
    if (seeds.size < limit) {
        watchlist.sortedByDescending { it.addedAt }.forEach { item ->
            add(item.title, item.provider, item.mediaId, "More like")
        }
    }
    if (seeds.size < limit) {
        playlists.sortedByDescending { it.updatedAt }.forEach { playlist ->
            playlist.items.sortedByDescending { it.addedAt }.forEach { item ->
                add(item.title, item.provider, item.mediaId, "Inspired by")
            }
        }
    }
    return seeds
}

fun consumedMediaKeys(
    history: List<WatchHistoryEntry>,
    watchlist: List<WatchlistItem>,
    playlists: List<Playlist>,
): Set<String> {
    val keys = HashSet<String>()
    history.forEach { if (it.provider != "offline") keys += "${it.provider}:${it.mediaId}" }
    watchlist.forEach { keys += "${it.provider}:${it.mediaId}" }
    playlists.forEach { playlist ->
        playlist.items.forEach { keys += "${it.provider}:${it.mediaId}" }
    }
    return keys
}

fun selectHomeRecommendations(
    results: List<CatalogItem>,
    seed: RecommendationSeed,
    excludedKeys: Set<String>,
    limit: Int = 12,
): List<CatalogItem> {
    if (limit <= 0) return emptyList()
    val seedTitle = normalizeRecommendationTitle(seed.query)
    return results.asSequence()
        .filterNot { item -> "${item.id.provider}:${item.id.value}" in excludedKeys }
        .filterNot { item -> normalizeRecommendationTitle(item.title) == seedTitle }
        .filterNot { item ->
            seed.provider != null &&
                seed.mediaId != null &&
                item.id.provider == seed.provider &&
                item.id.value == seed.mediaId
        }
        .distinctBy { "${it.id.provider}:${it.id.value}" }
        .take(limit)
        .toList()
}
