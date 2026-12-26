package com.sophia.music.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A podcast the person has subscribed to. */
@Entity(tableName = "podcasts", indices = [Index("source")])
data class PodcastEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String?,
    val description: String?,
    val coverUrl: String?,
    val language: String?,
    val genre: String?,
    val source: String,
    val feedUrl: String?,
    val episodeCount: Int,
    val totalDurationMs: Long,
    val subscribedAt: Long,
    val deleted: Boolean = false,
    val dirty: Boolean = true,
)

/** One episode of a subscribed podcast. */
@Entity(
    tableName = "podcast_episodes",
    primaryKeys = ["podcastId", "episodeIndex"],
    indices = [Index("podcastId")]
)
data class PodcastEpisodeEntity(
    val podcastId: String,
    val episodeIndex: Int,
    val title: String,
    val audioUrl: String,
    val durationMs: Long?,
    val pubDate: String?,
    val description: String?,
    val addedAt: Long,
)

/** Resume position for a podcast: which episode and where in it. */
@Entity(tableName = "podcast_progress")
data class PodcastProgressEntity(
    @PrimaryKey val podcastId: String,
    val episodeIndex: Int,
    val positionMs: Long,
    val completed: Boolean,
    val updatedAt: Long,
)
