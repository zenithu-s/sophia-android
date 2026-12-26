package com.sophia.music

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.sophia.music.data.audiobook.AudiobookRepository
import com.sophia.music.data.audiobook.InternetArchiveApi
import com.sophia.music.data.audiobook.LibriVoxApi
import com.sophia.music.data.audiobook.RssFeedParser
import com.sophia.music.data.podcast.PodcastRepository
import com.sophia.music.data.podcast.iTunesApi
import com.sophia.music.data.podcast.PodcastRssParser
import com.sophia.music.data.Library
import com.sophia.music.data.Settings
import com.sophia.music.data.account.AccountStore
import com.sophia.music.data.account.YtmSync
import com.sophia.music.data.download.Downloads
import com.sophia.music.data.db.SophiaDb
import com.sophia.music.data.innertube.InnerTube
import com.sophia.music.data.innertube.YouTubeMusic
import com.sophia.music.data.local.DeviceMusic
import com.sophia.music.data.mix.Mixes
import com.sophia.music.data.lyrics.LyricsRepository
import com.sophia.music.data.stream.DebugBotCheck
import com.sophia.music.data.stream.StreamResolver
import com.sophia.music.data.update.Updater
import com.sophia.music.player.SophiaDataSourceFactory
import com.sophia.music.player.PlayerConnection
import com.sophia.music.player.QueueStore
import com.sophia.music.player.SavedQueue
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

@OptIn(kotlinx.coroutines.FlowPreview::class)
class SophiaApp : Application(), SingletonImageLoader.Factory {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        com.sophia.music.data.stream.NewPipeDownloader.playerDir = File(cacheDir, "player")
        graph = AppGraph(this)
        // Ready for the first song before one is pressed, without slowing the launch
        graph.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(1_500)
            graph.streams.warmUp(graph.unmetered())
        }
        // Liked songs saved on Wi-Fi by themselves, when asked for
        graph.scope.launch {
            combine(
                graph.settings.prefs.map { it.autoDownloadLiked }.distinctUntilChanged(),
                graph.library.liked,
                graph.downloads.all,
            ) { on, liked, entries -> Triple(on, liked, entries) }
                .debounce(3_000)
                .collectLatest { (on, liked, entries) -> runCatching { graph.downloads.syncLiked(on, liked, entries) } }
        }
        // Back in front: catch up with the account (at most every few minutes)
        graph.scope.launch { visible.collect { if (it) { graph.sync.resumed(); graph.handoff.check(graph.player.isPlaying.value) } } }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) { _visible.value = ++started > 0 }
            override fun onActivityStopped(activity: Activity) { _visible.value = --started > 0 }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    companion object {
        private val _visible = MutableStateFlow(false)

        /** True while a Sophia screen is on show (the person is using the app). */
        val visible: StateFlow<Boolean> = _visible
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(com.sophia.music.ui.image.YouTubeThumbnails())
            add(OkHttpNetworkFetcherFactory(callFactory = { graph.http }))
        }
        .diskCache { DiskCache.Builder().directory(File(cacheDir, "images")).maxSizeBytes(200L * 1024 * 1024).build() }
        .crossfade(true)
        .build()
}

val Context.graph: AppGraph get() = (applicationContext as SophiaApp).graph

/** The app's long-lived parts, made once and shared by the screens and the playback service. */
@UnstableApi
class AppGraph(private val app: Application) {
    val scope = MainScope()

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .dns(com.sophia.music.data.stream.SameFamilyDns)
        .build()

    /**
     * Song bytes get their own connections, so a stalled download never holds up a page loading,
     * and a request that hangs on a weak link or a tunnel gives up and is asked again.
     */
    private val mediaHttp: OkHttpClient = http.newBuilder()
        .connectionPool(okhttp3.ConnectionPool())
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Asking YouTube for a song's address: never longer than this, so a dead tunnel fails fast. */
    private val resolverHttp: OkHttpClient = http.newBuilder().callTimeout(30, TimeUnit.SECONDS).build()

