package notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.alirezaiyan.vokab.platforms.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class AndroidNotificationManager(
    private val context: Context
) : INotificationManager {
    
    companion object {
        private const val CHANNEL_ID = "lexicon_notifications"
        private const val REVIEW_NOTIFICATION_ID = 1001
        private const val MOTIVATIONAL_NOTIFICATION_ID = 1002
    }
    
    init {
        createNotificationChannel()
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hamava Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Friendly reminders to practice your vocabulary"
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            
            val notificationManager = context.getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    override suspend fun areNotificationsEnabled(): Boolean = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
    
    override suspend fun wasNotificationPermissionDenied(): Boolean = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                false
            } else {
                val activity = context.findActivity()
                activity?.let {
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        it,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                } ?: false
            }
        } else {
            !NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
    
    private fun Context.findActivity(): android.app.Activity? {
        var ctx = this
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
    
    @SuppressLint("InlinedApi")
    override suspend fun requestNotificationPermission(): Boolean {
        // For Android 13+, we need to trigger the system permission dialog
        // This will be handled through an Intent to open system settings
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Check if already granted
            val alreadyGranted = areNotificationsEnabled()
            if (alreadyGranted) {
                true
            } else {
                // Open system settings for the app so user can enable notifications
                try {
                    val intent = Intent().apply {
                        action = android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    false // Return false since we're navigating to settings
                } catch (_: Exception) {
                    false
                }
            }
        } else {
            // Pre-Android 13, check if notifications are enabled in system settings
            val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (!enabled) {
                // Open app settings
                try {
                    val intent = Intent().apply {
                        action = android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        data = android.net.Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    // Ignore
                }
            }
            enabled
        }
    }
    
    override suspend fun scheduleReviewReminder(
        dueCount: Int,
        title: String,
        message: String,
        delayMinutes: Int
    ) = withContext(Dispatchers.Main) {
        if (!areNotificationsEnabled()) return@withContext

        try {
            if (delayMinutes <= 0) {
                postNotification(title, message, TYPE_REVIEW_REMINDER)
            } else {
                scheduleWithWorkManager(
                    title = title,
                    message = message,
                    delayMinutes = delayMinutes,
                    tag = NotificationWorker.TAG_REVIEW_REMINDER,
                    notificationId = REVIEW_NOTIFICATION_ID,
                    type = TYPE_REVIEW_REMINDER
                )
            }
        } catch (_: SecurityException) {
            // Silently fail - don't crash the app
        }
    }
    
    override suspend fun scheduleMotivationalNotification(
        title: String,
        message: String,
        delayMinutes: Int
    ) = withContext(Dispatchers.Main) {
        if (!areNotificationsEnabled()) return@withContext

        try {
            if (delayMinutes <= 0) {
                showImmediateNotification(title, message)
            } else {
                scheduleWithWorkManager(
                    title = title,
                    message = message,
                    delayMinutes = delayMinutes,
                    tag = NotificationWorker.TAG_MOTIVATIONAL,
                    notificationId = MOTIVATIONAL_NOTIFICATION_ID
                )
            }
        } catch (_: SecurityException) {
            // Silently fail - don't crash the app
        }
    }
    
    private fun scheduleWithWorkManager(
        title: String,
        message: String,
        delayMinutes: Int,
        tag: String,
        notificationId: Int,
        type: String? = null
    ) {
        val data = workDataOf(
            NotificationWorker.KEY_TITLE to title,
            NotificationWorker.KEY_MESSAGE to message,
            NotificationWorker.KEY_NOTIFICATION_ID to notificationId,
            NotificationWorker.KEY_TYPE to type
        )

        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delayMinutes.toLong(), TimeUnit.MINUTES)
            .setInputData(data)
            .addTag(tag)
            .build()

        WorkManager.getInstance(context)
            .enqueue(request)
    }

    @SuppressLint("MissingPermission")
    override suspend fun showImmediateNotification(
        title: String,
        message: String
    ) = postNotification(title, message, type = null)

    @SuppressLint("MissingPermission")
    private suspend fun postNotification(
        title: String,
        message: String,
        type: String?
    ) = withContext(Dispatchers.Main) {
        // Explicitly check permissions before posting notification
        if (!areNotificationsEnabled()) return@withContext

        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_hamava)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(context.openAppPendingIntent(REVIEW_NOTIFICATION_ID, type))
                .setAutoCancel(true)
                .build()
            
            // Check permission one more time before posting to handle SecurityException
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@withContext
                }
            }
            
            NotificationManagerCompat.from(context).notify(REVIEW_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Handle case where permission was revoked between checks
            // Silently fail - don't crash the app
        }
    }
    
    override suspend fun cancelAllNotifications(): Unit = withContext(Dispatchers.Main) {
        try {
            NotificationManagerCompat.from(context).cancelAll()
            WorkManager.getInstance(context).cancelAllWorkByTag(NotificationWorker.TAG_REVIEW_REMINDER)
            WorkManager.getInstance(context).cancelAllWorkByTag(NotificationWorker.TAG_MOTIVATIONAL)
        } catch (_: Exception) {
            // Silently fail - don't crash the app
        }
        Unit
    }
    
    override suspend fun clearBadge() = withContext(Dispatchers.Main) {
        try {
            // On Android, badge count is typically managed by active notifications
            // Clear all notifications to clear the badge
            NotificationManagerCompat.from(context).cancelAll()
            println(" Badge cleared (Android)")
        } catch (_: SecurityException) {
            // Silently fail - don't crash the app
        }
    }
    
    @SuppressLint("InlinedApi")
    override suspend fun openNotificationSettings() = withContext(Dispatchers.Main) {
        try {
            val intent = Intent().apply {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                        action = android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    else -> {
                        action = android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        data = "package:${context.packageName}".toUri()
                    }
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            println(" Opened notification settings")
        } catch (e: Exception) {
            println(" Failed to open notification settings: ${e.message}")
        }
    }
}

