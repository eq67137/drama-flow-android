package com.dramaflow.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

@Serializable
data class Stream(
    val url: String,
    val quality: String = "auto",
    val format: String = "mp4"
)

@Serializable
data class CatalogItem(
    val id: String,
    val title: String,
    val description: String = "",
    val type: String = "FILM", // AI_SHORT | DRAMA | FILM
    val genre: String = "Uncategorized",
    val language: String = "en",
    val aiGenerated: Boolean = false,
    val source: String = "",
    val license: String = "",
    val licenseUrl: String = "",
    val verification: String = "UNVERIFIED",
    val durationSec: Int = 0,
    val thumbnail: String = "",
    val streams: List<Stream> = emptyList()
)

@Serializable
data class Catalog(
    val items: List<CatalogItem> = emptyList(),
    val version: Int = 1,
    val updated: String = ""
)

object CatalogRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val client = OkHttpClient()

    // Point this at a hosted catalog.json when you publish one.
    private const val REMOTE = "https://raw.githubusercontent.com/eq67137/drama-flow-catalog/main/catalog.json"

    suspend fun load(context: Context): List<CatalogItem> {
        val remote = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(REMOTE).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList<CatalogItem>()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) emptyList() else json.decodeFromString<Catalog>(body).items
                }
            }.getOrDefault(emptyList())
        }
        if (remote.isNotEmpty()) return remote
        return try {
            val text = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
            json.decodeFromString<Catalog>(text).items
        } catch (t: Throwable) {
            emptyList()
        }
    }
}
