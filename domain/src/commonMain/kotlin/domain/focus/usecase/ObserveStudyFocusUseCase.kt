package domain.focus.usecase

import core.common.NoParamFlowUseCase
import domain.focus.LearningFocusPolicy
import domain.focus.filterBy
import domain.focus.model.StudyFocusOverview
import domain.focus.repository.ILearningFocusRepository
import domain.tag.repository.ITagRepository
import domain.word.model.DailyPlan
import domain.word.model.PracticePicks
import domain.word.model.TodayPath
import domain.word.repository.IWordRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** One stream for Today and Practice: focus, language list, notes, scoped stats, tags and picks. */
class ObserveStudyFocusUseCase(
    private val wordRepository: IWordRepository,
    private val tagRepository: ITagRepository,
    private val focusRepository: ILearningFocusRepository,
    /** The learner's daily goal, which is also the pace new words start at. */
    private val dailyGoal: Flow<Int> = flowOf(DailyPlan.DEFAULT_PACE),
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : NoParamFlowUseCase<StudyFocusOverview> {

    operator fun invoke(): Flow<StudyFocusOverview> = combine(
        combine(wordRepository.getAllWords(), dailyGoal, focusRepository.observeCelebratedDay(), ::Triple),
        tagRepository.getTags(),
        focusRepository.observePreference(),
        focusRepository.observeNudgeDismissedDay(),
        focusRepository.observeNotes(),
    ) { (words, pace, celebratedDay), tags, preference, dismissedDay, notes ->
        val now = nowMillis()
        val midnight = startOfDay(now)
        val focus = LearningFocusPolicy.resolve(words, preference, now)
        val languages = LearningFocusPolicy.summaries(words, focus, now)
        val focusedWords = words.filterBy(focus)
        val plan = DailyPlan.of(focusedWords, pace, now, midnight)
        StudyFocusOverview(
            focus = focus,
            languages = languages,
            nudge = LearningFocusPolicy.nudge(languages, focus, dismissedDay, now),
            showIntro = languages.size >= 2 && !notes.introAcknowledged,
            // "Due" on the home screen is what today's plan still holds, never the whole pile.
            progressStats = LearningFocusPolicy.progressStats(focusedWords, now).copy(dueCards = plan.words.size),
            tagStats = LearningFocusPolicy.tagStats(tags, focusedWords, focus, now),
            reviewedToday = words.count { it.lastReviewDate >= midnight },
            plan = plan,
            path = TodayPath.of(plan),
            todaysWords = focusedWords.filter { it.lastReviewDate >= midnight }
                .sortedByDescending { it.level }.take(TODAYS_WORDS),
            practice = PracticePicks.of(focusedWords),
            showMovedNote = !notes.movedNoteSeen,
            creditsIntroSeen = notes.creditsIntroSeen,
            celebratedToday = celebratedDay == midnight,
        )
    }.distinctUntilChanged()

    override operator fun invoke(params: Unit) = invoke()

    private fun startOfDay(nowMillis: Long): Long = localMidnight(nowMillis, timeZone())

    private companion object {
        const val TODAYS_WORDS = 3
    }
}

/** Local midnight of [nowMillis] in [zone], epoch millis: the key for "today". */
internal fun localMidnight(nowMillis: Long, zone: TimeZone): Long =
    Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date.atStartOfDayIn(zone).toEpochMilliseconds()
