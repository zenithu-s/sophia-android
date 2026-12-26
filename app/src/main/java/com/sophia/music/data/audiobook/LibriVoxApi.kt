package com.sophia.music.data.audiobook

import com.sophia.music.data.model.Audiobook
import com.sophia.music.data.model.Chapter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/** LibriVox's public catalog: search audiobooks by title, author, or genre. No API key needed. */
class LibriVoxApi(private val http: OkHttpClient) {
    private val base = "https://librivox.org/api/feed/audiobooks/"

    /** Search LibriVox for books matching [term]. Returns up to [limit] results. */
    suspend fun search(term: String, limit: Int = 25): List<Audiobook> = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val url = "$base?title=${java.net.URLEncoder.encode(term, "UTF-8")}&limit=$limit&format=json"
        val request = Request.Builder().url(url).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val text = response.body.string()
            val json = Json.decodeFromString<LibriVoxResponse>(text)
            json.books.map { it.toAudiobook() }
        }
    }

    /** Look up a single book by its LibriVox id. */
    suspend fun book(id: String): Audiobook? = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val url = "$base?id=$id&format=json"
        val request = Request.Builder().url(url).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val json = Json.decodeFromString<LibriVoxResponse>(response.body.string())
            json.books.firstOrNull()?.toAudiobook()
        }
    }
}

@Serializable
private data class LibriVoxResponse(
    @SerialName("books") val books: List<LibriVoxBook>,
)

@Serializable
private data class LibriVoxBook(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("author") val author: String?,
    @SerialName("description") val description: String?,
    @SerialName("url_librivox") val librivoxUrl: String?,
    @SerialName("url_rss") val rssUrl: String?,
    @SerialName("languages") val languages: List<String>?,
    @SerialName("genre") val genre: List<String>?,
    @SerialName("cover_url") val coverUrl: String?,
    @SerialName("total_sections") val totalSections: Int?,
    @SerialName("total_duration") val totalDuration: String?,
)

private fun LibriVoxBook.toAudiobook(): Audiobook =
    Audiobook(
        id = id,
        title = title,
        author = author,
        description = description,
        coverUrl = coverUrl,
        language = languages?.firstOrNull(),
        genre = genre?.firstOrNull(),
        chapters = emptyList(), // filled in from the RSS feed later
        source = "librivox",
        thumbnail = coverUrl,
    )

/** Parse LibriVox's duration string like "1:23:45" into milliseconds. */
fun parseDuration(text: String?): Long {
    if (text.isNullOrBlank()) return 0L
    val parts = text.split(":").map { it.toIntOrNull() ?: 0 }
    return when (parts.size) {
        1 -> parts[0].toLong() * 1000
        2 -> parts[0].toLong() * 60 * 1000 + parts[1].toLong() * 1000
        else -> parts[0].toLong() * 3600 * 1000 + parts[1].toLong() * 60 * 1000 + parts[2].toLong() * 1000
    }
}
