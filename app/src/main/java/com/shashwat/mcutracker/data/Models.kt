package com.shashwat.mcutracker.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class HeroThemeKey(
    val displayName: String,
    val emoji: String,
    val posterTitle: String,
    val posterSubtitle: String,
    val posterUrl: String
) {
    STARK(
        displayName = "Stark",
        emoji = "🤖",
        posterTitle = "Iron Man",
        posterSubtitle = "Stark Tech • Phase 1",
        posterUrl = "https://image.tmdb.org/t/p/w500/78lPtwv72eTNqFW9COBYI0dWDJa.jpg"
    ),
    ASGARD(
        displayName = "Asgard",
        emoji = "🌩️",
        posterTitle = "Thor",
        posterSubtitle = "Asgard • Phase 1",
        posterUrl = "https://image.tmdb.org/t/p/w500/rzRwTcFvttcN1ZpX2xv4j3tSdJu.jpg"
    ),
    HULK(
        displayName = "Hulk",
        emoji = "💚",
        posterTitle = "The Incredible Hulk",
        posterSubtitle = "Hulk Smash • Phase 1",
        posterUrl = "https://image.tmdb.org/t/p/w500/gKzYx79y0AQTL4UAk1cBQJ3nvrm.jpg"
    ),
    WAKANDA(
        displayName = "Wakanda",
        emoji = "🐾",
        posterTitle = "Black Panther",
        posterSubtitle = "Wakanda Forever • Phase 3",
        posterUrl = "https://image.tmdb.org/t/p/w500/uxzzxijgPIY7slzFvMotPv8wjKA.jpg"
    ),
    SANCTUM(
        displayName = "Sanctum",
        emoji = "🪄",
        posterTitle = "Doctor Strange",
        posterSubtitle = "Sanctum • Phase 3",
        posterUrl = "https://image.tmdb.org/t/p/w500/uGBVj3bEbCoZbDjjl9wTxcygko1.jpg"
    ),
    DOOMSDAY(
        displayName = "Doomsday",
        emoji = "☠️",
        posterTitle = "Avengers: Doomsday",
        posterSubtitle = "Doomsday • Phase 6",
        posterUrl = "https://image.tmdb.org/t/p/w500/8cdWjvZQUExUUTzyp4t6EDMubfO.jpg"
    ),
    SPIDERVERSE(
        displayName = "Spider-Verse",
        emoji = "🕷️",
        posterTitle = "Spider-Man",
        posterSubtitle = "Spider-Verse • Phase 4",
        posterUrl = "https://image.tmdb.org/t/p/w500/1g0dhYtq4irTY1GPXvft6k4YLjm.jpg"
    )
}

@Immutable
@Serializable
data class AuthSession(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val idToken: String = "",
    val refreshToken: String = "",
    val expiresAtMillis: Long = 0L,
    val role: String = "user"
) {
    val shownName: String
        get() = displayName.trim().ifEmpty {
            email.substringBefore("@").ifEmpty { "User" }
        }

    val isAdmin: Boolean
        get() = role == "admin" || email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true)
}

@Immutable
@Serializable
data class Movie(
    val id: String = "",
    val title: String = "",
    val type: String = "movie", // movie | series | special
    val year: Int? = null,
    val releaseDate: String = "",
    val rating: Double = 0.0,
    val runtime: Int? = null,
    val phase: String = "MCU",
    val importance: String = "Important",
    val timelineSlot: Int = 999,
    val poster: String = "",
    val backdrop: String = "",
    val trailer: String = "",
    val downloadUrl: String = "",
    val watchUrl: String = "",
    val description: String = "",
    val cast: String = "",
    val genres: String = "",
    val status: String = "published" // published | draft
) {
    val isPublished: Boolean
        get() = status.isBlank() || status == "published"

    val hasAssignedSlot: Boolean
        get() = timelineSlot in 0 until 999

    val genreList: List<String>
        get() = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val typeBadge: String
        get() = when (type) {
            "series" -> "📺 WEB SERIES"
            "special" -> "⭐ SPECIAL"
            else -> "🎬 MOVIE"
        }
}

@Immutable
@Serializable
data class ReleaseTimer(
    val id: String = "",
    val title: String = "",
    val targetDate: String = "", // ISO-8601
    val poster: String = "",
    val subtitle: String = "",
    val isConfig: Boolean = false,
    val hideDefault: Boolean = false
)

@Immutable
@Serializable
data class AppUser(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = "user"
) {
    val isPrimaryAdmin: Boolean
        get() = email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true)
}

@Immutable
@Serializable
data class FeedbackItem(
    val id: String = "",
    val user: String = "Guest",
    val message: String = "",
    val createdAtMillis: Long = 0L
)

@Immutable
@Serializable
data class TrackerState(
    val watched: Map<String, Boolean> = emptyMap(),
    val favorites: Map<String, Boolean> = emptyMap(),
    val dropped: Map<String, Boolean> = emptyMap()
) {
    val isEmpty: Boolean
        get() = watched.isEmpty() && favorites.isEmpty() && dropped.isEmpty()
}

@Immutable
@Serializable
data class TmdbSearchItem(
    val id: Long,
    val title: String,
    val year: String,
    val rating: Double,
    val posterUrl: String
)

@Immutable
@Serializable
data class TmdbDetails(
    val slug: String,
    val title: String,
    val type: String,
    val year: String,
    val releaseDate: String,
    val rating: Double,
    val runtime: Int?,
    val poster: String,
    val backdrop: String,
    val trailer: String,
    val description: String,
    val cast: String,
    val genres: String
)

enum class MovieFilter(val label: String) {
    ALL("All"),
    MOVIE("Movies"),
    SERIES("Series"),
    SPECIAL("Specials"),
    WATCHED("Watched"),
    UNWATCHED("Unwatched"),
    FAVORITES("Favorites"),
    DROPPED("Dropped")
}

enum class MovieSort(val label: String) {
    STORY_ORDER("Story Order"),
    TITLE("Title"),
    YEAR("Release Year"),
    RATING("Rating"),
    PHASE("Phase")
}

enum class MainTab(val label: String) {
    HOME("Home"),
    CATALOG("Catalog"),
    DOWNLOADS("Downloads"),
    SETTINGS("Settings")
}

enum class AdminTab(val label: String) {
    DASHBOARD("Stats"),
    ADD("Add/Edit"),
    CATALOG("Catalog"),
    TIMERS("Timers"),
    USERS("Users"),
    FEEDBACK("Feedback")
}
