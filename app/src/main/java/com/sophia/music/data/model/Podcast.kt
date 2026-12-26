package com.sophia.music.data.model

/** One episode of a podcast: its audio URL, title, and length. */
data class Episode(
    override val id: String,
    override val title: String,
    /** Direct audio stream URL for this episode. */
    val audioUrl: String,
    val durationMs: Long? = null,
    val pubDate: String? = null,
    override val thumbnail: String? = null,
    val description: String? = null,
) : MusicItem {
    val artistLine: String get() = title
}

/** A podcast with episodes, ready to play through Sophia's player. */
data class Podcast(
    override val id: String,
    override val title: String,
    val author: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val language: String? = null,
    val genre: String? = null,
    val episodes: List<Episode> = emptyList(),
    /** Where the feed came from: "itunes" or "rss". */
    val source: String = "itunes",
    val feedUrl: String? = null,
    override val thumbnail: String? = null,
) : MusicItem {
    val artistLine: String get() = author ?: ""
    val totalDurationMs: Long get() = episodes.sumOf { it.durationMs ?: 0 }
    val episodeCount: Int get() = episodes.size
}

/** Resume position for a podcast: which episode and where in it. */
data class PodcastProgress(
    val podcastId: String,
    val episodeIndex: Int,
    val positionMs: Long,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)
