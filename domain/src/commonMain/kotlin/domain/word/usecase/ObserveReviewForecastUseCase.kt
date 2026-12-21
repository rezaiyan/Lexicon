package domain.word.usecase

import core.common.NoParamFlowUseCase
import domain.word.model.DailyPlan
import domain.word.model.ReviewForecast
import domain.word.repository.IWordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

/** Today's plan and the days after it, from the words on this device (works offline). */
class ObserveReviewForecastUseCase(
    private val wordRepository: IWordRepository,
    /** The learner's pace, words a day: it sets how many new words start and the daily review cap. */
    private val dailyGoal: Flow<Int> = flowOf(DailyPlan.DEFAULT_PACE),
    private val now: () -> Instant = { Clock.System.now() },
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : NoParamFlowUseCase<ReviewForecast> {
    override operator fun invoke(params: Unit): Flow<ReviewForecast> =
        combine(wordRepository.getAllWords(), dailyGoal) { words, pace ->
            ReviewForecast.planned(words, pace, now(), timeZone())
        }
}
