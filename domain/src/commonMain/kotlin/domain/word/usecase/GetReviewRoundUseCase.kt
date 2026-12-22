package domain.word.usecase

import core.common.Try
import core.common.UseCase
import core.common.getOrDefault
import domain.focus.filterBy
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.word.model.DailyPlan
import domain.word.model.ReviewRound
import domain.word.repository.IWordRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/** Which of today's rounds is about to start; pass the round just finished to count on from it. */
class GetReviewRoundUseCase(
    private val getDailyGoalWords: GetDailyGoalWordsUseCase,
    private val observeLearningFocus: ObserveLearningFocusUseCase,
    private val wordRepository: IWordRepository,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : UseCase<ReviewRound?, ReviewRound> {

    override suspend fun invoke(params: ReviewRound?): Try<ReviewRound> = Try<ReviewRound> {
        val pace = getDailyGoalWords().getOrDefault(DailyPlan.DEFAULT_PACE)
        val words = wordRepository.getAllWords().first().filterBy(observeLearningFocus().first())
        ReviewRound.next(DailyPlan.today(words, pace, nowMillis(), timeZone()), params)
    }
}
