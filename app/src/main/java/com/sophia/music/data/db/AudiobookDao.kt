package com.sophia.music.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AudiobookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBook(book: AudiobookEntity)

    @Query("SELECT * FROM audiobooks WHERE deleted = 0 ORDER BY savedAt DESC")
    fun books(): Flow<List<AudiobookEntity>>

    @Query("SELECT * FROM audiobooks WHERE id = :id")
    suspend fun book(id: String): AudiobookEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM audiobooks WHERE id = :id AND deleted = 0)")
    fun isBookSaved(id: String): Flow<Boolean>

    @Query("UPDATE audiobooks SET deleted = 1, dirty = 1 WHERE id = :id")
    suspend fun forgetBook(id: String)

    @Query("SELECT * FROM audiobook_chapters WHERE bookId = :bookId ORDER BY chapterIndex")
    fun chapters(bookId: String): Flow<List<ChapterEntity>>

    @Insert
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM audiobook_chapters WHERE bookId = :bookId")
    suspend fun clearChapters(bookId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProgress(progress: BookProgressEntity)

    @Query("SELECT * FROM audiobook_progress WHERE bookId = :bookId")
    suspend fun progress(bookId: String): BookProgressEntity?
}
