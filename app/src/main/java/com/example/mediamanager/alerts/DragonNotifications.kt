package com.example.mediamanager.alerts

import android.Manifest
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
import androidx.core.net.toUri
import com.example.mediamanager.domain.model.AlertChannel
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsIssue

internal fun OperationsIssue.notificationRoute(): String = when {
    id.startsWith("push-") -> when (id.substringAfterLast('-')) {
        "Health", "HealthRestored" -> "mediamanager://operations"
        "Import", "Download" -> "mediamanager://downloads/imports"
        else -> "mediamanager://downloads/activity"
    }
    else -> scheduledNotificationRoute()
}

private fun OperationsIssue.scheduledNotificationRoute(): String = when (type) {
    AlertType.DOWNLOAD_COMPLETE -> "mediamanager://downloads/history"
    AlertType.DOWNLOAD_FAILURE, AlertType.DOWNLOAD_STALLED ->
        if (service == "SABnzbd") "mediamanager://downloads" else "mediamanager://downloads/activity"
    AlertType.WANTED_MEDIA, AlertType.SUBTITLE_PROBLEM -> "mediamanager://downloads/wanted"
    AlertType.CUTOFF_UNMET -> "mediamanager://downloads/cutoff"
    else -> "mediamanager://operations"
}

internal class DragonNotifications(private val applicationContext: Context) {
    fun canPostNotifications(): Boolean {
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureNotificationChannels() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                AlertChannel.ACTIVITY.channelId,
                "Operations activity",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Downloads, wanted-media counts, subtitle gaps, and upgrades." },
            NotificationChannel(
                AlertChannel.WARNINGS.channelId,
                "Operations warnings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Service health, stalled jobs, temperatures, and container warnings." },
            NotificationChannel(
                AlertChannel.CRITICAL.channelId,
                "Critical operations alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Failures, outages, parity problems, and critically low disk space." }
        )
        manager.createNotificationChannels(channels)
    }

    fun postNotification(issue: OperationsIssue, channel: AlertChannel, route: String = issue.notificationRoute()): Boolean {
        if (!canPostNotifications()) return false
        val manager = NotificationManagerCompat.from(applicationContext)
        if (manager.getNotificationChannel(channel.channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val notificationId = issue.id.hashCode()
        val intent = Intent(Intent.ACTION_VIEW, route.toUri()).apply {
            `package` = applicationContext.packageName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val priority = when (issue.severity) {
            OperationSeverity.INFO -> NotificationCompat.PRIORITY_LOW
            OperationSeverity.WARNING -> NotificationCompat.PRIORITY_DEFAULT
            OperationSeverity.CRITICAL -> NotificationCompat.PRIORITY_HIGH
        }
        val icon = when (issue.severity) {
            OperationSeverity.INFO -> android.R.drawable.stat_notify_sync_noanim
            OperationSeverity.WARNING -> android.R.drawable.stat_notify_error
            OperationSeverity.CRITICAL -> android.R.drawable.stat_sys_warning
        }
        val notification = NotificationCompat.Builder(applicationContext, channel.channelId)
            .setSmallIcon(icon)
            .setContentTitle(issue.title)
            .setContentText(issue.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(issue.message))
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setGroup("operations_center")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        return try {
            manager.notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false // Permission can be revoked after the worker begins.
        }
    }
}
