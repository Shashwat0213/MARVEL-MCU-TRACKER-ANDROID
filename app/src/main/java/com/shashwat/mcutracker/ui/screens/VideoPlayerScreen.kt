package com.shashwat.mcutracker.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.shashwat.mcutracker.R
import com.shashwat.mcutracker.data.VideoPlaybackHelper
import com.shashwat.mcutracker.data.VideoPlayerTarget
import com.shashwat.mcutracker.ui.theme.LocalHeroPalette
import com.shashwat.mcutracker.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerAspectMode(val label: String, val desc: String, val resizeMode: Int) {
    FIT("Normal (Fit)", "Original video size & aspect ratio (no crop, no stretch)", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    CROP("Crop (Fill)", "Fill full screen evenly without stretching", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", "Stretch video to fill edges", AspectRatioFrameLayout.RESIZE_MODE_FILL)
}

private data class TrackOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val selected: Boolean,
    val supported: Boolean
)

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

private val LANG_NAME_MAP = mapOf(
    "hi" to "Hindi", "hin" to "Hindi",
    "en" to "English", "eng" to "English",
    "ta" to "Tamil", "tam" to "Tamil",
    "te" to "Telugu", "tel" to "Telugu",
    "ml" to "Malayalam", "mal" to "Malayalam",
    "kn" to "Kannada", "kan" to "Kannada",
    "bn" to "Bengali", "ben" to "Bengali",
    "mr" to "Marathi", "mar" to "Marathi",
    "gu" to "Gujarati", "guj" to "Gujarati",
    "pa" to "Punjabi", "pan" to "Punjabi",
    "ur" to "Urdu", "urd" to "Urdu",
    "es" to "Spanish", "spa" to "Spanish",
    "fr" to "French", "fra" to "French", "fre" to "French",
    "de" to "German", "deu" to "German", "ger" to "German",
    "it" to "Italian", "ita" to "Italian",
    "pt" to "Portuguese", "por" to "Portuguese",
    "ru" to "Russian", "rus" to "Russian",
    "ja" to "Japanese", "jpn" to "Japanese",
    "ko" to "Korean", "kor" to "Korean",
    "zh" to "Chinese", "zho" to "Chinese", "chi" to "Chinese",
    "ar" to "Arabic", "ara" to "Arabic",
    "tr" to "Turkish", "tur" to "Turkish",
    "id" to "Indonesian", "ind" to "Indonesian",
    "th" to "Thai", "tha" to "Thai"
)

private fun formatLanguageName(rawCode: String?): String? {
    val code = rawCode?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() && it != "und" } ?: return null
    val base = code.substringBefore('-').substringBefore('_')
    LANG_NAME_MAP[code]?.let { return it }
    LANG_NAME_MAP[base]?.let { return it }
    val localeDisplay = runCatching { Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH) }.getOrNull()
    return localeDisplay?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
        ?: code.uppercase(Locale.ROOT)
}

private fun formatAudioCodec(mimeType: String?): String? = when (mimeType?.lowercase(Locale.ROOT)) {
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_AC3 -> "AC3"
    MimeTypes.AUDIO_E_AC3 -> "EAC3"
    MimeTypes.AUDIO_E_AC3_JOC -> "EAC3 Atmos"
    MimeTypes.AUDIO_DTS -> "DTS"
    MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_MPEG -> "MP3"
    else -> null
}

private fun formatChannels(count: Int): String? = when (count) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> if (count > 0) "${count}ch" else null
}

private fun buildAudioMeta(fmt: Format, supported: Boolean): String {
    val parts = mutableListOf<String>()
    formatChannels(fmt.channelCount)?.let(parts::add)
    formatAudioCodec(fmt.sampleMimeType)?.let(parts::add)
    if (!supported) parts.add("May need external player")
    return parts.joinToString(" • ")
}

