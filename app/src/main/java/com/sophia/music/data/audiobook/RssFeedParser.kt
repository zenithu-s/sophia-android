package com.sophia.music.data.audiobook

import com.sophia.music.data.model.Audiobook
import com.sophia.music.data.model.Chapter
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import okhttp3.OkHttpClient
import okhttp3.Request

/** Parses a podcast-style RSS feed into an Audiobook with chapters, one per <item>. */
class RssFeedParser(private val http: OkHttpClient) {

    /** Fetch and parse [feedUrl] into an Audiobook. Each <item> becomes a Chapter. */
    suspend fun parse(feedUrl: String): Audiobook? = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val request = Request.Builder().url(feedUrl).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val input = response.body.byteStream()
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(input, null)

            var title = ""
            var author = ""
            var description = ""
            var coverUrl: String? = null
            val chapters = mutableListOf<Chapter>()
            var inItem = false
            var currentTag = ""
            var chapterTitle = ""
            var chapterAudioUrl: String? = null
            var pendingDuration: Long? = null

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name
                        currentTag = tag
                        when (tag) {
                            "item" -> {
                                inItem = true
                                chapterTitle = ""
                                chapterAudioUrl = null
                                pendingDuration = null
                            }
                            "itunes:image" -> coverUrl = parser.getAttributeValue(null, "href")
                            "enclosure" -> {
                                if (inItem) {
                                    chapterAudioUrl = parser.getAttributeValue(null, "url")
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text
                        if (text.isNotBlank()) {
                            if (!inItem) {
                                when (currentTag) {
                                    "title" -> title += text
                                    "creator", "dc:creator", "itunes:author" -> author += text
                                    "description", "itunes:subtitle" -> description += text
                                    "url" -> {
                                        if (coverUrl == null || coverUrl.isEmpty()) {
                                            coverUrl = text.trim().takeIf { it.isNotEmpty() }
                                        }
                                    }
                                }
                            } else {
                                when (currentTag) {
                                    "title" -> chapterTitle += text
                                    "itunes:duration" -> pendingDuration = parseDuration(text)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "item" -> {
                                inItem = false
                                val url = chapterAudioUrl
                                chapterAudioUrl = null
                                pendingDuration = null
                                if (url != null) {
                                    chapters.add(
                                        Chapter(
                                            id = url,
                                            title = chapterTitle.takeIf { it.isNotEmpty() } ?: "Chapter ${chapters.size + 1}",
                                            audioUrl = url,
                                            durationMs = pendingDuration,
                                            thumbnail = coverUrl,
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                eventType = parser.next()
            }

            if (chapters.isEmpty()) return@withContext null

            Audiobook(
                id = "rss:${java.net.URLEncoder.encode(feedUrl, "UTF-8")}",
                title = title.takeIf { it.isNotEmpty() } ?: "Audiobook",
                author = author.takeIf { it.isNotEmpty() },
                description = description.takeIf { it.isNotEmpty() },
                coverUrl = coverUrl,
                chapters = chapters,
                source = "rss",
                thumbnail = coverUrl,
            )
        }
    }

    fun parseDuration(text: String?): Long {
        if (text.isNullOrBlank()) return 0L
        val cleaned = text.trim()
        return when {
            cleaned.contains(":") -> {
                val parts = cleaned.split(":").map { it.toIntOrNull() ?: 0 }
                when (parts.size) {
                    1 -> parts[0].toLong() * 1000
                    2 -> parts[0].toLong() * 60 * 1000 + parts[1].toLong() * 1000
                    else -> parts[0].toLong() * 3600 * 1000 + parts[1].toLong() * 60 * 1000 + parts[2].toLong() * 1000
                }
            }
            else -> cleaned.toLongOrNull() ?: 0L
        }
    }
}
