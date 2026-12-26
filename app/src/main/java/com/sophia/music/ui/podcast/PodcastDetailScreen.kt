package com.sophia.music.ui.podcast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.sophia.music.R
import com.sophia.music.data.db.PodcastEntity
import com.sophia.music.data.db.PodcastEpisodeEntity
import com.sophia.music.data.model.Episode
import com.sophia.music.data.model.Podcast
import com.sophia.music.graph
import com.sophia.music.ui.LocalNav
import com.sophia.music.ui.Nav
import com.sophia.music.ui.components.Page
import com.sophia.music.ui.components.PageTitle
import com.sophia.music.ui.components.SectionHeader
import com.sophia.music.ui.theme.Sophia
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sophia.music.ui.components.Cover

/** Podcast detail: cover, description, and episode list. Tap an episode to play it. */
@Composable
fun PodcastDetailScreen(podcastId: String) {
    val graph = LocalContext.current.graph
    val nav = LocalNav.current
    val entityState = remember { mutableStateOf<PodcastEntity?>(null) }
    val episodes by graph.podcasts.episodes(podcastId).collectAsState(emptyList<PodcastEpisodeEntity>())

    LaunchedEffect(podcastId) {
        entityState.value = graph.podcasts.podcast(podcastId)
    }

    val podcast = entityState.value?.let { graph.podcasts.toDomain(it, episodes) } ?: return

    Page {
        Column(Modifier.fillMaxWidth()) {
            Cover(podcast.coverUrl, modifier = Modifier.width(112.dp).height(112.dp).clip(CircleShape))
            Spacer(Modifier.height(16.dp))
            Text(
                text = podcast.title,
                style = androidx.compose.material3.MaterialTheme.typography.displayMedium,
                color = Sophia.fg0,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = podcast.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.podcast_unknown_author),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = Sophia.fg2,
            )
            Spacer(Modifier.height(16.dp))
            if (podcast.description != null && podcast.description.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.podcast_description))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = podcast.description,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = Sophia.fg1,
                    maxLines = 4,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
            }
            SectionHeader(title = stringResource(R.string.podcast_episodes))
            if (episodes.isEmpty()) {
                Text(text = stringResource(R.string.podcast_no_episodes), color = Sophia.fg2)
            } else {
                LazyColumn {
                    itemsIndexed(episodes, key = { _, e -> "${podcastId}_${e.episodeIndex}" }) { _, ep -> EpisodeRow(ep, nav) }
                }
            }
        }
    }
}

/** One episode: title + duration, taps to play. */
@Composable
private fun EpisodeRow(episode: com.sophia.music.data.db.PodcastEpisodeEntity, nav: Nav) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { /* play episode */ },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = episode.title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = Sophia.fg0,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = episode.durationMs?.let { ms ->
                val m = ms / 60_000
                val s = (ms % 60_000) / 1000
                "$m:${"%02d".format(s)}"
            } ?: "",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = Sophia.fg3,
        )
    }
}
