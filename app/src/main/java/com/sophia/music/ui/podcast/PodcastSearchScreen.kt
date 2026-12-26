package com.sophia.music.ui.podcast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import com.sophia.music.R
import com.sophia.music.data.model.Podcast
import com.sophia.music.graph
import com.sophia.music.ui.LocalNav
import com.sophia.music.ui.Nav
import com.sophia.music.ui.components.EmptyState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sophia.music.ui.components.Cover

/** Search podcasts on iTunes and subscribe to them. */
@Composable
fun PodcastSearchScreen() {
    val graph = LocalContext.current.graph
    val nav = LocalNav.current
    val queryState = remember { mutableStateOf("") }
    val resultsState = remember { mutableStateOf(emptyList<Podcast>()) }
    val searchingState = remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val querySaved = rememberUpdatedState(queryState.value)
    LaunchedEffect(querySaved.value) {
        val q = querySaved.value
        if (q.isBlank()) {
            resultsState.value = emptyList()
            searchingState.value = false
        } else {
            searchingState.value = true
            scope.launch {
                val found = graph.podcasts.search(q)
                resultsState.value = found
                searchingState.value = false
            }
        }
    }

    Page {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            androidx.compose.material3.TextField(
                value = queryState.value,
                onValueChange = { queryState.value = it },
                label = { Text(stringResource(R.string.podcast_search)) },
                leadingIcon = { androidx.compose.material3.Icon(painterResource(R.drawable.ph_magnifying_glass), null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = stringResource(R.string.podcast_search_results))
        if (queryState.value.isBlank()) {
            EmptyState(
                heading = stringResource(R.string.podcast_search_empty_heading),
                body = stringResource(R.string.podcast_search_empty_body),
            )
        } else if (searchingState.value) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp))
        } else if (resultsState.value.isEmpty()) {
            EmptyState(
                heading = stringResource(R.string.podcast_search_none_heading),
                body = stringResource(R.string.podcast_search_none_body),
            )
        } else {
            LazyColumn {
                itemsIndexed(resultsState.value, key = { _, p -> p.id }) { _, p -> PodcastSearchRow(p, nav) }
            }
        }
    }
}

/** One search result: a podcast with a subscribe button. */
@Composable
private fun PodcastSearchRow(podcast: Podcast, nav: Nav) {
    val graph = LocalContext.current.graph
    val scope = rememberCoroutineScope()
    val subscribed by graph.podcasts.isSubscribed(podcast.id).collectAsState(false)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { nav.podcastDetail(podcast.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(podcast.coverUrl, modifier = Modifier.width(56.dp).height(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = podcast.title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = Sophia.fg0,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = podcast.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.podcast_unknown_author),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = Sophia.fg2,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (!subscribed) {
            androidx.compose.material3.Button(
                onClick = {
                    scope.launch {
                        graph.podcasts.save(podcast, emptyList())
                    }
                },
            ) {
                Text(stringResource(R.string.podcast_subscribe))
            }
        } else {
            androidx.compose.material3.TextButton(
                onClick = { nav.podcastDetail(podcast.id) },
            ) {
                Text(stringResource(R.string.podcast_view))
            }
        }
    }
}
