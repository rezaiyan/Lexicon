package domain.widget.usecase

import core.common.NoParamUseCase
import core.common.Try
import core.common.flatMap
import core.common.getOrDefault
import core.common.map
import domain.focus.filterBy
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.streak.repository.IStreakRepository
import domain.widget.IWidgetRefresher
import domain.widget.model.DailyWidgetData
import domain.word.model.DailyPlan
import domain.word.repository.IWordRepository
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/**
 * What the home screen widget shows: the next word of today's plan, how many the plan still holds and
 * the streak, all scoped to the learning focus. A finished day shows one word that stays until midnight.
 *
 * Pushes the data to the platform widget, which remembers the word so it can be replaced when that
 * word is deleted.
 */
class GetDailyWidgetDataUseCase(
    private val wordRepository: IWordRepository,
    private val streakRepository: IStreakRepository,
    private val widgetRefresher: IWidgetRefresher,
    private val observeLearningFocus: ObserveLearningFocusUseCase,
    private val getDailyGoal: suspend () -> Int = { DailyPlan.DEFAULT_PACE },
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : NoParamUseCase<DailyWidgetData> {

    override suspend operator fun invoke(params: Unit): Try<DailyWidgetData> {
        val focus = observeLearningFocus().first()
        return wordRepository.getAllWordsAsync().flatMap { allWords ->
            val words = allWords.filterBy(focus)
            if (words.isEmpty()) return@flatMap Try.failure(NoWordsAvailableException())

            val now = nowMillis()
            val plan = DailyPlan.today(words, getDailyGoal(), now, timeZone())
            val word = plan.words.firstOrNull() ?: words.random(Random(now / MILLIS_PER_DAY))
            val data = DailyWidgetData(
                wordId = word.id,
                word = word.originalWord,
                translation = word.translation,
                streakCount = streakRepository.getStreak().map { it.currentStreak }.getOrDefault(0),
                wordsLeft = plan.words.size,
            )
            widgetRefresher.push(data)
            Try.success(data)
        }
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L
    }
}

class NoWordsAvailableException : Exception("No words available for widget")
