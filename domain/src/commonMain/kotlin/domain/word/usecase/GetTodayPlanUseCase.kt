package domain.word.usecase

import core.common.NoParamUseCase
import core.common.Try
import core.common.getOrDefault
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.word.model.DailyPlan
import domain.word.repository.IWordRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/**
 * Today's [DailyPlan] over the whole library, at the learner's daily goal.
 *
 * shortcut: ignores the learning focus, so with several languages the reserve counts all of them;
 * filter by focus if this ever drives the review queue.
 */
class GetTodayPlanUseCase(
    private val wordRepository: IWordRepository,
    private val getDailyGoal: GetDailyGoalWordsUseCase,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : NoParamUseCase<DailyPlan> {

    override suspend fun invoke(params: Unit): Try<DailyPlan> = Try {
        val pace = getDailyGoal().getOrDefault(DailyPlan.DEFAULT_PACE)
        DailyPlan.today(wordRepository.getAllWords().first(), pace, nowMillis(), timeZone())
    }
}
