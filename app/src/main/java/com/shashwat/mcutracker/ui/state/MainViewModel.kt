package com.shashwat.mcutracker.ui.state

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.shashwat.mcutracker.McuTrackerApp
import com.shashwat.mcutracker.data.AdminTab
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.AppUser
import com.shashwat.mcutracker.data.AuthSession
import com.shashwat.mcutracker.data.FeedbackEmailClient
import com.shashwat.mcutracker.data.FeedbackItem
import com.shashwat.mcutracker.data.FirebaseAuthClient
import com.shashwat.mcutracker.data.FirestoreClient
import com.shashwat.mcutracker.data.GoogleSignInHelper
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.data.LocalStore
import com.shashwat.mcutracker.data.MainTab
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.MovieFilter
import com.shashwat.mcutracker.data.MovieSort
import com.shashwat.mcutracker.data.NotificationHelper
import com.shashwat.mcutracker.data.ReleaseTimer
import com.shashwat.mcutracker.data.SoundFx
import com.shashwat.mcutracker.data.TmdbBackendClient
import com.shashwat.mcutracker.data.TmdbDetails
import com.shashwat.mcutracker.data.TmdbSearchItem
import com.shashwat.mcutracker.data.TrackerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.Instant

@Immutable
data class AdminDashboardStats(
    val userCount: Int = 0,
    val movieCount: Int = 0,
    val totalWatched: Int = 0,
    val totalFavorites: Int = 0,
    val topMovies: List<Pair<String, Int>> = emptyList()
)

@Immutable
data class BrowserTarget(
    val title: String,
    val url: String
)

