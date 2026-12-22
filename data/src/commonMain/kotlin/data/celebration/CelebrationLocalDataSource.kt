package data.celebration

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import data.core.database.LexiconQueries
import domain.celebration.model.CelebrationPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface ICelebrationLocalDataSource {
    fun observe(): Flow<CelebrationPrefs>
    suspend fun setEnabled(enabled: Boolean)
    suspend fun setTopMilestone(words: Int)
    suspend fun setRecapSeenWeek(weekStart: String)
}

/** Shares the single row of client-only learner notes with the learning focus. */
class CelebrationLocalDataSource(private val queries: LexiconQueries) : ICelebrationLocalDataSource {

    override fun observe(): Flow<CelebrationPrefs> =
        queries.getLearningFocus().asFlow().mapToOneOrNull(Dispatchers.Default).map { row ->
            row?.let { CelebrationPrefs(it.celebrationsEnabled != 0L, it.topMilestone.toInt(), it.recapSeenWeek) }
                ?: CelebrationPrefs()
        }.distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        queries.ensureLearningFocusRow()
        queries.setCelebrationsEnabled(if (enabled) 1L else 0L)
    }

    override suspend fun setTopMilestone(words: Int) {
        queries.ensureLearningFocusRow()
        queries.setTopMilestone(words.toLong())
    }

    override suspend fun setRecapSeenWeek(weekStart: String) {
        queries.ensureLearningFocusRow()
        queries.setRecapSeenWeek(weekStart)
    }
}
