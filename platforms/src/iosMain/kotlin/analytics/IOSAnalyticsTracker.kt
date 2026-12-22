package analytics

import kotlin.concurrent.Volatile

/** Firebase, which only Swift can reach here. `FirebaseAnalyticsHelper.swift` implements it. */
interface IosAnalyticsSink {
    fun logScreenView(screenName: String)
    fun logEvent(name: String, parameters: Map<String, Any>)
    fun setUserProperty(name: String, value: String)
    fun recordError(message: String, info: Map<String, String>)
}

/** Set by the app delegate, once Firebase is configured. */
object IosAnalytics {
    @Volatile
    var sink: IosAnalyticsSink? = null
}

/** iOS implementation of analytics tracker: same event names as on Android. */
class IOSAnalyticsTracker : IAnalyticsTracker {

    private val sink get() = IosAnalytics.sink

    override fun logScreenView(screenName: String) {
        sink?.logScreenView(screenName)
    }

    override fun logEvent(eventName: String, parameters: Map<String, Any>?) {
        sink?.logEvent(eventName, parameters.orEmpty())
    }

    override fun logWordReviewed(rating: Int, wordLevel: Int, wasCorrect: Boolean) = logEvent(
        "word_reviewed",
        mapOf("rating" to rating, "word_level" to wordLevel, "was_correct" to wasCorrect),
    )

    override fun logReviewSessionStart(cardCount: Int) =
        logEvent("review_session_start", mapOf("card_count" to cardCount))

    override fun logReviewSessionComplete(cardsReviewed: Int, durationMs: Long, perfectCount: Int) = logEvent(
        "review_session_complete",
        mapOf(
            "cards_reviewed" to cardsReviewed,
            "duration_ms" to durationMs,
            "perfect_count" to perfectCount,
            "accuracy" to if (cardsReviewed > 0) perfectCount.toDouble() / cardsReviewed else 0.0,
        ),
    )

    override fun logWordsImported(count: Int, method: String) =
        logEvent("words_imported", mapOf("quantity" to count, "method" to method))

    override fun logWordMastered(level: Int) = logEvent("word_mastered", mapOf("mastery_level" to level))

    override fun logStreakUpdated(days: Int, isNewRecord: Boolean) {
        logEvent("streak_updated", mapOf("streak_days" to days, "is_new_record" to isNewRecord))
        if (days in STREAK_MILESTONES) logEvent("streak_milestone", mapOf("milestone_days" to days))
    }

    override fun logDailyGoalCompleted(cardsTarget: Int, cardsActual: Int) = logEvent(
        "daily_goal_completed",
        mapOf("target" to cardsTarget, "actual" to cardsActual, "exceeded" to (cardsActual > cardsTarget)),
    )

    override fun logThemeChanged(themeMode: String, isDark: Boolean) =
        logEvent("theme_changed", mapOf("theme_mode" to themeMode, "is_dark" to isDark))

    override fun setUserProperty(name: String, value: String) {
        sink?.setUserProperty(name, value)
    }

    override fun updateUserProgress(totalWords: Int, matureWords: Int, currentStreak: Int) {
        setUserProperty("total_words", totalWords.toString())
        setUserProperty("mature_words", matureWords.toString())
        setUserProperty("current_streak", currentStreak.toString())
    }

    override fun logError(error: Throwable, context: String?) {
        sink?.recordError(
            error.message ?: error::class.simpleName ?: "unknown",
            context?.let { mapOf("error_context" to it) }.orEmpty(),
        )
    }

    override fun logNonFatalError(message: String, additionalInfo: Map<String, Any>?) {
        sink?.recordError(message, additionalInfo.orEmpty().mapValues { it.value.toString() })
    }

    private companion object {
        val STREAK_MILESTONES = setOf(7, 30, 100, 365)
    }
}

/**
 * iOS factory function
 */
actual fun createAnalyticsTracker(): IAnalyticsTracker {
    return IOSAnalyticsTracker()
}
