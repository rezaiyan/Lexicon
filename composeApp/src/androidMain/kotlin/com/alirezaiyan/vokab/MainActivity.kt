package com.alirezaiyan.vokab

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import domain.notifications.usecase.ReportNotificationOpenedUseCase.Companion.NOTIFICATION_LOG_ID_KEY
import notification.NotificationTapHandler
import org.koin.android.ext.android.inject
import presentation.navigation.AppLinkHandler
import presentation.ui.LexiconApp

private const val SPLASH_FADE_MS = 200L

class MainActivity : ComponentActivity() {

    private val notificationTapHandler: NotificationTapHandler by inject()
    private val appLinkHandler: AppLinkHandler by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash can only show a flat colour: hand over to the app's own logo screen at its first frame
        installSplashScreen().setOnExitAnimationListener { splash ->
            splash.view.animate().alpha(0f).setDuration(SPLASH_FADE_MS).withEndAction(splash::remove).start()
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        reportNotificationTap(intent)
        openFromOutside(intent)
        setContent {
            LexiconApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        reportNotificationTap(intent)
        openFromOutside(intent)
    }

    /** A web link the app opens itself, or a word selected or shared in another app. */
    private fun openFromOutside(intent: Intent?) {
        intent ?: return
        // Reopened from Recents: the system hands over the old intent, which was handled then
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let(appLinkHandler::open)
            Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.let { appLinkHandler.addWord(it.toString()) }
            Intent.ACTION_SEND ->
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { appLinkHandler.addWord(it.toString()) }
            else -> return
        }
        // Consumed, so a recreated activity doesn't open it again
        intent.action = Intent.ACTION_MAIN
    }

    /**
     * Notification tap: reports the open and opens the screen the push is about. Both tap paths
     * land here with the push data as extras: notifications we display in the
     * foreground (AndroidNotificationDisplayService) and ones the system tray shows while the
     * app is in the background (FCM puts the data payload on the launcher intent).
     */
    private fun reportNotificationTap(intent: Intent?) {
        intent ?: return
        val data = listOf(
            NOTIFICATION_LOG_ID_KEY,
            NotificationTapHandler.TYPE_KEY,
            NotificationTapHandler.DEEP_LINK_KEY,
        )
            .mapNotNull { key -> intent.getStringExtra(key)?.let { key to it } }
            .toMap()
        if (data.isEmpty()) return
        // Consume them so a configuration change re-delivering this intent doesn't handle the tap again
        data.keys.forEach(intent::removeExtra)
        notificationTapHandler.onNotificationTapped(data)
    }
}
