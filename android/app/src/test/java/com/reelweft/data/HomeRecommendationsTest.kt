package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRecommendationsTest {
    private fun history(
        provider: String,
        id: String,
        title: String,
        updatedAt: Long = 1L,
    ) = WatchHistoryEntry(
        key = "$provider:$id",
        provider = provider,
        mediaId = id,
        title = title,
        mediaType = "movie",
        year = "2024",
        posterUrl = null,
        season = null,
        episode = null,
        episodeTitle = null,
        positionMs = 60_000L,
        durationMs = 600_000L,
        updatedAt = updatedAt,
        completed = false,
        releaseJson = null,
        captionName = null,
        sourceLabel = null,
        offlineDownloadId = if (provider == "offline") id else null,
    )

    private fun catalog(provider: String, id: String, title: String) = CatalogItem(
        id = MediaId(provider, id),
        title = title,
        mediaType = "movie",
        year = "2024",
        posterUrl = null,
        seasonCount = null,
    )

    @Test
    fun seedsPreferRecentHistoryAndHandleOfflineTitles() {
        val seeds = selectHomeRecommendationSeeds(
            history = listOf(
                history("moviebox", "1", "Arrival", updatedAt = 10L),
                history("offline", "dl1", "Dune", updatedAt = 20L),
                history("moviebox", "1", "Arrival", updatedAt = 30L),
            ),
            watchlist = listOf(
                WatchlistItem("netmirror", "7", "Contact", "movie", "1997", null, 1L),
            ),
            playlists = emptyList(),
        )
        assertEquals(listOf("Arrival", "Dune", "Contact"), seeds.map { it.query })
        assertEquals("moviebox", seeds.first().provider)
        assertEquals(null, seeds[1].provider)
        assertEquals("More like", seeds[2].reason)
    }

    @Test
    fun seedsUsePlaylistsWhenHistoryAndWatchlistAreEmpty() {
        val playlist = Playlist(
            id = "p1",
            name = "Friday",
            createdAt = 1L,
            updatedAt = 2L,
            items = listOf(
                PlaylistItem("dramachi", "9", "Dark", "series", "2017", null, 1L),
            ),
        )
        val seeds = selectHomeRecommendationSeeds(emptyList(), emptyList(), listOf(playlist))
        assertEquals(1, seeds.size)
        assertEquals("Dark", seeds.first().query)
        assertEquals("Inspired by", seeds.first().reason)
    }

    @Test
    fun filtersConsumedTitlesAndDeduplicatesResults() {
        val seed = RecommendationSeed("Arrival", "moviebox", "1", "Because you watched")
        val results = listOf(
            catalog("moviebox", "1", "Arrival"),
            catalog("netmirror", "1", "Arrival"),
            catalog("moviebox", "2", "Arrival 2"),
            catalog("moviebox", "2", "Arrival 2"),
            catalog("dramachi", "3", "Contact"),
            catalog("netmirror", "4", "Dune"),
        )
        val selected = selectHomeRecommendations(
            results = results,
            seed = seed,
            excludedKeys = setOf("netmirror:4"),
        )
        assertEquals(listOf("moviebox:2", "dramachi:3"), selected.map { "${it.id.provider}:${it.id.value}" })
        assertTrue(selectHomeRecommendations(results, seed, emptySet(), limit = 0).isEmpty())
    }
}
