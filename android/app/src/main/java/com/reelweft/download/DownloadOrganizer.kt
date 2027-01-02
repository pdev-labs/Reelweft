package com.reelweft.download

data class DownloadSeasonGroup(
    val seasonNumber: Int?,
    val items: List<DownloadItem>,
)

data class DownloadTitleGroup(
    val title: String,
    val posterUrl: String? = null,
    val seasons: List<DownloadSeasonGroup>,
) {
    val items: List<DownloadItem>
        get() = seasons.flatMap { it.items }

    val itemCount: Int get() = seasons.sumOf { it.items.size }
    val activeCount: Int get() = items.count { it.state != DownloadState.COMPLETED }
    val completedCount: Int get() = itemCount - activeCount
    val seasonNumbers: List<Int> get() = seasons.mapNotNull { it.seasonNumber }
}

fun downloadGroupTitle(item: DownloadItem): String =
    item.groupTitle?.trim()?.takeIf { it.isNotEmpty() }
        ?: item.title.trim().ifBlank { "Untitled" }

/**
 * Groups saved or active downloads by title, then by season. Episodes inside a
 * season are ordered naturally; movies without a season are newest first.
 */
fun groupDownloadsByTitle(items: List<DownloadItem>): List<DownloadTitleGroup> {
    val byTitle = LinkedHashMap<String, LinkedHashMap<Int?, MutableList<DownloadItem>>>()
    items.forEach { item ->
        val title = downloadGroupTitle(item)
        val season = item.seasonNumber?.takeIf { it > 0 }
        val seasons = byTitle.getOrPut(title) { LinkedHashMap() }
        seasons.getOrPut(season) { mutableListOf() }.add(item)
    }
    return byTitle.map { (title, seasonMap) ->
        val seasons = seasonMap.entries
            .sortedWith(compareBy { it.key ?: Int.MAX_VALUE })
            .map { (season, list) ->
                val sorted = if (season != null) {
                    list.sortedWith(
                        compareBy<DownloadItem> { it.episodeNumber ?: Int.MAX_VALUE }
                            .thenByDescending { it.createdAt },
                    )
                } else {
                    list.sortedByDescending { it.createdAt }
                }
                DownloadSeasonGroup(seasonNumber = season, items = sorted)
            }
        val posterUrl = seasons
            .asSequence()
            .flatMap { it.items.asSequence() }
            .mapNotNull { item -> item.posterUrl?.trim()?.takeIf { it.isNotEmpty() } }
            .firstOrNull()
        DownloadTitleGroup(title = title, posterUrl = posterUrl, seasons = seasons)
    }.sortedByDescending { group ->
        group.seasons.flatMap { it.items }.maxOfOrNull { it.createdAt } ?: 0L
    }
}
