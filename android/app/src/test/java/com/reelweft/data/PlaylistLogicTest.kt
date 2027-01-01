package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlaylistLogicTest {
    private fun item(id: String, title: String = "Title $id", addedAt: Long = 1L) = PlaylistItem(
        provider = "moviebox",
        mediaId = id,
        title = title,
        mediaType = "movie",
        year = "2024",
        posterUrl = null,
        addedAt = addedAt,
    )

    @Test
    fun namesAreTrimmedCollapsedAndCapped() {
        assertEquals("Weekend watch", normalizePlaylistName("  Weekend   watch  "))
        assertEquals("", normalizePlaylistName("   "))
        assertEquals(
            PLAYLIST_NAME_MAX_LENGTH,
            normalizePlaylistName("a".repeat(PLAYLIST_NAME_MAX_LENGTH + 20)).length,
        )
    }

    @Test
    fun addingAppendsAndReplacesDuplicates() {
        val first = item("1")
        val second = item("2")
        val replacement = item("1", "Updated", addedAt = 9L)

        assertEquals(listOf(first, second), playlistItemsWithIncluded(listOf(first), second, true))
        assertEquals(listOf(second, replacement), playlistItemsWithIncluded(listOf(first, second), replacement, true))
    }

    @Test
    fun removingDropsOnlyMatchingItem() {
        val first = item("1")
        val second = item("2")
        assertEquals(listOf(second), playlistItemsWithIncluded(listOf(first, second), first, false))
        assertEquals(listOf(first, second), playlistItemsWithIncluded(listOf(first, second), item("3"), false))
    }

    @Test
    fun playlistItemRoundTripKeepsCatalogIdentity() {
        val media = MediaDetails(
            id = MediaId("moviebox", "abc"),
            title = "Example",
            mediaType = "series",
            year = "2025",
            description = null,
            tagline = null,
            imdbRating = null,
            stars = null,
            posterUrl = "https://example.test/poster.jpg",
            duration = null,
            genres = emptyList(),
            seasons = emptyList(),
            dubs = emptyList(),
        )
        val playlistItem = PlaylistItem.fromMedia(media, addedAt = 42L)
        assertEquals("moviebox:abc", playlistItem.key)
        assertEquals("moviebox", playlistItem.toCatalogItem().id.provider)
        assertEquals("abc", playlistItem.toCatalogItem().id.value)
        assertEquals("series", playlistItem.mediaType)
        assertFalse(playlistItem.title.isBlank())
    }
}