    val settings = Settings(app, scope)
    val db = SophiaDb.open(app)
    val library = Library(db)
    val cloudApi = com.sophia.music.data.cloud.CloudApi(http)
    val cloud = com.sophia.music.data.cloud.CloudAccount(app, cloudApi)
    val sync = com.sophia.music.data.cloud.CloudSync(scope, cloud, cloudApi, db).also { sync -> library.onChange = sync::poke }
    val handoff = com.sophia.music.data.cloud.Handoff(app, scope, cloud, cloudApi)
    val scrobbler = com.sophia.music.data.scrobble.Scrobbler(app, scope, http)
    val account = AccountStore(app)
    val innerTube = InnerTube(http, auth = { account.current }, onCookies = account::refresh)
    val music = YouTubeMusic(innerTube)
    val bestParts = com.sophia.music.data.innertube.BestParts(innerTube)
    val lyricsTranslator = com.sophia.music.data.lyrics.LyricsTranslator(http)
    val streams = StreamResolver(
        if (BuildConfig.DEBUG) DebugBotCheck.wrap(app, resolverHttp) else resolverHttp,
        quality = { if (onWifi()) settings.prefs.value.qualityWifi else settings.prefs.value.qualityMobile },
        downloadQuality = { settings.prefs.value.downloadQuality },
        auth = { account.current },
        onVpn = { onVpn() },
        lossless = { settings.prefs.value.lossless },
        atmos = { settings.prefs.value.atmos },
        songInfo = { id ->
            kotlinx.coroutines.runBlocking { db.songs().get(id) }?.let { it.title to it.artistNames.replace("\u001F", " ") }
        },
    ).also { if (BuildConfig.DEBUG) DebugBotCheck.attach(app, it) }

    init {
        // A VPN switched on or off, or another network: what YouTube blocked before may play now
        runCatching {
            app.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    private var lastVpn: Boolean? = null
                    override fun onAvailable(network: android.net.Network) = streams.reset()
                    override fun onCapabilitiesChanged(network: android.net.Network, caps: NetworkCapabilities) {
                        val vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                        if (lastVpn != null && lastVpn != vpn) streams.reset()
                        lastVpn = vpn
                    }
                },
            )
        }
    }
    val lyrics = LyricsRepository(http, music, db.lyrics())
    val motion = com.sophia.music.data.motion.MotionCovers(http)
    val spotify = com.sophia.music.data.spotify.SpotifyImport(http, music)
    val spotifyAccount = com.sophia.music.data.spotify.SpotifyAccount(app, http)
    val device = DeviceMusic(app)
    val downloads = Downloads(app, library)
    val ytm = YtmSync(scope, innerTube, music, account, library, settings)
    val player = PlayerConnection(app)
    val updater = Updater(app, http, settings, scope)
    val mixes = Mixes(scope, music, db, settings)
    val audiobooks = AudiobookRepository(db, LibriVoxApi(http), InternetArchiveApi(http), RssFeedParser(http))
    val podcasts = PodcastRepository(db, iTunesApi(http), PodcastRssParser)
    /** Friends, live presence, chat and the community. */
    val social = com.sophia.music.data.social.Social(app, scope, cloud, cloudApi, player.current, player.isPlaying) {
        com.sophia.music.ui.wrapped.wrappedShare(this)
    }

    /** Streamed audio already heard, so replays and seeking back cost no data. */
    private val audioCache by lazy {
        val mb = settings.prefs.value.cacheMb.toLong()
        SimpleCache(File(app.cacheDir, "audio"), LeastRecentlyUsedCacheEvictor(mb * 1024 * 1024), StandaloneDatabaseProvider(app))
    }

    val dataSources by lazy { SophiaDataSourceFactory(app, mediaHttp, audioCache, streams, downloads) }

    fun audioCacheBytes(): Long = runCatching { audioCache.cacheSpace }.getOrDefault(0)

    fun clearAudioCache() {
        runCatching { audioCache.keys.toList().forEach { audioCache.removeResource(it) } }
    }

    /** Whether the connection goes through a VPN. */
    fun onVpn(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** Wi-Fi quality applies on any connection that isn't metered. */
    fun unmetered(): Boolean = onWifi()

    private fun onWifi(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return true
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun saveQueue(queue: SavedQueue) = settings.putRaw("queue", QueueStore.encode(queue))

    suspend fun savedQueue(): SavedQueue? = settings.getRaw("queue")?.let(QueueStore::decode)

    fun savedQueueBlocking(): SavedQueue? = runBlocking { savedQueue() }
}
