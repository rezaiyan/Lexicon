package domain.word.usecase

import core.common.Try
import core.common.UseCase
import core.common.getOrDefault
import domain.focus.filterBy
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.word.model.DailyPlan
import domain.word.model.ReviewSource
import domain.word.model.Word
import domain.word.repository.IWordRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/**
 * Single entry point for loading a review queue.
 *
 * Dispatches on [ReviewSource] so callers don't need to pick among five
 * different use cases or special-case tag filtering in the ViewModel.
 *
 * Every source is scoped to the user's learning focus. [ReviewSource.DueCards] is today's
 * [DailyPlan] (reviews first, new words at the daily goal's pace); a heavy day is split into
 * goal-sized sessions so each one stays focused and achievable.
 */
class LoadReviewQueueUseCase(
    private val getWordsByStage: GetWordsByStageUseCase,
    private val getDueWordsByTag: GetDueWordsByTagUseCase,
    private val getDailyGoalWords: GetDailyGoalWordsUseCase,
    private val observeLearningFocus: ObserveLearningFocusUseCase,
    private val wordRepository: IWordRepository,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : UseCase<ReviewSource, List<Word>> {

    override suspend fun invoke(params: ReviewSource): Try<List<Word>> = Try<List<Word>> {
        val limit = getDailyGoalWords().getOrDefault(DailyPlan.DEFAULT_PACE)
        val focus = observeLearningFocus().first()
        when (params) {
            is ReviewSource.DueCards -> {
                val words = wordRepository.getAllWords().first().filterBy(focus)
                val today = DailyPlan.today(words, pace = limit, nowMillis(), timeZone()).words
                // A small overshoot stays in one session: "11 today" shouldn't end on a lone leftover card.
                today.take(if (today.size <= limit * 3 / 2) today.size else limit)
            }

            is ReviewSource.FirstSession -> {
                val words = wordRepository.getAllWords().first().filterBy(focus)
                DailyPlan.today(words, pace = limit, nowMillis(), timeZone()).words.take(ReviewSource.FirstSession.SIZE)
            }

            is ReviewSource.ByStage ->
                getWordsByStage(params.stage).first().filterBy(focus)

            is ReviewSource.ByTag ->
                getDueWordsByTag(params.tagId).first().filterBy(focus).take(limit)

            is ReviewSource.ByWords -> {
                val ids = params.wordIds.toSet()
                wordRepository.getAllWords().first().filter { it.id.toLong() in ids }.filterBy(focus)
            }

            is ReviewSource.ComebackRescue -> {
                val byId = wordRepository.getAllWords().first().associateBy { it.id.toLong() }
                params.wordIds.mapNotNull { byId[it] }
            }

            is ReviewSource.ByStageAndTag ->
                getWordsByStage(params.stage).first()
                    .filter { params.tagId in it.tagIds }
                    .filterBy(focus)
        }
    }
}
