package domain.celebration.repository

import core.common.Try
import domain.celebration.model.CelebrationPrefs
import kotlinx.coroutines.flow.Flow

/** Local-only record of milestones and weekly recaps. */
interface ICelebrationRepository {
    fun observe(): Flow<CelebrationPrefs>
    suspend fun setEnabled(enabled: Boolean): Try<Unit>
    suspend fun setTopMilestone(words: Int): Try<Unit>
    suspend fun markRecapSeen(weekStart: String): Try<Unit>
}
