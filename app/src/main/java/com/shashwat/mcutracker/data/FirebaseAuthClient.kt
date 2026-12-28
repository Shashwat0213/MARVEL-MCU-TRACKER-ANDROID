package com.shashwat.mcutracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class FirebaseAuthClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val key = AppConfig.FIREBASE_API_KEY

    suspend fun signIn(email: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }
        val obj = post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$key", body)
        val expiresIn = obj["expiresIn"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
        AuthSession(
            uid = obj["localId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            email = obj["email"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            displayName = obj["displayName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            photoUrl = obj["profilePicture"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            idToken = obj["idToken"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            refreshToken = obj["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            expiresAtMillis = System.currentTimeMillis() + (expiresIn - 120L).coerceAtLeast(60L) * 1000L
        )
    }

    suspend fun signUp(name: String, email: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }
        val obj = post("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$key", body)
        val expiresIn = obj["expiresIn"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
        val session = AuthSession(
            uid = obj["localId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            email = obj["email"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            displayName = name.trim(),
            idToken = obj["idToken"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            refreshToken = obj["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            expiresAtMillis = System.currentTimeMillis() + (expiresIn - 120L).coerceAtLeast(60L) * 1000L
        )
        if (name.isNotBlank() && session.idToken.isNotBlank()) {
            runCatching { updateDisplayName(session.idToken, name.trim()) }
        }
        session
    }

    suspend fun updateDisplayName(idToken: String, displayName: String): Unit = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("idToken", idToken)
            put("displayName", displayName.trim())
            put("returnSecureToken", false)
        }
        post("https://identitytoolkit.googleapis.com/v1/accounts:update?key=$key", body)
    }

    suspend fun sendPasswordReset(email: String): Unit = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("requestType", "PASSWORD_RESET")
            put("email", email.trim())
        }
        post("https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=$key", body)
    }

    suspend fun refreshSession(session: AuthSession): AuthSession = withContext(Dispatchers.IO) {
        if (session.refreshToken.isBlank()) return@withContext session
        val body = "grant_type=refresh_token&refresh_token=${java.net.URLEncoder.encode(session.refreshToken, "UTF-8")}"
        val req = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=$key")
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IllegalStateException("Session expired. Please sign in again.")
            val obj = json.parseToJsonElement(raw).jsonObject
            val expiresIn = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
            session.copy(
                idToken = obj["id_token"]?.jsonPrimitive?.contentOrNull ?: session.idToken,
                refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: session.refreshToken,
                expiresAtMillis = System.currentTimeMillis() + (expiresIn - 120L).coerceAtLeast(60L) * 1000L
            )
        }
    }

    suspend fun lookupUser(idToken: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("idToken", idToken) }
        val obj = runCatching {
            post("https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=$key", body)
        }.getOrNull() ?: return@withContext null
        val user = obj["users"]?.jsonArray?.firstOrNull() as? JsonObject ?: return@withContext null
        val displayName = user["displayName"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val photo = user["photoUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
        displayName to photo
    }

    private fun post(url: String, body: JsonObject): JsonObject {
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            if (!res.isSuccessful || obj == null) {
                val code = (obj?.get("error") as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty()
                throw IllegalStateException(friendlyAuthError(code))
            }
            return obj
        }
    }

    private fun friendlyAuthError(code: String): String = when {
        code.contains("INVALID_LOGIN_CREDENTIALS") || code.contains("INVALID_PASSWORD") || code.contains("EMAIL_NOT_FOUND") ->
            "Email or password is incorrect."
        code.contains("EMAIL_EXISTS") ->
            "That email is already registered."
        code.contains("WEAK_PASSWORD") ->
            "Password must be at least 6 characters."
        code.contains("INVALID_EMAIL") ->
            "Please enter a valid email address."
        code.contains("USER_DISABLED") ->
            "This account has been disabled."
        code.contains("TOO_MANY_ATTEMPTS_TRY_LATER") ->
            "Too many attempts. Please wait a minute and try again."
        code.contains("OPERATION_NOT_ALLOWED") ->
            "Email/Password sign-in is disabled in Firebase."
        code.isNotBlank() -> code.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
        else -> "Authentication failed. Please try again."
    }
}
