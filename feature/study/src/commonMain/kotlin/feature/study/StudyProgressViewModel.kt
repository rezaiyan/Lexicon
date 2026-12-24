package feature.study

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.UiState
import core.common.getOrNull
import domain.credits.model.CreditAction
import domain.credits.model.CreditBalance
import domain.credits.model.CreditTier
import domain.credits.usecase.ObserveCreditsUseCase
import domain.credits.usecase.RefreshCreditsUseCase
import domain.focus.model.LanguageSummary
import domain.focus.model.LearningFocus
import domain.focus.usecase.AcknowledgeFocusIntroUseCase
import domain.focus.usecase.DismissFocusNudgeUseCase
import domain.focus.usecase.MarkCelebratedUseCase
import domain.focus.usecase.MarkCreditsIntroSeenUseCase
import domain.focus.usecase.MarkMovedNoteSeenUseCase
import domain.focus.usecase.ObserveStudyFocusUseCase
import domain.focus.usecase.SetLearningFocusUseCase
import domain.notifications.usecase.ScheduleNotificationsUseCase
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.settings.usecase.GetSkipTagSelectorUseCase
import domain.settings.usecase.SetDailyGoalWordsUseCase
import domain.settings.usecase.SetSkipTagSelectorUseCase
import domain.streak.usecase.GetStreakUseCase
import domain.tag.model.Tag
import domain.word.model.DailyPlan
import domain.word.model.LearningStage
import domain.word.model.PracticePicks
import domain.word.model.ProgressStats
import domain.word.model.TodayPath
import domain.word.model.Word
import feature.study.util.ComposeNotificationTextResolver
import feature.study.util.NotificationTextResolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import performance.IPerformanceTracer

data class StudyTagUseCases(
    val getSkipTagSelector: GetSkipTagSelectorUseCase,
    val setSkipTagSelector: SetSkipTagSelectorUseCase,
)

/** Today's progress: the daily goal (the pace new words start at) and the streak. */
data class StudyTodayUseCases(
    val getDailyGoal: GetDailyGoalWordsUseCase,
    val getStreak: GetStreakUseCase,
    val setDailyGoal: SetDailyGoalWordsUseCase,
    val observeCredits: ObserveCreditsUseCase,
    val refreshCredits: RefreshCreditsUseCase,
)

data class StudyFocusUseCases(
    val observeStudyFocus: ObserveStudyFocusUseCase,
    val setLearningFocus: SetLearningFocusUseCase,
    val dismissFocusNudge: DismissFocusNudgeUseCase,
    val acknowledgeFocusIntro: AcknowledgeFocusIntroUseCase,
    val markCelebrated: MarkCelebratedUseCase,
    val markMovedNoteSeen: MarkMovedNoteSeenUseCase,
    val markCreditsIntroSeen: MarkCreditsIntroSeenUseCase,
)

