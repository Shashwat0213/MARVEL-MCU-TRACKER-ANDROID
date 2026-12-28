package com.shashwat.mcutracker

import android.app.Application
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class McuTrackerApp : Application() {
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
}
