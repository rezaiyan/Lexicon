package domain.widget.model

/** @param wordsLeft words today's plan still holds; 0 once the day is done. */
data class DailyWidgetData(
    val wordId: Int,
    val word: String,
    val translation: String,
    val streakCount: Int,
    val wordsLeft: Int,
)
