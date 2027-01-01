package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeNavigatorTest {
    @Test
    fun orderedEpisodesSortsSeasonsAndEpisodesAndSkipsEmptySeasons() {
        val ordered = EpisodeNavigator.orderedEpisodes(
            listOf(
                Season(2, listOf(Episode(2, 2, "Second"), Episode(2, 1, "First"))),
                Season(3, emptyList()),
                Season(1, listOf(Episode(0, 1, "Pilot"))),
            ),
        )

        assertEquals(
            listOf("1:1", "2:1", "2:2"),
            ordered.map { "${it.season}:${it.number}" },
        )
    }

    @Test
    fun queueCrossesSeasonBoundaryAndStopsAtSeriesEnds() {
        val media = series(
            Season(1, listOf(Episode(1, 1, "Pilot"), Episode(1, 2, "Finale"))),
            Season(2, listOf(Episode(2, 1, "Return"))),
        )

        val seasonOneFinale = EpisodeNavigator.queueFor(media, 1, 2)
        assertNotNull(seasonOneFinale)
        seasonOneFinale!!
        assertTrue(seasonOneFinale.hasPrevious)
        assertTrue(seasonOneFinale.hasNext)
        assertEquals(1, EpisodeNavigator.previous(seasonOneFinale)?.number ?: -1)
        assertEquals(2, EpisodeNavigator.next(seasonOneFinale)?.season ?: -1)
        assertEquals(1, EpisodeNavigator.next(seasonOneFinale)?.number ?: -1)

        val seasonTwoPremiere = EpisodeNavigator.queueFor(media, 2, 1)!!
        assertTrue(seasonTwoPremiere.hasPrevious)
        assertFalse(seasonTwoPremiere.hasNext)
        assertNull(EpisodeNavigator.next(seasonTwoPremiere))
        assertEquals(1, EpisodeNavigator.previous(seasonTwoPremiere)?.season ?: -1)
        assertEquals(2, EpisodeNavigator.previous(seasonTwoPremiere)?.number ?: -1)

        val pilot = EpisodeNavigator.queueFor(media, 1, 1)!!
        assertFalse(pilot.hasPrevious)
        assertTrue(pilot.hasNext)
        assertNull(EpisodeNavigator.previous(pilot))
    }

    @Test
    fun queueIsUnavailableForMoviesOrUnknownEpisodes() {
        assertNull(EpisodeNavigator.queueFor(series(Season(1, listOf(Episode(1, 1, null)))), 1, 9))
        val movie = MediaDetails(
            id = MediaId("moviebox", "movie"),
            title = "Movie",
            mediaType = "movie",
            year = null,
            description = null,
            tagline = null,
            imdbRating = null,
            stars = null,
            posterUrl = null,
            duration = null,
            genres = emptyList(),
            seasons = emptyList(),
            dubs = emptyList(),
        )
        assertNull(EpisodeNavigator.queueFor(movie, 0, 0))
    }

    @Test
    fun episodeLabelIncludesOptionalTitle() {
        assertEquals("S1 E2 · The Long Night", EpisodeNavigator.episodeLabel(Episode(1, 2, " The Long Night ")))
        assertEquals("S2 E10", EpisodeNavigator.episodeLabel(Episode(2, 10, "   ")))
        assertEquals("S0 E1", EpisodeNavigator.episodeLabel(Episode(0, 1, null)))
    }

    @Test
    fun pickReleaseIndexPrefersMatchingQualitySourceCodecAndLanguage() {
        val preferred = release(provider = "moviebox", quality = "1080p", codec = "h264", language = "English")
        val releases = listOf(
            release(provider = "moviebox", quality = "720p", codec = "h264", language = "English"),
            release(provider = "moviebox", quality = "1080p", codec = "h264", language = "Spanish"),
            release(provider = "moviebox", quality = "1080p", codec = "h264", language = "English"),
        )

        assertEquals(2, EpisodeNavigator.pickReleaseIndex(releases, preferred))
        assertEquals(1, EpisodeNavigator.pickReleaseIndex(releases.take(2), preferred))
        assertEquals(0, EpisodeNavigator.pickReleaseIndex(releases.take(1), preferred))
    }

    @Test
    fun pickReleaseIndexFallsBackGracefully() {
        val preferred = release(provider = "moviebox", quality = "1080p", codec = "h265", language = "English")
        val otherProvider = release(provider = "other", quality = "1080p", codec = "h264", language = "English")
        val matchingProvider = release(provider = "moviebox", quality = "480p", codec = "h264", language = "English")

        assertEquals(0, EpisodeNavigator.pickReleaseIndex(listOf(otherProvider, matchingProvider), preferred))
        assertEquals(0, EpisodeNavigator.pickReleaseIndex(listOf(otherProvider), preferred))
        assertEquals(0, EpisodeNavigator.pickReleaseIndex(listOf(matchingProvider), null))
        assertEquals(-1, EpisodeNavigator.pickReleaseIndex(emptyList(), preferred))
    }

    @Test
    fun pickCaptionIndexMatchesNameIgnoringCaseAndTreatsOffAsNone() {
        val captions = listOf(
            SubtitleOption("English SDH", "https://example.test/en-sdh.vtt"),
            SubtitleOption("English", "https://example.test/en.vtt"),
            SubtitleOption("French", "https://example.test/fr.vtt"),
        )

        assertEquals(1, EpisodeNavigator.pickCaptionIndex(captions, " english "))
        assertEquals(2, EpisodeNavigator.pickCaptionIndex(captions, "FRENCH"))
        assertEquals(-1, EpisodeNavigator.pickCaptionIndex(captions, null))
        assertEquals(-1, EpisodeNavigator.pickCaptionIndex(captions, "German"))
    }

    private fun series(vararg seasons: Season): MediaDetails = MediaDetails(
        id = MediaId("moviebox", "show"),
        title = "Show",
        mediaType = "series",
        year = "2024",
        description = null,
        tagline = null,
        imdbRating = null,
        stars = null,
        posterUrl = null,
        duration = null,
        genres = emptyList(),
        seasons = seasons.toList(),
        dubs = emptyList(),
    )

    private fun release(
        provider: String,
        quality: String,
        codec: String,
        language: String,
    ): Release = Release(
        provider = provider,
        filename = "episode.mp4",
        quality = quality,
        codec = codec,
        language = language,
        sizeBytes = null,
        season = 1,
        episode = 1,
        mirrors = emptyList(),
        resourceId = "resource",
    )
}
