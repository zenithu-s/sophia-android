package com.sophia.music.data.model

/** One chapter of an audiobook: its audio URL, title, and length. */
data class Chapter(
    override val id: String,
    override val title: String,
    /** Direct audio stream URL for this chapter. */
    val audioUrl: String,
    val durationMs: Long? = null,
    override val thumbnail: String? = null,
) : MusicItem {
    val artistLine: String get() = title
}

/** A public-domain audiobook with chapters, ready to play through Sophia's player. */
data class Audiobook(
    override val id: String,
    override val title: String,
    val author: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val language: String? = null,
    val genre: String? = null,
    val chapters: List<Chapter> = emptyList(),
    /** Where the chapters came from: "librivox", "archive", or "rss". */
    val source: String = "librivox",
    override val thumbnail: String? = null,
) : MusicItem {
    val artistLine: String get() = author ?: ""
    val totalDurationMs: Long get() = chapters.sumOf { it.durationMs ?: 0 }
    val chapterCount: Int get() = chapters.size
}

/** Resume position for a book: which chapter and where in it. */
data class BookProgress(
    val bookId: String,
    val chapterIndex: Int,
    val positionMs: Long,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)
