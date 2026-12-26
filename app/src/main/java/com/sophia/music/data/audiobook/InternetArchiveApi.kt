package com.sophia.music.data.audiobook

import com.sophia.music.data.model.Audiobook
import com.sophia.music.data.model.Chapter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Internet Archive: search audiobooks and fetch metadata + file listing. No API key needed. */
class InternetArchiveApi(private val http: OkHttpClient) {
    private val searchBase = "https://archive.org/advancedsearch.php"
    private val metaBase = "https://archive.org/metadata/"

    /** Search the archive for audiobooks matching [term]. */
    suspend fun search(term: String, limit: Int = 25): List<Audiobook> = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val url = "$searchBase?q=${java.net.URLEncoder.encode(term, "UTF-8")}&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=description&fl[]=language&rows=$limit&output=json"
        val request = Request.Builder().url(url).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val json = Json.decodeFromString<ArchiveSearchResponse>(response.body.string())
            val docs = json.response.docs
            val books = mutableListOf<Audiobook>()
            for (doc in docs) {
                doc.identifier?.let { id ->
                    val meta = metadata(id)
                    if (meta != null) books.add(meta)
                }
            }
            books
        }
    }

    /** Fetch metadata + file list for a single item, building an Audiobook with chapter URLs. */
    suspend fun item(identifier: String): Audiobook? = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        metadata(identifier)
    }

    private suspend fun metadata(identifier: String): Audiobook? {
        val request = Request.Builder().url("$metaBase$identifier").build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val json = Json.decodeFromString<ArchiveMetadataResponse>(response.body.string())
            val meta = json.metadata
            val files = json.files

            // Audio files: MP3s, typically named like "something_64kb.mp3" or "something_djvu.txt"
            val audioFiles = files.filter { it.name.endsWith(".mp3", ignoreCase = true) }
                .sortedBy { it.name }

            val chapters = audioFiles.mapIndexed { index, file ->
                Chapter(
                    id = "$identifier/${file.name}",
                    title = file.name.removeSuffix(".mp3"),
                    audioUrl = "https://archive.org/download/$identifier/${file.name}",
                    durationMs = null,
                    thumbnail = null,
                )
            }

            val cover = files.firstOrNull { it.name.endsWith("_cover.jpg", ignoreCase = true) || it.name.endsWith("_cover.png", ignoreCase = true) }?.name
                ?: files.firstOrNull { it.name.endsWith(".jpg", ignoreCase = true) || it.name.endsWith(".png", ignoreCase = true) }?.name

            Audiobook(
                id = identifier,
                title = meta.title ?: identifier,
                author = meta.creator,
                description = meta.description,
                coverUrl = if (cover != null) "https://archive.org/download/$identifier/$cover" else null,
                language = meta.language?.firstOrNull(),
                genre = null,
                chapters = chapters,
                source = "archive",
                thumbnail = if (cover != null) "https://archive.org/download/$identifier/$cover" else null,
            )
        }
    }
}

@Serializable
private data class ArchiveSearchResponse(
    @SerialName("response") val response: ArchiveSearchResult,
)

@Serializable
private data class ArchiveSearchResult(
    @SerialName("docs") val docs: List<ArchiveDoc>,
)

@Serializable
private data class ArchiveDoc(
    @SerialName("identifier") val identifier: String?,
    @SerialName("title") val title: String?,
    @SerialName("creator") val creator: String?,
)

@Serializable
private data class ArchiveMetadataResponse(
    @SerialName("metadata") val metadata: ArchiveMetadata,
    @SerialName("files") val files: List<ArchiveFile>,
)

@Serializable
private data class ArchiveMetadata(
    @SerialName("title") val title: String?,
    @SerialName("creator") val creator: String?,
    @SerialName("description") val description: String?,
    @SerialName("language") val language: List<String>?,
)

@Serializable
private data class ArchiveFile(
    @SerialName("name") val name: String,
)
