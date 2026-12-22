package fakes

import core.common.Try
import domain.celebration.model.CelebrationPrefs
import domain.celebration.repository.ICelebrationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCelebrationRepository(prefs: CelebrationPrefs = CelebrationPrefs()) : ICelebrationRepository {
    val prefs = MutableStateFlow(prefs)

    override fun observe(): Flow<CelebrationPrefs> = prefs
    override suspend fun setEnabled(enabled: Boolean) = change { copy(enabled = enabled) }
    override suspend fun setTopMilestone(words: Int) = change { copy(topMilestone = words) }
    override suspend fun markRecapSeen(weekStart: String) = change { copy(recapSeenWeek = weekStart) }

    private fun change(edit: CelebrationPrefs.() -> CelebrationPrefs): Try<Unit> {
        prefs.value = prefs.value.edit()
        return Try.success(Unit)
    }
}
