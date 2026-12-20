package feature.study

import domain.tts.model.TtsSettings
import domain.tts.model.TtsState
import domain.word.model.Word
import domain.word.model.ReviewSource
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
        val knownCount: Int = 0,
        val unknownCount: Int = 0,
        val isAutoPlayEnabled: Boolean = false,
        val missedWords: List<Word> = emptyList(),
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
        val knownCount: Int,
        val unknownCount: Int,
        val missedWords: List<Word> = emptyList(),
        val newStreak: Int? = null,
        /** Closing line of a comeback rescue session, written for this learner; null otherwise. */
        val outro: String? = null,
        /** Cards the next session would hold ("Keep going"); 0 when nothing more is due. */
        val moreDue: Int = 0,
    ) : ReviewState()
}

sealed class ReviewEffect {
    data object SessionComplete : ReviewEffect()
}
