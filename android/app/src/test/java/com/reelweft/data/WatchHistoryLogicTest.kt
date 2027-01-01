package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryLogicTest {
    private fun entry(
        key: String,
        mediaId: String = "movie-1",
        positionMs: Long = 60_000L,
        durationMs: Long = 600_000L,
        completed: Boolean = false,
        updatedAt: Long = 1_000L,
        offlineId: String? = null,
        season: Int? = null,
        episode: Int? = null,
    ) = WatchHistoryEntry(
        key = key,
        provider = if (offlineId != null) "offline" else "moviebox",
        mediaId = if (offlineId != null) offlineId else mediaId,
        title = "Title",
        mediaType = if (season != null) "series" else "movie",
        year = "2026",
        posterUrl = null,
        season = season,
        episode = episode,
        episodeTitle = null,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = updatedAt,
        completed = completed,
        releaseJson = null,
        captionName = null,
        sourceLabel = null,
        offlineDownloadId = offlineId,
    )

    @Test
    fun resumeThresholdsSkipStartAndFinishedVideos() {
        assertFalse(shouldResumeWatch(0L, 600_000L))
        assertFalse(shouldResumeWatch(4_999L, 600_000L))
        assertTrue(shouldResumeWatch(5_000L, 600_000L))
        assertTrue(shouldResumeWatch(551_999L, 600_000L))
        assertFalse(shouldResumeWatch(552_000L, 600_000L))
        assertFalse(shouldResumeWatch(590_000L, 600_000L, completed = true))
        assertEquals(0L, resumePositionMs(0L, 600_000L))
        assertEquals(0L, resumePositionMs(552_000L, 600_000L))
        assertEquals(120_000L, resumePositionMs(120_000L, 600_000L))
        assertTrue(isWatchCompleted(552_000L, 600_000L))
        assertFalse(isWatchCompleted(100_000L, 600_000L))
    }

    @Test
    fun continueWatchingKeepsLatestEntryPerTitleAndOfflineItem() {
        val olderEpisode = entry(
            key = "show-s1e1",
            mediaId = "show",
            positionMs = 120_000L,
            updatedAt = 100L,
            season = 1,
            episode = 1,
        )
        val newerEpisode = entry(
            key = "show-s1e2",
            mediaId = "show",
            positionMs = 180_000L,
            updatedAt = 300L,
            season = 1,
            episode = 2,
        )
        val completed = entry(
            key = "done",
            mediaId = "done",
            positionMs = 600_000L,
            completed = true,
            updatedAt = 500L,
        )
        val offline = entry(
            key = "offline:dl1",
            offlineId = "dl1",
            positionMs = 90_000L,
            updatedAt = 200L,
        )
        val items = continueWatchingEntries(listOf(olderEpisode, newerEpisode, completed, offline))
        assertEquals(listOf("show-s1e2", "offline:dl1"), items.map { it.key })
    }

    @Test
    fun trimKeepsNewestAndPrefersInProgressEntries() {
        val entries = (0 until 5).map { index ->
            entry(
                key = "k$index",
                mediaId = "m$index",
                updatedAt = index.toLong(),
                completed = index % 2 == 0,
            )
        }
        val trimmed = trimWatchHistory(entries, limit = 3)
        assertEquals(3, trimmed.size)
        assertTrue(trimmed.any { it.key == "k4" })
        assertTrue(trimmed.any { it.key == "k3" })
        assertTrue(trimmed.any { it.key == "k1" })
        assertFalse(trimmed.any { it.key == "k0" })
    }

    @Test
    fun progressLabelsDescribeState() {
        assertEquals("Watched", watchProgressLabel(entry("a", completed = true)))
        assertEquals("Started", watchProgressLabel(entry("b", positionMs = 2_000L)))
        assertEquals("9 min left", watchProgressLabel(entry("c", positionMs = 60_000L, durationMs = 600_000L)))
    }

    @Test
    fun relativeTimeFormatsRecentActivity() {
        val now = 10_000_000L
        assertEquals("Just now", formatWatchTime(now - 20_000L, now))
        assertEquals("5 min ago", formatWatchTime(now - 5 * 60_000L, now))
        assertEquals("2 h ago", formatWatchTime(now - 2 * 3_600_000L, now))
        assertEquals("3 d ago", formatWatchTime(now - 3 * 86_400_000L, now))
    }
}
