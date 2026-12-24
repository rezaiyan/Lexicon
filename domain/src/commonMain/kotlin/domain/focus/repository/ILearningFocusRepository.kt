package domain.focus.repository

import core.common.Try
import domain.focus.model.FocusNotes
import domain.focus.model.LearningFocus
import kotlinx.coroutines.flow.Flow

/** Local-only preference storage for the learning focus feature. */
interface ILearningFocusRepository {
    /** null = the user never picked a focus. */
    fun observePreference(): Flow<LearningFocus?>
    suspend fun setPreference(focus: LearningFocus): Try<Unit>

    /** Epoch day (UTC) the nudge was last dismissed, or null. */
    fun observeNudgeDismissedDay(): Flow<Long?>
    suspend fun dismissNudge(epochDay: Long): Try<Unit>

    fun observeNotes(): Flow<FocusNotes>
    suspend fun acknowledgeIntro(): Try<Unit>

    /** The note about where things moved was read, or the learner is too new to need it. */
    suspend fun markMovedNoteSeen(): Try<Unit>
    suspend fun markCreditsIntroSeen(): Try<Unit>

    /** Day (local midnight, epoch millis) the learner last saw the day-done screen, or null. */
    fun observeCelebratedDay(): Flow<Long?>
    suspend fun markCelebrated(day: Long): Try<Unit>
}
