package com.sophia.music.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PodcastDao {
    @Query("SELECT * FROM podcasts WHERE id = :id")
    suspend fun get(id: String): PodcastEntity?

    @Query("SELECT * FROM podcasts WHERE deleted = 0 ORDER BY subscribedAt DESC")
    fun all(): Flow<List<PodcastEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM podcasts WHERE id = :id AND deleted = 0)")
    fun isSubscribed(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(podcast: PodcastEntity)

    @Query("UPDATE podcasts SET deleted = 1, dirty = 1, subscribedAt = :now WHERE id = :id")
    suspend fun unsubscribe(id: String, now: Long)

    @Query("SELECT * FROM podcasts WHERE dirty = 1")
    suspend fun dirty(): List<PodcastEntity>

    @Query("UPDATE podcasts SET dirty = 0 WHERE id = :id AND subscribedAt <= :upTo")
    suspend fun podcastSent(id: String, upTo: Long)

    @Query("SELECT * FROM podcast_episodes WHERE podcastId = :podcastId ORDER BY episodeIndex")
    fun episodes(podcastId: String): Flow<List<PodcastEpisodeEntity>>

    @Query("SELECT * FROM podcast_episodes WHERE podcastId = :podcastId AND episodeIndex = :index")
    suspend fun episode(podcastId: String, index: Int): PodcastEpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<PodcastEpisodeEntity>)
}

@Dao
interface PodcastProgressDao {
    @Query("SELECT * FROM podcast_progress WHERE podcastId = :id")
    suspend fun get(id: String): PodcastProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(progress: PodcastProgressEntity)

    @Query("SELECT * FROM podcast_progress")
    fun all(): Flow<List<PodcastProgressEntity>>
}
