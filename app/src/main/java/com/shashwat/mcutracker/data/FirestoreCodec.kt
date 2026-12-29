package com.shashwat.mcutracker.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/**
 * Lightweight encoder/decoder for Firestore REST API v1 typed fields.
 */
object FirestoreCodec {
    fun stringValue(v: String): JsonObject = buildJsonObject { put("stringValue", JsonPrimitive(v)) }
    fun intValue(v: Int): JsonObject = buildJsonObject { put("integerValue", JsonPrimitive(v.toString())) }
    fun doubleValue(v: Double): JsonObject = buildJsonObject { put("doubleValue", JsonPrimitive(v)) }
    fun boolValue(v: Boolean): JsonObject = buildJsonObject { put("booleanValue", JsonPrimitive(v)) }
    fun nullValue(): JsonObject = buildJsonObject { put("nullValue", JsonNull) }
    fun timestampNow(): JsonObject =
        buildJsonObject { put("timestampValue", JsonPrimitive(Instant.now().toString())) }

    fun boolMapValue(map: Map<String, Boolean>): JsonObject = buildJsonObject {
        put(
            "mapValue",
            buildJsonObject {
                put(
                    "fields",
                    buildJsonObject {
                        map.forEach { (k, v) -> if (v) put(k, boolValue(true)) }
                    }
                )
            }
        )
    }

    fun docIdFromName(name: String?): String =
        name?.substringAfterLast("/") ?: ""

    fun getString(fields: JsonObject?, key: String): String {
        val value = fields?.get(key) as? JsonObject ?: return ""
        return value["stringValue"]?.jsonPrimitive?.contentOrNull
            ?: value["integerValue"]?.jsonPrimitive?.contentOrNull
            ?: ""
    }

    fun getStringOrListAsCsv(fields: JsonObject?, key: String): String {
        val value = fields?.get(key) as? JsonObject ?: return ""
        value["stringValue"]?.jsonPrimitive?.contentOrNull?.let { return it }
        val arr = (value["arrayValue"] as? JsonObject)?.get("values") as? JsonArray ?: return ""
        return arr.mapNotNull {
            (it as? JsonObject)?.get("stringValue")?.jsonPrimitive?.contentOrNull?.trim()
        }.filter { it.isNotEmpty() }.joinToString(", ")
    }

