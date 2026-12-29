package com.shashwat.mcutracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

class FirestoreClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val base = AppConfig.FIRESTORE_BASE_URL

    private fun enc(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun Request.Builder.withAuth(token: String?): Request.Builder {
        if (!token.isNullOrBlank()) header("Authorization", "Bearer $token")
        return this
    }

    private fun listAllDocuments(collectionPath: String, idToken: String?): List<JsonObject> {
        val docs = mutableListOf<JsonObject>()
        var pageToken: String? = null
        do {
            val url = buildString {
                append("$base/$collectionPath?pageSize=300")
                if (!pageToken.isNullOrBlank()) append("&pageToken=${enc(pageToken!!)}")
            }
            val req = Request.Builder().url(url).get().withAuth(idToken).build()
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException(parseError(raw, "Could not load $collectionPath (${res.code})"))
                }
                val obj = json.parseToJsonElement(raw).jsonObject
                val arr = obj["documents"] as? JsonArray
                arr?.forEach { elem ->
                    (elem as? JsonObject)?.let { docs.add(it) }
                }
                pageToken = obj["nextPageToken"]?.jsonPrimitive?.content
            }
        } while (!pageToken.isNullOrBlank())
        return docs
    }

    private fun getDocument(path: String, idToken: String?): JsonObject? {
        val req = Request.Builder().url("$base/$path").get().withAuth(idToken).build()
        http.newCall(req).execute().use { res ->
            if (res.code == 404) return null
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException(parseError(raw, "Could not load $path (${res.code})"))
            }
            return json.parseToJsonElement(raw).jsonObject
        }
    }

    private fun patchDocument(
        path: String,
        body: JsonObject,
        idToken: String?,
        fieldMasks: List<String> = emptyList()
    ) {
        val query = if (fieldMasks.isEmpty()) "" else {
            fieldMasks.joinToString("&", prefix = "?") { "updateMask.fieldPaths=${enc(it)}" }
        }
        val req = Request.Builder()
            .url("$base/$path$query")
            .patch(body.toString().toRequestBody(jsonMedia))
            .withAuth(idToken)
            .build()
        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException(parseError(raw, "Save failed (${res.code})"))
            }
        }
    }

    private fun createDocument(collectionPath: String, body: JsonObject, idToken: String?) {
        val req = Request.Builder()
            .url("$base/$collectionPath")
            .post(body.toString().toRequestBody(jsonMedia))
            .withAuth(idToken)
            .build()
        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException(parseError(raw, "Create failed (${res.code})"))
            }
        }
    }

    private fun deleteDocument(path: String, idToken: String?) {
        val req = Request.Builder()
            .url("$base/$path")
            .delete()
            .withAuth(idToken)
            .build()
        http.newCall(req).execute().use { res ->
            if (res.code == 404) return
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException(parseError(raw, "Delete failed (${res.code})"))
            }
        }
    }

    /* ═══════════ MOVIES ═══════════ */
    private fun queryPublishedMovies(idToken: String?): List<JsonObject> {
        val body = buildJsonObject {
            put(
                "structuredQuery",
                buildJsonObject {
                    put(
                        "from",
                        kotlinx.serialization.json.buildJsonArray {
                            add(buildJsonObject { put("collectionId", kotlinx.serialization.json.JsonPrimitive("movies")) })
                        }
                    )
                    put(
                        "where",
                        buildJsonObject {
                            put(
                                "fieldFilter",
                                buildJsonObject {
                                    put("field", buildJsonObject { put("fieldPath", kotlinx.serialization.json.JsonPrimitive("status")) })
                                    put("op", kotlinx.serialization.json.JsonPrimitive("EQUAL"))
                                    put("value", buildJsonObject { put("stringValue", kotlinx.serialization.json.JsonPrimitive("published")) })
                                }
                            )
                        }
                    )
                }
            )
        }
        val req = Request.Builder()
            .url("$base:runQuery")
            .post(body.toString().toRequestBody(jsonMedia))
            .withAuth(idToken)
            .build()
        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException(parseError(raw, "Could not load movies (${res.code})"))
            }
            val arr = json.parseToJsonElement(raw).jsonArray
            return arr.mapNotNull { elem ->
                (elem as? JsonObject)?.get("document") as? JsonObject
            }
        }
    }

    suspend fun fetchMovies(idToken: String? = null, includeDrafts: Boolean = false): List<Movie> =
        withContext(Dispatchers.IO) {
            val docs = if (includeDrafts) {
                listAllDocuments("movies", idToken)
            } else {
                queryPublishedMovies(idToken)
            }
            docs.map { FirestoreCodec.parseMovie(it) }
                .filter { includeDrafts || it.isPublished }
        }

    suspend fun getMovie(movieId: String, idToken: String?): Movie? = withContext(Dispatchers.IO) {
        getDocument("movies/${enc(movieId)}", idToken)?.let { FirestoreCodec.parseMovie(it) }
    }

    suspend fun saveMovie(movie: Movie, idToken: String, updatedBy: String) = withContext(Dispatchers.IO) {
        patchDocument("movies/${enc(movie.id)}", FirestoreCodec.encodeMovie(movie, updatedBy), idToken)
    }

    suspend fun deleteMovie(movieId: String, idToken: String) = withContext(Dispatchers.IO) {
        deleteDocument("movies/${enc(movieId)}", idToken)
    }

    /* ═══════════ TIMERS & GLOBAL CONFIG ═══════════ */
    suspend fun fetchTimers(idToken: String? = null): Pair<List<ReleaseTimer>, Boolean> {
        val (timers, cfg) = fetchTimersWithConfig(idToken)
        return timers to cfg.hideDefault
    }

    suspend fun fetchTimersWithConfig(idToken: String? = null): Pair<List<ReleaseTimer>, AppConfigDoc> =
        withContext(Dispatchers.IO) {
            var config = AppConfigDoc()
            val timers = mutableListOf<ReleaseTimer>()
            listAllDocuments("timers", idToken).forEach { doc ->
                val timer = FirestoreCodec.parseTimer(doc)
                if (timer.id == AppConfig.TIMER_CONFIG_ID || timer.isConfig) {
                    config = AppConfigDoc(
                        hideDefault = timer.hideDefault,
                        defaultTheme = timer.defaultTheme.ifBlank { "cap" },
                        customCategories = timer.customCategories
                    )
                } else {
                    timers.add(timer)
                }
            }
            timers to config
        }

    suspend fun getTimer(timerId: String, idToken: String): ReleaseTimer? = withContext(Dispatchers.IO) {
        getDocument("timers/${enc(timerId)}", idToken)?.let { FirestoreCodec.parseTimer(it) }
    }

    suspend fun saveTimer(timer: ReleaseTimer, idToken: String) = withContext(Dispatchers.IO) {
        patchDocument("timers/${enc(timer.id)}", FirestoreCodec.encodeTimer(timer), idToken)
    }

    suspend fun deleteTimer(timerId: String, idToken: String) = withContext(Dispatchers.IO) {
        deleteDocument("timers/${enc(timerId)}", idToken)
    }

    suspend fun setDefaultTimerHidden(hidden: Boolean, idToken: String) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "fields",
                buildJsonObject {
                    put("isConfig", FirestoreCodec.boolValue(true))
                    put("hideDefault", FirestoreCodec.boolValue(hidden))
                    put("updatedAt", FirestoreCodec.timestampNow())
                }
            )
        }
        patchDocument(
            "timers/${enc(AppConfig.TIMER_CONFIG_ID)}",
            body,
            idToken,
            listOf("isConfig", "hideDefault", "updatedAt")
        )
    }

    suspend fun setDefaultTheme(themeKey: String, idToken: String) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "fields",
                buildJsonObject {
                    put("isConfig", FirestoreCodec.boolValue(true))
                    put("defaultTheme", FirestoreCodec.stringValue(themeKey))
                    put("updatedAt", FirestoreCodec.timestampNow())
                }
            )
        }
        patchDocument(
            "timers/${enc(AppConfig.TIMER_CONFIG_ID)}",
            body,
            idToken,
            listOf("isConfig", "defaultTheme", "updatedAt")
        )
    }

    suspend fun setCustomCategories(categories: List<String>, idToken: String) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "fields",
                buildJsonObject {
                    put("isConfig", FirestoreCodec.boolValue(true))
                    put("customCategories", FirestoreCodec.stringArrayValue(categories))
                    put("updatedAt", FirestoreCodec.timestampNow())
                }
            )
        }
        patchDocument(
            "timers/${enc(AppConfig.TIMER_CONFIG_ID)}",
            body,
            idToken,
            listOf("isConfig", "customCategories", "updatedAt")
        )
    }

    /* ═══════════ USERS & ROLES ═══════════ */
    suspend fun getUserProfile(uid: String, idToken: String): AppUser? = withContext(Dispatchers.IO) {
        getDocument("users/${enc(uid)}", idToken)?.let { FirestoreCodec.parseUser(it) }
    }

    suspend fun upsertUserProfile(session: AuthSession) = withContext(Dispatchers.IO) {
        val existing = runCatching { getUserProfile(session.uid, session.idToken) }.getOrNull()
        val isAdminEmail = session.email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true)
        if (existing == null) {
            val body = buildJsonObject {
                put(
                    "fields",
                    buildJsonObject {
                        put("uid", FirestoreCodec.stringValue(session.uid))
                        put("email", FirestoreCodec.stringValue(session.email))
                        put("displayName", FirestoreCodec.stringValue(session.shownName))
                        put("photoURL", FirestoreCodec.stringValue(session.photoUrl))
                        put("role", FirestoreCodec.stringValue(if (isAdminEmail) "admin" else "user"))
                        put("createdAt", FirestoreCodec.timestampNow())
                        put("updatedAt", FirestoreCodec.timestampNow())
                    }
                )
            }
            patchDocument("users/${enc(session.uid)}", body, session.idToken)
        } else {
            val body = buildJsonObject {
                put(
                    "fields",
                    buildJsonObject {
                        put("email", FirestoreCodec.stringValue(session.email.ifEmpty { existing.email }))
                        put(
                            "displayName",
                            FirestoreCodec.stringValue(session.displayName.ifEmpty { existing.displayName })
                        )
                        put(
                            "photoURL",
                            FirestoreCodec.stringValue(session.photoUrl.ifEmpty { existing.photoUrl })
                        )
                        put("updatedAt", FirestoreCodec.timestampNow())
                    }
                )
            }
            patchDocument(
                "users/${enc(session.uid)}",
                body,
                session.idToken,
                listOf("email", "displayName", "photoURL", "updatedAt")
            )
        }
    }

    suspend fun fetchAllUsers(idToken: String): List<AppUser> = withContext(Dispatchers.IO) {
        listAllDocuments("users", idToken).map { FirestoreCodec.parseUser(it) }
    }

    suspend fun setUserRole(uid: String, role: String, idToken: String) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "fields",
                buildJsonObject {
                    put("role", FirestoreCodec.stringValue(role))
                    put("updatedAt", FirestoreCodec.timestampNow())
                }
            )
        }
        patchDocument("users/${enc(uid)}", body, idToken, listOf("role", "updatedAt"))
    }

    /* ═══════════ TRACKER ═══════════ */
    suspend fun fetchTracker(uid: String, idToken: String): TrackerState? = withContext(Dispatchers.IO) {
        getDocument("users/${enc(uid)}/private/tracker", idToken)?.let { FirestoreCodec.parseTracker(it) }
    }

    suspend fun saveTracker(uid: String, state: TrackerState, idToken: String) = withContext(Dispatchers.IO) {
        patchDocument("users/${enc(uid)}/private/tracker", FirestoreCodec.encodeTracker(state), idToken)
    }

    /* ═══════════ FEEDBACK ═══════════ */
    suspend fun submitFeedback(userEmail: String, message: String, idToken: String?) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "fields",
                buildJsonObject {
                    put("user", FirestoreCodec.stringValue(userEmail.ifEmpty { "Guest" }))
                    put("message", FirestoreCodec.stringValue(message))
                    put("createdAt", FirestoreCodec.timestampNow())
                }
            )
        }
        createDocument("feedbacks", body, idToken)
    }

    suspend fun fetchFeedbacks(idToken: String): List<FeedbackItem> = withContext(Dispatchers.IO) {
        listAllDocuments("feedbacks", idToken)
            .map { FirestoreCodec.parseFeedback(it) }
            .sortedByDescending { it.createdAtMillis }
    }

    suspend fun deleteFeedback(id: String, idToken: String) = withContext(Dispatchers.IO) {
        deleteDocument("feedbacks/${enc(id)}", idToken)
    }

    private fun parseError(raw: String, fallback: String): String {
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
        val msg = (obj?.get("error") as? JsonObject)?.get("message")?.jsonPrimitive?.content
        return if (!msg.isNullOrBlank()) msg else fallback
    }
}
