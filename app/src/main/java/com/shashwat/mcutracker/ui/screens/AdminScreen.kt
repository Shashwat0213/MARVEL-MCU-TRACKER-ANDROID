package com.shashwat.mcutracker.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shashwat.mcutracker.data.AdminTab
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.AppUser
import com.shashwat.mcutracker.data.FeedbackItem
import com.shashwat.mcutracker.data.HeroThemeKey
import com.shashwat.mcutracker.data.Movie
import com.shashwat.mcutracker.data.ReleaseTimer
import com.shashwat.mcutracker.data.TmdbSearchItem
import com.shashwat.mcutracker.ui.theme.heroPalette
import com.shashwat.mcutracker.ui.components.InitialAvatar
import com.shashwat.mcutracker.ui.components.McuProgressBar
import com.shashwat.mcutracker.ui.components.StatTile
import com.shashwat.mcutracker.ui.components.StatusPill
import com.shashwat.mcutracker.ui.state.MainUiState
import com.shashwat.mcutracker.ui.state.MainViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val istZone = ZoneId.of("Asia/Kolkata")
private val adminDateTimeFmt = DateTimeFormatter.ofPattern("d MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH).withZone(istZone)
private val feedbackDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm", Locale.ENGLISH).withZone(istZone)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    state: MainUiState,
    vm: MainViewModel,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Admin Control Center", fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text(
                            state.session?.email.orEmpty(),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.selectAdminTab(state.adminTab) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh tab")
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Admin")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            val selectedIndex = AdminTab.entries.indexOf(state.adminTab).coerceAtLeast(0)
            ScrollableTabRow(
                selectedTabIndex = selectedIndex,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AdminTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == state.adminTab,
                        onClick = { vm.selectAdminTab(tab) },
                        text = {
                            Text(
                                tab.label,
                                fontWeight = if (tab == state.adminTab) FontWeight.Black else FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }

            if (state.adminBusy || state.tmdbBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when (state.adminTab) {
                AdminTab.DASHBOARD -> AdminDashboardTab(state)
                AdminTab.ADD -> AdminAddEditMovieTab(state, vm)
                AdminTab.CATALOG -> AdminCatalogTab(state, vm)
                AdminTab.TIMERS -> AdminTimersTab(state, vm)
                AdminTab.USERS -> AdminUsersTab(state, vm)
                AdminTab.FEEDBACK -> AdminFeedbackTab(state, vm)
            }
        }
    }
}

/* ═══════════ 1. DASHBOARD ═══════════ */
@Composable
private fun AdminDashboardTab(state: MainUiState) {
    val stats = state.adminDashboard
    val maxTop = (stats.topMovies.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("👥", stats.userCount.toString(), "Users", Modifier.weight(1f))
                StatTile("🎬", stats.movieCount.toString(), "Movies", Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("✅", stats.totalWatched.toString(), "Total Watched", Modifier.weight(1f))
                StatTile("❤️", stats.totalFavorites.toString(), "Favorites", Modifier.weight(1f))
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "TOP 5 MOST WATCHED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (stats.topMovies.isEmpty()) {
                        Text(
                            "No watch data yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    } else {
                        stats.topMovies.forEach { (title, count) ->
                            McuProgressBar(
                                percent = ((count.toFloat() / maxTop) * 100).toInt(),
                                label = title,
                                valueText = "$count"
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ═══════════ 2. ADD / EDIT MOVIE ═══════════ */
@Composable
private fun AdminAddEditMovieTab(state: MainUiState, vm: MainViewModel) {
    var tmdbType by remember { mutableStateOf("movie") }
    var tmdbQuery by remember { mutableStateOf("") }

    var id by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("movie") }
    var year by remember { mutableStateOf("") }
    var releaseDate by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf("") }
    var runtime by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var phase by remember { mutableStateOf("Phase 1") }
    var importance by remember { mutableStateOf("Important") }
    var timelineSlot by remember { mutableStateOf("") }
    var poster by remember { mutableStateOf("") }
    var backdrop by remember { mutableStateOf("") }
    var trailer by remember { mutableStateOf("") }
    var downloadUrl by remember { mutableStateOf("") }
    var watchUrl by remember { mutableStateOf("") }
    var cast by remember { mutableStateOf("") }
    var genres by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    var pendingSave by remember { mutableStateOf<Movie?>(null) }

    val editingOriginalId = state.editingMovie?.id

    fun clearForm() {
        id = ""; title = ""; type = "movie"; category = ""; year = ""; releaseDate = ""
        rating = ""; runtime = ""; phase = "Phase 1"; importance = "Important"
        timelineSlot = ""; poster = ""; backdrop = ""; trailer = ""
        downloadUrl = ""; watchUrl = ""; cast = ""; genres = ""; description = ""
        vm.clearEditingMovie()
    }

    LaunchedEffect(state.editingMovie?.id) {
        state.editingMovie?.let { m ->
            id = m.id
            title = m.title
            type = m.type.ifBlank { "movie" }
            category = m.category
            year = m.year?.toString().orEmpty()
            releaseDate = m.releaseDate
            rating = if (m.rating > 0) m.rating.toString() else ""
            runtime = m.runtime?.toString().orEmpty()
            phase = m.phase
            importance = m.importance
            timelineSlot = if (m.hasAssignedSlot) m.timelineSlot.toString() else ""
            poster = m.poster
            backdrop = m.backdrop
            trailer = m.trailer
            downloadUrl = m.downloadUrl
            watchUrl = m.watchUrl
            cast = m.cast
            genres = m.genres
            description = m.description
        }
    }

    LaunchedEffect(state.tmdbPrefill) {
        state.tmdbPrefill?.let { d ->
            id = d.slug
            title = d.title
            type = d.type
            year = d.year
            releaseDate = d.releaseDate
            rating = if (d.rating > 0) d.rating.toString() else ""
            runtime = d.runtime?.toString().orEmpty()
            poster = d.poster
            backdrop = d.backdrop
            trailer = d.trailer
            description = d.description
            cast = d.cast
            genres = d.genres
            vm.clearTmdbPrefill()
        }
    }

    fun buildMovie(status: String): Movie = Movie(
        id = id.trim(),
        title = title.trim(),
        type = type,
        category = category.trim(),
        year = year.trim().toIntOrNull(),
        releaseDate = releaseDate.trim(),
        rating = rating.trim().toDoubleOrNull() ?: 0.0,
        runtime = runtime.trim().toIntOrNull(),
        phase = phase.trim().ifBlank { "MCU" },
        importance = importance.trim().ifBlank { "Important" },
        timelineSlot = timelineSlot.trim().toIntOrNull() ?: 999,
        poster = poster.trim(),
        backdrop = backdrop.trim(),
        trailer = trailer.trim(),
        downloadUrl = downloadUrl.trim(),
        watchUrl = watchUrl.trim(),
        cast = cast.trim(),
        genres = genres.trim(),
        description = description.trim(),
        status = status
    )

    fun triggerSave(status: String) {
        val m = buildMovie(status)
        val resolvedId = m.id.ifBlank { AppConfig.makeSlug(m.title, "movie") }
        if (!editingOriginalId.isNullOrBlank() && resolvedId != editingOriginalId) {
            pendingSave = m.copy(id = resolvedId)
        } else {
            vm.saveMovie(m, editingOriginalId) {
                if (editingOriginalId == null) clearForm()
            }
        }
    }

    pendingSave?.let { candidate ->
        AlertDialog(
            onDismissRequest = { pendingSave = null },
            title = { Text("Rename Movie ID?") },
            text = {
                Text(
                    "Changing ID from \"$editingOriginalId\" to \"${candidate.id}\" creates a new document and deletes the old one. Existing users' watched/favorite marks tied to the old ID will be orphaned."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        pendingSave = null
                        vm.saveMovie(candidate, editingOriginalId) {}
                    }
                ) { Text("Rename & Save") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSave = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // TMDB Auto-Fill Box
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "TMDB AUTO-FILL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = tmdbType == "movie",
                            onClick = { tmdbType = "movie" },
                            label = { Text("Movie") }
                        )
                        FilterChip(
                            selected = tmdbType == "tv",
                            onClick = { tmdbType = "tv" },
                            label = { Text("Series / TV") }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tmdbQuery,
                            onValueChange = { tmdbQuery = it },
                            label = { Text("Search TMDB title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { vm.searchTmdb(tmdbType, tmdbQuery) },
                            enabled = !state.tmdbBusy
                        ) {
                            Icon(Icons.Outlined.Search, null)
                        }
                    }
                    if (state.tmdbStatus.isNotBlank()) {
                        Text(state.tmdbStatus, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.tmdbResults.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.tmdbResults) { item ->
                                TmdbResultCard(item) {
                                    vm.selectTmdbResult(tmdbType, item)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (editingOriginalId != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x22F59E0B),
                    border = BorderStroke(1.dp, Color(0x66F59E0B))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Editing: $editingOriginalId", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFBBF24))
                        TextButton(onClick = { clearForm() }) { Text("Cancel Edit") }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = id,
                onValueChange = { id = it },
                label = { Text("Document ID / Slug (auto if blank)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    listOf("movie" to "Movie", "series" to "Series", "special" to "Special", "pre-mcu" to "🛡️ PRE-MCU")
                ) { (k, label) ->
                    FilterChip(
                        selected = type == k,
                        onClick = { type = k },
                        label = { Text(label) }
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category / Collection (e.g. PRE-MCU, X-Men)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val quickCats = (listOf("PRE-MCU") + state.customCategories).distinct()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickCats, key = { "qc_$it" }) { qc ->
                        FilterChip(
                            selected = category.equals(qc, ignoreCase = true),
                            onClick = { category = if (category.equals(qc, ignoreCase = true)) "" else qc },
                            label = { Text(qc, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = releaseDate,
                    onValueChange = { releaseDate = it },
                    label = { Text("Release Date") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = rating,
                    onValueChange = { rating = it },
                    label = { Text("Rating (0-10)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = runtime,
                    onValueChange = { runtime = it },
                    label = { Text("Runtime (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phase,
                    onValueChange = { phase = it },
                    label = { Text("Phase") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = timelineSlot,
                    onValueChange = { timelineSlot = it },
                    label = { Text("Timeline Slot") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            OutlinedTextField(
                value = importance,
                onValueChange = { importance = it },
                label = { Text("Importance (Essential / Important / Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item { OutlinedTextField(poster, { poster = it }, label = { Text("Poster URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(backdrop, { backdrop = it }, label = { Text("Backdrop URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(trailer, { trailer = it }, label = { Text("Trailer URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(watchUrl, { watchUrl = it }, label = { Text("Watch URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(downloadUrl, { downloadUrl = it }, label = { Text("Download URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(genres, { genres = it }, label = { Text("Genres (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(cast, { cast = it }, label = { Text("Cast (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Overview / Description") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { triggerSave("published") },
                    enabled = !state.adminBusy,
                    modifier = Modifier.weight(1f)
                ) { Text("Save & Publish") }
                OutlinedButton(
                    onClick = { triggerSave("draft") },
                    enabled = !state.adminBusy,
                    modifier = Modifier.weight(1f)
                ) { Text("Save Draft") }
            }
            TextButton(onClick = { clearForm() }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear Form")
            }
        }
    }
}

@Composable
private fun TmdbResultCard(item: TmdbSearchItem, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.width(116.dp)
    ) {
        Column {
            AsyncImage(
                model = AppConfig.safeUrl(item.posterUrl),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .background(Color(0xFF1E293B))
            )
            Column(modifier = Modifier.padding(6.dp)) {
                Text(item.title, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(item.year.takeIf { it.isNotBlank() }, if (item.rating > 0) "★ ${"%.1f".format(item.rating)}" else null).joinToString(" • "),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/* ═══════════ 3. ADMIN CATALOG ═══════════ */
@Composable
private fun AdminCatalogTab(state: MainUiState, vm: MainViewModel) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var deleteTarget by remember { mutableStateOf<Movie?>(null) }

    val list = state.adminMovies.filter { m ->
        val matchesQ = query.isBlank() || m.title.contains(query, true) || m.id.contains(query, true)
        val matchesS = when (statusFilter) {
            "published" -> m.isPublished
            "draft" -> !m.isPublished
            else -> true
        }
        matchesQ && matchesS
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("This permanently deletes ${target.id} from Firestore.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        vm.deleteMovie(target.id)
                        deleteTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search catalog by title or ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All (${state.adminMovies.size})", "published" to "Published", "draft" to "Draft").forEach { (k, label) ->
                    FilterChip(
                        selected = statusFilter == k,
                        onClick = { statusFilter = k },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(list, key = { it.id }) { m ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = AppConfig.safeUrl(m.poster),
                            contentDescription = m.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 44.dp, height = 64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${if (m.hasAssignedSlot) "#${m.timelineSlot}" else "No slot"} • ${m.phase} • ${m.id}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                text = if (m.isPublished) "PUBLISHED" else "DRAFT",
                                containerColor = if (m.isPublished) Color(0x2222C55E) else Color(0x22F59E0B),
                                contentColor = if (m.isPublished) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            )
                        }
                        IconButton(onClick = { vm.startEditMovie(m) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { deleteTarget = m }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

/* ═══════════ 4. TIMERS ═══════════ */
@Composable
private fun AdminTimersTab(state: MainUiState, vm: MainViewModel) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var poster by remember { mutableStateOf("") }
    var timerTmdbType by remember { mutableStateOf("movie") }
    var timerTmdbQuery by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    var selectedDateTime by remember {
        mutableStateOf(LocalDateTime.now(istZone).plusDays(7).withSecond(0).withNano(0))
    }
    var deleteTarget by remember { mutableStateOf<ReleaseTimer?>(null) }
    var overwriteCandidate by remember { mutableStateOf<ReleaseTimer?>(null) }

    val editing = state.editingTimer

    fun clearTimerForm() {
        title = ""; subtitle = ""; poster = ""; timerTmdbQuery = ""
        selectedDateTime = LocalDateTime.now(istZone).plusDays(7).withSecond(0).withNano(0)
        vm.clearEditingTimer()
        vm.clearTimerTmdbResults()
    }

    LaunchedEffect(editing?.id) {
        if (editing != null) {
            title = editing.title
            subtitle = editing.subtitle
            poster = editing.poster
            runCatching {
                Instant.parse(editing.targetDate).atZone(istZone).toLocalDateTime()
            }.getOrNull()?.let { selectedDateTime = it }
        }
    }

    fun pickDateTime() {
        DatePickerDialog(
            context,
            { _, y, m, d ->
                val date = LocalDate.of(y, m + 1, d)
                TimePickerDialog(
                    context,
                    { _, h, min ->
                        selectedDateTime = LocalDateTime.of(date, LocalTime.of(h, min))
                    },
                    selectedDateTime.hour,
                    selectedDateTime.minute,
                    false
                ).show()
            },
            selectedDateTime.year,
            selectedDateTime.monthValue - 1,
            selectedDateTime.dayOfMonth
        ).show()
    }

    fun submitTimer() {
        val targetIso = selectedDateTime.atZone(istZone).toInstant().toString()
        val slug = editing?.id ?: AppConfig.makeSlug(title, "timer")
        val timer = ReleaseTimer(
            id = slug,
            title = title.trim(),
            subtitle = subtitle.trim(),
            poster = poster.trim(),
            targetDate = targetIso
        )
        if (editing == null && state.timers.any { it.id == slug }) {
            overwriteCandidate = timer
        } else {
            vm.saveTimer(timer) { clearTimerForm() }
        }
    }

    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete timer \"${t.title}\"?") },
            text = { Text("This removes the countdown timer from all users.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        vm.deleteTimer(t.id)
                        deleteTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    overwriteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { overwriteCandidate = null },
            title = { Text("Overwrite existing timer?") },
            text = { Text("A timer with ID \"${candidate.id}\" already exists. Overwrite it?") },
            confirmButton = {
                Button(onClick = {
                    overwriteCandidate = null
                    vm.saveTimer(candidate) { clearTimerForm() }
                }) { Text("Overwrite") }
            },
            dismissButton = {
                TextButton(onClick = { overwriteCandidate = null }) { Text("Cancel") }
            }
        )
    }

    val now = System.currentTimeMillis()
    val liveTimerId = state.activeCountdownTimer?.id

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Default fallback toggle card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Fallback Countdown", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            if (state.hideDefaultTimer) "Hidden when no active custom timer exists" else "Shows ${AppConfig.DEFAULT_COUNTDOWN_TITLE} as fallback",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = !state.hideDefaultTimer,
                        onCheckedChange = { vm.toggleDefaultCountdown() }
                    )
                }
            }
        }

        // Global Default Theme (App & Website)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "GLOBAL DEFAULT THEME (APP & WEB)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Applied to users who haven't manually picked a theme. Users can still switch anytime.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(HeroThemeKey.entries, key = { "def_${it.name}" }) { theme ->
                            val selected = theme == state.defaultTheme
                            val p = heroPalette(theme, false)
                            Surface(
                                onClick = { vm.saveGlobalDefaultTheme(theme) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) p.glow else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) p.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    "${theme.emoji} ${theme.displayName}${if (selected) " ✓" else ""}",
                                    color = if (selected) p.accent2 else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Custom Categories Manager (PRE-MCU built-in + custom collections)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "CUSTOM CATEGORIES / COLLECTIONS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "PRE-MCU is built-in. Create extra collections like X-Men, Sony-Verse, or Defenders.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("New category name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                vm.addCustomCategory(newCategoryName)
                                newCategoryName = ""
                            }
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add category")
                        }
                    }
                    if (state.customCategories.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.customCategories, key = { "cc_$it" }) { cat ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Text("🏷️ $cat", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        IconButton(
                                            onClick = { vm.deleteCustomCategory(cat) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Delete $cat",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TMDB Auto-Fill for Release Timer
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "TMDB TIMER AUTO-FILL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = timerTmdbType == "movie",
                            onClick = { timerTmdbType = "movie" },
                            label = { Text("Movie") }
                        )
                        FilterChip(
                            selected = timerTmdbType == "tv",
                            onClick = { timerTmdbType = "tv" },
                            label = { Text("Series / TV") }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = timerTmdbQuery,
                            onValueChange = { timerTmdbQuery = it },
                            label = { Text("Search upcoming title on TMDB") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { vm.searchTmdbForTimer(timerTmdbType, timerTmdbQuery) },
                            enabled = !state.timerTmdbBusy
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search TMDB")
                        }
                    }
                    if (state.timerTmdbStatus.isNotBlank()) {
                        Text(state.timerTmdbStatus, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.timerTmdbResults.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.timerTmdbResults) { item ->
                                TmdbResultCard(item) {
                                    vm.fillTimerFromTmdb(timerTmdbType, item) { d ->
                                        title = d.title
                                        poster = d.poster
                                        if (subtitle.isBlank()) {
                                            subtitle = if (timerTmdbType == "tv") "UPCOMING SERIES" else "UPCOMING MOVIE"
                                        }
                                        if (d.releaseDate.isNotBlank()) {
                                            runCatching {
                                                LocalDate.parse(d.releaseDate).atStartOfDay()
                                            }.getOrNull()?.let { selectedDateTime = it }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Create / Edit Form
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (editing != null) "EDITING: ${editing.title}" else "CREATE RELEASE TIMER",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = if (editing != null) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Timer Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Subtitle / Kicker (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = poster,
                        onValueChange = { poster = it },
                        label = { Text("Poster URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { pickDateTime() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Schedule, null)
                        Spacer(Modifier.width(8.dp))
                        Text(adminDateTimeFmt.format(selectedDateTime.atZone(istZone)))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { submitTimer() },
                            enabled = !state.adminBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (editing != null) "Update Timer" else "Save Timer")
                        }
                        if (editing != null) {
                            OutlinedButton(onClick = { clearTimerForm() }) {
                                Text("Cancel Edit")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "SAVED TIMERS (${state.timers.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.timers.isEmpty()) {
            item {
                Text(
                    "No custom timers saved yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        } else {
            items(state.timers, key = { it.id }) { timer ->
                val targetMs = runCatching { Instant.parse(timer.targetDate).toEpochMilli() }.getOrDefault(0L)
                val statusText = when {
                    timer.id == liveTimerId -> "LIVE"
                    targetMs > now -> "UPCOMING"
                    else -> "EXPIRED"
                }
                val (bg, fg) = when (statusText) {
                    "LIVE" -> Color(0x2222C55E) to Color(0xFF4ADE80)
                    "UPCOMING" -> Color(0x2238BDF8) to Color(0xFF7DD3FC)
                    else -> Color(0x22EF4444) to Color(0xFFFCA5A5)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (timer.poster.isNotBlank()) {
                            AsyncImage(
                                model = AppConfig.safeUrl(timer.poster),
                                contentDescription = timer.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 44.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(statusText, bg, fg)
                                Text(timer.id, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(timer.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                if (targetMs > 0L) adminDateTimeFmt.format(Instant.ofEpochMilli(targetMs)) else timer.targetDate,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { vm.startEditTimer(timer) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit timer", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { deleteTarget = timer }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete timer", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

/* ═══════════ 5. USERS ═══════════ */
@Composable
private fun AdminUsersTab(state: MainUiState, vm: MainViewModel) {
    var query by remember { mutableStateOf("") }
    val myUid = state.session?.uid
    val users = state.adminUsers.filter { u ->
        query.isBlank() || u.email.contains(query, true) || u.displayName.contains(query, true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search users by name or email") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(users, key = { it.uid }) { user ->
                UserAdminRow(
                    user = user,
                    isSelf = user.uid == myUid,
                    onChangeRole = { role -> vm.setUserRole(user.uid, role) }
                )
            }
        }
    }
}

@Composable
private fun UserAdminRow(user: AppUser, isSelf: Boolean, onChangeRole: (String) -> Unit) {
    val isAdmin = user.role == "admin" || user.isPrimaryAdmin
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InitialAvatar(
                name = user.displayName.ifBlank { user.email },
                photoUrl = user.photoUrl,
                size = 42
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(user.displayName.ifBlank { user.email.substringBefore("@") }, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(user.email, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(
                        text = if (isAdmin) "ADMIN" else "USER",
                        containerColor = if (isAdmin) Color(0x33F59E0B) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isAdmin) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (user.isPrimaryAdmin) StatusPill("OWNER", Color(0x3322C55E), Color(0xFF4ADE80))
                    if (isSelf) StatusPill("YOU", MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), MaterialTheme.colorScheme.primary)
                }
            }
            if (!user.isPrimaryAdmin && !isSelf) {
                OutlinedButton(
                    onClick = { onChangeRole(if (isAdmin) "user" else "admin") },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isAdmin) "Demote" else "Promote", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/* ═══════════ 6. FEEDBACK ═══════════ */
@Composable
private fun AdminFeedbackTab(state: MainUiState, vm: MainViewModel) {
    var deleteTarget by remember { mutableStateOf<FeedbackItem?>(null) }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete feedback?") },
            text = { Text("From: ${item.user}") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        vm.deleteFeedback(item.id)
                        deleteTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (state.adminFeedbacks.isEmpty()) {
            item {
                Text(
                    "No feedback submitted yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        } else {
            items(state.adminFeedbacks, key = { it.id }) { fb ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fb.user, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            if (fb.createdAtMillis > 0L) {
                                Text(
                                    feedbackDateFmt.format(Instant.ofEpochMilli(fb.createdAtMillis)),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(fb.message, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                        IconButton(onClick = { deleteTarget = fb }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete feedback", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
