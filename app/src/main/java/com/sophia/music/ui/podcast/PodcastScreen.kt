package com.sophia.music.ui.podcast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sophia.music.R
import com.sophia.music.data.db.PodcastEntity
import com.sophia.music.data.model.Podcast
import com.sophia.music.graph
import com.sophia.music.ui.LocalNav
import com.sophia.music.ui.Nav
import com.sophia.music.ui.components.EmptyState
import com.sophia.music.ui.components.Page
import com.sophia.music.ui.components.PageTitle
import com.sophia.music.ui.components.SectionHeader
import com.sophia.music.ui.components.Cover
import com.sophia.music.ui.theme.Sophia
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val featuredPodcasts = listOf(
    Podcast(id = "feat_1", title = "The Daily Briefing", author = "Sophia", source = "featured", genre = "News"),
    Podcast(id = "feat_2", title = "Deep Sleep Stories", author = "Sophia", source = "featured", genre = "Sleep"),
    Podcast(id = "feat_3", title = "The Night Shift Podcast", author = "Sophia", source = "featured", genre = "Story"),
    Podcast(id = "feat_4", title = "Mindful Minutes", author = "Sophia", source = "featured", genre = "Wellness"),
    Podcast(id = "feat_5", title = "Tech Today", author = "Sophia", source = "featured", genre = "Technology"),
    Podcast(id = "feat_6", title = "Crime & Mystery", author = "Sophia", source = "featured", genre = "True Crime"),
)

@Composable
fun PodcastScreen() {
    val graph = LocalContext.current.graph
    val nav = LocalNav.current
    val podcasts by graph.podcasts.podcasts().collectAsState(emptyList())

    Page {
        PageTitle(text = stringResource(R.string.tab_podcasts))
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = "Discover")
        LazyColumn {
            items(featuredPodcasts, key = { it.id }) { p -> FeaturedPodcastRow(p, nav) }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = stringResource(R.string.podcast_library))
        if (podcasts.isEmpty()) {
            EmptyState(
                heading = stringResource(R.string.podcast_library_empty_heading),
                body = stringResource(R.string.podcast_library_empty_body),
            )
        } else {
            LazyColumn {
                items(podcasts, key = { it.id }) { p -> SubscribedPodcastRow(p, nav) }
            }
        }
    }
}

@Composable
private fun FeaturedPodcastRow(podcast: Podcast, nav: Nav) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { nav.podcastDetail(podcast.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(podcast.coverUrl, modifier = Modifier.size(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = podcast.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = Sophia.fg0, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(text = "${podcast.genre} · ${podcast.author ?: "Podcast"}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = Sophia.fg2, maxLines = 1)
        }
    }
}

@Composable
private fun SubscribedPodcastRow(entity: PodcastEntity, nav: Nav) {
    val graph = LocalContext.current.graph
    val episodes by graph.podcasts.episodes(entity.id).collectAsState(emptyList())
    val podcast = graph.podcasts.toDomain(entity, episodes)
    Row(
        modifier = Modifier.fillMaxWidth().clickable { nav.podcastDetail(podcast.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(podcast.coverUrl, modifier = Modifier.size(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = podcast.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = Sophia.fg0, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(text = podcast.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.podcast_unknown_author), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = Sophia.fg2, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Text(text = podcast.episodeCount.toString(), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = Sophia.fg3, modifier = Modifier.align(Alignment.Bottom))
    }
}
