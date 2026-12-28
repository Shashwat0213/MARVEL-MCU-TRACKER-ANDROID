package com.shashwat.mcutracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

class TmdbBackendClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val base = AppConfig.RENDER_BACKEND_URL

    suspend fun search(type: String, query: String, idToken: String): List<TmdbSearchItem> =
        withContext(Dispatchers.IO) {
            val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "$base/api/tmdb/search?type=${URLEncoder.encode(type, "UTF-8")}&query=$encodedQuery"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $idToken")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                if (!res.isSuccessful || obj == null) {
                    val serverErr = obj?.get("error")?.jsonPrimitive?.contentOrNull
                    throw IllegalStateException(serverErr ?: "TMDB search failed (${res.code})")
                }
                val results = obj["results"] as? JsonArray ?: return@withContext emptyList()
                results.take(20).mapNotNull { el ->
                    val r = el as? JsonObject ?: return@mapNotNull null
                    val id = r["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                    val title = r["title"]?.jsonPrimitive?.contentOrNull
                        ?: r["name"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val date = r["release_date"]?.jsonPrimitive?.contentOrNull
                        ?: r["first_air_date"]?.jsonPrimitive?.contentOrNull
                        ?: ""
                    val posterPath = r["poster_path"]?.jsonPrimitive?.contentOrNull
                    TmdbSearchItem(
                        id = id,
                        title = title,
                        year = date.take(4),
                        rating = r["vote_average"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                        posterUrl = if (!posterPath.isNullOrBlank()) "https://image.tmdb.org/t/p/w300$posterPath" else ""
                    )
                }
            }
        }

    suspend fun details(type: String, tmdbId: Long, idToken: String): TmdbDetails =
        withContext(Dispatchers.IO) {
            val url = "$base/api/tmdb/details/${URLEncoder.encode(type, "UTF-8")}/$tmdbId"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $idToken")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val d = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                if (!res.isSuccessful || d == null) {
                    val serverErr = d?.get("error")?.jsonPrimitive?.contentOrNull
                    throw IllegalStateException(serverErr ?: "TMDB details failed (${res.code})")
                }
                val title = d["title"]?.jsonPrimitive?.contentOrNull
                    ?: d["name"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val releaseDate = d["release_date"]?.jsonPrimitive?.contentOrNull
                    ?: d["first_air_date"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val posterPath = d["poster_path"]?.jsonPrimitive?.contentOrNull
                val backdropPath = d["backdrop_path"]?.jsonPrimitive?.contentOrNull
                val videos = ((d["videos"] as? JsonObject)?.get("results") as? JsonArray).orEmpty()
                val trailerKey = findVideoKey(videos, "Trailer") ?: findVideoKey(videos, "Teaser")
                val runtime = if (type == "tv") {
                    (d["episode_run_time"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.intOrNull
                } else {
                    d["runtime"]?.jsonPrimitive?.intOrNull
                }
                val cast = ((d["credits"] as? JsonObject)?.get("cast") as? JsonArray).orEmpty()
                    .take(10)
                    .mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
                    .joinToString(", ")
                val genres = (d["genres"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
                    .joinToString(", ")

                TmdbDetails(
                    slug = AppConfig.makeSlug(title, if (type == "tv") "series" else "movie"),
                    title = title,
                    type = if (type == "tv") "series" else "movie",
                    year = releaseDate.take(4),
                    releaseDate = releaseDate,
                    rating = d["vote_average"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    runtime = runtime,
                    poster = if (!posterPath.isNullOrBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else "",
                    backdrop = if (!backdropPath.isNullOrBlank()) "https://image.tmdb.org/t/p/w780$backdropPath" else "",
                    trailer = if (!trailerKey.isNullOrBlank()) "https://www.youtube.com/watch?v=$trailerKey" else "",
                    description = d["overview"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    cast = cast,
                    genres = genres
                )
            }
        }

    private fun findVideoKey(videos: List<kotlinx.serialization.json.JsonElement>, type: String): String? =
        videos.firstNotNullOfOrNull { el ->
            val v = el as? JsonObject ?: return@firstNotNullOfOrNull null
            val vType = v["type"]?.jsonPrimitive?.contentOrNull
            val site = v["site"]?.jsonPrimitive?.contentOrNull
            if (vType == type && site == "YouTube") v["key"]?.jsonPrimitive?.contentOrNull else null
        }
}
