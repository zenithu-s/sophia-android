package com.sophia.music.ui.audiobook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sophia.music.R
import com.sophia.music.data.model.Audiobook
import com.sophia.music.graph
import com.sophia.music.ui.LocalNav
import com.sophia.music.ui.Nav
import com.sophia.music.ui.components.EmptyState
import com.sophia.music.ui.components.Page
import com.sophia.music.ui.components.PageTitle
import com.sophia.music.ui.components.SectionHeader
import com.sophia.music.ui.theme.Sophia
import com.sophia.music.ui.components.Cover
import kotlinx.coroutines.launch

/** Search audiobooks on LibriVox and Internet Archive. */
@Composable
fun AudiobookSearchScreen() {
    val graph = LocalContext.current.graph
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val queryState = remember { mutableStateOf("") }
    val resultsState = remember { mutableStateOf(emptyList<Audiobook>()) }
    val searchingState = remember { mutableStateOf(false) }

    val canSearch by derivedStateOf { queryState.value.isNotBlank() && !searchingState.value }

    Page {
        PageTitle(text = stringResource(R.string.audiobook_search))
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = stringResource(R.string.audiobook_search_books))
        Spacer(Modifier.height(8.dp))

        TextField(
            value = queryState.value,
            onValueChange = { queryState.value = it },
            label = { Text(text = stringResource(R.string.audiobook_search_hint)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                unfocusedContainerColor = Sophia.bg1,
                focusedContainerColor = Sophia.bg1,
            ),
        )
        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth()) {
            com.sophia.music.ui.components.PrimaryPill(
                text = stringResource(R.string.audiobook_search_button),
                onClick = {
                    if (canSearch) {
                        searchingState.value = true
                        scope.launch {
                            val found = graph.audiobooks.search(queryState.value)
                            resultsState.value = found
                            searchingState.value = false
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))

        if (searchingState.value) {
            Text(text = stringResource(R.string.audiobook_searching), color = Sophia.fg2)
        } else if (resultsState.value.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.audiobook_results))
            LazyColumn {
                items(resultsState.value) { book: Audiobook ->
                    DiscoverRow(book, nav)
                }
            }
        } else if (!searchingState.value && queryState.value.isNotBlank() && resultsState.value.isEmpty()) {
            EmptyState(
                heading = stringResource(R.string.audiobook_no_results),
                body = stringResource(R.string.audiobook_no_results_body),
            )
        }
    }
}

/** One discovered book row, with a save-to-library action. */
@Composable
private fun DiscoverRow(book: Audiobook, nav: Nav) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { nav.audiobookDetail(book.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book.coverUrl, modifier = Modifier.size(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = Sophia.fg0,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = book.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.audiobook_unknown_author),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = Sophia.fg2,
                maxLines = 1,
            )
        }
    }
}