data class StudyProgressState(
    val progress: UiState<ProgressStats> = UiState.Loading,
    val dueTags: List<Tag> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val skipTagSelector: Boolean = false,
    val stageTagsMap: Map<LearningStage, List<Tag>> = emptyMap(),
    val focus: LearningFocus = LearningFocus.All,
    val languages: List<LanguageSummary> = emptyList(),
    val nudge: LanguageSummary? = null,
    val showIntro: Boolean = false,
    val reviewedToday: Int = 0,
    val dailyGoal: Int = DEFAULT_DAILY_GOAL,
    /** Days in a row with a review; null until the server answers (offline keeps it hidden). */
    val streak: Int? = null,
    /** Missed days the streak survived, newest first. */
    val coveredDays: List<LocalDate> = emptyList(),
    /** What's left for today, the words in reserve and any catch-up; null until words load. */
    val plan: DailyPlan? = null,
    /** Today's rounds; null until words load. */
    val path: TodayPath? = null,
    /** A few of the words done today, for the day-done screen. */
    val todaysWords: List<Word> = emptyList(),
    val practice: PracticePicks = PracticePicks(),
    /** Tell an existing learner once where things moved to. */
    val showMovedNote: Boolean = false,
    /** The day-done screen was already shown today. */
    val celebratedToday: Boolean = false,
    /** Null while unknown. */
    val credits: CreditBalance? = null,
    /** True until known, so the note can't flash up. */
    val creditsIntroSeen: Boolean = true,
) {
    private val isFreePlan: Boolean get() = credits?.tier == CreditTier.FREE

    /** Credits to tell someone about who has not used any yet; null when there is nothing to say. */
    val creditsIntro: Int?
        get() = credits?.takeIf {
            !creditsIntroSeen && it.bonusBalance > 0 && it.allowanceRemaining >= it.monthlyAllowance &&
                it.canAfford(CreditAction.AI_SUGGESTION)
        }?.balance

    /**
     * Premium is mentioned after a win only: on a finished day that reaches a streak milestone.
     * A daily mention would be an ad.
     */
    val offerPremium: Boolean
        get() = isFreePlan && streak != null && (streak == FIRST_MILESTONE || (streak > 0 && streak % WEEK == 0))

    val showFocusSwitcher: Boolean get() = languages.size >= 2

    private companion object {
        const val DEFAULT_DAILY_GOAL = 10
        const val FIRST_MILESTONE = 3
        const val WEEK = 7
    }
}

sealed interface StudyProgressEffect {
    /** Today's rounds were just finished: show the day-done moment (once a day). */
    data object DayDone : StudyProgressEffect
}

