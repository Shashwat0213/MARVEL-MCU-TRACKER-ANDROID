package com.shashwat.mcutracker

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.messaging.FirebaseMessaging
import com.shashwat.mcutracker.data.AppConfig
import com.shashwat.mcutracker.data.LocalStore
import com.shashwat.mcutracker.data.NotificationHelper
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class McuTrackerApp : Application(), ImageLoaderFactory {
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val tmdbHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(65, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        com.shashwat.mcutracker.data.AppDownloader.init(this)
        initFirebase()
    }

    private fun initFirebase() {
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApiKey(AppConfig.FIREBASE_API_KEY)
                    .setProjectId(AppConfig.FIREBASE_PROJECT_ID)
                    .setApplicationId(AppConfig.FIREBASE_APP_ID)
                    .setGcmSenderId(AppConfig.FIREBASE_SENDER_ID)
                    .setStorageBucket(AppConfig.FIREBASE_STORAGE_BUCKET)
                    .build()
                FirebaseApp.initializeApp(this, options)
            }
            // Enable Firestore local SQLite offline persistence so offline ticks sync on reconnect
            val firestore = FirebaseFirestore.getInstance()
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(60L * 1024L * 1024L)
                        .build()
                )
                .build()
            firestore.firestoreSettings = settings

            // Subscribe to updates topic when notifications are enabled
            if (LocalStore(this).notificationsEnabled) {
                FirebaseMessaging.getInstance().subscribeToTopic(AppConfig.FCM_UPDATES_TOPIC)
            }
        }
    }

    /**
     * Tuned Coil ImageLoader for smooth 90/120fps scrolling:
     * - 25% heap memory cache for instant recycled card hits
     * - 150 MB disk cache with respectCacheHeaders(false) so TMDB posters stay cached
     * - Hardware bitmaps enabled for fast GPU texture uploads
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(httpClient)
            .allowHardware(true)
            .allowRgb565(false)
            .crossfade(false)
            .respectCacheHeaders(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
