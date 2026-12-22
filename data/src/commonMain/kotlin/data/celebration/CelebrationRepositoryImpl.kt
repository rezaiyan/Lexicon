package data.celebration

import core.common.Try
import domain.celebration.model.CelebrationPrefs
import domain.celebration.repository.ICelebrationRepository
import kotlinx.coroutines.flow.Flow

class CelebrationRepositoryImpl(private val local: ICelebrationLocalDataSource) : ICelebrationRepository {
    override fun observe(): Flow<CelebrationPrefs> = local.observe()
    override suspend fun setEnabled(enabled: Boolean): Try<Unit> = Try { local.setEnabled(enabled) }
    override suspend fun setTopMilestone(words: Int): Try<Unit> = Try { local.setTopMilestone(words) }
    override suspend fun markRecapSeen(weekStart: String): Try<Unit> = Try { local.setRecapSeenWeek(weekStart) }
}