class StudyProgressViewModel(
    private val scheduleNotificationsUseCase: ScheduleNotificationsUseCase,
    private val analyticsTracker: IAnalyticsTracker,
    private val performanceTracer: IPerformanceTracer,
    private val tagUseCases: StudyTagUseCases,
    private val focusUseCases: StudyFocusUseCases,
    private val todayUseCases: StudyTodayUseCases,
    private val notificationTextResolver: NotificationTextResolver = ComposeNotificationTextResolver,
) : BaseViewModel<StudyProgressState, StudyProgressEffect>() {

    override fun initialState() = StudyProgressState()

    private var progressObservationJob: Job? = null

    /** Set once the day-done moment went out, so a second stream update can't repeat it. */
    private var dayDoneSent = false

    init {
        startObservingProgress()
        observeSkipTagSelector()
        observeCredits()
        loadToday()
    }

    fun selectFocus(focus: LearningFocus) {
        viewModelScope.launch {
            focusUseCases.setLearningFocus(focus)
            // Picking a focus means the user found the switcher; the intro has done its job.
            focusUseCases.acknowledgeFocusIntro()
            analyticsTracker.logEvent(
                "learning_focus_changed",
                mapOf("focus" to ((focus as? LearningFocus.Single)?.language?.code ?: "all")),
            )
        }
    }

    fun dismissNudge() {
        viewModelScope.launch { focusUseCases.dismissFocusNudge() }
    }

    fun acknowledgeIntro() {
        viewModelScope.launch { focusUseCases.acknowledgeFocusIntro() }
    }

    /** New pace (words a day); the plan follows once settings report the change. */
    fun setPace(words: Int) {
        updateState { copy(dailyGoal = words) }
        viewModelScope.launch {
            todayUseCases.setDailyGoal(words)
            analyticsTracker.logEvent("daily_pace_changed", mapOf("words" to words.toString()))
        }
    }

    fun dismissMovedNote() {
        viewModelScope.launch { focusUseCases.markMovedNoteSeen(Unit) }
    }

    /** [used]: the learner went on to try AI, rather than closing the note. */
    fun dismissCreditsIntro(used: Boolean) {
        viewModelScope.launch { focusUseCases.markCreditsIntroSeen(Unit) }
        analyticsTracker.logEvent("credits_intro_closed", mapOf("used" to used.toString()))
    }

    /** The day-done screen was shown; it appears once a day. */
    fun markCelebrated() {
        updateState { copy(celebratedToday = true) }
        viewModelScope.launch { focusUseCases.markCelebrated(Unit) }
    }

    private fun celebrateIfDayDone(isDayDone: Boolean, alreadyCelebrated: Boolean) {
        if (!isDayDone) {
            dayDoneSent = false
            return
        }
        if (alreadyCelebrated || dayDoneSent) return
        dayDoneSent = true
        markCelebrated()
        emitEffect(StudyProgressEffect.DayDone)
        analyticsTracker.logEvent("today_day_done")
    }

    private fun observeCredits() {
        viewModelScope.launch {
            todayUseCases.observeCredits()
                .catch { emit(null) }
                .collect { credits -> updateState { copy(credits = credits) } }
        }
    }

    private fun observeSkipTagSelector() {
        viewModelScope.launch {
            tagUseCases.getSkipTagSelector(Unit)
                .catch { /* ignore */ }
                .collect { skip -> updateState { copy(skipTagSelector = skip) } }
        }
    }

    fun setSkipTagSelector(skip: Boolean) {
        viewModelScope.launch { tagUseCases.setSkipTagSelector(skip) }
    }

    fun refreshStats() {
        progressObservationJob?.cancel()
        startObservingProgress()
        loadToday()
    }

    /** The goal may have changed in settings and a finished session may have extended the streak. */
    private fun loadToday() {
        viewModelScope.launch { todayUseCases.refreshCredits() }
        viewModelScope.launch {
            todayUseCases.getDailyGoal().getOrNull()?.let { goal -> updateState { copy(dailyGoal = goal) } }
            todayUseCases.getStreak(Unit).getOrNull()?.let {
                updateState { copy(streak = it.currentStreak, coveredDays = it.coveredDays) }
            }
        }
    }

    private fun startObservingProgress() {
        progressObservationJob = viewModelScope.launch {
            val trace = performanceTracer.startTrace("study_session_load")
            focusUseCases.observeStudyFocus()
                .collect { overview ->
                    val stats = overview.progressStats
                    updateState {
                        copy(
                            progress = UiState.Loaded(stats),
                            focus = overview.focus,
                            languages = overview.languages,
                            nudge = overview.nudge,
                            showIntro = overview.showIntro,
                            tags = overview.tagStats.tags,
                            dueTags = overview.tagStats.dueTags,
                            stageTagsMap = overview.tagStats.tagsByStage,
                            reviewedToday = overview.reviewedToday,
                            plan = overview.plan,
                            path = overview.path,
                            todaysWords = overview.todaysWords,
                            practice = overview.practice,
                            showMovedNote = overview.showMovedNote,
                            creditsIntroSeen = overview.creditsIntroSeen,
                            celebratedToday = overview.celebratedToday,
                            dailyGoal = overview.plan?.pace ?: dailyGoal,
                        )
                    }
                    // A day with nothing due is quiet, not an achievement.
                    val finishedToday = overview.path?.let { it.isDayDone && it.plan.doneToday > 0 } == true
                    celebrateIfDayDone(finishedToday, overview.celebratedToday)
                    performanceTracer.putMetric(trace, "total_words", stats.totalWords.toLong())
                    performanceTracer.putMetric(trace, "due_cards", stats.dueCards.toLong())
                    performanceTracer.stopTrace(trace)

                    analyticsTracker.updateUserProgress(
                        totalWords = stats.totalWords,
                        matureWords = stats.matureWords,
                        currentStreak = 0
                    )

                    val text = notificationTextResolver.resolve(stats.dueCards)
                    scheduleNotificationsUseCase(
                        stats = stats,
                        titleProvider = { text.title },
                        messageProvider = { text.message }
                    )
                }
        }
    }
}
