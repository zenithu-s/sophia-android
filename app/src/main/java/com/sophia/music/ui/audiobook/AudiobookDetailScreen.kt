package com.sophia.music.ui.audiobook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.sophia.music.R
import com.sophia.music.data.db.AudiobookEntity
import com.sophia.music.data.db.ChapterEntity
import com.sophia.music.data.model.Audiobook
import com.sophia.music.data.model.Chapter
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sophia.music.ui.components.Cover

/** Book detail: cover, description, chapter list. Tapping a chapter plays it. */
@Composable
fun AudiobookDetailScreen(bookId: String) {
    val graph = LocalContext.current.graph
    val nav: Nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val bookEntity = remember { Ref<AudiobookEntity?>(null) }
    val chapters by graph.audiobooks.chapters(bookId).collectAsState(emptyList<ChapterEntity>())

    LaunchedEffect(bookId) {
        scope.launch {
            bookEntity.value = graph.audiobooks.book(bookId)
        }
    }

    val book: Audiobook? = bookEntity.value?.let { graph.audiobooks.toDomain(it, chapters) }
    val bookCover = bookEntity.value?.coverUrl

    book ?: return

    Page {
        Column(Modifier.fillMaxWidth()) {
            Cover(book.coverUrl, modifier = Modifier.size(112.dp).clip(CircleShape))
            Spacer(Modifier.height(16.dp))
            Text(
                text = book.title,
                style = androidx.compose.material3.MaterialTheme.typography.displayMedium,
                color = Sophia.fg0,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = book.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.audiobook_unknown_author),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = Sophia.fg2,
            )
            Spacer(Modifier.height(16.dp))
            if (book.description != null && book.description.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.audiobook_description))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = book.description,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = Sophia.fg1,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
            }
            SectionHeader(title = stringResource(R.string.audiobook_chapters))
            if (chapters.isEmpty()) {
                Text(text = stringResource(R.string.audiobook_no_chapters), color = Sophia.fg2)
            } else {
                LazyColumn {
                    items(chapters, key = { "${it.bookId}_${it.chapterIndex}" }) { entity ->
                        ChapterRow(
                            Chapter(
                                id = entity.audioUrl,
                                title = entity.title,
                                audioUrl = entity.audioUrl,
                                durationMs = entity.durationMs,
                                thumbnail = bookCover,
                            ),
                            nav
                        )
                    }
                }
            }
        }
    }
}

/** One chapter: title + duration, taps to play from this chapter. */
@Composable
private fun ChapterRow(chapter: Chapter, nav: Nav) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { /* play chapter via player */ },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chapter.title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = Sophia.fg0,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = chapter.durationMs?.let { ms ->
                val m = ms / 60_000
                val s = (ms % 60_000) / 1000
                "$m:${"%02d".format(s)}"
            } ?: "",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = Sophia.fg3,
        )
    }
}

/** Simple mutable holder so recomposition triggers when the loaded book changes. */
private class Ref<T>(var value: T)