/**
 * MX Player–style built-in video player powered by AndroidX Media3 (ExoPlayer) + TextureView:
 * - True Normal (Fit) / Crop (Fill) / Stretch modes + two-finger Pinch-to-Zoom (50%–300%) + Zoom sliders
 * - Smooth pan while zoomed > 100%
 * - Horizontal swipe anywhere to Seek forward / backward with live delta preview
 * - Vertical swipe Left = Brightness (0%–100%), Right = Volume (0%–100% + 200% Boost)
 * - Double-tap Left / Right (-10s / +10s) & Center (Play / Pause)
 * - Full Multi-Language Audio track picker (shows ALL tracks incl. AC3/EAC3 with Hindi/English labels)
 * - Embedded Subtitles toggle + load external .srt / .vtt / .ass file
 * - Playback speed (0.5x–2.0x), Screen Lock, Rotate, Resume Position & External player fallback
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    target: VideoPlayerTarget,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalHeroPalette.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxSystemVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val positionKey = remember(target) {
        target.localFilePath.ifBlank { target.uriString }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeekingWithSlider by remember { mutableStateOf(false) }
    var sliderPosMs by remember { mutableLongStateOf(0L) }

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsHideTick by remember { mutableIntStateOf(0) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(true) }
    var aspectMode by remember { mutableStateOf(PlayerAspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    // Pinch-to-Zoom & Pan state (50% .. 300%)
    var videoZoom by remember { mutableFloatStateOf(1.0f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var showZoomOsd by remember { mutableStateOf(false) }
    var zoomOsdTick by remember { mutableIntStateOf(0) }

    // Track lists & dialogs
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }

    // Gesture OSD states
    var containerSize by remember { mutableStateOf(IntSize(1, 1)) }
    var seekGestureActive by remember { mutableStateOf(false) }
    var seekStartPosMs by remember { mutableLongStateOf(0L) }
    var seekPreviewPosMs by remember { mutableLongStateOf(0L) }

    var volumeLevelPercent by remember { mutableIntStateOf(0) } // 0..200 (101..200 = boost)
    var showVolumeOsd by remember { mutableStateOf(false) }
    var volumeOsdTick by remember { mutableIntStateOf(0) }
    var currentVirtualVolume by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume.toFloat()
        )
    }

    var brightnessPercent by remember { mutableIntStateOf(50) }
    var showBrightnessOsd by remember { mutableStateOf(false) }
    var brightnessOsdTick by remember { mutableIntStateOf(0) }
    var currentBrightness by remember {
        val initial = activity?.window?.attributes?.screenBrightness
        mutableFloatStateOf(if (initial != null && initial in 0f..1f) initial else 0.5f)
    }

    var doubleTapIndicator by remember { mutableStateOf<String?>(null) }
    var doubleTapIsForward by remember { mutableStateOf(true) }
    var doubleTapTick by remember { mutableIntStateOf(0) }

    var loudnessEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    // Resolve safe Uri (supports direct file path AND public MediaStore content:// Uri)
    val mediaUri = remember(target) {
        if (target.localFilePath.isNotBlank() && File(target.localFilePath).exists()) {
            Uri.fromFile(File(target.localFilePath))
        } else {
            Uri.parse(target.uriString)
        }
    }

    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember(target.uriString, target.localFilePath) {
        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                val item = MediaItem.fromUri(mediaUri)
                setMediaItem(item)
                val saved = VideoPlaybackHelper.getSavedPosition(context, positionKey)
                if (saved > 5_000L) {
                    seekTo(saved)
                    onToast("Resumed from ${VideoPlaybackHelper.formatDuration(saved)}")
                }
                prepare()
                playWhenReady = true
            }
    }

    // Clamp pan nicely whenever zoom changes
    fun setZoomAndClamp(newZoom: Float, showOsd: Boolean = true) {
        val z = newZoom.coerceIn(0.5f, 3.0f)
        videoZoom = z
        if (z <= 1.01f) {
            panX = 0f
            panY = 0f
        } else {
            val maxPanX = (containerSize.width * (z - 1f)) / 2f
            val maxPanY = (containerSize.height * (z - 1f)) / 2f
            panX = panX.coerceIn(-maxPanX, maxPanX)
            panY = panY.coerceIn(-maxPanY, maxPanY)
        }
        if (showOsd) {
            showZoomOsd = true
            zoomOsdTick++
        }
    }

    // Parse ALL Audio & Subtitle tracks (never hide unsupported AC3/EAC3 tracks so user sees all languages!)
    fun refreshTrackLists(tracks: Tracks) {
        val audios = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()
        var aIdx = 1
        var sIdx = 1
        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val supported = group.isTrackSupported(i)
                        val lang = formatLanguageName(fmt.language)
                        val title = fmt.label?.takeIf { it.isNotBlank() }
                        val mainLabel = when {
                            !title.isNullOrBlank() && !lang.isNullOrBlank() && !title.contains(lang, ignoreCase = true) -> "$lang • $title"
                            !title.isNullOrBlank() -> title
                            !lang.isNullOrBlank() -> lang
                            else -> "Audio Track $aIdx"
                        }
                        audios.add(
                            TrackOption(
                                id = "a_${aIdx}_$i",
                                label = mainLabel,
                                subtitle = buildAudioMeta(fmt, supported),
                                group = group,
                                trackIndex = i,
                                selected = group.isTrackSelected(i),
                                supported = supported
                            )
                        )
                        aIdx++
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val supported = group.isTrackSupported(i)
                        val lang = formatLanguageName(fmt.language)
                        val title = fmt.label?.takeIf { it.isNotBlank() }
                        val mainLabel = when {
                            !title.isNullOrBlank() && !lang.isNullOrBlank() && !title.contains(lang, ignoreCase = true) -> "$lang • $title"
                            !title.isNullOrBlank() -> title
                            !lang.isNullOrBlank() -> lang
                            else -> "Subtitle $sIdx"
                        }
                        subs.add(
                            TrackOption(
                                id = "s_${sIdx}_$i",
                                label = mainLabel,
                                subtitle = if (supported) "" else "Unsupported format",
                                group = group,
                                trackIndex = i,
                                selected = group.isTrackSelected(i) && !subtitlesDisabled,
                                supported = supported
                            )
                        )
                        sIdx++
                    }
                }
            }
        }
        audioTracks = audios
        subtitleTracks = subs
    }

    // External subtitle file picker (.srt / .vtt / .ass / .ssa)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val fileName = uri.lastPathSegment.orEmpty().lowercase(Locale.ROOT)
                val mime = when {
                    fileName.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                    fileName.endsWith(".ass") || fileName.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                    else -> MimeTypes.APPLICATION_SUBRIP
                }
                val pos = exoPlayer.currentPosition
                val wasPlaying = exoPlayer.playWhenReady
                val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                    .setMimeType(mime)
                    .setLanguage("en")
                    .setLabel("External Subtitle")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                val newItem = MediaItem.Builder()
                    .setUri(mediaUri)
                    .setSubtitleConfigurations(listOf(subConfig))
                    .build()
                subtitlesDisabled = false
                trackSelector.parameters = trackSelector.buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                exoPlayer.setMediaItem(newItem, pos)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = wasPlaying
                onToast("External subtitle loaded!")
            }.onFailure {
                onToast("Could not load subtitle file.")
            }
        }
    }

    // Attach ExoPlayer listener & LoudnessEnhancer
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = (state == Player.STATE_BUFFERING)
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playerError = null
                    refreshTrackLists(exoPlayer.currentTracks)
                }
                if (state == Player.STATE_ENDED) {
                    controlsVisible = true
                    VideoPlaybackHelper.savePosition(context, positionKey, durationMs, durationMs)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) controlsHideTick++
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackLists(tracks)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                runCatching { loudnessEnhancer?.release() }
                loudnessEnhancer = if (audioSessionId > 0) {
                    runCatching {
                        LoudnessEnhancer(audioSessionId).apply { enabled = false }
                    }.getOrNull()
                } else null
            }

            override fun onPlayerError(error: PlaybackException) {
                val hint = if (error.errorCodeName.contains("DECOD", ignoreCase = true)) {
                    "\nTry opening in External Player (MX / VLC) for full codec support."
                } else {
                    ""
                }
                playerError = (error.localizedMessage ?: "Unable to play this video format.") + hint
                controlsVisible = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            VideoPlaybackHelper.savePosition(context, positionKey, exoPlayer.currentPosition, exoPlayer.duration)
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Lifecycle pause (background / call)
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                VideoPlaybackHelper.savePosition(context, positionKey, exoPlayer.currentPosition, exoPlayer.duration)
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Immersive fullscreen + keep screen on + orientation management
    DisposableEffect(activity) {
        val window = activity?.window
        val origOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window?.attributes?.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = origOrientation
        }
    }

    // Toggle orientation cleanly
    val toggleOrientation: () -> Unit = {
        isLandscape = !isLandscape
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        controlsHideTick++
    }

    // Position ticker & auto-save every 3s
    LaunchedEffect(exoPlayer) {
        var saveCounter = 0
        while (true) {
            if (!isSeekingWithSlider && !seekGestureActive) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val d = exoPlayer.duration
            if (d > 0L) durationMs = d
            saveCounter++
            if (saveCounter >= 6 && durationMs > 0L) {
                saveCounter = 0
                VideoPlaybackHelper.savePosition(context, positionKey, exoPlayer.currentPosition, durationMs)
            }
            delay(500L)
        }
    }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(
        controlsVisible, controlsHideTick, isPlaying, isLocked,
        showAudioDialog, showSubtitleDialog, showSpeedDialog, showAspectDialog
    ) {
        val anyDialog = showAudioDialog || showSubtitleDialog || showSpeedDialog || showAspectDialog
        if (controlsVisible && isPlaying && !anyDialog) {
            delay(if (isLocked) 2500L else 3500L)
            controlsVisible = false
        }
    }

    // Auto-hide OSD indicators
    LaunchedEffect(volumeOsdTick) {
        if (showVolumeOsd) {
            delay(900L)
            showVolumeOsd = false
        }
    }
    LaunchedEffect(brightnessOsdTick) {
        if (showBrightnessOsd) {
            delay(900L)
            showBrightnessOsd = false
        }
    }
    LaunchedEffect(zoomOsdTick) {
        if (showZoomOsd) {
            delay(900L)
            showZoomOsd = false
        }
    }
    LaunchedEffect(doubleTapTick) {
        if (doubleTapIndicator != null) {
            delay(650L)
            doubleTapIndicator = null
        }
    }

    // Apply volume (0..1 = system, 1..2 = LoudnessEnhancer boost)
    fun applyVirtualVolume(v: Float) {
        val clamped = v.coerceIn(0f, 2f)
        currentVirtualVolume = clamped
        volumeLevelPercent = (clamped * 100f).roundToInt()

        val sysFraction = clamped.coerceIn(0f, 1f)
        val sysInt = (sysFraction * maxSystemVolume).roundToInt().coerceIn(0, maxSystemVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, sysInt, 0)

        runCatching {
            val le = loudnessEnhancer
            if (le != null) {
                if (clamped > 1.01f) {
                    val boostGainMb = ((clamped - 1f) * 900f).roundToInt().coerceIn(0, 900)
                    le.setTargetGain(boostGainMb)
                    le.enabled = true
                } else {
                    le.enabled = false
                }
            }
        }
        showVolumeOsd = true
        volumeOsdTick++
    }

    // Apply window brightness (0.02..1.0)
    fun applyBrightness(b: Float) {
        val clamped = b.coerceIn(0.02f, 1.0f)
        currentBrightness = clamped
        brightnessPercent = (clamped * 100f).roundToInt()
        activity?.window?.let { win ->
            val attrs = win.attributes
            attrs.screenBrightness = clamped
            win.attributes = attrs
        }
        showBrightnessOsd = true
        brightnessOsdTick++
    }

    BackHandler {
        if (isLocked) {
            controlsVisible = true
            onToast("Screen is locked. Tap the unlock icon first.")
        } else {
            onClose()
        }
    }

    val effectivePosMs = when {
        seekGestureActive -> seekPreviewPosMs
        isSeekingWithSlider -> sliderPosMs
        else -> currentPosMs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .onSizeChanged { containerSize = it }
    ) {
        // TextureView-backed PlayerView (fixes scaling, Fit/Crop/Stretch & smooth 50%–300% Pinch-to-Zoom!)
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = videoZoom
                    scaleY = videoZoom
                    translationX = panX
                    translationY = panY
                },
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.mcu_player_view, null, false) as PlayerView).apply {
                    useController = false
                    player = exoPlayer
                    resizeMode = aspectMode.resizeMode
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                AndroidColor.WHITE,
                                AndroidColor.TRANSPARENT,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                null
                            )
                        )
                        setFractionalTextSize(0.056f)
                    }
                }
            },
            update = { view ->
                if (view.resizeMode != aspectMode.resizeMode) {
                    view.resizeMode = aspectMode.resizeMode
                    view.requestLayout()
                }
            }
        )

        // Unified MX Player Gesture Overlay (Tap, Double-Tap, Pinch-to-Zoom, Pan, Seek, Brightness, Volume)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, containerSize.width) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            if (controlsVisible) controlsHideTick++
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) {
                                controlsVisible = true
                                return@detectTapGestures
                            }
                            val w = containerSize.width.coerceAtLeast(1)
                            val frac = offset.x / w.toFloat()
                            when {
                                frac < 0.35f -> {
                                    val targetPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(targetPos)
                                    currentPosMs = targetPos
                                    doubleTapIsForward = false
                                    doubleTapIndicator = "-10s"
                                    doubleTapTick++
                                }
                                frac > 0.65f -> {
                                    val maxP = exoPlayer.duration.coerceAtLeast(0L)
                                    val targetPos = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxP)
                                    exoPlayer.seekTo(targetPos)
                                    currentPosMs = targetPos
                                    doubleTapIsForward = true
                                    doubleTapIndicator = "+10s"
                                    doubleTapTick++
                                }
                                else -> {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    controlsVisible = true
                                    controlsHideTick++
                                }
                            }
                        }
                    )
                }
                .pointerInput(isLocked, durationMs, containerSize.width, containerSize.height) {
                    if (isLocked) return@pointerInput
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        var totalDx = 0f
                        var totalDy = 0f
                        // 0 = undecided, 1 = seek, 2 = brightness (left), 3 = volume (right), 4 = pinch zoom/pan
                        var mode = 0
                        val isLeftSide = startX < (containerSize.width / 2f)

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.isEmpty()) {
                                if (mode == 1 && seekGestureActive) {
                                    exoPlayer.seekTo(seekPreviewPosMs)
                                    currentPosMs = seekPreviewPosMs
                                    seekGestureActive = false
                                    controlsHideTick++
                                }
                                break
                            }

                            // Two-finger Pinch-to-Zoom & Pan takes instant priority!
                            if (pressedChanges.size >= 2) {
                                mode = 4
                                if (seekGestureActive) seekGestureActive = false
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.004f || panChange.x != 0f || panChange.y != 0f) {
                                    val nextZoom = (videoZoom * zoomChange).coerceIn(0.5f, 3.0f)
                                    if (nextZoom > 1.01f) {
                                        val maxPanX = (containerSize.width * (nextZoom - 1f)) / 2f
                                        val maxPanY = (containerSize.height * (nextZoom - 1f)) / 2f
                                        panX = (panX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                        panY = (panY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    } else {
                                        panX = 0f
                                        panY = 0f
                                    }
                                    videoZoom = nextZoom
                                    showZoomOsd = true
                                    zoomOsdTick++
                                    event.changes.forEach { it.consume() }
                                }
                                continue
                            }

                            if (mode == 4) continue // Wait until all fingers lift after a pinch

                            val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                            val delta = change.positionChange()
                            if (delta.x == 0f && delta.y == 0f) continue
                            totalDx += delta.x
                            totalDy += delta.y

                            if (mode == 0) {
                                if (abs(totalDx) > slop && abs(totalDx) > abs(totalDy) * 1.15f) {
                                    mode = 1
                                    seekStartPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    seekPreviewPosMs = seekStartPosMs
                                    seekGestureActive = true
                                } else if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx) * 1.15f) {
                                    mode = if (isLeftSide) 2 else 3
                                    if (mode == 3) {
                                        val actual = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume.toFloat()
                                        if (currentVirtualVolume <= 1.0f || actual < 0.99f) {
                                            currentVirtualVolume = actual
                                        }
                                    }
                                }
                            }

                            when (mode) {
                                1 -> {
                                    change.consume()
                                    val widthPx = containerSize.width.coerceAtLeast(1).toFloat()
                                    val rangeMs = (durationMs * 0.12f).coerceIn(90_000f, 180_000f)
                                    val deltaMs = ((totalDx / widthPx) * rangeMs).toLong()
                                    val maxDur = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                    seekPreviewPosMs = (seekStartPosMs + deltaMs).coerceIn(0L, maxDur)
                                }
                                2 -> {
                                    change.consume()
                                    val heightPx = containerSize.height.coerceAtLeast(1).toFloat()
                                    applyBrightness(currentBrightness + (-delta.y / (heightPx * 0.72f)))
                                }
                                3 -> {
                                    change.consume()
                                    val heightPx = containerSize.height.coerceAtLeast(1).toFloat()
                                    applyVirtualVolume(currentVirtualVolume + (-delta.y / (heightPx * 0.72f)) * 1.4f)
                                }
                            }
                        }
                    }
                }
        )

        // Buffering spinner
        if (isBuffering && playerError == null) {
            CircularProgressIndicator(
                color = palette.accent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .size(52.dp)
                    .align(Alignment.Center)
            )
        }

        // Error fallback overlay
        if (playerError != null) {
            Surface(
                color = Color(0xEE0B0E14),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0x55EF4444)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 380.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Playback Error",
                        color = Color(0xFFF87171),
                        fontFamily = OrbitronFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        playerError.orEmpty(),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                playerError = null
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D))
                        ) { Text("Retry", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = {
                                val opened = VideoPlaybackHelper.openExternal(context, target)
                                if (!opened) onToast("No external video player found.")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.White)
                        ) { Text("Open External", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Live Pinch-to-Zoom OSD (center)
        AnimatedVisibility(
            visible = showZoomOsd && !seekGestureActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color(0xCC070A11),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (videoZoom >= 1.0f) Icons.Outlined.ZoomIn else Icons.Outlined.ZoomOut,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        "ZOOM ${(videoZoom * 100f).roundToInt()}%",
                        color = Color.White,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Horizontal Swipe Seek Preview OSD (center)
        AnimatedVisibility(
            visible = seekGestureActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val deltaMs = seekPreviewPosMs - seekStartPosMs
            val sign = if (deltaMs >= 0) "+" else "-"
            Surface(
                color = Color(0xCC070A11),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (deltaMs >= 0) Icons.Outlined.FastForward else Icons.Outlined.FastRewind,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            VideoPlaybackHelper.formatDuration(seekPreviewPosMs),
                            color = Color.White,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "[$sign${VideoPlaybackHelper.formatDuration(abs(deltaMs))}]",
                            color = palette.accent2,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Double-tap -10s / +10s indicator
        AnimatedVisibility(
            visible = doubleTapIndicator != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (doubleTapIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 44.dp)
        ) {
            Surface(
                color = Color(0x99000000),
                shape = CircleShape,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        if (doubleTapIsForward) Icons.Outlined.Forward10 else Icons.Outlined.Replay10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        doubleTapIndicator.orEmpty(),
                        color = palette.accent,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Vertical Brightness OSD (shown on left swipe)
        AnimatedVisibility(
            visible = showBrightnessOsd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            VerticalOsdBar(
                percent = brightnessPercent,
                maxPercent = 100,
                label = "$brightnessPercent%",
                barColor = Color(0xFFFBBF24),
                icon = if (brightnessPercent < 35) Icons.Outlined.BrightnessLow else Icons.Outlined.BrightnessHigh
            )
        }

        // Vertical Volume OSD (shown on right swipe, supports up to 200% boost!)
        AnimatedVisibility(
            visible = showVolumeOsd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            val isBoost = volumeLevelPercent > 100
            VerticalOsdBar(
                percent = volumeLevelPercent,
                maxPercent = 200,
                label = if (isBoost) "$volumeLevelPercent%\nBOOST" else "$volumeLevelPercent%",
                barColor = if (isBoost) Color(0xFFE62429) else palette.accent,
                icon = if (volumeLevelPercent == 0) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp
            )
        }

        // Locked Mode — show only floating Unlock button
        AnimatedVisibility(
            visible = controlsVisible && isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(24.dp)
        ) {
            Surface(
                onClick = {
                    isLocked = false
                    controlsVisible = true
                    controlsHideTick++
                },
                shape = RoundedCornerShape(99.dp),
                color = Color(0xCC070A11),
                border = BorderStroke(1.dp, palette.accent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = "Unlock", tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text("UNLOCK", color = Color.White, fontFamily = OrbitronFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Unlocked Full Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !seekGestureActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xDD000000), Color.Transparent))
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = target.title,
                        color = Color.White,
                        fontFamily = OrbitronFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    IconButton(
                        onClick = {
                            isLocked = true
                            controlsVisible = true
                            controlsHideTick++
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Lock screen", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            refreshTrackLists(exoPlayer.currentTracks)
                            showAudioDialog = true
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        if (audioTracks.size > 1) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = palette.accent, contentColor = Color(0xFF05070D)) {
                                        Text(audioTracks.size.toString(), fontSize = 8.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.Audiotrack, contentDescription = "Audio track", tint = palette.accent, modifier = Modifier.size(20.dp))
                            }
                        } else {
                            Icon(Icons.Outlined.Audiotrack, contentDescription = "Audio track", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(
                        onClick = {
                            refreshTrackLists(exoPlayer.currentTracks)
                            showSubtitleDialog = true
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Subtitles,
                            contentDescription = "Subtitles",
                            tint = if (!subtitlesDisabled && subtitleTracks.any { it.selected }) palette.accent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { showSpeedDialog = true }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Outlined.Speed,
                            contentDescription = "Speed",
                            tint = if (playbackSpeed != 1.0f) palette.accent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { showAspectDialog = true }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Outlined.AspectRatio,
                            contentDescription = "Aspect ratio & zoom",
                            tint = if (aspectMode != PlayerAspectMode.FIT || abs(videoZoom - 1.0f) > 0.02f) palette.accent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = toggleOrientation, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.ScreenRotation, contentDescription = "Rotate", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            exoPlayer.pause()
                            val opened = VideoPlaybackHelper.openExternal(context, target)
                            if (!opened) onToast("No external player installed.")
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = "External player", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                    }
                }

                // Quick Reset Zoom pill when zoomed in/out
                if (abs(videoZoom - 1.0f) > 0.03f) {
                    Surface(
                        onClick = {
                            setZoomAndClamp(1.0f, showOsd = true)
                            controlsHideTick++
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xCC070A11),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 58.dp)
                    ) {
                        Text(
                            "ZOOM ${(videoZoom * 100f).roundToInt()}% • RESET",
                            color = palette.accent,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Center Play / Pause / ±10s row
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    IconButton(
                        onClick = {
                            val p = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(p)
                            currentPosMs = p
                            controlsHideTick++
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0x77000000))
                    ) {
                        Icon(Icons.Outlined.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            controlsHideTick++
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    ) {
                        Icon(
                            if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color(0xFF05070D),
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val maxP = exoPlayer.duration.coerceAtLeast(0L)
                            val p = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxP)
                            exoPlayer.seekTo(p)
                            currentPosMs = p
                            controlsHideTick++
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0x77000000))
                    ) {
                        Icon(Icons.Outlined.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Bottom seekbar & metadata bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            VideoPlaybackHelper.formatDuration(effectivePosMs),
                            color = Color.White,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(
                            value = if (durationMs > 0L) (effectivePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                isSeekingWithSlider = true
                                sliderPosMs = (frac * durationMs).toLong()
                                controlsHideTick++
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(sliderPosMs)
                                currentPosMs = sliderPosMs
                                isSeekingWithSlider = false
                                controlsHideTick++
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            VideoPlaybackHelper.formatDuration(durationMs),
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Swipe ◄► Seek • Pinch Zoom • L:Bright • R:Vol (200%)",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${playbackSpeed}x",
                                color = palette.accent2,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${aspectMode.label.uppercase().substringBefore(" ")} ${(videoZoom * 100f).roundToInt()}%",
                                color = palette.accent2,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { showAspectDialog = true }
                            )
                        }
                    }
                }
            }
        }

        // Aspect Ratio & Zoom Dialog (Normal / Crop / Stretch + Zoom Slider 50%-300%)
        if (showAspectDialog) {
            AlertDialog(
                onDismissRequest = { showAspectDialog = false },
                containerColor = Color(0xFF0F141F),
                titleContentColor = Color.White,
                title = {
                    Text(
                        "Screen Size & Zoom",
                        fontFamily = OrbitronFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerAspectMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (aspectMode == mode) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        aspectMode = mode
                                        setZoomAndClamp(1.0f, showOsd = false)
                                        onToast("Screen: ${mode.label}")
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = aspectMode == mode,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = Color.Gray)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(mode.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(mode.desc, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ZOOM: ${(videoZoom * 100f).roundToInt()}%",
                                color = palette.accent2,
                                fontFamily = OrbitronFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Reset 100%",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { setZoomAndClamp(1.0f, showOsd = true) }
                            )
                        }
                        Slider(
                            value = videoZoom,
                            onValueChange = { setZoomAndClamp(it, showOsd = true) },
                            valueRange = 0.5f..3.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { setZoomAndClamp(videoZoom - 0.1f, showOsd = true) },
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.ZoomOut, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("-10%", color = Color.White, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { setZoomAndClamp(videoZoom + 0.1f, showOsd = true) },
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.ZoomIn, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+10%", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAspectDialog = false }) { Text("Done", color = palette.accent) }
                }
            )
        }

        // Audio Track Dialog (Multi-language Hindi / English / etc.)
        if (showAudioDialog) {
            AlertDialog(
                onDismissRequest = { showAudioDialog = false },
                containerColor = Color(0xFF0F141F),
                titleContentColor = Color.White,
                title = {
                    Text(
                        "Audio Language (${audioTracks.size})",
                        fontFamily = OrbitronFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        if (audioTracks.isEmpty()) {
                            Text(
                                "No audio tracks detected in this file.",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                        } else {
                            audioTracks.forEach { opt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (opt.selected) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
                                        .clickable {
                                            trackSelector.parameters = trackSelector.buildUponParameters()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                                .setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex))
                                                .build()
                                            onToast(
                                                if (opt.supported) "Audio: ${opt.label}"
                                                else "Selected ${opt.label} (if silent, use External Player)"
                                            )
                                            showAudioDialog = false
                                        }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = opt.selected,
                                        onClick = null,
                                        colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = Color.Gray)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(opt.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        if (opt.subtitle.isNotBlank()) {
                                            Text(
                                                opt.subtitle,
                                                color = if (opt.supported) Color.White.copy(alpha = 0.6f) else Color(0xFFFBBF24),
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAudioDialog = false }) { Text("Close", color = palette.accent) }
                }
            )
        }

        // Subtitle Track Dialog (+ Load external .srt / .vtt / .ass)
        if (showSubtitleDialog) {
            AlertDialog(
                onDismissRequest = { showSubtitleDialog = false },
                containerColor = Color(0xFF0F141F),
                titleContentColor = Color.White,
                title = { Text("Subtitles", fontFamily = OrbitronFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    subtitlesDisabled = true
                                    trackSelector.parameters = trackSelector.buildUponParameters()
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                        .build()
                                    showSubtitleDialog = false
                                    onToast("Subtitles turned off")
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = subtitlesDisabled || subtitleTracks.none { it.selected },
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = Color.Gray)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Off", color = Color.White, fontSize = 13.sp)
                        }
                        subtitleTracks.forEach { opt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        subtitlesDisabled = false
                                        trackSelector.parameters = trackSelector.buildUponParameters()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                            .setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex))
                                            .build()
                                        onToast("Subtitle: ${opt.label}")
                                        showSubtitleDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = opt.selected && !subtitlesDisabled,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = Color.Gray)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(opt.label, color = Color.White, fontSize = 13.sp)
                                    if (opt.subtitle.isNotBlank()) {
                                        Text(opt.subtitle, color = Color(0xFFFBBF24), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                showSubtitleDialog = false
                                subtitlePicker.launch(arrayOf("*/*"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color(0xFF05070D)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Load .SRT / .VTT / .ASS File", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSubtitleDialog = false }) { Text("Close", color = palette.accent) }
                }
            )
        }

        // Playback Speed Dialog
        if (showSpeedDialog) {
            AlertDialog(
                onDismissRequest = { showSpeedDialog = false },
                containerColor = Color(0xFF0F141F),
                titleContentColor = Color.White,
                title = { Text("Playback Speed", fontFamily = OrbitronFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black) },
                text = {
                    Column {
                        SPEED_OPTIONS.forEach { sp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        playbackSpeed = sp
                                        exoPlayer.playbackParameters = PlaybackParameters(sp)
                                        showSpeedDialog = false
                                        onToast("Speed: ${sp}x")
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = playbackSpeed == sp,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = Color.Gray)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (sp == 1.0f) "1.0x (Normal)" else "${sp}x", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSpeedDialog = false }) { Text("Close", color = palette.accent) }
                }
            )
        }
    }
}

@Composable
private fun VerticalOsdBar(
    percent: Int,
    maxPercent: Int,
    label: String,
    barColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val fillFrac = (percent.toFloat() / maxPercent.toFloat()).coerceIn(0f, 1f)
    Surface(
        color = Color(0xCC070A11),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(22.dp))
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fillFrac)
                        .clip(RoundedCornerShape(99.dp))
                        .background(barColor)
                )
            }
            Text(
                text = label,
                color = Color.White,
                fontFamily = OrbitronFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 11.sp
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
