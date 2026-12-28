package com.shashwat.mcutracker.data

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.shashwat.mcutracker.MainActivity
import com.shashwat.mcutracker.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service keeping high-speed downloads alive in the background with live
 * notification progress, speed (MB/s), ETA, and Pause / Cancel action buttons.
 */
class DownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppDownloader.init(this)
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_TASK_ID)
                if (id != null) AppDownloader.pause(this, id) else AppDownloader.pauseAll(this)
            }
            ACTION_CANCEL -> {
                val id = intent.getStringExtra(EXTRA_TASK_ID)
                if (id != null) AppDownloader.cancelAndRemove(this, id)
            }
            ACTION_STOP_IF_IDLE -> {
                if (AppDownloader.activeCount() == 0) {
                    stopForegroundSafely()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }

        val active = AppDownloader.tasks.value.filter { it.isActive }
        if (active.isEmpty()) {
            stopForegroundSafely()
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely(buildNotification(active))
        startMonitoring()
        return START_STICKY
    }

    private fun startMonitoring() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                val active = AppDownloader.tasks.value.filter { it.isActive }
                if (active.isEmpty()) {
                    stopForegroundSafely()
                    stopSelf()
                    break
                }
                val notif = buildNotification(active)
                runCatching {
                    NotificationManagerCompat.from(this@DownloadService).notify(NOTIFICATION_ID, notif)
                }
                delay(700L)
            }
        }
    }

    private fun buildNotification(active: List<AppDownloadTask>): android.app.Notification {
        val openDownloads = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, "downloads")
        }
        val contentPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openDownloads,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val primary = active.first()
        val metric = AppDownloader.metrics.value[primary.id]
        val title = if (active.size == 1) {
            primary.title
        } else {
            "Downloading ${active.size} files"
        }

        val textParts = mutableListOf<String>()
        if (primary.totalBytes > 0L) textParts.add("${primary.progressPercent}%")
        if (!metric?.speedText.isNullOrBlank()) textParts.add(metric!!.speedText)
        if (!metric?.etaText.isNullOrBlank()) textParts.add(metric!!.etaText)
        if (textParts.isEmpty()) textParts.add(primary.sizeText)

        val builder = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification_bolt)
            .setContentTitle(title)
            .setContentText(textParts.joinToString(" • "))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(
                100,
                primary.progressPercent,
                primary.totalBytes <= 0L
            )

        // Pause action
        val pauseIntent = Intent(this, DownloadService::class.java).apply {
            action = ACTION_PAUSE
            if (active.size == 1) putExtra(EXTRA_TASK_ID, primary.id)
        }
        val pausePi = PendingIntent.getService(
            this,
            9011,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, if (active.size == 1) "Pause" else "Pause All", pausePi)

        // Cancel action (single download)
        if (active.size == 1) {
            val cancelIntent = Intent(this, DownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_TASK_ID, primary.id)
            }
            val cancelPi = PendingIntent.getService(
                this,
                9012,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Cancel", cancelPi)
        }

        return builder.build()
    }

    private fun startForegroundSafely(notification: android.app.Notification) {
        runCatching {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        }
    }

    private fun stopForegroundSafely() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 9001
        const val ACTION_START = "com.shashwat.mcutracker.download.START"
        const val ACTION_PAUSE = "com.shashwat.mcutracker.download.PAUSE"
        const val ACTION_CANCEL = "com.shashwat.mcutracker.download.CANCEL"
        const val ACTION_STOP_IF_IDLE = "com.shashwat.mcutracker.download.STOP_IF_IDLE"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_OPEN_TAB = "open_tab"

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, DownloadService::class.java).apply {
                    action = ACTION_START
                }
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun notifyStateChanged(context: Context) {
            runCatching {
                val intent = Intent(context, DownloadService::class.java).apply {
                    action = if (AppDownloader.activeCount() > 0) ACTION_START else ACTION_STOP_IF_IDLE
                }
                context.startService(intent)
            }
        }
    }
}
