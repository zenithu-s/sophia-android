package com.sophia.music.data.podcast

import com.sophia.music.data.model.Episode
import com.sophia.music.data.model.Podcast
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Apple's iTunes Search API: podcast search + lookup. No API key needed, rate-limited. */
class iTunesApi(private val http: okhttp3.OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = http

    /** Search podcasts by term. Returns up to 25 results. */
    suspend fun search(term: String): List<Podcast> = withContext(Dispatchers.IO) { runCatching {
        val url = "https://itunes.apple.com/search?term=${'{'}URLEncoder.encode(term, StandardCharsets.UTF_8){'}'}&media=podcast&entity=podcast&limit=25"
        val request = okhttp3.Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) throw RuntimeException("iTunes answered ${response.code}")
        val root = json.parseToJsonElement(response.body.use { it.string() }).jsonObject
        root["results"]?.jsonArray?.mapNotNull { it.jsonObject }?.map { o ->
            val id = o["collectionId"]?.jsonPrimitive?.contentOrNull
            if (id == null) null else Podcast(
                id = id.toString(),
                title = o["collectionName"]?.jsonPrimitive?.contentOrNull ?: "",
                author = o["artistName"]?.jsonPrimitive?.contentOrNull,
                description = o["collectionViewUrl"]?.jsonPrimitive?.contentOrNull,
                coverUrl = o["artworkUrl600"]?.jsonPrimitive?.contentOrNull
                    ?: o["artworkUrl100"]?.jsonPrimitive?.contentOrNull,
                genre = o["primaryGenreName"]?.jsonPrimitive?.contentOrNull,
                language = o["country"]?.jsonPrimitive?.contentOrNull,
                source = "itunes",
                feedUrl = o["feedUrl"]?.jsonPrimitive?.contentOrNull,
                thumbnail = o["artworkUrl600"]?.jsonPrimitive?.contentOrNull
                    ?: o["artworkUrl100"]?.jsonPrimitive?.contentOrNull,
            )
        }?.mapNotNull { it } ?: emptyList()
    }.getOrDefault(emptyList())
    }

    /** Lookup a podcast by id to get its feed URL. */
    suspend fun lookup(id: String): Podcast? = withContext(Dispatchers.IO) { runCatching {
        val url = "https://itunes.apple.com/lookup?id=$id&media=podcast&entity=podcast"
        val request = okhttp3.Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) return@runCatching null
        val root = json.parseToJsonElement(response.body.use { it.string() }).jsonObject
        val results = root["results"]?.jsonArray ?: return@runCatching null
        if (results.size == 0) return@runCatching null
        val o = results.get(0).jsonObject
        val collectionId = o["collectionId"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
        val title = o["collectionName"]?.jsonPrimitive?.contentOrNull ?: ""
        val author = o["artistName"]?.jsonPrimitive?.contentOrNull
        val coverUrl = o["artworkUrl600"]?.jsonPrimitive?.contentOrNull
            ?: o["artworkUrl100"]?.jsonPrimitive?.contentOrNull
        val genre = o["primaryGenreName"]?.jsonPrimitive?.contentOrNull
        val feedUrl = o["feedUrl"]?.jsonPrimitive?.contentOrNull
        val description = o["collectionViewUrl"]?.jsonPrimitive?.contentOrNull
        Podcast(
            id = collectionId.toString(),
            title = title,
            author = author,
            description = description,
            coverUrl = coverUrl,
            genre = genre,
            source = "itunes",
            feedUrl = feedUrl,
            thumbnail = coverUrl,
        )
    }.getOrNull()
    }
}

/** Result of parsing a podcast RSS feed. */
data class ParsedFeed(
    val title: String,
    val author: String?,
    val description: String?,
    val coverUrl: String?,
    val language: String?,
    val genre: String?,
    val episodes: List<ParsedEpisode>,
)

data class ParsedEpisode(
    val id: String,
    val title: String,
    val audioUrl: String,
    val durationMs: Long?,
    val pubDate: String?,
    val description: String?,
)

