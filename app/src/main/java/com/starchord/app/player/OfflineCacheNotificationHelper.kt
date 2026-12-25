package com.starchord.app.player

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.starchord.app.MainActivity
import com.starchord.app.R
import java.util.Locale

/**
 * Silent, non-intrusive Android notification bar progress indicator for explicit offline caching.
 */
object OfflineCacheNotificationHelper {

    private const val CHANNEL_ID = "starchord_offline_cache_v1"
    const val NOTIFICATION_ID = 4201
    private const val COMPLETED_NOTIFICATION_ID = 4202

    private fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "离线缓存进度",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "显示手动离线缓存歌曲的下载进度"
                    setShowBadge(false)
                    enableVibration(false)
                    enableLights(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildProgressNotification(
        context: Context,
        currentTrackTitle: String,
        completedTracks: Int,
        totalTracks: Int,
        currentTrackPercent: Int,
        overallPercent: Int,
        bytesCached: Long,
        totalBytes: Long,
        cancelPendingIntent: PendingIntent? = null
    ): Notification {
        ensureChannel(context)

        val currentIdx = (completedTracks + 1).coerceAtMost(totalTracks.coerceAtLeast(1))
        val sizePart = when {
            totalBytes > 0L -> "${formatMb(bytesCached)} / ${formatMb(totalBytes)}"
            bytesCached > 0L -> formatMb(bytesCached)
            else -> "准备中…"
        }
        val subtitle = if (totalTracks > 1) {
            "$currentIdx / $totalTracks 首 · $currentTrackPercent% · $sizePart"
        } else {
            "$currentTrackPercent% · $sizePart"
        }
        val indeterminate = totalBytes <= 0L && totalTracks <= 1

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle("正在离线缓存 · $currentTrackTitle")
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, overallPercent.coerceIn(0, 100), indeterminate)
            .setContentIntent(openAppIntent(context))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (cancelPendingIntent != null) {
            builder.addAction(0, "取消", cancelPendingIntent)
        }
        return builder.build()
    }

    @SuppressLint("MissingPermission")
    fun showProgress(
        context: Context,
        currentTrackTitle: String,
        completedTracks: Int,
        totalTracks: Int,
        currentTrackPercent: Int,
        overallPercent: Int,
        bytesCached: Long,
        totalBytes: Long,
        cancelPendingIntent: PendingIntent? = null
    ) {
        if (!canPostNotifications(context)) return
        val notification = buildProgressNotification(
            context = context,
            currentTrackTitle = currentTrackTitle,
            completedTracks = completedTracks,
            totalTracks = totalTracks,
            currentTrackPercent = currentTrackPercent,
            overallPercent = overallPercent,
            bytesCached = bytesCached,
            totalBytes = totalBytes,
            cancelPendingIntent = cancelPendingIntent
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun showCompleted(
        context: Context,
        label: String,
        succeededCount: Int,
        totalCount: Int
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val text = if (totalCount == 1) {
            if (succeededCount == 1) "「$label」已离线缓存完成" else "「$label」离线缓存失败"
        } else {
            "「$label」已完成 $succeededCount / $totalCount 首"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle("离线缓存完成")
            .setContentText(text)
            .setOngoing(false)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(0, 0, false)
            .setContentIntent(openAppIntent(context))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(COMPLETED_NOTIFICATION_ID, notification)
        }
    }

    fun cancel(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }

    private fun formatMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
