package domain.focus.repository

import core.common.Try
import domain.focus.model.LearningFocus
import domain.focus.model.TodayMarks
import kotlinx.coroutines.flow.Flow

/** Local-only preference storage for the learning focus feature. */
interface ILearningFocusRepository {
    /** null = the user never picked a focus. */
    fun observePreference(): Flow<LearningFocus?>
    suspend fun setPreference(focus: LearningFocus): Try<Unit>

    /** Epoch day (UTC) the nudge was last dismissed, or null. */
    fun observeNudgeDismissedDay(): Flow<Long?>
    suspend fun dismissNudge(epochDay: Long): Try<Unit>

    fun observeIntroAcknowledged(): Flow<Boolean>
    suspend fun acknowledgeIntro(): Try<Unit>

    /** Days (local midnight, epoch millis) the learner used today's words and saw the day-done screen. */
    fun observeTodayMarks(): Flow<TodayMarks>
    suspend fun markUsed(day: Long): Try<Unit>
    suspend fun markCelebrated(day: Long): Try<Unit>
}
