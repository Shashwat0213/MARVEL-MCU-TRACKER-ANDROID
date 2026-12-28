package com.shashwat.mcutracker.data

object AppConfig {
    const val FIREBASE_API_KEY = "AIzaSyAxiho1OLRry1mU8CRm6lQirUGQCVlNDWg"
    const val FIREBASE_PROJECT_ID = "marvel-mcu-tracker"
    const val ADMIN_EMAIL = "mcutrackersupport@gmail.com"
    const val RENDER_BACKEND_URL = "https://marvel-mcu-tracker.onrender.com"
    const val WEB3FORMS_ACCESS_KEY = "bc7dccc9-63ce-48a7-8eab-1d05811d824f"

    const val TIMER_CONFIG_ID = "default-settings"
    const val DEFAULT_COUNTDOWN_TITLE = "AVENGERS: DOOMSDAY"
    const val DEFAULT_COUNTDOWN_KICKER = "PHASE 6 • FINAL STORY TARGET"
    const val DEFAULT_COUNTDOWN_ISO = "2026-12-18T00:00:00+05:30"
    const val DEFAULT_COUNTDOWN_POSTER =
        "https://images.flickdirect.com/movies/avengers-doomsday/avengers-doomsday-poster.jpg"

    const val LOGIN_BG_URL =
        "https://image.tmdb.org/t/p/w1280/7WsyChQLEftFiDOVTGkv3hFpyyt.jpg"

    val FIRESTORE_BASE_URL =
        "https://firestore.googleapis.com/v1/projects/$FIREBASE_PROJECT_ID/databases/(default)/documents"

    fun safeUrl(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return ""
        return try {
            val uri = java.net.URI(value)
            val scheme = uri.scheme?.lowercase()
            if (scheme == "https" || scheme == "http") value else ""
        } catch (_: Exception) {
            ""
        }
    }

    fun makeSlug(text: String, prefix: String): String {
        val slug = text.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return slug.ifEmpty { "$prefix-${System.currentTimeMillis()}" }
    }
}
