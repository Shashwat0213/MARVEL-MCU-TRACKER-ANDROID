package com.shashwat.mcutracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class FeedbackEmailClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun send(userEmail: String, message: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = buildJsonObject {
                put("access_key", AppConfig.WEB3FORMS_ACCESS_KEY)
                put("subject", "⚡ New MCU Tracker Android Feedback")
                put("from_name", "MCU Tracker Android")
                put("user_email", userEmail.ifEmpty { "Guest" })
                put("message", message)
            }
            val req = Request.Builder()
                .url("https://api.web3forms.com/submit")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@use false
                val obj = json.parseToJsonElement(raw).jsonObject
                obj["success"]?.jsonPrimitive?.booleanOrNull ?: false
            }
        }.getOrDefault(false)
    }
}