    fun getInt(fields: JsonObject?, key: String): Int? {
        val value = fields?.get(key) as? JsonObject ?: return null
        value["integerValue"]?.jsonPrimitive?.longOrNull?.let { return it.toInt() }
        value["doubleValue"]?.jsonPrimitive?.doubleOrNull?.let { return it.toInt() }
        value["stringValue"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()?.let { return it }
        return null
    }

    fun getDouble(fields: JsonObject?, key: String): Double {
        val value = fields?.get(key) as? JsonObject ?: return 0.0
        value["doubleValue"]?.jsonPrimitive?.doubleOrNull?.let { return it }
        value["integerValue"]?.jsonPrimitive?.longOrNull?.let { return it.toDouble() }
        value["stringValue"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.let { return it }
        return 0.0
    }

    fun getBoolean(fields: JsonObject?, key: String): Boolean {
        val value = fields?.get(key) as? JsonObject ?: return false
        return value["booleanValue"]?.jsonPrimitive?.booleanOrNull ?: false
    }

    fun getTimestampMillis(fields: JsonObject?, key: String): Long {
        val value = fields?.get(key) as? JsonObject ?: return 0L
        val raw = value["timestampValue"]?.jsonPrimitive?.contentOrNull ?: return 0L
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
    }

    fun getBoolMap(fields: JsonObject?, key: String): Map<String, Boolean> {
        val mapObj = (fields?.get(key) as? JsonObject)?.get("mapValue") as? JsonObject ?: return emptyMap()
        val inner = mapObj["fields"] as? JsonObject ?: return emptyMap()
        val out = linkedMapOf<String, Boolean>()
        inner.forEach { (k, v) ->
            val boolVal = (v as? JsonObject)?.get("booleanValue")?.jsonPrimitive?.booleanOrNull ?: false
            if (boolVal) out[k] = true
        }
        return out
    }

    fun getStringList(fields: JsonObject?, key: String): List<String> {
        val value = fields?.get(key) as? JsonObject ?: return emptyList()
        val arr = (value["arrayValue"] as? JsonObject)?.get("values") as? JsonArray ?: return emptyList()
        return arr.mapNotNull {
            (it as? JsonObject)?.get("stringValue")?.jsonPrimitive?.contentOrNull?.trim()
        }.filter { it.isNotEmpty() }.distinct()
    }

    fun stringArrayValue(items: List<String>): JsonObject = buildJsonObject {
        put(
            "arrayValue",
            buildJsonObject {
                put(
                    "values",
                    kotlinx.serialization.json.buildJsonArray {
                        items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach {
                            add(stringValue(it))
                        }
                    }
                )
            }
        )
    }

    fun parseMovie(doc: JsonObject): Movie {
        val fields = doc["fields"] as? JsonObject
        val docId = docIdFromName(doc["name"]?.jsonPrimitive?.contentOrNull)
        val rawSlot = getInt(fields, "timelineSlot")
        return Movie(
            id = docId.ifEmpty { getString(fields, "id") },
            title = getString(fields, "title"),
            type = getString(fields, "type").ifEmpty { "movie" },
            category = getString(fields, "category"),
            year = getInt(fields, "year"),
            releaseDate = getString(fields, "releaseDate"),
            rating = getDouble(fields, "rating"),
            runtime = getInt(fields, "runtime"),
            phase = getString(fields, "phase").ifEmpty { "MCU" },
            importance = getString(fields, "importance").ifEmpty { "Important" },
            timelineSlot = if (rawSlot != null && rawSlot >= 0) rawSlot else 999,
            poster = getString(fields, "poster"),
            backdrop = getString(fields, "backdrop"),
            trailer = getString(fields, "trailer"),
            downloadUrl = getString(fields, "downloadUrl"),
            watchUrl = getString(fields, "watchUrl"),
            description = getString(fields, "description"),
            cast = getStringOrListAsCsv(fields, "cast"),
            genres = getStringOrListAsCsv(fields, "genres"),
            status = getString(fields, "status").ifEmpty { "published" }
        )
    }

    fun encodeMovie(movie: Movie, updatedBy: String): JsonObject = buildJsonObject {
        put(
            "fields",
            buildJsonObject {
                put("id", stringValue(movie.id))
                put("title", stringValue(movie.title))
                put("type", stringValue(movie.type.ifEmpty { "movie" }))
                put("category", stringValue(movie.category))
                put("year", movie.year?.let { intValue(it) } ?: nullValue())
                put("releaseDate", stringValue(movie.releaseDate))
                put("rating", doubleValue(movie.rating))
                put("runtime", movie.runtime?.let { intValue(it) } ?: nullValue())
                put("phase", stringValue(movie.phase.ifEmpty { "MCU" }))
                put("importance", stringValue(movie.importance.ifEmpty { "Important" }))
                put("timelineSlot", intValue(movie.timelineSlot))
                put("poster", stringValue(movie.poster))
                put("backdrop", stringValue(movie.backdrop))
                put("trailer", stringValue(movie.trailer))
                put("downloadUrl", stringValue(movie.downloadUrl))
                put("watchUrl", stringValue(movie.watchUrl))
                put("description", stringValue(movie.description))
                put("cast", stringValue(movie.cast))
                put("genres", stringValue(movie.genres))
                put("status", stringValue(movie.status.ifEmpty { "published" }))
                put("updatedAt", timestampNow())
                put("updatedBy", stringValue(updatedBy))
            }
        )
    }

    fun parseTimer(doc: JsonObject): ReleaseTimer {
        val fields = doc["fields"] as? JsonObject
        val docId = docIdFromName(doc["name"]?.jsonPrimitive?.contentOrNull)
        return ReleaseTimer(
            id = docId.ifEmpty { getString(fields, "id") },
            title = getString(fields, "title"),
            targetDate = getString(fields, "targetDate"),
            poster = getString(fields, "poster"),
            subtitle = getString(fields, "subtitle"),
            isConfig = getBoolean(fields, "isConfig"),
            hideDefault = getBoolean(fields, "hideDefault"),
            defaultTheme = getString(fields, "defaultTheme"),
            customCategories = getStringList(fields, "customCategories")
        )
    }

    fun encodeTimer(timer: ReleaseTimer): JsonObject = buildJsonObject {
        put(
            "fields",
            buildJsonObject {
                put("id", stringValue(timer.id))
                put("title", stringValue(timer.title))
                put("targetDate", stringValue(timer.targetDate))
                put("poster", stringValue(timer.poster))
                put("subtitle", stringValue(timer.subtitle))
                put("isConfig", boolValue(false))
                put("updatedAt", timestampNow())
            }
        )
    }

    fun parseUser(doc: JsonObject): AppUser {
        val fields = doc["fields"] as? JsonObject
        val docId = docIdFromName(doc["name"]?.jsonPrimitive?.contentOrNull)
        return AppUser(
            uid = docId.ifEmpty { getString(fields, "uid") },
            email = getString(fields, "email"),
            displayName = getString(fields, "displayName"),
            photoUrl = getString(fields, "photoURL"),
            role = getString(fields, "role").ifEmpty { "user" }
        )
    }

    fun parseFeedback(doc: JsonObject): FeedbackItem {
        val fields = doc["fields"] as? JsonObject
        return FeedbackItem(
            id = docIdFromName(doc["name"]?.jsonPrimitive?.contentOrNull),
            user = getString(fields, "user").ifEmpty { "Guest" },
            message = getString(fields, "message"),
            createdAtMillis = getTimestampMillis(fields, "createdAt")
        )
    }

    fun parseTracker(doc: JsonObject): TrackerState {
        val fields = doc["fields"] as? JsonObject
        return TrackerState(
            watched = getBoolMap(fields, "watched"),
            favorites = getBoolMap(fields, "favorites"),
            dropped = getBoolMap(fields, "dropped")
        )
    }

    fun encodeTracker(state: TrackerState): JsonObject = buildJsonObject {
        put(
            "fields",
            buildJsonObject {
                put("watched", boolMapValue(state.watched))
                put("favorites", boolMapValue(state.favorites))
                put("dropped", boolMapValue(state.dropped))
                put("updatedAt", timestampNow())
            }
        )
    }
}
