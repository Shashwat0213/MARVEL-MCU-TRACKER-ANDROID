package com.shashwat.mcutracker.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DownloadSaveLocation(val label: String, val desc: String) {
    APP_ONLY("App Only", "Private app storage (fast, deleted if app uninstalled)"),
    PHONE_STORAGE("Phone Storage", "Public Download/MCU Tracker folder (stays safe forever)"),
    BOTH("Both", "Keep copy in App AND Phone Download/MCU Tracker")
}

class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("mcu_tracker_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    var hasVisited: Boolean
        get() = prefs.getBoolean(KEY_VISITED, false)
        set(value) = prefs.edit().putBoolean(KEY_VISITED, value).apply()

    var guestName: String
        get() = prefs.getString(KEY_GUEST_NAME, "Guest")?.trim().orEmpty().ifEmpty { "Guest" }
        set(value) = prefs.edit().putString(KEY_GUEST_NAME, value.trim().take(24)).apply()

    var heroTheme: HeroThemeKey
        get() {
            val saved = prefs.getString(KEY_THEME, HeroThemeKey.CAP.name)
            return if (saved.equals("STARK", ignoreCase = true)) {
                HeroThemeKey.CAP
            } else {
                HeroThemeKey.entries.firstOrNull { it.name == saved } ?: HeroThemeKey.CAP
            }
        }
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var heroThemeManual: Boolean
        get() = prefs.getBoolean(KEY_THEME_MANUAL, false)
        set(value) = prefs.edit().putBoolean(KEY_THEME_MANUAL, value).apply()

    var defaultTheme: HeroThemeKey
        get() {
            val saved = prefs.getString(KEY_DEFAULT_THEME, HeroThemeKey.CAP.name)
            return HeroThemeKey.fromConfigKey(saved) ?: HeroThemeKey.CAP
        }
        set(value) = prefs.edit().putString(KEY_DEFAULT_THEME, value.name.lowercase()).apply()

    var customCategories: List<String>
        get() {
            val raw = prefs.getString(KEY_CUSTOM_CATEGORIES, null) ?: return emptyList()
            return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }
        set(value) = prefs.edit().putString(KEY_CUSTOM_CATEGORIES, json.encodeToString(value)).apply()

    var lightMode: Boolean
        get() = prefs.getBoolean(KEY_LIGHT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_LIGHT_MODE, value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, value).apply()

    var downloadSaveLocation: DownloadSaveLocation
        get() {
            val saved = prefs.getString(KEY_DOWNLOAD_LOCATION, DownloadSaveLocation.APP_ONLY.name)
            return DownloadSaveLocation.entries.firstOrNull { it.name == saved } ?: DownloadSaveLocation.APP_ONLY
        }
        set(value) = prefs.edit().putString(KEY_DOWNLOAD_LOCATION, value.name).apply()

    var localOwnerUid: String
        get() = prefs.getString(KEY_OWNER_UID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_OWNER_UID, value).apply()

    fun saveSession(session: AuthSession?) {
        if (session == null) {
            prefs.edit().remove(KEY_SESSION).apply()
        } else {
            prefs.edit().putString(KEY_SESSION, json.encodeToString(session)).apply()
        }
    }

    fun loadSession(): AuthSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return runCatching { json.decodeFromString<AuthSession>(raw) }.getOrNull()
    }

    fun saveTracker(tracker: TrackerState) {
        prefs.edit().putString(KEY_TRACKER, json.encodeToString(tracker)).apply()
    }

    fun loadTracker(): TrackerState {
        val raw = prefs.getString(KEY_TRACKER, null) ?: return TrackerState()
        return runCatching { json.decodeFromString<TrackerState>(raw) }.getOrDefault(TrackerState())
    }

    fun saveMoviesCache(movies: List<Movie>) {
        prefs.edit().putString(KEY_MOVIES_CACHE, json.encodeToString(movies)).apply()
    }

    fun loadMoviesCache(): List<Movie> {
        val raw = prefs.getString(KEY_MOVIES_CACHE, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Movie>>(raw) }.getOrDefault(emptyList())
    }

    fun saveTimersCache(timers: List<ReleaseTimer>, hideDefault: Boolean) {
        prefs.edit()
            .putString(KEY_TIMERS_CACHE, json.encodeToString(timers))
            .putBoolean(KEY_HIDE_DEFAULT_TIMER, hideDefault)
            .apply()
    }

    fun loadTimersCache(): Pair<List<ReleaseTimer>, Boolean> {
        val raw = prefs.getString(KEY_TIMERS_CACHE, null)
        val timers = if (raw != null) {
            runCatching { json.decodeFromString<List<ReleaseTimer>>(raw) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return timers to prefs.getBoolean(KEY_HIDE_DEFAULT_TIMER, false)
    }

    fun saveKnownMovieIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_KNOWN_MOVIE_IDS, ids).apply()
    }

    fun loadKnownMovieIds(): Set<String>? {
        return prefs.getStringSet(KEY_KNOWN_MOVIE_IDS, null)?.toSet()
    }

    private companion object {
        const val KEY_VISITED = "visited"
        const val KEY_GUEST_NAME = "guest_name"
        const val KEY_THEME = "hero_theme"
        const val KEY_THEME_MANUAL = "hero_theme_manual"
        const val KEY_DEFAULT_THEME = "admin_default_theme"
        const val KEY_CUSTOM_CATEGORIES = "custom_categories"
        const val KEY_LIGHT_MODE = "light_mode"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_DOWNLOAD_LOCATION = "download_save_location"
        const val KEY_OWNER_UID = "local_owner_uid"
        const val KEY_SESSION = "auth_session"
        const val KEY_TRACKER = "tracker_state"
        const val KEY_MOVIES_CACHE = "movies_cache"
        const val KEY_TIMERS_CACHE = "timers_cache"
        const val KEY_HIDE_DEFAULT_TIMER = "hide_default_timer"
        const val KEY_KNOWN_MOVIE_IDS = "known_movie_ids"
    }
}
