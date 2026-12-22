package domain.onboarding.usecase

import core.common.NoParamUseCase
import core.common.Try
import core.common.map
import domain.onboarding.model.GuestProgress
import domain.word.repository.IWordRepository
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** Reads what a signed-out learner has on this device. Read it before sign-in: that brings in the account's words. */
class GetGuestProgressUseCase(
    private val wordRepository: IWordRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : NoParamUseCase<GuestProgress> {

    override suspend fun invoke(params: Unit): Try<GuestProgress> = wordRepository.getAllWordsAsync().map { words ->
        val zone = timeZone()
        val today = clock.now().toLocalDateTime(zone).date.atStartOfDayIn(zone).toEpochMilliseconds()
        GuestProgress(
            words = words.sortedBy { it.id }.map { it.originalWord },
            reviewedToday = words.count { it.lastReviewDate >= today },
        )
    }
}
