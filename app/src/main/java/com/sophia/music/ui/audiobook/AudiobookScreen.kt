package com.sophia.music.ui.audiobook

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
import com.sophia.music.data.db.AudiobookEntity
import com.sophia.music.data.model.Audiobook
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

val featuredAudiobooks = listOf(
    Audiobook(id = "feat_ab_1", title = "Mystery in the Dark", author = "A. Writer", source = "featured", genre = "Mystery"),
    Audiobook(id = "feat_ab_2", title = "Audiobook Essentials", author = "Sophia", source = "featured", genre = "Education"),
    Audiobook(id = "feat_ab_3", title = "The Silent Sea", author = "R. Novak", source = "featured", genre = "Fiction"),
    Audiobook(id = "feat_ab_4", title = "Startup Stories", author = "Biz Weekly", source = "featured", genre = "Business"),
)

@Composable
fun AudiobookScreen() {
    val graph = LocalContext.current.graph
    val nav = LocalNav.current
    val books by graph.audiobooks.books().collectAsState(emptyList())

    Page {
        PageTitle(text = stringResource(R.string.tab_audiobooks))
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = "Discover")
        LazyColumn {
            items(featuredAudiobooks, key = { it.id }) { book -> FeaturedBookRow(book, nav) }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = stringResource(R.string.audiobook_library))
        if (books.isEmpty()) {
            EmptyState(
                heading = stringResource(R.string.audiobook_library_empty_heading),
                body = stringResource(R.string.audiobook_library_empty_body),
            )
        } else {
            LazyColumn {
                items(books, key = { it.id }) { book -> BookRow(book, nav) }
            }
        }
    }
}

@Composable
private fun FeaturedBookRow(book: Audiobook, nav: Nav) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { nav.audiobookDetail(book.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book.coverUrl, modifier = Modifier.size(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = book.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = Sophia.fg0, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(text = "${book.genre} · ${book.author ?: "Audiobook"}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = Sophia.fg2, maxLines = 1)
        }
    }
}

@Composable
private fun BookRow(entity: AudiobookEntity, nav: Nav) {
    val graph = LocalContext.current.graph
    val chapters by graph.audiobooks.chapters(entity.id).collectAsState(emptyList())
    val book = graph.audiobooks.toDomain(entity, chapters)
    Row(
        modifier = Modifier.fillMaxWidth().clickable { nav.audiobookDetail(book.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book.coverUrl, modifier = Modifier.size(56.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = book.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = Sophia.fg0, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(text = book.author?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.audiobook_unknown_author), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = Sophia.fg2, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Text(text = book.chapterCount.toString(), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = Sophia.fg3, modifier = Modifier.align(Alignment.Bottom))
    }
}
