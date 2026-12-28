package com.shashwat.mcutracker.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shashwat.mcutracker.McuTrackerApp
import com.shashwat.mcutracker.data.AdminTab
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.AppUser
import com.shashwat.mcutracker.data.AuthSession
import com.shashwat.mcutracker.data.FeedbackEmailClient
import com.shashwat.mcutracker.data.FeedbackItem
import com.shashwat.mcutracker.data.FirebaseAuthClient
import com.shashwat.mcutracker.data.FirestoreClient
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.data.LocalStore
import com.shashwat.mcutracker.data.MainTab
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.MovieFilter
import com.shashwat.mcutracker.data.MovieSort
import com.shashwat.mcutracker.data.ReleaseTimer
import com.shashwat.mcutracker.data.TmdbBackendClient
import com.shashwat.mcutracker.data.TmdbDetails
import com.shashwat.mcutracker.data.TmdbSearchItem
import com.shashwat.mcutracker.data.TrackerState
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
import java.time.Instant

data class AdminDashboardStats(
    val userCount: Int = 0,
    val movieCount: Int = 0,
    val totalWatched: Int = 0,
    val totalFavorites: Int = 0,
    val topMovies: List<Pair<String, Int>> = emptyList()
)

data class MainUiState(
    val isBooting: Boolean = true,
    val showAuthScreen: Boolean = false,
    val isGuest: Boolean = false,
    val session: AuthSession? = null,
    val guestName: String = "Guest",
    val authBusy: Boolean = false,
    val authError: String = "",
    val heroTheme: HeroThemeKey = HeroThemeKey.STARK,
    val lightMode: Boolean = false,
    val currentTab: MainTab = MainTab.HOME,
    val movies: List<Movie> = emptyList(),
    val isLoadingMovies: Boolean = false,
    val moviesError: String? = null,
    val timers: List<ReleaseTimer> = emptyList(),
    val hideDefaultTimer: Boolean = false,
    val tracker: TrackerState = TrackerState(),
    val syncStatus: String = "Local",
    val searchQuery: String = "",
    val filter: MovieFilter = MovieFilter.ALL,
    val sort: MovieSort = MovieSort.STORY_ORDER,
    val selectedMovie: Movie? = null,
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
            val list = movies.filter { m ->
                val matchesSearch = q.isEmpty() ||
                    m.title.lowercase().contains(q) ||
                    m.description.lowercase().contains(q) ||
                    m.cast.lowercase().contains(q) ||
                    m.genres.lowercase().contains(q) ||
                    m.phase.lowercase().contains(q) ||
                    (m.year?.toString()?.contains(q) == true)

                val matchesFilter = when (filter) {
                    MovieFilter.ALL -> true
                    MovieFilter.MOVIE -> m.type == "movie" || m.type.isBlank()
                    MovieFilter.SERIES -> m.type == "series"
                    MovieFilter.SPECIAL -> m.type == "special"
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

    private val _state = MutableStateFlow(
        MainUiState(
            heroTheme = store.heroTheme,
            lightMode = store.lightMode,
            guestName = store.guestName,
            movies = store.loadMoviesCache(),
            tracker = store.loadTracker()
        )
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts = _toasts.asSharedFlow()

    private var cloudSaveJob: Job? = null
    private var tmdbSeq = 0

    init {
        val (cachedTimers, cachedHideDefault) = store.loadTimersCache()
        _state.update { it.copy(timers = cachedTimers, hideDefaultTimer = cachedHideDefault) }
        bootstrap()
    }

    private fun toast(message: String) {
        _toasts.tryEmit(message)
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val savedSession = store.loadSession()
            val catalogDeferred = async { refreshCatalog(silent = true) }
            val timersDeferred = async { refreshTimers(silent = true) }

            if (savedSession != null && savedSession.uid.isNotBlank()) {
                val refreshed = runCatching { authClient.refreshSession(savedSession) }.getOrNull()
                if (refreshed != null) {
                    val enriched = hydrateSession(refreshed)
                    store.saveSession(enriched)
                    store.hasVisited = true
                    _state.update {
                        it.copy(
                            session = enriched,
                            isGuest = false,
                            showAuthScreen = false,
                            syncStatus = "Loading cloud…"
                        )
                    }
                    loadCloudTracker(enriched)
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

            catalogDeferred.await()
            timersDeferred.await()
            _state.update { it.copy(isBooting = false) }
        }
    }

    private suspend fun ensureValidSession(): AuthSession {
        val current = _state.value.session ?: throw IllegalStateException("Please sign in first.")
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

    /* ═══════════ AUTH ═══════════ */
    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Please enter email and password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authError = "") }
            runCatching {
                val base = authClient.signIn(email, password)
                val full = hydrateSession(base)
                runCatching { firestore.upsertUserProfile(full) }
                store.saveSession(full)
                store.hasVisited = true
                _state.update {
                    it.copy(
                        session = full,
                        isGuest = false,
                        showAuthScreen = false,
                        authBusy = false,
                        syncStatus = "Loading cloud…"
                    )
                }
                loadCloudTracker(full)
                toast("✓ Signed in as ${full.shownName}")
            }.onFailure { err ->
                _state.update { it.copy(authBusy = false, authError = err.message ?: "Sign-in failed.") }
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
                val base = authClient.signUp(name, email, password)
                val full = hydrateSession(base).copy(displayName = name.trim())
                runCatching { firestore.upsertUserProfile(full) }
                store.saveSession(full)
                store.hasVisited = true
                _state.update {
                    it.copy(
                        session = full,
                        isGuest = false,
                        showAuthScreen = false,
                        authBusy = false,
                        syncStatus = "Syncing…"
                    )
                }
                loadCloudTracker(full)
                toast("✓ Account created!")
            }.onFailure { err ->
                _state.update { it.copy(authBusy = false, authError = err.message ?: "Sign-up failed.") }
            }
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
                authClient.sendPasswordReset(email)
                _state.update { it.copy(authBusy = false) }
                toast("✓ Password reset email sent. Check your inbox.")
            }.onFailure { err ->
                _state.update { it.copy(authBusy = false, authError = err.message ?: "Could not send reset email.") }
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
                syncStatus = "Guest (Local)"
            )
        }
        toast("✓ Entered as Guest. Progress saves on this device.")
    }

    fun openSignInFromGuest() {
        _state.update { it.copy(showAuthScreen = true, authError = "") }
    }

    fun signOut() {
        viewModelScope.launch {
            flushCloudSave()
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
                    selectedMovie = null,
                    currentTab = MainTab.HOME,
                    syncStatus = "Signed out"
                )
            }
            toast("✓ Signed out")
        }
    }

    fun clearAuthError() {
        _state.update { it.copy(authError = "") }
    }

    /* ═══════════ PROFILE / THEME ═══════════ */
    fun setHeroTheme(key: HeroThemeKey) {
        store.heroTheme = key
        _state.update { it.copy(heroTheme = key) }
    }

    fun toggleLightMode() {
        val next = !_state.value.lightMode
        store.lightMode = next
        _state.update { it.copy(lightMode = next) }
    }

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
                    val valid = ensureValidSession()
                    authClient.updateDisplayName(valid.idToken, name)
                    val updated = valid.copy(displayName = name)
                    firestore.upsertUserProfile(updated)
                    store.saveSession(updated)
                    _state.update { it.copy(session = updated) }
                    toast("✓ Display name saved")
                }.onFailure { err ->
                    toast(err.message ?: "Could not save name.")
                }
            } else {
                store.guestName = name
                _state.update { it.copy(guestName = name) }
                toast("✓ Guest name saved")
            }
        }
    }

    /* ═══════════ CATALOG & TIMERS ═══════════ */
    fun refreshCatalog(silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMovies = true, moviesError = null) }
            runCatching {
                val movies = firestore.fetchMovies(includeDrafts = false)
                store.saveMoviesCache(movies)
                _state.update { it.copy(movies = movies, isLoadingMovies = false, moviesError = null) }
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
                val (timers, hideDefault) = firestore.fetchTimers()
                store.saveTimersCache(timers, hideDefault)
                _state.update { it.copy(timers = timers, hideDefaultTimer = hideDefault) }
            }.onFailure {
                if (!silent) toast("Could not refresh timers.")
            }
        }
    }

    fun setSearch(query: String) = _state.update { it.copy(searchQuery = query) }
    fun setFilter(filter: MovieFilter) = _state.update { it.copy(filter = filter) }
    fun setSort(sort: MovieSort) = _state.update { it.copy(sort = sort) }
    fun openMovie(movie: Movie) = _state.update { it.copy(selectedMovie = movie) }
    fun closeMovie() = _state.update { it.copy(selectedMovie = null) }

    /* ═══════════ TRACKER SYNC ═══════════ */
    private suspend fun loadCloudTracker(session: AuthSession) {
        runCatching {
            val cloud = firestore.fetchTracker(session.uid, session.idToken)
            val owner = store.localOwnerUid
            val local = _state.value.tracker
            val localIsGuest = owner.isEmpty()
            val merged = when {
                cloud == null -> local
                localIsGuest && !local.isEmpty -> {
                    val w = cloud.watched + local.watched
                    val f = cloud.favorites + local.favorites
                    val d = (cloud.dropped + local.dropped).filterKeys { w[it] != true }
                    TrackerState(w, f, d)
                }
                else -> cloud
            }
            store.localOwnerUid = session.uid
            store.saveTracker(merged)
            _state.update { it.copy(tracker = merged, syncStatus = "Synced") }
            if (cloud == null || (localIsGuest && !local.isEmpty)) {
                firestore.saveTracker(session.uid, merged, session.idToken)
            }
        }.onFailure {
            _state.update { it.copy(syncStatus = "Sync failed") }
        }
    }

    private fun commitTracker(next: TrackerState) {
        store.saveTracker(next)
        _state.update { it.copy(tracker = next) }
        if (_state.value.session != null) {
            _state.update { it.copy(syncStatus = "Syncing…") }
            cloudSaveJob?.cancel()
            cloudSaveJob = viewModelScope.launch {
                delay(450)
                pushTrackerNow()
            }
        }
    }

    fun pushTrackerNow() {
        viewModelScope.launch {
            flushCloudSave()
        }
    }

    private suspend fun flushCloudSave() {
        cloudSaveJob?.cancel()
        cloudSaveJob = null
        val session = _state.value.session ?: return
        runCatching {
            val valid = ensureValidSession()
            firestore.saveTracker(valid.uid, _state.value.tracker, valid.idToken)
            _state.update { it.copy(syncStatus = "Synced") }
        }.onFailure {
            _state.update { it.copy(syncStatus = "Save failed") }
        }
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
        commitTracker(current.copy(watched = w, dropped = d))
    }

    fun toggleFavorite(movieId: String) {
        val current = _state.value.tracker
        val f = current.favorites.toMutableMap()
        if (f[movieId] == true) f.remove(movieId) else f[movieId] = true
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
        commitTracker(current.copy(watched = w, dropped = d))
    }

    fun resetTracker() {
        commitTracker(TrackerState())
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
                val (timers, hideDefault) = firestore.fetchTimers(valid.idToken)
                store.saveTimersCache(timers, hideDefault)
                _state.update { it.copy(timers = timers, hideDefaultTimer = hideDefault, adminBusy = false) }
            }.onFailure { err ->
                _state.update { it.copy(adminBusy = false) }
                toast(err.message ?: "Could not load timers.")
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
