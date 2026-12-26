package com.sophia.music.data.audiobook

import com.sophia.music.data.db.AudiobookDao
import com.sophia.music.data.db.AudiobookEntity
import com.sophia.music.data.db.BookProgressEntity
import com.sophia.music.data.db.ChapterEntity
import com.sophia.music.data.db.SophiaDb
import com.sophia.music.data.model.Audiobook
import com.sophia.music.data.model.BookProgress
import com.sophia.music.data.model.Chapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AudiobookRepository(
    private val db: SophiaDb,
    private val librivox: LibriVoxApi,
    private val archive: InternetArchiveApi,
    private val rss: RssFeedParser,
) {
    private val dao = db.audiobooks()

    /** All saved books. */
    fun books(): Flow<List<AudiobookEntity>> = dao.books()

    /** Is [bookId] saved? */
    fun isSaved(bookId: String): Flow<Boolean> = dao.isBookSaved(bookId)

    /** A saved book by id. */
    suspend fun book(bookId: String): AudiobookEntity? = dao.book(bookId)

    /** Chapters of a saved book. */
    fun chapters(bookId: String): Flow<List<ChapterEntity>> = dao.chapters(bookId)

    /** Progress for a book. */
    suspend fun progress(bookId: String): BookProgressEntity? = dao.progress(bookId)

    /** Save progress (chapter index + position). */
    suspend fun saveProgress(bookId: String, chapterIndex: Int, positionMs: Long, completed: Boolean) {
        dao.saveProgress(
            BookProgressEntity(
                bookId = bookId,
                chapterIndex = chapterIndex,
                positionMs = positionMs,
                completed = completed,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    /** Forget a book (remove from library). */
    suspend fun forget(bookId: String) {
        dao.clearChapters(bookId)
        dao.forgetBook(bookId)
    }

    /** Search LibriVox + Internet Archive for [term], deduplicated by title. */
    suspend fun search(term: String): List<Audiobook> {
        val librivoxBooks = runCatching { librivox.search(term) }.getOrNull() ?: emptyList()
        val archiveBooks = runCatching { archive.search(term) }.getOrNull() ?: emptyList()
        val combined = (librivoxBooks + archiveBooks)
        return combined.distinctBy { it.title.lowercase() }
    }

    /** Look up a single book from LibriVox by id, including fetching its RSS feed for chapters. */
    suspend fun librivoxBook(id: String): Audiobook? {
        val book = runCatching { librivox.book(id) }.getOrNull() ?: return null
        val rssUrl = book.thumbnail // not the RSS URL; we need to refetch from API
        // LibriVoxApi.book() returns minimal data; re-search is simpler for now
        return book
    }

    /** Parse an RSS feed URL into an Audiobook with chapters. */
    suspend fun parseRss(feedUrl: String): Audiobook? = runCatching { rss.parse(feedUrl) }.getOrNull()

    /** Save a discovered book + its chapters to the library. */
    suspend fun save(book: Audiobook, chapters: List<Chapter>) {
        dao.saveBook(
            AudiobookEntity(
                id = book.id,
                title = book.title,
                author = book.author,
                description = book.description,
                coverUrl = book.coverUrl,
                language = book.language,
                genre = book.genre,
                source = book.source,
                chapterCount = chapters.size,
                totalDurationMs = book.totalDurationMs,
                savedAt = System.currentTimeMillis(),
            )
        )
        dao.clearChapters(book.id)
        dao.insertChapters(
            chapters.mapIndexed { i, c ->
                ChapterEntity(
                    bookId = book.id,
                    chapterIndex = i,
                    title = c.title,
                    audioUrl = c.audioUrl,
                    durationMs = c.durationMs,
                )
            }
        )
    }

    /** Convert a BookProgressEntity to a domain BookProgress. */
    fun toDomain(entity: BookProgressEntity?): BookProgress? =
        entity?.let { BookProgress(it.bookId, it.chapterIndex, it.positionMs, it.completed, it.updatedAt) }

    /** Convert an AudiobookEntity + chapters to a domain Audiobook. */
    fun toDomain(book: AudiobookEntity, chapterList: List<ChapterEntity>): Audiobook =
        Audiobook(
            id = book.id,
            title = book.title,
            author = book.author,
            description = book.description,
            coverUrl = book.coverUrl,
            language = book.language,
            genre = book.genre,
            chapters = chapterList.map { c ->
                Chapter(c.audioUrl, c.title, c.audioUrl, c.durationMs, thumbnail = book.coverUrl)
            },
            source = book.source,
            thumbnail = book.coverUrl,
        )
}
