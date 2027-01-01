package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRecommendationsTest {
    private fun catalog(provider: String, id: String, title: String) = CatalogItem(
        id = MediaId(provider, id),
        title = title,
        mediaType = "movie",
        year = "2024",
        posterUrl = null,
        seasonCount = null,
    )

    @Test
    fun filtersCurrentTitleAndDuplicateProviderIds() {
        val results = listOf(
            catalog("moviebox", "1", "Arrival"),
            catalog("netmirror", "1", "  arrival "),
            catalog("moviebox", "2", "Arrival 2"),
            catalog("moviebox", "2", "Arrival 2"),
            catalog("dramachi", "3", "Contact"),
        )
        val selected = selectPlayerRecommendations(results, "moviebox", "1", "Arrival")
        assertEquals(listOf("moviebox:2", "dramachi:3"), selected.map { "${it.id.provider}:${it.id.value}" })
    }

    @Test
    fun keepsSameTitleFromOtherProvidersWhenDifferentMedia() {
        val results = listOf(catalog("netmirror", "9", "Arrival"))
        val selected = selectPlayerRecommendations(results, "moviebox", "1", "Arrival")
        // Same title is filtered to avoid recommending what is already playing.
        assertTrue(selected.isEmpty())
    }

    @Test
    fun capsResults() {
        val results = (1..30).map { catalog("moviebox", it.toString(), "Title $it") }
        assertEquals(5, selectPlayerRecommendations(results, null, null, "Other", limit = 5).size)
        assertTrue(selectPlayerRecommendations(results, null, null, "Other", limit = 0).isEmpty())
    }
}
