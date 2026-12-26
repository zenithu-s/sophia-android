package com.sophia.music.data.podcast

import com.sophia.music.data.db.PodcastDao
import com.sophia.music.data.db.PodcastEntity
import com.sophia.music.data.db.PodcastEpisodeEntity
import com.sophia.music.data.db.PodcastProgressDao
import com.sophia.music.data.db.PodcastProgressEntity
import com.sophia.music.data.db.SophiaDb
import com.sophia.music.data.model.Episode
import com.sophia.music.data.model.Podcast
import com.sophia.music.data.model.PodcastProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PodcastRepository(
    private val db: SophiaDb,
    private val itunes: iTunesApi,
    private val rss: PodcastRssParser,
) {
    private val dao = db.podcasts()
    private val progressDao = db.podcastProgress()

    /** All subscribed podcasts. */
    fun podcasts(): Flow<List<PodcastEntity>> = dao.all()

    /** Is [podcastId] subscribed? */
    fun isSubscribed(podcastId: String): Flow<Boolean> = dao.isSubscribed(podcastId)

    /** A subscribed podcast by id. */
    suspend fun podcast(podcastId: String): PodcastEntity? = dao.get(podcastId)

    /** Episodes of a subscribed podcast. */
    fun episodes(podcastId: String): Flow<List<PodcastEpisodeEntity>> = dao.episodes(podcastId)

    /** Progress for a podcast. */
    suspend fun progress(podcastId: String): PodcastProgressEntity? = progressDao.get(podcastId)

    /** Save progress (episode index + position). */
    suspend fun saveProgress(podcastId: String, episodeIndex: Int, positionMs: Long, completed: Boolean) {
        progressDao.put(
            PodcastProgressEntity(
                podcastId = podcastId,
                episodeIndex = episodeIndex,
                positionMs = positionMs,
                completed = completed,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    /** Forget a podcast (remove from library). */
    suspend fun forget(podcastId: String) {
        dao.unsubscribe(podcastId, System.currentTimeMillis())
    }

    /** Search iTunes for [term]. */
    suspend fun search(term: String): List<Podcast> =
        runCatching { itunes.search(term) }.getOrNull() ?: emptyList()

    /** Look up a single podcast from iTunes by id. */
    suspend fun itunesPodcast(id: String): Podcast? = runCatching { itunes.lookup(id) }.getOrNull()

    /** Parse an RSS feed URL into a Podcast with episodes. */
    suspend fun parseRss(feedUrl: String, xml: String): Podcast? = runCatching {
        val parsed = rss.parse(xml)
        Podcast(
            id = feedUrl.hashCode().toString(),
            title = parsed.title,
            author = parsed.author,
            description = parsed.description,
            coverUrl = parsed.coverUrl,
            language = parsed.language,
            genre = parsed.genre,
            source = "rss",
            feedUrl = feedUrl,
            thumbnail = parsed.coverUrl,
        )
    }.getOrNull()

    /** Save a discovered podcast + its episodes to the library. */
    suspend fun save(podcast: Podcast, episodes: List<Episode>) {
        dao.save(
            PodcastEntity(
                id = podcast.id,
                title = podcast.title,
                author = podcast.author,
                description = podcast.description,
                coverUrl = podcast.coverUrl,
                language = podcast.language,
                genre = podcast.genre,
                source = podcast.source,
                feedUrl = podcast.feedUrl,
                episodeCount = episodes.size,
                totalDurationMs = podcast.totalDurationMs,
                subscribedAt = System.currentTimeMillis(),
            )
        )
        dao.insertEpisodes(
            episodes.mapIndexed { i, e ->
                PodcastEpisodeEntity(
                    podcastId = podcast.id,
                    episodeIndex = i,
                    title = e.title,
                    audioUrl = e.audioUrl,
                    durationMs = e.durationMs,
                    pubDate = e.pubDate,
                    description = e.description,
                    addedAt = System.currentTimeMillis(),
                )
            }
        )
    }

    /** Convert a PodcastProgressEntity to a domain PodcastProgress. */
    fun toDomain(entity: PodcastProgressEntity?): PodcastProgress? =
        entity?.let { PodcastProgress(it.podcastId, it.episodeIndex, it.positionMs, it.completed, it.updatedAt) }

    /** Convert a PodcastEntity + episodes to a domain Podcast. */
    fun toDomain(podcast: PodcastEntity, episodeList: List<PodcastEpisodeEntity>): Podcast =
        Podcast(
            id = podcast.id,
            title = podcast.title,
            author = podcast.author,
            description = podcast.description,
            coverUrl = podcast.coverUrl,
            language = podcast.language,
            genre = podcast.genre,
            episodes = episodeList.map { e ->
                Episode(e.audioUrl, e.title, e.audioUrl, e.durationMs, e.pubDate, thumbnail = podcast.coverUrl, description = e.description)
            },
            source = podcast.source,
            feedUrl = podcast.feedUrl,
            thumbnail = podcast.coverUrl,
        )
}
