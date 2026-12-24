package fakes

import core.common.Try
import domain.focus.model.FocusNotes
import domain.focus.model.LearningFocus
import domain.focus.repository.ILearningFocusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeLearningFocusRepository(
    initialPreference: LearningFocus? = null,
) : ILearningFocusRepository {
    val preference = MutableStateFlow(initialPreference)
    val nudgeDismissedDay = MutableStateFlow<Long?>(null)
    val notes = MutableStateFlow(FocusNotes())
    val celebratedDay = MutableStateFlow<Long?>(null)

    override fun observePreference(): Flow<LearningFocus?> = preference
    override suspend fun setPreference(focus: LearningFocus): Try<Unit> {
        preference.value = focus
        return Try.success(Unit)
    }

    override fun observeNudgeDismissedDay(): Flow<Long?> = nudgeDismissedDay
    override suspend fun dismissNudge(epochDay: Long): Try<Unit> {
        nudgeDismissedDay.value = epochDay
        return Try.success(Unit)
    }

    override fun observeNotes(): Flow<FocusNotes> = notes
    override suspend fun acknowledgeIntro(): Try<Unit> {
        notes.value = notes.value.copy(introAcknowledged = true)
        return Try.success(Unit)
    }

    override suspend fun markMovedNoteSeen(): Try<Unit> {
        notes.value = notes.value.copy(movedNoteSeen = true)
        return Try.success(Unit)
    }

    override suspend fun markCreditsIntroSeen(): Try<Unit> {
        notes.value = notes.value.copy(creditsIntroSeen = true)
        return Try.success(Unit)
    }

    override fun observeCelebratedDay(): Flow<Long?> = celebratedDay
    override suspend fun markCelebrated(day: Long): Try<Unit> {
        celebratedDay.value = day
        return Try.success(Unit)
    }
}