@Immutable
data class MainUiState(
    val isBooting: Boolean = true,
    val showAuthScreen: Boolean = false,
    val isGuest: Boolean = false,
    val session: AuthSession? = null,
    val guestName: String = "Guest",
    val authBusy: Boolean = false,
    val authError: String = "",
    val heroTheme: HeroThemeKey = HeroThemeKey.CAP,
    val defaultTheme: HeroThemeKey = HeroThemeKey.CAP,
    val customCategories: List<String> = emptyList(),
    val activeCategoryFilter: String? = null,
    val lightMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val isOffline: Boolean = false,
    val currentTab: MainTab = MainTab.HOME,
    val movies: List<Movie> = emptyList(),
    val isLoadingMovies: Boolean = false,
    val moviesError: String? = null,
    val timers: List<ReleaseTimer> = emptyList(),
    val hideDefaultTimer: Boolean = false,
    val tracker: TrackerState = TrackerState(),
    val syncStatus: String = "Local",
    val syncErrorDetail: String = "",
    val searchQuery: String = "",
    val filter: MovieFilter = MovieFilter.ALL,
    val sort: MovieSort = MovieSort.STORY_ORDER,
    val selectedMovie: Movie? = null,
    val showSettings: Boolean = false,
    val showFeedback: Boolean = false,
    val browserTarget: BrowserTarget? = null,
    val showAdmin: Boolean = false,
    val adminTab: AdminTab = AdminTab.DASHBOARD,
    val adminBusy: Boolean = false,
    val adminDashboard: AdminDashboardStats = AdminDashboardStats(),
    val adminMovies: List<Movie> = emptyList(),
    val adminUsers: List<AppUser> = emptyList(),
    val adminFeedbacks: List<FeedbackItem> = emptyList(),
    val tmdbResults: List<TmdbSearchItem> = emptyList(),
    val tmdbStatus: String = "",
    val tmdbBusy: Boolean = false,
    val timerTmdbResults: List<TmdbSearchItem> = emptyList(),
    val timerTmdbStatus: String = "",
    val timerTmdbBusy: Boolean = false,
    val tmdbPrefill: TmdbDetails? = null,
    val editingMovie: Movie? = null,
    val editingTimer: ReleaseTimer? = null
) {
    val shownName: String
        get() = session?.shownName ?: guestName

    val isAdmin: Boolean
        get() = session?.isAdmin == true

    val totalCount: Int
        get() = movies.size

    val watchedCount: Int
        get() = movies.count { tracker.watched[it.id] == true }

    val favoriteCount: Int
        get() = movies.count { tracker.favorites[it.id] == true }

    val droppedCount: Int
        get() = movies.count { tracker.dropped[it.id] == true && tracker.watched[it.id] != true }

    val activeTotal: Int
        get() = (totalCount - droppedCount).coerceAtLeast(0)

    val remainingCount: Int
        get() = (totalCount - watchedCount - droppedCount).coerceAtLeast(0)

    val progressPercent: Int
        get() = if (activeTotal > 0) ((watchedCount.toDouble() / activeTotal) * 100.0).toInt().coerceIn(0, 100) else 0

    val recommendedNext: Movie?
        get() = movies.sortedWith(storyOrderComparator)
            .firstOrNull { tracker.watched[it.id] != true && tracker.dropped[it.id] != true }

    val activeCountdownTimer: ReleaseTimer?
        get() {
            val now = System.currentTimeMillis()
            return timers
                .mapNotNull { t ->
                    val ms = runCatching { Instant.parse(t.targetDate).toEpochMilli() }.getOrNull()
                    if (ms != null && ms > now) ms to t else null
                }
                .minByOrNull { it.first }
                ?.second
        }

    val filteredMovies: List<Movie>
        get() {
            val q = searchQuery.trim().lowercase()
            val catFilter = activeCategoryFilter?.trim()?.takeIf { it.isNotEmpty() }
            val list = movies.filter { m ->
                val matchesSearch = q.isEmpty() ||
                    m.title.lowercase().contains(q) ||
                    m.description.lowercase().contains(q) ||
                    m.cast.lowercase().contains(q) ||
                    m.genres.lowercase().contains(q) ||
                    m.phase.lowercase().contains(q) ||
                    m.category.lowercase().contains(q) ||
                    (m.year?.toString()?.contains(q) == true)

                val matchesFilter = if (catFilter != null) {
                    m.category.equals(catFilter, ignoreCase = true)
                } else when (filter) {
                    MovieFilter.ALL -> true
                    MovieFilter.MOVIE -> m.type == "movie" || m.type.isBlank()
                    MovieFilter.SERIES -> m.type == "series"
                    MovieFilter.SPECIAL -> m.type == "special"
                    MovieFilter.PRE_MCU -> m.type == "pre-mcu" || m.category.contains("pre-mcu", ignoreCase = true)
                    MovieFilter.WATCHED -> tracker.watched[m.id] == true
                    MovieFilter.UNWATCHED -> tracker.watched[m.id] != true && tracker.dropped[m.id] != true
                    MovieFilter.FAVORITES -> tracker.favorites[m.id] == true
                    MovieFilter.DROPPED -> tracker.dropped[m.id] == true
                }
                matchesSearch && matchesFilter
            }
            return when (sort) {
                MovieSort.TITLE -> list.sortedBy { it.title.lowercase() }
                MovieSort.YEAR -> list.sortedWith(
                    compareBy<Movie>({ it.year ?: 9999 }, { it.releaseDate }).then(storyOrderComparator)
                )
                MovieSort.RATING -> list.sortedWith(
                    compareByDescending<Movie> { it.rating }.thenBy { it.title.lowercase() }
                )
                MovieSort.PHASE -> list.sortedWith(
                    Comparator<Movie> { a, b -> compareNatural(a.phase, b.phase) }.then(storyOrderComparator)
                )
                MovieSort.STORY_ORDER -> list.sortedWith(storyOrderComparator)
            }
        }

    companion object {
        val storyOrderComparator: Comparator<Movie> = Comparator { a, b ->
            val sa = if (a.timelineSlot >= 0) a.timelineSlot else 9999
            val sb = if (b.timelineSlot >= 0) b.timelineSlot else 9999
            val c = sa.compareTo(sb)
            if (c != 0) c else a.title.compareTo(b.title, ignoreCase = true)
        }

        private fun compareNatural(a: String, b: String): Int {
            val regex = Regex("(\\d+)|(\\D+)")
            val partsA = regex.findAll(a.lowercase()).map { it.value }.toList()
            val partsB = regex.findAll(b.lowercase()).map { it.value }.toList()
            val min = minOf(partsA.size, partsB.size)
            for (i in 0 until min) {
                val na = partsA[i].toIntOrNull()
                val nb = partsB[i].toIntOrNull()
                val cmp = if (na != null && nb != null) na.compareTo(nb) else partsA[i].compareTo(partsB[i])
                if (cmp != 0) return cmp
            }
            return partsA.size.compareTo(partsB.size)
        }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as McuTrackerApp
    private val store = LocalStore(application)
    private val authClient = FirebaseAuthClient(app.httpClient)
    private val firestore = FirestoreClient(app.httpClient)
    private val tmdbClient = TmdbBackendClient(app.tmdbHttpClient)
    private val emailClient = FeedbackEmailClient(app.httpClient)
    private val fbAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val fbDb: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val _state = MutableStateFlow(
        MainUiState(
            heroTheme = store.heroTheme,
            defaultTheme = store.defaultTheme,
            customCategories = store.customCategories,
            lightMode = store.lightMode,
            soundEnabled = store.soundEnabled,
            notificationsEnabled = store.notificationsEnabled,
            guestName = store.guestName
        )
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts = _toasts.asSharedFlow()

    private var cloudSaveJob: Job? = null
    private var moviesListener: ListenerRegistration? = null
    private var timersListener: ListenerRegistration? = null
    private var trackerListener: ListenerRegistration? = null
    private var tmdbSeq = 0
    private var timerTmdbSeq = 0
    private var cloudReadyUid: String? = null
    private var initialMoviesSnapshotHandled = false
    private var initialTimersSnapshotHandled = false
    private var lastActiveTimerId: String? = null
    private var pendingDeepLinkMovieId: String? = null

    init {
        SoundFx.enabled = store.soundEnabled
        bootstrap()
    }

    override fun onCleared() {
        super.onCleared()
        moviesListener?.remove()
        timersListener?.remove()
        trackerListener?.remove()
    }

    fun showToast(message: String) {
        _toasts.tryEmit(message)
    }

    private fun toast(message: String) {
        _toasts.tryEmit(message)
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val (cachedMovies, cachedTracker, cachedTimersPair) = withContext(Dispatchers.IO) {
                Triple(store.loadMoviesCache(), store.loadTracker(), store.loadTimersCache())
            }
            val savedSession = withContext(Dispatchers.IO) { store.loadSession() }
            _state.update {
                it.copy(
                    movies = cachedMovies,
                    tracker = cachedTracker,
                    timers = cachedTimersPair.first,
                    hideDefaultTimer = cachedTimersPair.second
                )
            }

            // Start real-time Firestore listeners for movies & timers (offline cached + live updates)
            attachCatalogListeners()

            // Prefer live FirebaseAuth currentUser (works for both Google & Email/Password)
            val fbUser = runCatching { fbAuth.currentUser }.getOrNull()
            if (fbUser != null) {
                val full = buildSessionFromFirebaseUser(fbUser)
                finishSignedInSession(full, showWelcomeToast = false)
            } else if (savedSession != null && savedSession.uid.isNotBlank()) {
                val refreshed = runCatching { authClient.refreshSession(savedSession) }.getOrNull()
                if (refreshed != null) {
                    val enriched = hydrateSession(refreshed)
                    finishSignedInSession(enriched, showWelcomeToast = false)
                } else {
                    store.saveSession(null)
                    _state.update { it.copy(session = null, isGuest = false, showAuthScreen = true) }
                }
            } else if (store.hasVisited) {
                _state.update {
                    it.copy(
                        isGuest = true,
                        showAuthScreen = false,
                        syncStatus = "Guest (Local)"
                    )
                }
            } else {
                _state.update { it.copy(showAuthScreen = true) }
            }

            // Also kick initial REST catalog refresh if Firebase SDK wasn't yet synced
            if (cachedMovies.isEmpty()) {
                refreshCatalog(silent = true)
            }
            _state.update { it.copy(isBooting = false) }
        }
    }

    private suspend fun buildSessionFromFirebaseUser(user: FirebaseUser): AuthSession {
        val tokenResult = runCatching { user.getIdToken(false).await() }.getOrNull()
        val idToken = tokenResult?.token.orEmpty()
        val expiresAt = (tokenResult?.expirationTimestamp ?: (System.currentTimeMillis() / 1000L + 3600L)) * 1000L - 120_000L
        val profile = runCatching {
            val snap = fbDb.collection("users").document(user.uid).get().await()
            if (snap.exists()) snap.data else null
        }.getOrNull()
        val isOwnerEmail = user.email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true)
        val role = when {
            profile?.get("role") == "admin" -> "admin"
            isOwnerEmail -> "admin"
            else -> "user"
        }
        val display = user.displayName?.takeIf { it.isNotBlank() }
            ?: (profile?.get("displayName") as? String).orEmpty()
        val photo = user.photoUrl?.toString()?.takeIf { it.isNotBlank() }
            ?: (profile?.get("photoURL") as? String).orEmpty()

        return AuthSession(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = display,
            photoUrl = photo,
            idToken = idToken,
            expiresAtMillis = expiresAt,
            role = role
        )
    }

    private suspend fun ensureUserProfileInFirestore(session: AuthSession) {
        runCatching {
            val ref = fbDb.collection("users").document(session.uid)
            val snap = ref.get().await()
            val isOwnerEmail = session.email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true)
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "uid" to session.uid,
                        "email" to session.email,
                        "displayName" to session.shownName,
                        "photoURL" to session.photoUrl,
                        "role" to if (isOwnerEmail) "admin" else "user",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "email" to session.email.ifEmpty { snap.getString("email").orEmpty() },
                        "displayName" to session.displayName.ifEmpty { snap.getString("displayName").orEmpty() },
                        "photoURL" to session.photoUrl.ifEmpty { snap.getString("photoURL").orEmpty() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
        }
    }

    private suspend fun ensureValidSession(): AuthSession {
        val current = _state.value.session ?: throw IllegalStateException("Please sign in first.")
        val fbUser = runCatching { fbAuth.currentUser }.getOrNull()
        if (fbUser != null) {
            val tokenRes = fbUser.getIdToken(System.currentTimeMillis() >= current.expiresAtMillis).await()
            val fresh = current.copy(
                idToken = tokenRes.token.orEmpty(),
                expiresAtMillis = tokenRes.expirationTimestamp * 1000L - 120_000L
            )
            store.saveSession(fresh)
            _state.update { it.copy(session = fresh) }
            return fresh
        }
        return if (System.currentTimeMillis() >= current.expiresAtMillis) {
            val refreshed = authClient.refreshSession(current).copy(role = current.role)
            store.saveSession(refreshed)
            _state.update { it.copy(session = refreshed) }
            refreshed
        } else {
            current
        }
    }

    private suspend fun hydrateSession(session: AuthSession): AuthSession {
        val lookup = authClient.lookupUser(session.idToken)
        val withProfile = if (lookup != null) {
            session.copy(
                displayName = lookup.first.ifEmpty { session.displayName },
                photoUrl = lookup.second.ifEmpty { session.photoUrl }
            )
        } else {
            session
        }
        val profile = runCatching { firestore.getUserProfile(withProfile.uid, withProfile.idToken) }.getOrNull()
        val role = when {
            profile?.role == "admin" -> "admin"
            withProfile.email.equals(AppConfig.ADMIN_EMAIL, ignoreCase = true) -> "admin"
            else -> "user"
        }
        return withProfile.copy(
            displayName = withProfile.displayName.ifEmpty { profile?.displayName.orEmpty() },
            photoUrl = withProfile.photoUrl.ifEmpty { profile?.photoUrl.orEmpty() },
            role = role
        )
    }

    private suspend fun finishSignedInSession(full: AuthSession, showWelcomeToast: Boolean) {
        ensureUserProfileInFirestore(full)
        store.saveSession(full)
        store.hasVisited = true
        _state.update {
            it.copy(
                session = full,
                isGuest = false,
                showAuthScreen = false,
                authBusy = false,
                syncStatus = "Loading cloud…",
                syncErrorDetail = ""
            )
        }
        attachTrackerListener(full.uid)
        tryOpenPendingDeepLink()
        if (showWelcomeToast) {
            SoundFx.success()
            toast("✓ Signed in as ${full.shownName}")
        }
    }

    /* ═══════════ REAL-TIME FIRESTORE LISTENERS ═══════════ */
    private fun attachCatalogListeners() {
        runCatching {
            moviesListener?.remove()
            moviesListener = fbDb.collection("movies")
                .whereEqualTo("status", "published")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        _state.update {
                            if (it.movies.isEmpty()) {
                                it.copy(
                                    isLoadingMovies = false,
                                    moviesError = error.message ?: "Permission denied loading movies."
                                )
                            } else {
                                it
                            }
                        }
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val parsed = snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        docToMovie(doc.id, data)
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        val knownIds = store.loadKnownMovieIds()
                        val currentIds = parsed.map { it.id }.toSet()
                        if (knownIds != null && initialMoviesSnapshotHandled) {
                            val newlyAdded = parsed.filter { it.id !in knownIds }
                            if (newlyAdded.isNotEmpty()) {
                                val first = newlyAdded.first()
                                val title = if (newlyAdded.size == 1) "🎬 New MCU Release Added!" else "🎬 ${newlyAdded.size} New Titles Added!"
                                val body = if (newlyAdded.size == 1) {
                                    "${first.title} is now live in MCU Tracker."
                                } else {
                                    "${first.title} and ${newlyAdded.size - 1} more are now live!"
                                }
                                NotificationHelper.showUpdateNotification(app, title, body, id = 1101)
                            }
                        }
                        store.saveKnownMovieIds(currentIds)
                        store.saveMoviesCache(parsed)
                        initialMoviesSnapshotHandled = true
                    }
                    _state.update { it.copy(movies = parsed, isLoadingMovies = false, moviesError = null) }
                    tryOpenPendingDeepLink()
                }

            timersListener?.remove()
            timersListener = fbDb.collection("timers")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    var hideDefault = false
                    var cfgDefaultTheme = store.defaultTheme
                    var cfgCustomCategories = store.customCategories
                    val timers = mutableListOf<ReleaseTimer>()
                    snapshot.documents.forEach { doc ->
                        val data = doc.data ?: return@forEach
                        val isConfig = data["isConfig"] as? Boolean ?: false
                        if (doc.id == AppConfig.TIMER_CONFIG_ID || isConfig) {
                            hideDefault = data["hideDefault"] as? Boolean ?: false
                            HeroThemeKey.fromConfigKey(data["defaultTheme"] as? String)?.let {
                                cfgDefaultTheme = it
                            }
                            val rawCats = data["customCategories"] as? List<*>
                            if (rawCats != null) {
                                cfgCustomCategories = rawCats.mapNotNull { it?.toString()?.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                            }
                        } else {
                            timers.add(
                                ReleaseTimer(
                                    id = doc.id,
                                    title = (data["title"] as? String).orEmpty(),
                                    targetDate = (data["targetDate"] as? String).orEmpty(),
                                    poster = (data["poster"] as? String).orEmpty(),
                                    subtitle = (data["subtitle"] as? String).orEmpty()
                                )
                            )
                        }
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        store.saveTimersCache(timers, hideDefault)
                        store.defaultTheme = cfgDefaultTheme
                        store.customCategories = cfgCustomCategories
                        if (!store.heroThemeManual) {
                            store.heroTheme = cfgDefaultTheme
                        }
                    }
                    val prevTimerId = lastActiveTimerId
                    _state.update {
                        it.copy(
                            timers = timers,
                            hideDefaultTimer = hideDefault,
                            defaultTheme = cfgDefaultTheme,
                            customCategories = cfgCustomCategories,
                            heroTheme = if (!store.heroThemeManual) cfgDefaultTheme else it.heroTheme
                        )
                    }
                    val newTimer = _state.value.activeCountdownTimer
                    if (initialTimersSnapshotHandled && newTimer != null && newTimer.id != prevTimerId) {
                        NotificationHelper.showUpdateNotification(
                            app,
                            "⏱️ Countdown Updated!",
                            "Now counting down to ${newTimer.title}.",
                            id = 1102
                        )
                    }
                    lastActiveTimerId = newTimer?.id
                    initialTimersSnapshotHandled = true
                }
        }
    }

    private fun attachTrackerListener(uid: String) {
        trackerListener?.remove()
        trackerListener = null
        cloudReadyUid = null

        // If restored via REST without live FirebaseAuth SDK user, sync cleanly via REST token
        // instead of attaching an unauthenticated listener that triggers PERMISSION_DENIED.
        if (runCatching { fbAuth.currentUser }.getOrNull() == null) {
            viewModelScope.launch {
                runCatching {
                    val valid = ensureValidSession()
                    val cloudTracker = firestore.fetchTracker(uid, valid.idToken)
                    val local = _state.value.tracker
                    val localIsGuest = store.localOwnerUid.isEmpty()
                    val merged = when {
                        cloudTracker == null -> local
                        localIsGuest && !local.isEmpty -> {
                            val w = cloudTracker.watched + local.watched
                            val f = cloudTracker.favorites + local.favorites
                            val d = (cloudTracker.dropped + local.dropped).filterKeys { w[it] != true }
                            TrackerState(w, f, d)
                        }
                        else -> cloudTracker
                    }
                    store.localOwnerUid = uid
                    cloudReadyUid = uid
                    withContext(Dispatchers.IO) { store.saveTracker(merged) }
                    _state.update { it.copy(tracker = merged, syncStatus = "Synced", syncErrorDetail = "") }
                    if (cloudTracker == null || (localIsGuest && !local.isEmpty)) {
                        writeTrackerToFirestore(uid, merged)
                    }
                }.onFailure { err ->
                    _state.update {
                        it.copy(
                            syncStatus = if (it.isOffline) "Offline (queued)" else "Sync error",
                            syncErrorDetail = if (it.isOffline) "" else (err.message?.take(120) ?: "Auth session missing")
                        )
                    }
                }
            }
            return
        }

        runCatching {
            val ref = fbDb.collection("users").document(uid).collection("private").document("tracker")
            trackerListener = ref.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val detail = error.message?.take(120).orEmpty()
                    _state.update {
                        it.copy(
                            syncStatus = if (it.isOffline) "Offline (queued)" else "Sync error",
                            syncErrorDetail = if (it.isOffline) "" else detail
                        )
                    }
                    return@addSnapshotListener
                }
                val isFromCache = snapshot?.metadata?.isFromCache == true
                val hasPending = snapshot?.metadata?.hasPendingWrites() == true
                val owner = store.localOwnerUid
                val local = _state.value.tracker
                val localIsGuest = owner.isEmpty()

                val cloudTracker = if (snapshot != null && snapshot.exists()) {
                    TrackerState(
                        watched = parseBoolMap(snapshot.get("watched")),
                        favorites = parseBoolMap(snapshot.get("favorites")),
                        dropped = parseBoolMap(snapshot.get("dropped"))
                    )
                } else {
                    null
                }

                if (cloudReadyUid != uid) {
                    // First load for this account: merge guest local progress safely without wiping cloud data
                    val merged = when {
                        cloudTracker == null -> local
                        localIsGuest && !local.isEmpty -> {
                            val w = cloudTracker.watched + local.watched
                            val f = cloudTracker.favorites + local.favorites
                            val d = (cloudTracker.dropped + local.dropped).filterKeys { w[it] != true }
                            TrackerState(w, f, d)
                        }
                        else -> cloudTracker
                    }
                    store.localOwnerUid = uid
                    cloudReadyUid = uid
                    viewModelScope.launch(Dispatchers.IO) { store.saveTracker(merged) }
                    _state.update {
                        it.copy(
                            tracker = merged,
                            syncStatus = if (hasPending) "Syncing…" else if (isFromCache) "Offline (cached)" else "Synced",
                            syncErrorDetail = ""
                        )
                    }
                    if (cloudTracker == null || (localIsGuest && !local.isEmpty)) {
                        writeTrackerToFirestore(uid, merged)
                    }
                } else if (cloudTracker != null && !hasPending) {
                    // Live two-way update pushed from website or another device!
                    viewModelScope.launch(Dispatchers.IO) { store.saveTracker(cloudTracker) }
                    _state.update {
                        it.copy(
                            tracker = cloudTracker,
                            syncStatus = if (isFromCache) "Offline (cached)" else "Synced",
                            syncErrorDetail = ""
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            syncStatus = if (hasPending) "Syncing…" else if (isFromCache) "Offline (cached)" else "Synced",
                            syncErrorDetail = ""
                        )
                    }
                }
            }
        }
    }

    private fun writeTrackerToFirestore(uid: String, state: TrackerState) {
        if (runCatching { fbAuth.currentUser }.getOrNull() == null) {
            viewModelScope.launch {
                runCatching {
                    val valid = ensureValidSession()
                    firestore.saveTracker(uid, state, valid.idToken)
                    _state.update { it.copy(syncStatus = "Synced", syncErrorDetail = "") }
                }.onFailure { err ->
                    _state.update {
                        it.copy(
                            syncStatus = if (it.isOffline) "Offline (queued)" else "Save failed",
                            syncErrorDetail = if (it.isOffline) "" else err.message?.take(120).orEmpty()
                        )
                    }
                }
            }
            return
        }
        val data = mapOf(
            "watched" to state.watched.filterValues { it },
            "favorites" to state.favorites.filterValues { it },
            "dropped" to state.dropped.filterValues { it },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            fbDb.collection("users").document(uid).collection("private").document("tracker")
                .set(data)
                .addOnSuccessListener {
                    _state.update { it.copy(syncStatus = "Synced", syncErrorDetail = "") }
                }
                .addOnFailureListener { err ->
                    _state.update {
                        it.copy(
                            syncStatus = if (it.isOffline) "Offline (queued)" else "Save failed",
                            syncErrorDetail = if (it.isOffline) "" else err.message?.take(120).orEmpty()
                        )
                    }
                }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseBoolMap(raw: Any?): Map<String, Boolean> {
        val m = raw as? Map<*, *> ?: return emptyMap()
        return m.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            if (v == true) key to true else null
        }.toMap()
    }

    private fun docToMovie(id: String, data: Map<String, Any>): Movie {
        fun asText(v: Any?): String = when (v) {
            is List<*> -> v.mapNotNull { it?.toString()?.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
            null -> ""
            else -> v.toString().trim()
        }
        fun asInt(v: Any?): Int? = when (v) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull()
            else -> null
        }
        fun asDouble(v: Any?): Double = when (v) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        return Movie(
            id = id,
            title = asText(data["title"]).ifBlank { id },
            type = asText(data["type"]).ifBlank { "movie" },
            category = asText(data["category"]),
            year = asInt(data["year"]),
            releaseDate = asText(data["releaseDate"]),
            rating = asDouble(data["rating"]),
            runtime = asInt(data["runtime"]),
            phase = asText(data["phase"]).ifBlank { "MCU" },
            importance = asText(data["importance"]).ifBlank { "Important" },
            timelineSlot = asInt(data["timelineSlot"]) ?: 999,
            poster = asText(data["poster"]),
            backdrop = asText(data["backdrop"]),
            trailer = asText(data["trailer"]),
            downloadUrl = asText(data["downloadUrl"]),
            watchUrl = asText(data["watchUrl"]),
            description = asText(data["description"]),
            cast = asText(data["cast"]),
            genres = asText(data["genres"]),
            status = asText(data["status"]).ifBlank { "published" }
        )
    }

    /* ═══════════ AUTH ═══════════ */
    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authError = "") }
            runCatching {
                val user = GoogleSignInHelper.signInWithGoogle(context)
                val full = buildSessionFromFirebaseUser(user)
                finishSignedInSession(full, showWelcomeToast = true)
            }.onFailure { err ->
                SoundFx.error()
                _state.update { it.copy(authBusy = false, authError = err.message ?: "Google sign-in failed.") }
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Please enter email and password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authError = "") }
            runCatching {
                val res = fbAuth.signInWithEmailAndPassword(email.trim(), password).await()
                val user = res.user ?: throw IllegalStateException("Sign-in failed.")
                val full = buildSessionFromFirebaseUser(user)
                finishSignedInSession(full, showWelcomeToast = true)
            }.onFailure { err ->
                SoundFx.error()
                _state.update { it.copy(authBusy = false, authError = friendlyAuthError(err)) }
            }
        }
    }

    fun signUp(name: String, email: String, password: String) {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            _state.update { it.copy(authError = "Enter name, email, and a 6+ character password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authError = "") }
            runCatching {
                val res = fbAuth.createUserWithEmailAndPassword(email.trim(), password).await()
                val user = res.user ?: throw IllegalStateException("Sign-up failed.")
                runCatching {
                    user.updateProfile(
                        UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
                    ).await()
                }
                val full = buildSessionFromFirebaseUser(user).copy(displayName = name.trim())
                finishSignedInSession(full, showWelcomeToast = false)
                SoundFx.success()
                toast("✓ Account created!")
            }.onFailure { err ->
                SoundFx.error()
                _state.update { it.copy(authBusy = false, authError = friendlyAuthError(err)) }
            }
        }
    }

    private fun friendlyAuthError(err: Throwable): String {
        val code = (err as? FirebaseAuthException)?.errorCode.orEmpty()
        return when (code) {
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                "Email or password is incorrect."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "That email is already registered."
            "ERROR_WEAK_PASSWORD" -> "Password must be at least 6 characters."
            "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
            "ERROR_USER_DISABLED" -> "This account has been disabled."
            else -> err.message ?: "Authentication failed."
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(authError = "Enter your email address first.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authError = "") }
            runCatching {
                fbAuth.sendPasswordResetEmail(email.trim()).await()
                _state.update { it.copy(authBusy = false) }
                toast("✓ Password reset email sent. Check your inbox.")
            }.onFailure { err ->
                _state.update { it.copy(authBusy = false, authError = friendlyAuthError(err)) }
            }
        }
    }

    fun continueAsGuest() {
        store.hasVisited = true
        _state.update {
            it.copy(
                session = null,
                isGuest = true,
                showAuthScreen = false,
                authError = "",
                syncStatus = "Guest (Local)",
                syncErrorDetail = ""
            )
        }
        SoundFx.click()
        toast("✓ Entered as Guest. Progress saves on this device.")
        tryOpenPendingDeepLink()
    }

    fun handleDeepLinkMovie(movieId: String) {
        val clean = movieId.trim()
        if (clean.isEmpty()) return
        pendingDeepLinkMovieId = clean
        tryOpenPendingDeepLink()
    }

    private fun tryOpenPendingDeepLink() {
        val targetId = pendingDeepLinkMovieId ?: return
        val cur = _state.value
        if (cur.isBooting) return
        if (cur.movies.isEmpty()) return
        if (cur.session == null && !cur.isGuest) {
            _state.update { it.copy(showAuthScreen = true) }
            toast("🔐 Sign in (or continue as Guest) to open this movie!")
            return
        }
        val movie = cur.movies.firstOrNull { it.id == targetId }
        pendingDeepLinkMovieId = null
        if (movie != null) {
            _state.update { it.copy(currentTab = MainTab.CATALOG, selectedMovie = movie) }
        } else {
            toast("Shared movie wasn't found in catalog.")
        }
    }

    fun openSignInFromGuest() {
        _state.update { it.copy(showAuthScreen = true, authError = "") }
    }

    fun signOut() {
        viewModelScope.launch {
            flushCloudSave()
            trackerListener?.remove()
            trackerListener = null
            cloudReadyUid = null
            runCatching { fbAuth.signOut() }
            val wasAccount = _state.value.session != null
            store.saveSession(null)
            store.hasVisited = false
            if (wasAccount) {
                store.localOwnerUid = ""
                val empty = TrackerState()
                store.saveTracker(empty)
                _state.update { it.copy(tracker = empty) }
            }
            _state.update {
                it.copy(
                    session = null,
                    isGuest = false,
                    showAuthScreen = true,
                    showAdmin = false,
                    showSettings = false,
                    selectedMovie = null,
                    currentTab = MainTab.HOME,
                    syncStatus = "Signed out",
                    syncErrorDetail = ""
                )
            }
            toast("✓ Signed out")
        }
    }

    fun clearAuthError() {
        _state.update { it.copy(authError = "") }
    }

    /* ═══════════ PROFILE / THEME / SOUND / NOTIFICATIONS ═══════════ */
    fun setHeroTheme(key: HeroThemeKey) {
        store.heroTheme = key
        store.heroThemeManual = true
        _state.update { it.copy(heroTheme = key) }
        SoundFx.click()
    }

    fun toggleLightMode() {
        val next = !_state.value.lightMode
        store.lightMode = next
        _state.update { it.copy(lightMode = next) }
        SoundFx.click()
    }

    fun toggleSound() {
        val next = !_state.value.soundEnabled
        store.soundEnabled = next
        SoundFx.enabled = next
        _state.update { it.copy(soundEnabled = next) }
        if (next) SoundFx.success()
    }

    fun toggleNotifications(enabled: Boolean) {
        store.notificationsEnabled = enabled
        _state.update { it.copy(notificationsEnabled = enabled) }
        runCatching {
            if (enabled) FirebaseMessaging.getInstance().subscribeToTopic(AppConfig.FCM_UPDATES_TOPIC)
            else FirebaseMessaging.getInstance().unsubscribeFromTopic(AppConfig.FCM_UPDATES_TOPIC)
        }
        toast(if (enabled) "✓ Notifications enabled" else "Notifications muted")
    }

    fun setOffline(offline: Boolean) {
        _state.update {
            it.copy(
                isOffline = offline,
                syncStatus = if (offline && it.session != null) "Offline (queued)" else it.syncStatus
            )
        }
    }

    fun onNetworkReconnected() {
        if (_state.value.session != null) {
            pushTrackerNow()
        }
        refreshCatalog(silent = true)
    }

    fun onCacheCleared() {
        SoundFx.success()
        toast("✓ Cache cleared!")
    }

    fun openSettings() = _state.update { it.copy(showSettings = true) }
    fun closeSettings() = _state.update { it.copy(showSettings = false) }
    fun openFeedback() = _state.update { it.copy(showFeedback = true) }
    fun closeFeedback() = _state.update { it.copy(showFeedback = false) }
    fun openBrowser(title: String, url: String) {
        val safe = AppConfig.safeUrl(url)
        if (safe.isBlank()) {
            toast("Invalid link.")
            return
        }
        _state.update { it.copy(browserTarget = BrowserTarget(title = title, url = safe)) }
    }
    fun closeBrowser() = _state.update { it.copy(browserTarget = null) }

    fun setTab(tab: MainTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun saveDisplayName(rawName: String) {
        val name = rawName.trim().take(24)
        if (name.isEmpty()) {
            toast("Enter a display name first.")
            return
        }
        viewModelScope.launch {
            val session = _state.value.session
            if (session != null) {
                runCatching {
                    val fbUser = fbAuth.currentUser
                    if (fbUser != null) {
                        fbUser.updateProfile(
                            UserProfileChangeRequest.Builder().setDisplayName(name).build()
                        ).await()
                        val updated = session.copy(displayName = name)
                        ensureUserProfileInFirestore(updated)
                        store.saveSession(updated)
                        _state.update { it.copy(session = updated) }
                    } else {
                        val valid = ensureValidSession()
                        authClient.updateDisplayName(valid.idToken, name)
                        val updated = valid.copy(displayName = name)
                        firestore.upsertUserProfile(updated)
                        store.saveSession(updated)
                        _state.update { it.copy(session = updated) }
                    }
                    SoundFx.success()
                    toast("✓ Display name saved")
                }.onFailure { err ->
                    toast(err.message ?: "Could not save name.")
                }
            } else {
                store.guestName = name
                _state.update { it.copy(guestName = name) }
                SoundFx.success()
                toast("✓ Guest name saved")
            }
        }
    }

    /* ═══════════ CATALOG & TIMERS ═══════════ */
    fun refreshCatalog(silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMovies = true, moviesError = null) }
            runCatching {
                val movies = firestore.fetchMovies(
                    idToken = _state.value.session?.idToken,
                    includeDrafts = false
                )
                withContext(Dispatchers.IO) { store.saveMoviesCache(movies) }
                _state.update { it.copy(movies = movies, isLoadingMovies = false, moviesError = null) }
                tryOpenPendingDeepLink()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingMovies = false,
                        moviesError = if (it.movies.isEmpty()) (err.message ?: "Could not load catalog.") else null
                    )
                }
                if (!silent) toast(err.message ?: "Could not refresh movies.")
            }
        }
    }

    fun refreshTimers(silent: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                val (timers, cfg) = firestore.fetchTimersWithConfig()
                val themeKey = HeroThemeKey.fromConfigKey(cfg.defaultTheme) ?: HeroThemeKey.CAP
                withContext(Dispatchers.IO) {
                    store.saveTimersCache(timers, cfg.hideDefault)
                    store.defaultTheme = themeKey
                    store.customCategories = cfg.customCategories
                    if (!store.heroThemeManual) store.heroTheme = themeKey
                }
                _state.update {
                    it.copy(
                        timers = timers,
                        hideDefaultTimer = cfg.hideDefault,
                        defaultTheme = themeKey,
                        customCategories = cfg.customCategories,
                        heroTheme = if (!store.heroThemeManual) themeKey else it.heroTheme
                    )
                }
            }.onFailure {
                if (!silent) toast("Could not refresh timers.")
            }
        }
    }

    fun setSearch(query: String) = _state.update { it.copy(searchQuery = query) }
    fun setFilter(filter: MovieFilter) {
        SoundFx.click()
        _state.update { it.copy(filter = filter, activeCategoryFilter = null) }
    }
    fun setCategoryFilter(category: String?) {
        SoundFx.click()
        _state.update {
            it.copy(
                activeCategoryFilter = category,
                filter = if (category != null) MovieFilter.ALL else it.filter
            )
        }
    }
    fun setSort(sort: MovieSort) {
        SoundFx.click()
        _state.update { it.copy(sort = sort) }
    }
    fun openMovie(movie: Movie) {
        SoundFx.click()
        _state.update { it.copy(selectedMovie = movie) }
    }
    fun closeMovie() = _state.update { it.copy(selectedMovie = null) }

    /* ═══════════ TRACKER SYNC ═══════════ */
    private fun commitTracker(next: TrackerState) {
        viewModelScope.launch(Dispatchers.IO) { store.saveTracker(next) }
        _state.update { it.copy(tracker = next) }
        val session = _state.value.session ?: return
        _state.update { it.copy(syncStatus = if (it.isOffline) "Offline (queued)" else "Syncing…") }
        cloudSaveJob?.cancel()
        cloudSaveJob = viewModelScope.launch {
            delay(250)
            writeTrackerToFirestore(session.uid, next)
        }
    }

    fun pushTrackerNow() {
        val session = _state.value.session ?: return
        if (trackerListener == null || _state.value.syncErrorDetail.isNotBlank()) {
            _state.update { it.copy(syncStatus = "Syncing…", syncErrorDetail = "") }
            attachTrackerListener(session.uid)
        }
        writeTrackerToFirestore(session.uid, _state.value.tracker)
    }

    private suspend fun flushCloudSave() {
        cloudSaveJob?.cancel()
        cloudSaveJob = null
        val session = _state.value.session ?: return
        writeTrackerToFirestore(session.uid, _state.value.tracker)
    }

    fun toggleWatched(movieId: String) {
        val current = _state.value.tracker
        val w = current.watched.toMutableMap()
        val d = current.dropped.toMutableMap()
        if (w[movieId] == true) {
            w.remove(movieId)
        } else {
            w[movieId] = true
            d.remove(movieId)
        }
        SoundFx.click()
        commitTracker(current.copy(watched = w, dropped = d))
    }

    fun toggleFavorite(movieId: String) {
        val current = _state.value.tracker
        val f = current.favorites.toMutableMap()
        if (f[movieId] == true) f.remove(movieId) else f[movieId] = true
        SoundFx.click()
        commitTracker(current.copy(favorites = f))
    }

    fun toggleDropped(movieId: String) {
        val current = _state.value.tracker
        val w = current.watched.toMutableMap()
        val d = current.dropped.toMutableMap()
        if (d[movieId] == true) {
            d.remove(movieId)
        } else {
            d[movieId] = true
            w.remove(movieId)
        }
        SoundFx.click()
        commitTracker(current.copy(watched = w, dropped = d))
    }

    fun resetTracker() {
        commitTracker(TrackerState())
        SoundFx.success()
        toast("✓ Tracker reset")
    }

    /* ═══════════ FEEDBACK ═══════════ */
    fun submitFeedback(message: String, onDone: () -> Unit) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            toast("Please write some feedback.")
            return
        }
        viewModelScope.launch {
            val userLabel = _state.value.session?.email?.ifEmpty { "Guest" } ?: "Guest"
            val token = _state.value.session?.idToken
            val dbSaved = runCatching {
                firestore.submitFeedback(userLabel, trimmed.take(2000), token)
                true
            }.getOrDefault(false)
            val mailSent = emailClient.send(userLabel, trimmed.take(2000))
            if (dbSaved || mailSent) {
                toast("✓ Feedback sent! Thank you.")
                onDone()
            } else {
                toast("Could not send feedback. Try again.")
            }
        }
    }

    /* ═══════════ ADMIN PANEL ═══════════ */
    fun openAdmin() {
        if (!_state.value.isAdmin) {
            toast("Admin access required.")
            return
        }
        _state.update { it.copy(showAdmin = true, adminTab = AdminTab.DASHBOARD) }
        loadAdminTab(AdminTab.DASHBOARD)
    }

    fun closeAdmin() {
        _state.update { it.copy(showAdmin = false) }
    }

    fun selectAdminTab(tab: AdminTab) {
        _state.update { it.copy(adminTab = tab) }
        loadAdminTab(tab)
    }

    private fun loadAdminTab(tab: AdminTab) {
        when (tab) {
            AdminTab.DASHBOARD -> loadAdminDashboard()
            AdminTab.CATALOG -> loadAdminCatalog()
            AdminTab.TIMERS -> loadAdminTimers()
            AdminTab.USERS -> loadAdminUsers()
            AdminTab.FEEDBACK -> loadAdminFeedback()
            AdminTab.ADD -> Unit
        }
    }

    fun loadAdminDashboard() {
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val (users, movies) = coroutineScope {
                    val u = async { firestore.fetchAllUsers(valid.idToken) }
                    val m = async { firestore.fetchMovies(valid.idToken, includeDrafts = true) }
                    u.await() to m.await()
                }
                val movieIds = movies.map { it.id }.toSet()
                val titleById = movies.associate { it.id to it.title.ifEmpty { it.id } }
                val trackers = coroutineScope {
                    users.take(100).map { user ->
                        async {
                            runCatching { firestore.fetchTracker(user.uid, valid.idToken) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }
                var totalW = 0
                var totalF = 0
                val watchCount = mutableMapOf<String, Int>()
                trackers.forEach { t ->
                    t.watched.forEach { (id, v) ->
                        if (v && id in movieIds) {
                            totalW++
                            watchCount[id] = (watchCount[id] ?: 0) + 1
                        }
                    }
                    t.favorites.forEach { (id, v) ->
                        if (v && id in movieIds) totalF++
                    }
                }
                val top = watchCount.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { (id, cnt) -> (titleById[id] ?: id) to cnt }
                _state.update {
                    it.copy(
                        adminBusy = false,
                        adminMovies = movies,
                        adminUsers = users,
                        adminDashboard = AdminDashboardStats(
                            userCount = users.size,
                            movieCount = movies.size,
                            totalWatched = totalW,
                            totalFavorites = totalF,
                            topMovies = top
                        )
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load dashboard.")
            }
        }
    }

    fun loadAdminCatalog() {
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val movies = firestore.fetchMovies(valid.idToken, includeDrafts = true)
                    .sortedWith(MainUiState.storyOrderComparator)
                _state.update { it.copy(adminMovies = movies, adminBusy = false) }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load catalog.")
            }
        }
    }

    fun searchTmdb(type: String, query: String) {
        if (query.isBlank()) {
            toast("Type a title to search.")
            return
        }
        val seq = ++tmdbSeq
        viewModelScope.launch {
            _state.update { it.copy(tmdbBusy = true, tmdbStatus = "Searching TMDB…", tmdbResults = emptyList()) }
            val hintJob = launch {
                delay(3500)
                if (seq == tmdbSeq && _state.value.tmdbBusy) {
                    _state.update { it.copy(tmdbStatus = "Waking up Render backend (~50s on free tier)…") }
                }
            }
            runCatching {
                val valid = ensureValidSession()
                val results = tmdbClient.search(type, query, valid.idToken)
                hintJob.cancel()
                if (seq != tmdbSeq) return@launch
                _state.update {
                    it.copy(
                        tmdbBusy = false,
                        tmdbResults = results,
                        tmdbStatus = if (results.isEmpty()) "No TMDB results found." else ""
                    )
                }
            }.onFailure { err ->
                hintJob.cancel()
                if (seq != tmdbSeq) return@launch
                _state.update { it.copy(tmdbBusy = false, tmdbStatus = err.message ?: "TMDB search failed.") }
                toast(err.message ?: "TMDB search failed.")
            }
        }
    }

    fun selectTmdbResult(type: String, item: TmdbSearchItem) {
        val seq = ++tmdbSeq
        viewModelScope.launch {
            _state.update { it.copy(tmdbBusy = true, tmdbStatus = "Loading details for ${item.title}…") }
            runCatching {
                val valid = ensureValidSession()
                val details = tmdbClient.details(type, item.id, valid.idToken)
                if (seq != tmdbSeq) return@launch
                _state.update {
                    it.copy(
                        tmdbBusy = false,
                        tmdbStatus = "✓ Auto-filled from TMDB. Review & save.",
                        tmdbPrefill = details,
                        editingMovie = null
                    )
                }
                toast("✓ Auto-filled from TMDB")
            }.onFailure { err ->
                if (seq != tmdbSeq) return@launch
                _state.update { it.copy(tmdbBusy = false, tmdbStatus = err.message ?: "Could not load details.") }
                toast(err.message ?: "Could not load details.")
            }
        }
    }

    fun clearTmdbPrefill() = _state.update { it.copy(tmdbPrefill = null) }

    fun startEditMovie(movie: Movie) {
        _state.update { it.copy(editingMovie = movie, tmdbPrefill = null, adminTab = AdminTab.ADD) }
    }

    fun clearEditingMovie() {
        _state.update { it.copy(editingMovie = null, tmdbPrefill = null, tmdbResults = emptyList(), tmdbStatus = "") }
    }

    fun saveMovie(movie: Movie, originalId: String?, onSuccess: () -> Unit) {
        if (movie.title.isBlank()) {
            toast("Title is required.")
            return
        }
        val safeMovie = movie.copy(
            id = movie.id.ifBlank { AppConfig.makeSlug(movie.title, "movie") },
            poster = validateLinkOrNull(movie.poster) ?: return,
            backdrop = validateLinkOrNull(movie.backdrop) ?: return,
            trailer = validateLinkOrNull(movie.trailer) ?: return,
            downloadUrl = validateLinkOrNull(movie.downloadUrl) ?: return,
            watchUrl = validateLinkOrNull(movie.watchUrl) ?: return
        )
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val existing = firestore.getMovie(safeMovie.id, valid.idToken)
                if (existing != null && originalId != safeMovie.id) {
                    throw IllegalStateException("Movie ID \"${safeMovie.id}\" already exists. Edit it from Catalog.")
                }
                firestore.saveMovie(safeMovie, valid.idToken, valid.uid)
                if (!originalId.isNullOrBlank() && originalId != safeMovie.id) {
                    firestore.deleteMovie(originalId, valid.idToken)
                }
                _state.update { it.copy(adminBusy = false, editingMovie = safeMovie) }
                refreshCatalog(silent = true)
                loadAdminCatalog()
                toast(if (safeMovie.status == "draft") "📝 Draft saved" else "✅ Published!")
                onSuccess()
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not save movie.")
            }
        }
    }

    fun deleteMovie(movieId: String) {
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.deleteMovie(movieId, valid.idToken)
                refreshCatalog(silent = true)
                loadAdminCatalog()
                toast("🗑️ Movie deleted")
            }.onFailure { err ->
                toast(err.message ?: "Could not delete movie.")
            }
        }
    }

    private fun validateLinkOrNull(raw: String): String? {
        val v = raw.trim()
        if (v.isEmpty()) return ""
        val safe = AppConfig.safeUrl(v)
        if (safe.isEmpty()) {
            toast("Links must start with https:// or http://")
            return null
        }
        return safe
    }

    fun loadAdminTimers() {
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val (timers, cfg) = firestore.fetchTimersWithConfig(valid.idToken)
                val themeKey = HeroThemeKey.fromConfigKey(cfg.defaultTheme) ?: HeroThemeKey.CAP
                withContext(Dispatchers.IO) {
                    store.saveTimersCache(timers, cfg.hideDefault)
                    store.defaultTheme = themeKey
                    store.customCategories = cfg.customCategories
                }
                _state.update {
                    it.copy(
                        timers = timers,
                        hideDefaultTimer = cfg.hideDefault,
                        defaultTheme = themeKey,
                        customCategories = cfg.customCategories,
                        adminBusy = false
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load timers.")
            }
        }
    }

    fun searchTmdbForTimer(type: String, query: String) {
        if (query.isBlank()) {
            toast("Type a title to search TMDB.")
            return
        }
        val seq = ++timerTmdbSeq
        viewModelScope.launch {
            _state.update { it.copy(timerTmdbBusy = true, timerTmdbStatus = "Searching TMDB…", timerTmdbResults = emptyList()) }
            val hintJob = launch {
                delay(3500)
                if (seq == timerTmdbSeq && _state.value.timerTmdbBusy) {
                    _state.update { it.copy(timerTmdbStatus = "Waking up Render backend (~50s on free tier)…") }
                }
            }
            runCatching {
                val valid = ensureValidSession()
                val results = tmdbClient.search(type, query, valid.idToken)
                hintJob.cancel()
                if (seq != timerTmdbSeq) return@launch
                _state.update {
                    it.copy(
                        timerTmdbBusy = false,
                        timerTmdbResults = results,
                        timerTmdbStatus = if (results.isEmpty()) "No TMDB results found." else ""
                    )
                }
            }.onFailure { err ->
                hintJob.cancel()
                if (seq != timerTmdbSeq) return@launch
                _state.update { it.copy(timerTmdbBusy = false, timerTmdbStatus = err.message ?: "TMDB search failed.") }
                toast(err.message ?: "TMDB search failed.")
            }
        }
    }

    fun fillTimerFromTmdb(type: String, item: TmdbSearchItem, onFilled: (TmdbDetails) -> Unit) {
        val seq = ++timerTmdbSeq
        viewModelScope.launch {
            _state.update { it.copy(timerTmdbBusy = true, timerTmdbStatus = "Loading release date for ${item.title}…") }
            runCatching {
                val valid = ensureValidSession()
                val details = tmdbClient.details(type, item.id, valid.idToken)
                if (seq != timerTmdbSeq) return@launch
                _state.update { it.copy(timerTmdbBusy = false, timerTmdbStatus = "✓ Timer auto-filled from TMDB!") }
                onFilled(details)
                toast("✓ Timer auto-filled from TMDB")
            }.onFailure { err ->
                if (seq != timerTmdbSeq) return@launch
                _state.update { it.copy(timerTmdbBusy = false, timerTmdbStatus = err.message ?: "Could not load details.") }
                toast(err.message ?: "Could not load details.")
            }
        }
    }

    fun clearTimerTmdbResults() {
        _state.update { it.copy(timerTmdbResults = emptyList(), timerTmdbStatus = "") }
    }

    fun saveGlobalDefaultTheme(theme: HeroThemeKey) {
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.setDefaultTheme(theme.name.lowercase(), valid.idToken)
                withContext(Dispatchers.IO) {
                    store.defaultTheme = theme
                    if (!store.heroThemeManual) store.heroTheme = theme
                }
                _state.update {
                    it.copy(
                        defaultTheme = theme,
                        heroTheme = if (!store.heroThemeManual) theme else it.heroTheme
                    )
                }
                toast("✓ Global default theme set to ${theme.displayName}")
            }.onFailure { err ->
                toast(err.message ?: "Could not update default theme.")
            }
        }
    }

    fun addCustomCategory(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) {
            toast("Enter a category name.")
            return
        }
        if (_state.value.customCategories.any { it.equals(name, ignoreCase = true) }) {
            toast("Category already exists.")
            return
        }
        val next = _state.value.customCategories + name
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.setCustomCategories(next, valid.idToken)
                withContext(Dispatchers.IO) { store.customCategories = next }
                _state.update { it.copy(customCategories = next) }
                toast("✓ Category \"$name\" added")
            }.onFailure { err ->
                toast(err.message ?: "Could not add category.")
            }
        }
    }

    fun deleteCustomCategory(name: String) {
        val next = _state.value.customCategories.filterNot { it == name }
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.setCustomCategories(next, valid.idToken)
                withContext(Dispatchers.IO) { store.customCategories = next }
                _state.update {
                    it.copy(
                        customCategories = next,
                        activeCategoryFilter = if (it.activeCategoryFilter == name) null else it.activeCategoryFilter
                    )
                }
                toast("🗑️ Category \"$name\" removed")
            }.onFailure { err ->
                toast(err.message ?: "Could not remove category.")
            }
        }
    }

    fun startEditTimer(timer: ReleaseTimer) = _state.update { it.copy(editingTimer = timer) }
    fun clearEditingTimer() = _state.update { it.copy(editingTimer = null) }

    fun saveTimer(timer: ReleaseTimer, onSuccess: () -> Unit) {
        if (timer.title.isBlank() || timer.targetDate.isBlank()) {
            toast("Title and target date/time are required.")
            return
        }
        val safePoster = validateLinkOrNull(timer.poster) ?: return
        val editing = _state.value.editingTimer
        val finalTimer = timer.copy(
            id = editing?.id ?: AppConfig.makeSlug(timer.title, "timer"),
            poster = safePoster,
            isConfig = false
        )
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                firestore.saveTimer(finalTimer, valid.idToken)
                _state.update { it.copy(adminBusy = false, editingTimer = null) }
                loadAdminTimers()
                toast(if (editing != null) "✓ Timer updated" else "✓ Timer saved")
                onSuccess()
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not save timer.")
            }
        }
    }

    fun deleteTimer(timerId: String) {
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.deleteTimer(timerId, valid.idToken)
                if (_state.value.editingTimer?.id == timerId) {
                    _state.update { it.copy(editingTimer = null) }
                }
                loadAdminTimers()
                toast("🗑️ Timer deleted")
            }.onFailure { err ->
                toast(err.message ?: "Could not delete timer.")
            }
        }
    }

    fun toggleDefaultCountdown() {
        val next = !_state.value.hideDefaultTimer
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.setDefaultTimerHidden(next, valid.idToken)
                store.saveTimersCache(_state.value.timers, next)
                _state.update { it.copy(hideDefaultTimer = next) }
                toast(if (next) "Default countdown hidden" else "Default countdown shown")
            }.onFailure { err ->
                toast(err.message ?: "Could not update default countdown.")
            }
        }
    }

    fun loadAdminUsers() {
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val users = firestore.fetchAllUsers(valid.idToken)
                _state.update { it.copy(adminUsers = users, adminBusy = false) }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load users.")
            }
        }
    }

    fun setUserRole(uid: String, role: String) {
        val myUid = _state.value.session?.uid
        if (uid == myUid && role != "admin") {
            toast("You cannot demote yourself.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.setUserRole(uid, role, valid.idToken)
                loadAdminUsers()
                toast("✓ Role updated to $role")
            }.onFailure { err ->
                toast(err.message ?: "Could not update role.")
            }
        }
    }

    fun loadAdminFeedback() {
        viewModelScope.launch {
            _state.update { it.copy(adminBusy = true) }
            runCatching {
                val valid = ensureValidSession()
                val list = firestore.fetchFeedbacks(valid.idToken)
                _state.update { it.copy(adminFeedbacks = list, adminBusy = false) }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load feedback.")
            }
        }
    }

    fun deleteFeedback(id: String) {
        viewModelScope.launch {
            runCatching {
                val valid = ensureValidSession()
                firestore.deleteFeedback(id, valid.idToken)
                loadAdminFeedback()
                toast("🗑️ Feedback deleted")
            }.onFailure { err ->
                toast(err.message ?: "Could not delete feedback.")
            }
        }
    }
}
