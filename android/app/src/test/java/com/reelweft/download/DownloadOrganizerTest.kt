package com.reelweft.download

import com.reelweft.data.Release
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadOrganizerTest {
    private fun item(
        id: String,
        title: String = "Show",
        groupTitle: String? = title,
        season: Int? = null,
        episode: Int? = null,
        createdAt: Long = 1L,
        state: DownloadState = DownloadState.COMPLETED,
        posterUrl: String? = null,
    ) = DownloadItem(
        id = id,
        title = title,
        fileName = "$id.mp4",
        filePath = "/library/$title/$id.mp4",
        posterUrl = posterUrl,
        quality = "1080p",
        releaseJson = "{}",
        downloadUrl = "https://example.test/$id.mp4",
        headers = emptyList(),
        subtitleUrl = null,
        subtitlePath = null,
        state = state,
        createdAt = createdAt,
        groupTitle = groupTitle,
        seasonNumber = season,
        episodeNumber = episode,
    )

    @Test
    fun downloadsGroupByTitleThenSeasonAndSortEpisodes() {
        val groups = groupDownloadsByTitle(
            listOf(
                item("s2e2", season = 2, episode = 2, createdAt = 5L),
                item("s1e2", season = 1, episode = 2, createdAt = 3L),
                item("s1e1", season = 1, episode = 1, createdAt = 4L),
                item("movie", title = "Movie", groupTitle = "Movie", createdAt = 10L),
            ),
        )

        assertEquals(listOf("Movie", "Show"), groups.map { it.title })
        val show = groups.first { it.title == "Show" }
        assertEquals(listOf(1, 2), show.seasons.map { it.seasonNumber })
        assertEquals(listOf("s1e1", "s1e2"), show.seasons.first().items.map { it.id })
        assertEquals(listOf("s2e2"), show.seasons.last().items.map { it.id })
        assertEquals(3, show.itemCount)
        val movie = groups.first { it.title == "Movie" }
        assertNull(movie.seasons.single().seasonNumber)
    }

    @Test
    fun titleGroupCarriesPosterAndCombinesActiveWithCompletedCounts() {
        val groups = groupDownloadsByTitle(
            listOf(
                item("s1e1", posterUrl = null, season = 1, episode = 1, state = DownloadState.COMPLETED),
                item(
                    "s1e2",
                    posterUrl = "https://example.test/show.jpg",
                    season = 1,
                    episode = 2,
                    state = DownloadState.DOWNLOADING,
                ),
                item(
                    "s2e1",
                    posterUrl = "https://example.test/other.jpg",
                    season = 2,
                    episode = 1,
                    state = DownloadState.COMPLETED,
                ),
            ),
        )
        val show = groups.single()
        assertEquals("https://example.test/show.jpg", show.posterUrl)
        assertEquals(3, show.itemCount)
        assertEquals(1, show.activeCount)
        assertEquals(2, show.completedCount)
        assertEquals(listOf(1, 2), show.seasonNumbers)
    }

    @Test
    fun titleGroupWithOnlyActiveDownloadsHasNoCompletedCount() {
        val show = groupDownloadsByTitle(
            listOf(item("queued", state = DownloadState.QUEUED)),
        ).single()
        assertNull(show.posterUrl)
        assertEquals(1, show.activeCount)
        assertEquals(0, show.completedCount)
        assertTrue(show.seasonNumbers.isEmpty())
    }

    @Test
    fun groupTitleFallsBackToTrimmedItemTitle() {
        val groups = groupDownloadsByTitle(
            listOf(item("one", title = "  Trimmed  ", groupTitle = null)),
        )
        assertEquals("Trimmed", groups.single().title)
    }

    @Test
    fun savedFoldersPutTitleFirstAndSeasonBelowIt() {
        assertEquals(listOf("My Show"), DownloadPaths.relativeDirectory("My Show", null))
        assertEquals(
            listOf("My Show", "Season 2"),
            DownloadPaths.relativeDirectory("My Show", 2),
        )
        assertEquals(
            listOf("Bad_ Show", "Season 1"),
            DownloadPaths.relativeDirectory("Bad: Show", 1),
        )
    }

    @Test
    fun episodeFileNamesAlwaysIncludeSeasonEpisodeAndStayInsideTheFolder() {
        val plain = release("Random.1080p.mkv")
        assertEquals(
            "S01E02 - Random.1080p.mp4",
            DownloadPaths.fileNameFor(plain, "Show", 1, 2),
        )
        val marked = release("Show.S01E02.1080p.mkv")
        assertEquals(
            "Show.S01E02.1080p.mp4",
            DownloadPaths.fileNameFor(marked, "Show", 1, 2),
        )
        assertTrue(DownloadPaths.fileNameFor(plain, "Movie").endsWith(".mp4"))
    }

    private fun release(filename: String) = Release(
        provider = "moviebox",
        filename = filename,
        quality = "1080p",
        codec = "h264",
        language = "English",
        sizeBytes = null,
        season = 1,
        episode = 2,
        mirrors = emptyList(),
        resourceId = "resource",
    )
}
