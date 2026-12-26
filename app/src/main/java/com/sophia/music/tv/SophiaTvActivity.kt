package com.sophia.music.tv

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentActivity
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.Presenter
import com.sophia.music.R
import com.sophia.music.data.model.ArtistRef
import com.sophia.music.data.model.Song
import com.sophia.music.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android TV / Android TV Leanback activity.
 *
 * Provides a 10-foot browsing interface with large cards for music content,
 * controlled via D-pad or remote. Playback is routed through the same media
 * session the phone app uses, so the TV controls Sophia just like everything else.
 */
class SophiaTvActivity : FragmentActivity() {

    private lateinit var browseFragment: BrowseSupportFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv)

        browseFragment = supportFragmentManager.findFragmentById(R.id.browse_fragment) as BrowseSupportFragment
        setupBrowseFragment()
    }

    private fun setupBrowseFragment() {
        browseFragment.headersState = BrowseSupportFragment.HEADERS_ENABLED
        browseFragment.isHeadersTransitionOnBackEnabled = true
        browseFragment.setTitle("Sophia")

        val rowsAdapter = ArrayObjectAdapter(ListRowPresenter())
        rowsAdapter.add(ListRow(HeaderItem("Music"), createMusicRow()))
        rowsAdapter.add(ListRow(HeaderItem("Playlists"), createPlaylistRow()))

        browseFragment.adapter = rowsAdapter

        browseFragment.setOnItemViewClickedListener { _, item, _, _ ->
            val song = item as? Song ?: return@setOnItemViewClickedListener
            playSong(song)
        }
    }

    private fun createMusicRow(): ArrayObjectAdapter {
        val adapter = ArrayObjectAdapter(CardPresenter())
        // Placeholder songs - populated from library in a real implementation
        adapter.add(Song(id = "placeholder_1", title = "Sample Song 1", artists = listOf(ArtistRef("Unknown Artist"))))
        adapter.add(Song(id = "placeholder_2", title = "Sample Song 2", artists = listOf(ArtistRef("Unknown Artist"))))
        return adapter
    }

    private fun createPlaylistRow(): ArrayObjectAdapter {
        val adapter = ArrayObjectAdapter(CardPresenter())
        adapter.add(Song(id = "playlist_1", title = "My Playlist", artists = listOf(ArtistRef("Sophia"))))
        return adapter
    }

    private fun playSong(song: Song) {
        val scope = CoroutineScope(Dispatchers.Main)
        scope.launch {
            withContext(Dispatchers.IO) {
                graph.player.play(listOf(song))
            }
        }
    }

    /** Simple card presenter for TV browsing. */
    private class CardPresenter : Presenter() {
        override fun onCreateViewHolder(viewGroup: ViewGroup): Presenter.ViewHolder {
            val cardView = ImageCardView(viewGroup.context)
            cardView.isFocusable = true
            cardView.isFocusedByDefault = true
            cardView.isFocusableInTouchMode = true
            return CardViewHolder(cardView)
        }

        override fun onBindViewHolder(viewHolder: Presenter.ViewHolder, item: Any?) {
            val cardView = (viewHolder as CardViewHolder).cardView
            val song = item as Song
            cardView.titleText = song.title
            cardView.contentText = song.artistLine
            cardView.setMainImageDimensions(412, 231)
            cardView.setMainImage(null) // placeholder - could load album art
        }

        override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {
            // no-op
        }

        private class CardViewHolder(val cardView: ImageCardView) : Presenter.ViewHolder(cardView)
    }
}