/** Parses an RSS 2.0 podcast feed into episodes. Uses only stdlib XML. */
object PodcastRssParser {
    fun parse(xml: String): ParsedFeed {
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(java.io.ByteArrayInputStream(xml.toByteArray()))
        doc.documentElement.normalize()

        val channel = doc.documentElement.getElementsByTagName("channel").item(0) as org.w3c.dom.Element

        fun text(tag: String): String? {
            val nodes = channel.getElementsByTagName(tag)
            return if (nodes.length > 0) nodes.item(0).textContent.takeIf { it.isNotBlank() } else null
        }

        fun firstText(element: org.w3c.dom.Element, tag: String): String? {
            val nodes = element.getElementsByTagName(tag)
            return if (nodes.length > 0) nodes.item(0).textContent.takeIf { it.isNotBlank() } else null
        }

        fun imageUrl(): String? {
            val itunesNodes = channel.getElementsByTagName("itunes:image")
            if (itunesNodes.length > 0) {
                val node = itunesNodes.item(0) as? org.w3c.dom.Element
                val href = node?.getAttribute("href")
                if (href?.isNotBlank() == true) return href
            }
            val imageNodes = channel.getElementsByTagName("image")
            if (imageNodes.length > 0) {
                val image = imageNodes.item(0) as? org.w3c.dom.Element
                val urlNodes = image?.getElementsByTagName("url")
                if (urlNodes?.length ?: 0 > 0) {
                    val url = urlNodes!!.item(0).textContent
                    if (url.isNotBlank()) return url
                }
            }
            return null
        }

        val title = text("title") ?: "Podcast"
        val author = text("itunes:author") ?: text("author")
        val description = text("description") ?: text("itunes:summary")
        val coverUrl = imageUrl()
        val language = text("language")
        val genre = text("itunes:category")

        val items = channel.getElementsByTagName("item")
        val episodes = (0 until items.length).mapNotNull { i ->
            val item = items.item(i) as org.w3c.dom.Element
            val epTitle = firstText(item, "title") ?: ""
            // Enclosure is the audio file
            val enclosureNodes = item.getElementsByTagName("enclosure")
            var audioUrl: String? = null
            if (enclosureNodes.length > 0) {
                val node = enclosureNodes.item(0) as? org.w3c.dom.Element
                audioUrl = node?.getAttribute("url")?.takeIf { it.isNotBlank() }
            }
            if (audioUrl.isNullOrBlank()) {
                val mediaNodes = item.getElementsByTagName("media:content")
                if (mediaNodes.length > 0) {
                    val node = mediaNodes.item(0) as? org.w3c.dom.Element
                    audioUrl = node?.getAttribute("url")?.takeIf { it.isNotBlank() }
                }
            }
            if (audioUrl.isNullOrBlank()) return@mapNotNull null
            val epId = firstText(item, "guid")
                ?: firstText(item, "pubDate")
                ?: audioUrl!!
            val duration = firstText(item, "itunes:duration") ?: firstText(item, "duration")
            val durationMs = parseDuration(duration)
            val pubDate = firstText(item, "pubDate")
            val epDesc = firstText(item, "description") ?: firstText(item, "itunes:summary")

            ParsedEpisode(
                id = epId,
                title = epTitle,
                audioUrl = audioUrl,
                durationMs = durationMs,
                pubDate = pubDate,
                description = epDesc,
            )
        }

        return ParsedFeed(title, author, description, coverUrl, language, genre, episodes)
    }

    private fun parseDuration(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        val t = text
        // "1:05:30", "65:30", "3930" (seconds), "1:05"
        val parts = t.split(":").map { it.toIntOrNull() ?: 0 }
        return when (parts.size) {
            3 -> parts[0].toLong() * 3_600_000 + parts[1].toLong() * 60_000 + parts[2].toLong() * 1000
            2 -> parts[0].toLong() * 60_000 + parts[1].toLong() * 1000
            1 -> parts[0].toLong() * 1000
            else -> null
        }
    }
}
