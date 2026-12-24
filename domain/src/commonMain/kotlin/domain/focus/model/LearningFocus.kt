package domain.focus.model

import domain.tag.model.Tag
import domain.word.model.DailyPlan
import domain.word.model.LearningStage
import domain.word.model.PracticePicks
import domain.word.model.ProgressStats
import domain.word.model.TodayPath
import domain.word.model.Word
import utils.Language

/** Which learning language (Word.learningLanguage) the user is currently studying. */
sealed interface LearningFocus {
    data class Single(val language: Language) : LearningFocus
    data object All : LearningFocus
}

data class LanguageSummary(
    val language: Language,
    val wordCount: Int,
    val dueCount: Int,
)

data class FocusedTagStats(
    val tags: List<Tag> = emptyList(),
    val dueTags: List<Tag> = emptyList(),
    val tagsByStage: Map<LearningStage, List<Tag>> = emptyMap(),
)

/** Everything the Study screen needs, computed from one pass over the word list. */
data class StudyFocusOverview(
    val focus: LearningFocus,
    val languages: List<LanguageSummary>,
    val nudge: LanguageSummary?,
    val showIntro: Boolean,
    val progressStats: ProgressStats,
    val tagStats: FocusedTagStats,
    /** Words reviewed since local midnight, in every language: progress toward the daily goal. */
    val reviewedToday: Int = 0,
    /** What today still asks for, and the words waiting to start; null until computed. */
    val plan: DailyPlan? = null,
    /** Today's rounds; null until the plan is computed. */
    val path: TodayPath? = null,
    /** A few of the words done today, strongest first, for the day-done screen. */
    val todaysWords: List<Word> = emptyList(),
    val practice: PracticePicks = PracticePicks(),
    /** An existing learner hasn't seen yet where things moved to. */
    val showMovedNote: Boolean = false,
    /** The learner was told about their credits for trying AI, or went and used them. */
    val creditsIntroSeen: Boolean = false,
    /** The day-done screen was already shown today. */
    val celebratedToday: Boolean = false,
)

/** @param introAcknowledged the learner knows the language switcher. */
data class FocusNotes(
    val introAcknowledged: Boolean = false,
    val movedNoteSeen: Boolean = false,
    val creditsIntroSeen: Boolean = false,
)
