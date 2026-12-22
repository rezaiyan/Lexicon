package data.analytics.tracking

import analytics.IAnalyticsTracker
import core.common.Try
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Passes everything on to the platform's own tracker and also sends the events to our server, so all platforms can be
 * read in one place. Events wait on the device until someone is signed in, which keeps the onboarding before sign-up.
 *
 * Single card reviews are left out: the server already gets them with the study session. So are errors (Crashlytics).
 */
class ServerAnalyticsTracker(
    private val platform: IAnalyticsTracker,
    private val queue: IAppEventQueue,
    /** Looked up late: the network client needs this tracker itself. */
    private val remote: () -> IAppEventRemoteDataSource,
    private val isSignedIn: suspend () -> Boolean,
    private val scope: CoroutineScope,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : IAnalyticsTracker by platform {

    private val mutex = Mutex()
    private var waiting: Job? = null

    override fun logScreenView(screenName: String) {
        platform.logScreenView(screenName)
        track("screen_view", mapOf("screen" to screenName))
    }

    override fun logEvent(eventName: String, parameters: Map<String, Any>?) {
        platform.logEvent(eventName, parameters)
        track(eventName, parameters.orEmpty())
    }

    override fun logReviewSessionStart(cardCount: Int) {
        platform.logReviewSessionStart(cardCount)
        track("review_session_start", mapOf("card_count" to cardCount))
    }

    override fun logReviewSessionComplete(cardsReviewed: Int, durationMs: Long, perfectCount: Int) {
        platform.logReviewSessionComplete(cardsReviewed, durationMs, perfectCount)
        track(
            "review_session_complete",
            mapOf("cards_reviewed" to cardsReviewed, "duration_ms" to durationMs, "perfect_count" to perfectCount),
        )
    }

    override fun logWordsImported(count: Int, method: String) {
        platform.logWordsImported(count, method)
        track("words_imported", mapOf("quantity" to count, "method" to method))
    }

    override fun logWordMastered(level: Int) {
        platform.logWordMastered(level)
        track("word_mastered", mapOf("mastery_level" to level))
    }

    override fun logStreakUpdated(days: Int, isNewRecord: Boolean) {
        platform.logStreakUpdated(days, isNewRecord)
        track("streak_updated", mapOf("streak_days" to days, "is_new_record" to isNewRecord))
    }

    override fun logDailyGoalCompleted(cardsTarget: Int, cardsActual: Int) {
        platform.logDailyGoalCompleted(cardsTarget, cardsActual)
        track("daily_goal_completed", mapOf("target" to cardsTarget, "actual" to cardsActual))
    }

    override fun logThemeChanged(themeMode: String, isDark: Boolean) {
        platform.logThemeChanged(themeMode, isDark)
        track("theme_changed", mapOf("theme_mode" to themeMode, "is_dark" to isDark))
    }

    override fun flush() {
        scope.launch { Try { upload() } }
    }

    private fun track(name: String, parameters: Map<String, Any>) {
        val at = now()
        // Error texts can hold an email address; they stay in Crashlytics.
        val properties = (parameters - "message").mapValues { it.value.toString().take(MAX_VALUE_LENGTH) }
        scope.launch {
            // Analytics never gets in the way of the app.
            Try {
                queue.add(name, properties, at)
                if (name == "logout") {
                    upload()
                    forgetWaiting()
                }
            }
        }
        if (waiting?.isActive != true) {
            waiting = scope.launch {
                delay(UPLOAD_DELAY_MS)
                Try { upload() }
            }
        }
    }

    private suspend fun upload() = mutex.withLock {
        while (isSignedIn()) {
            val events = queue.oldest(BATCH_SIZE)
            if (events.isEmpty() || remote().send(events).isFailure) break
            queue.removeUpTo(events.last().id)
        }
    }

    /** What could not be sent before signing out must not end up with the next account on this device. */
    private suspend fun forgetWaiting() = mutex.withLock {
        queue.oldest(Int.MAX_VALUE).lastOrNull()?.let { queue.removeUpTo(it.id) }
    }

    private companion object {
        const val BATCH_SIZE = 100
        const val UPLOAD_DELAY_MS = 10_000L
        const val MAX_VALUE_LENGTH = 200
    }
}
