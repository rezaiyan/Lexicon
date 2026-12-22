package feature.study

import domain.tts.model.TtsSettings
import domain.tts.model.TtsState
import domain.word.model.CardKind
import domain.word.model.LearningStage
import domain.word.model.ReviewRound
import domain.word.model.ReviewSource
import domain.word.model.Word
import feature.study.model.ReviewError
import feature.study.model.ReviewType

data class ReviewViewModelState(
    val review: ReviewState = ReviewState.Idle,
    val ttsState: TtsState = TtsState.Idle,
    val speechRate: Float = TtsSettings.DEFAULT_SPEECH_RATE,
    /** Credits one example sentence costs; null while the balance is unknown. */
    val exampleCost: Int? = null,
)

/** What the learner typed for a card before turning it; [correct] is set once they check it. */
data class TypedAnswer(val wordId: Int, val text: String = "", val correct: Boolean? = null)

/** An example sentence being written for a card, or why it wasn't. */
data class CardExample(val wordId: Int, val status: Status) {
    enum class Status { Loading, NoCredits, Failed }
}

sealed class ReviewState {
    data object Idle : ReviewState()
    data object Loading : ReviewState()
    data class Error(val error: ReviewError, val source: ReviewSource) : ReviewState()
    data class Empty(val nextDueAt: Long? = null) : ReviewState()

    data class Active(
        val words: List<Word>,
        val currentIndex: Int = 0,
        val isFlipped: Boolean = false,
        val reviewType: ReviewType,
        val isAutoPlayEnabled: Boolean = false,
        /** Answers so far, in the order given. */
        val results: List<ReviewedWord> = emptyList(),
        /** How each card asks, by word id; [CardKind.Read] when missing. */
        val kinds: Map<Int, CardKind> = emptyMap(),
        /** Which of today's rounds this is; null outside the daily plan. */
        val round: ReviewRound? = null,
        /** The last rating can still be taken back. */
        val canUndo: Boolean = false,
        val typed: TypedAnswer? = null,
        val example: CardExample? = null,
        /**
         * Index of the first new word when the session ends in new words: they are met (shown with
         * their meaning) one by one before any is quizzed. null once met, or when there are none.
         */
        val meetFrom: Int? = null,
        /** The card on screen is being met, not quizzed. */
        val isMeeting: Boolean = false,
    ) : ReviewState() {
        val currentWord: Word get() = words[currentIndex]
        val currentKind: CardKind get() = kindOf(currentWord)

        fun kindOf(word: Word): CardKind = kinds[word.id] ?: CardKind.Read

        /** The typed answer for the card on screen; another card's is ignored. */
        val currentTyped: TypedAnswer? get() = typed?.takeIf { it.wordId == currentWord.id }

        val currentExample: CardExample? get() = example?.takeIf { it.wordId == currentWord.id }
        val isLastCard: Boolean get() = currentIndex == words.size - 1
        val progress: Int get() = currentIndex + 1
        val total: Int get() = words.size

        companion object {
            /** Where the meet phase starts: the new words, only when they close the session. */
            fun meetStart(words: List<Word>): Int? {
                val first = words.indexOfFirst { it.lastReviewDate == 0L }
                return first.takeIf { it >= 0 && words.drop(it).all { w -> w.lastReviewDate == 0L } }
            }
        }
    }

    data class Completed(
        val results: List<ReviewedWord> = emptyList(),
        val round: ReviewRound? = null,
        val newStreak: Int? = null,
        /** Closing line of a comeback rescue session, written for this learner; null otherwise. */
        val outro: String? = null,
        /** Cards the next session would hold ("Keep going"); 0 when nothing more is due. */
        val moreDue: Int = 0,
    ) : ReviewState() {
        val missed: List<ReviewedWord> get() = results.filterNot { it.wasCorrect }

        /** At most three in ten words were missed. */
        val wentWell: Boolean get() = results.isNotEmpty() && missed.size * 10 <= results.size * 3

        /** Words that climbed to a stronger stage. */
        val movedUp: Int get() = results.count { it.stageAfter > it.stageBefore }

        /** Words that reached the last stage. */
        val nowKnown: Int
            get() = results.count { it.stageAfter > it.stageBefore && it.stageAfter == LearningStage.entries.last() }
    }
}

/** A word as it is after its rating. */
data class ReviewedWord(val word: Word, val previousLevel: Int, val wasCorrect: Boolean) {
    val stageBefore: LearningStage get() = LearningStage.fromLevel(previousLevel)
    val stageAfter: LearningStage get() = LearningStage.fromLevel(word.level)
}

sealed class ReviewEffect {
    data class SessionComplete(val wentWell: Boolean) : ReviewEffect()
}
