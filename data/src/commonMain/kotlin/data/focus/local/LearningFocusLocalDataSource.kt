package data.focus.local

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import data.core.database.LexiconQueries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class LearningFocusRecord(
    val focusCode: String?,
    val nudgeDismissedDay: Long?,
    val introAcknowledged: Boolean,
    val celebratedDay: Long? = null,
    val movedNoteSeen: Boolean = false,
    val creditsIntroSeen: Boolean = false,
)

interface ILearningFocusLocalDataSource {
    fun observe(): Flow<LearningFocusRecord?>
    suspend fun setFocusCode(code: String)
    suspend fun setNudgeDismissedDay(day: Long)
    suspend fun setIntroAcknowledged()
    suspend fun setCelebratedDay(day: Long)
    suspend fun setMovedNoteSeen()
    suspend fun setCreditsIntroSeen()
}

class LearningFocusLocalDataSourceImpl(
    private val queries: LexiconQueries,
) : ILearningFocusLocalDataSource {

    override fun observe(): Flow<LearningFocusRecord?> =
        queries.getLearningFocus().asFlow().mapToOneOrNull(Dispatchers.Default)
            .map { entity ->
                entity?.let {
                    LearningFocusRecord(
                        focusCode = it.focusCode,
                        nudgeDismissedDay = it.nudgeDismissedDay,
                        introAcknowledged = it.introAcknowledged != 0L,
                        celebratedDay = it.celebratedDay,
                        movedNoteSeen = it.movedNoteSeen != 0L,
                        creditsIntroSeen = it.creditsIntroSeen != 0L,
                    )
                }
            }

    override suspend fun setFocusCode(code: String) {
        queries.ensureLearningFocusRow()
        queries.setLearningFocusCode(code)
    }

    override suspend fun setNudgeDismissedDay(day: Long) {
        queries.ensureLearningFocusRow()
        queries.setLearningFocusNudgeDismissedDay(day)
    }

    override suspend fun setIntroAcknowledged() {
        queries.ensureLearningFocusRow()
        queries.setLearningFocusIntroAcknowledged()
    }

    override suspend fun setMovedNoteSeen() {
        queries.ensureLearningFocusRow()
        queries.setMovedNoteSeen()
    }

    override suspend fun setCreditsIntroSeen() {
        queries.ensureLearningFocusRow()
        queries.setCreditsIntroSeen()
    }

    override suspend fun setCelebratedDay(day: Long) {
        queries.ensureLearningFocusRow()
        queries.setTodayCelebratedDay(day)
    }
}
