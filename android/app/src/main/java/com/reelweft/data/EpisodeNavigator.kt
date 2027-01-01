package com.reelweft.data

import androidx.compose.runtime.Immutable

@Immutable
data class EpisodeQueue(
    val media: MediaDetails,
    val episodes: List<Episode>,
    val index: Int,
) {
    val current: Episode? get() = episodes.getOrNull(index)
    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index >= 0 && index < episodes.lastIndex
}

object EpisodeNavigator {
    /** Flattens seasons and episodes into their natural viewing order. */
    fun orderedEpisodes(seasons: List<Season>): List<Episode> =
        seasons
            .sortedBy { it.number }
            .flatMap { season ->
                season.episodes
                    .sortedBy { it.number }
                    .map { episode ->
                        if (episode.season == season.number) {
                            episode
                        } else {
                            episode.copy(season = season.number)
                        }
                    }
            }

    fun queueFor(media: MediaDetails, season: Int, episode: Int): EpisodeQueue? {
        if (!media.isSeries) return null
        val ordered = orderedEpisodes(media.seasons)
        val index = ordered.indexOfFirst { it.season == season && it.number == episode }
        if (index < 0) return null
        return EpisodeQueue(media = media, episodes = ordered, index = index)
    }

    fun previous(queue: EpisodeQueue): Episode? = queue.episodes.getOrNull(queue.index - 1)

    fun next(queue: EpisodeQueue): Episode? = queue.episodes.getOrNull(queue.index + 1)

    fun episodeLabel(episode: Episode): String {
        val base = "S${episode.season} E${episode.number}"
        val title = episode.title?.trim()?.takeIf { it.isNotEmpty() }
        return if (title == null) base else "$base · $title"
    }

    /**
     * Keeps the same quality and source when moving between episodes, falling back
     * to the closest available match before selecting the first source.
     */
    fun pickReleaseIndex(releases: List<Release>, preferred: Release?): Int {
        if (releases.isEmpty()) return -1
        if (preferred == null) return 0
        val preferredQuality = preferred.displayQuality.trim()
        val preferredProvider = preferred.provider.trim()

        fun indexOfMatch(predicate: (Release) -> Boolean): Int =
            releases.indexOfFirst(predicate)

        return indexOfMatch {
            it.provider.trim().equals(preferredProvider, ignoreCase = true) &&
                it.displayQuality.trim().equals(preferredQuality, ignoreCase = true) &&
                it.codec.equals(preferred.codec, ignoreCase = true) &&
                it.language.equals(preferred.language, ignoreCase = true)
        }.takeIf { it >= 0 }
            ?: indexOfMatch {
                it.provider.trim().equals(preferredProvider, ignoreCase = true) &&
                    it.displayQuality.trim().equals(preferredQuality, ignoreCase = true) &&
                    it.language.equals(preferred.language, ignoreCase = true)
            }.takeIf { it >= 0 }
            ?: indexOfMatch {
                it.provider.trim().equals(preferredProvider, ignoreCase = true) &&
                    it.displayQuality.trim().equals(preferredQuality, ignoreCase = true)
            }.takeIf { it >= 0 }
            ?: indexOfMatch {
                it.displayQuality.trim().equals(preferredQuality, ignoreCase = true) &&
                    it.language.equals(preferred.language, ignoreCase = true)
            }.takeIf { it >= 0 }
            ?: indexOfMatch {
                it.displayQuality.trim().equals(preferredQuality, ignoreCase = true)
            }.takeIf { it >= 0 }
            ?: indexOfMatch {
                it.provider.trim().equals(preferredProvider, ignoreCase = true)
            }.takeIf { it >= 0 }
            ?: 0
    }

    /** Returns -1 for subtitles turned off, or when the preferred track is unavailable. */
    fun pickCaptionIndex(captions: List<SubtitleOption>, preferredName: String?): Int {
        val name = preferredName?.trim()?.takeIf { it.isNotEmpty() } ?: return -1
        return captions.indexOfFirst { it.name.trim().equals(name, ignoreCase = true) }
    }
}
