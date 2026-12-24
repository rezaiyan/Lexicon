package presentation.feature.study

import analytics.IAnalyticsTracker
import app.cash.turbine.test
import core.common.Try
import core.common.UiState
import domain.credits.model.CreditTier
import domain.credits.model.StudyReward
import domain.credits.usecase.ObserveCreditsUseCase
import domain.credits.usecase.RefreshCreditsUseCase
import domain.focus.model.LearningFocus
import domain.focus.usecase.AcknowledgeFocusIntroUseCase
import domain.focus.usecase.DismissFocusNudgeUseCase
import domain.focus.usecase.MarkCelebratedUseCase
import domain.focus.usecase.MarkCreditsIntroSeenUseCase
import domain.focus.usecase.MarkMovedNoteSeenUseCase
import domain.focus.usecase.ObserveStudyFocusUseCase
import domain.focus.usecase.SetLearningFocusUseCase
import domain.notifications.repository.INotificationRepository
import domain.notifications.usecase.ScheduleNotificationsUseCase
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.settings.usecase.GetSkipTagSelectorUseCase
import domain.settings.usecase.SetDailyGoalWordsUseCase
import domain.settings.usecase.SetSkipTagSelectorUseCase
import domain.streak.model.StreakData
import domain.streak.usecase.GetStreakUseCase
import domain.tag.model.Tag
import domain.tag.repository.ITagRepository
import domain.word.add.model.AddWordsOutcome
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import domain.word.model.Word
import domain.word.repository.DeleteWordsProgress
import domain.word.repository.IWordRepository
import domain.word.repository.UpdateWordsLanguagesProgress
import fakes.FakeCreditsRepository
import fakes.FakeLearningFocusRepository
import fakes.FakePerformanceTracer
import fakes.FakePushTokenRepository
import fakes.FakeStreakRepository
import fakes.creditBalance
import feature.study.StudyFocusUseCases
import feature.study.StudyProgressEffect
import feature.study.StudyProgressViewModel
import feature.study.StudyTagUseCases
import feature.study.StudyTodayUseCases
import feature.study.util.NotificationText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import presentation.ViewModelTestBase
import utils.Language

class StudyProgressViewModelTest : ViewModelTestBase() {

    private fun fakeWordRepo(allWords: Flow<List<Word>> = emptyFlow()) = object : IWordRepository {
        override fun getDueCards(): Flow<List<Word>> = flowOf(emptyList())
        override fun getDueCardsByTag(tagId: Long): Flow<List<Word>> = flowOf(emptyList())
        override fun getWordsByStage(stage: LearningStage): Flow<List<Word>> = flowOf(emptyList())
        override suspend fun deleteWord(id: Int): Try<Unit> = Try.success(Unit)
        override suspend fun updateWord(word: Word): Try<Unit> = Try.success(Unit)
        override suspend fun getAllWordsAsync(): Try<List<Word>> = Try.success(emptyList())
        override fun getAllWords(): Flow<List<Word>> = allWords
        override suspend fun getWordById(id: Int): Word? = null
        override suspend fun addWords(words: List<Word>): Try<AddWordsOutcome> = Try.success(AddWordsOutcome(words.size, 0))
        override suspend fun uploadPendingWords(): Try<Int> = Try.success(0)
        override fun deleteWords(ids: List<Int>): Flow<DeleteWordsProgress> = flowOf()
        override fun updateWordsLanguages(
            ids: List<Int>,
            sourceLanguage: String,
            targetLanguage: String,
        ): Flow<UpdateWordsLanguagesProgress> = flowOf()
        override suspend fun deleteAllWords(): Try<Unit> = Try.success(Unit)
        override suspend fun syncWithRemote(): Try<Unit> = Try.success(Unit)
        override suspend fun syncRemoteToLocal(clearFirst: Boolean): Try<Unit> = Try.success(Unit)
        override fun getProgressStats(): Flow<ProgressStats> = emptyFlow()
        override suspend fun getTotalCount(): Try<Int> = Try.success(0)
        override suspend fun getDueCount(): Try<Int> = Try.success(0)
        override suspend fun getNextDueAt(): Try<Long?> = Try.success(null)
        override suspend fun getMostCommonSourceLanguage(): Try<String?> = Try.success(null)
        override suspend fun updateWordLocal(word: Word): Try<Unit> = Try.success(Unit)
        override suspend fun batchSyncWords(words: List<Word>): Try<Unit> = Try.success(Unit)
    }

    private fun fakeSettingsRepo() = object : ISettingsRepository {
        override fun getThemeMode(): Flow<ThemeMode> = flowOf(ThemeMode.AUTO)
        override suspend fun setThemeMode(mode: ThemeMode): Try<Unit> = Try.success(Unit)
        override suspend fun clearSettings(): Try<Unit> = Try.success(Unit)
        override fun getNotificationsEnabled(): Flow<Boolean> = flowOf(true)
        override suspend fun setNotificationsEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
        override fun getReviewRemindersEnabled(): Flow<Boolean> = flowOf(true)
        override suspend fun setReviewRemindersEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
        override fun getMotivationalMessagesEnabled(): Flow<Boolean> = flowOf(true)
        override suspend fun setMotivationalMessagesEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
                override suspend fun getMinimumDueCards(): Try<Int> = Try.success(5)
        override suspend fun setMinimumDueCards(count: Int): Try<Unit> = Try.success(Unit)
    }

    private fun fakeNotifRepo() = object : INotificationRepository {
        override suspend fun scheduleReviewReminder(
            dueCount: Int,
            title: String,
            message: String,
            delayMinutes: Int,
        ): Try<Unit> = Try.success(Unit)
        override suspend fun areNotificationsEnabled(): Try<Boolean> = Try.success(true)
        override suspend fun requestNotificationPermission(): Try<Boolean> = Try.success(true)
        override suspend fun wasNotificationPermissionDenied(): Try<Boolean> = Try.success(false)
        override suspend fun openNotificationSettings(): Try<Unit> = Try.success(Unit)
    }

    private fun fakeAnalytics() = object : IAnalyticsTracker {
        override fun logScreenView(screenName: String) {}
        override fun logEvent(eventName: String, parameters: Map<String, Any>?) {}
        override fun logWordReviewed(rating: Int, wordLevel: Int, wasCorrect: Boolean) {}
        override fun logReviewSessionStart(cardCount: Int) {}
        override fun logReviewSessionComplete(
            cardsReviewed: Int,
            durationMs: Long,
            perfectCount: Int,
        ) {}
        override fun logWordsImported(count: Int, method: String) {}
        override fun logWordMastered(level: Int) {}
        override fun logStreakUpdated(days: Int, isNewRecord: Boolean) {}
        override fun logDailyGoalCompleted(cardsTarget: Int, cardsActual: Int) {}
        override fun logThemeChanged(themeMode: String, isDark: Boolean) {}
        override fun setUserProperty(name: String, value: String) {}
        override fun updateUserProgress(totalWords: Int, matureWords: Int, currentStreak: Int) {}
        override fun logError(error: Throwable, context: String?) {}
        override fun logNonFatalError(message: String, additionalInfo: Map<String, Any>?) {}
    }

    private fun fakeTagRepo(tags: List<Tag> = emptyList()) = object : ITagRepository {
        override fun getTags(): Flow<List<Tag>> = flowOf(tags)
        override fun getTagsByLevel(): Flow<Map<Int, List<Tag>>> = flowOf(emptyMap())
        override fun getDueTags(): Flow<List<Tag>> = flowOf(emptyList())
        override suspend fun createTag(name: String): Try<Tag> = Try.success(Tag(1L, name, 0L, 0L, 0L))
        override suspend fun renameTag(id: Long, name: String): Try<Tag> = Try.success(Tag(1L, name, 0L, 0L, 0L))
        override suspend fun deleteTag(id: Long): Try<Unit> = Try.success(Unit)
        override suspend fun assignWordTags(wordId: Long, tagIds: List<Long>): Try<Unit> = Try.success(Unit)
        override suspend fun batchAssignWordTags(wordIds: List<Long>, tagIds: List<Long>): Try<Unit> = Try.success(Unit)
        override suspend fun syncTagsFromRemote(): Try<Unit> = Try.success(Unit)
    }

    private val now = 1_000_000_000L
    private lateinit var focusRepo: FakeLearningFocusRepository
    private val streakRepo = FakeStreakRepository()
    private val credits = FakeCreditsRepository(creditBalance(tier = CreditTier.FREE))

    private fun word(id: Int, language: Language, tags: List<Long> = emptyList()) = Word(
        id = id,
        originalWord = "w$id",
        translation = "t$id",
        description = "",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = language,
        nextReviewDate = now - 1,
        tagIds = tags,
    )

    private val mixedWords = buildList {
        add(word(1, Language.GERMAN))
        repeat(10) { add(word(100 + it, Language.SPANISH)) }
    }

    private fun createViewModel(
        tags: List<Tag> = emptyList(),
        words: Flow<List<Word>> = emptyFlow(),
        preference: LearningFocus? = null,
    ): StudyProgressViewModel {
        val wordRepo = fakeWordRepo(words)
        val settingsRepo = fakeSettingsRepo()
        val notifRepo = fakeNotifRepo()
        focusRepo = FakeLearningFocusRepository(preference)
        return StudyProgressViewModel(
            scheduleNotificationsUseCase = ScheduleNotificationsUseCase(notifRepo, settingsRepo, FakePushTokenRepository()),
            analyticsTracker = fakeAnalytics(),
            performanceTracer = FakePerformanceTracer(),
            tagUseCases = StudyTagUseCases(
                getSkipTagSelector = GetSkipTagSelectorUseCase(settingsRepo),
                setSkipTagSelector = SetSkipTagSelectorUseCase(settingsRepo),
            ),
            focusUseCases = StudyFocusUseCases(
                observeStudyFocus = ObserveStudyFocusUseCase(
                    wordRepo, fakeTagRepo(tags), focusRepo, nowMillis = { now }, timeZone = { TimeZone.UTC },
                ),
                setLearningFocus = SetLearningFocusUseCase(focusRepo),
                dismissFocusNudge = DismissFocusNudgeUseCase(focusRepo) { now },
                acknowledgeFocusIntro = AcknowledgeFocusIntroUseCase(focusRepo),
                markCelebrated = MarkCelebratedUseCase(focusRepo, timeZone = { TimeZone.UTC }) { now },
                markMovedNoteSeen = MarkMovedNoteSeenUseCase(focusRepo),
                markCreditsIntroSeen = MarkCreditsIntroSeenUseCase(focusRepo),
            ),
            todayUseCases = StudyTodayUseCases(
                getDailyGoal = GetDailyGoalWordsUseCase(settingsRepo),
                getStreak = GetStreakUseCase(streakRepo),
                setDailyGoal = SetDailyGoalWordsUseCase(settingsRepo),
                observeCredits = ObserveCreditsUseCase(credits),
                refreshCredits = RefreshCreditsUseCase(credits),
            ),
            notificationTextResolver = { NotificationText(title = "title", message = "message") },
        )
    }

    @Test
    fun `today shows words reviewed since midnight the daily goal and the streak`() = runTest {
        streakRepo.streakResult = Try.success(StreakData(currentStreak = 4))
        val words = flowOf(
            listOf(
                word(1, Language.GERMAN).copy(lastReviewDate = now),
                word(2, Language.SPANISH).copy(lastReviewDate = now),
                word(3, Language.GERMAN).copy(lastReviewDate = now - TWO_DAYS_MS),
            ),
        )

        val vm = createViewModel(words = words)

        assertEquals(2, vm.currentState.reviewedToday)
        assertEquals(10, vm.currentState.dailyGoal)
        assertEquals(4, vm.currentState.streak)
    }

    @Test
    fun `a big pile of new words shows only today's pace with the rest lined up`() = runTest {
        val vm = createViewModel(words = flowOf((1..30).map { word(it, Language.GERMAN) }))

        val plan = assertNotNull(vm.currentState.plan)
        assertEquals(10, plan.words.size)
        assertEquals(20, plan.waiting)
        val loaded = assertIs<UiState.Loaded<ProgressStats>>(vm.currentState.progress)
        assertEquals(10, loaded.value.dueCards)
    }

    @Test
    fun `initial progress state is Loading`() {
        val vm = createViewModel()
        assertIs<UiState.Loading>(vm.currentState.progress)
    }

    @Test
    fun `tags are counted from focused words`() = runTest {
        val tags = listOf(
            Tag(id = 1L, name = "Travel", wordCount = 99L, createdAt = 0L, updatedAt = 0L),
            Tag(id = 2L, name = "Work", wordCount = 99L, createdAt = 0L, updatedAt = 0L),
        )
        val words = flowOf(
            listOf(word(1, Language.GERMAN, tags = listOf(1L)), word(2, Language.GERMAN, tags = listOf(1L)))
        )
        val vm = createViewModel(tags = tags, words = words)
        // single language resolves to All focus: empty tags kept, counts recomputed from words
        assertEquals(listOf(1L to 2L, 2L to 0L), vm.currentState.tags.map { it.id to it.wordCount })
    }

    @Test
    fun `two languages expose switcher focus intro and nudge`() = runTest {
        val vm = createViewModel(words = flowOf(mixedWords), preference = LearningFocus.Single(Language.GERMAN))
        val state = vm.currentState
        assertEquals(LearningFocus.Single(Language.GERMAN), state.focus)
        assertTrue(state.showFocusSwitcher)
        assertTrue(state.showIntro)
        assertEquals(Language.SPANISH, state.nudge?.language)
        assertEquals(1, assertIs<UiState.Loaded<ProgressStats>>(state.progress).value.totalWords)
    }

    @Test
    fun `selectFocus rescopes stats and acknowledges intro`() = runTest {
        val vm = createViewModel(words = flowOf(mixedWords), preference = LearningFocus.Single(Language.GERMAN))
        vm.selectFocus(LearningFocus.Single(Language.SPANISH))
        val progress = assertIs<UiState.Loaded<ProgressStats>>(vm.currentState.progress)
        assertEquals(10, progress.value.totalWords)
        assertEquals(LearningFocus.Single(Language.SPANISH), focusRepo.preference.value)
        assertFalse(vm.currentState.showIntro)
    }

    @Test
    fun `dismissNudge hides nudge`() = runTest {
        val vm = createViewModel(words = flowOf(mixedWords), preference = LearningFocus.Single(Language.GERMAN))
        vm.dismissNudge()
        assertNull(vm.currentState.nudge)
    }

    @Test
    fun `acknowledgeIntro hides intro`() = runTest {
        val vm = createViewModel(words = flowOf(mixedWords))
        vm.acknowledgeIntro()
        assertFalse(vm.currentState.showIntro)
    }

    @Test
    fun `finishing the last word sends the day-done moment once`() = runTest {
        val due = word(1, Language.GERMAN).copy(lastReviewDate = now - 3 * DAY_MS, interval = 3, level = 2)
        val words = MutableStateFlow(listOf(due))
        val vm = createViewModel(words = words)

        vm.effects.test {
            words.value = listOf(due.copy(lastReviewDate = now, nextReviewDate = now + 3 * DAY_MS))
            assertEquals(StudyProgressEffect.DayDone, awaitItem())
            vm.refreshStats()
            expectNoEvents()
        }
        assertTrue(vm.currentState.celebratedToday)
        assertEquals(listOf(1), vm.currentState.todaysWords.map { it.id })
    }

    @Test
    fun `premium is offered on streak milestones to free learners only`() = runTest {
        fun offers(streak: Int): Boolean {
            streakRepo.streakResult = Try.success(StreakData(currentStreak = streak))
            return createViewModel().currentState.offerPremium
        }

        assertEquals(listOf(3, 7, 14), (0..15).filter(::offers))

        credits.serverBalance = creditBalance(tier = CreditTier.PREMIUM)
        assertFalse(offers(streak = 7))
        credits.serverBalance = null
        credits.balance.value = null
        assertFalse(offers(streak = 7))
    }

    @Test
    fun `the first AI credits are shown once and only while none is spent`() = runTest {
        credits.serverBalance = creditBalance(allowanceRemaining = 4)
        val words = flowOf(listOf(word(1, Language.GERMAN)))
        assertNull(createViewModel(words = words).currentState.creditsIntro)

        credits.serverBalance = creditBalance(allowanceRemaining = 5, bonusBalance = 15)
        val vm = createViewModel(words = words)
        assertEquals(20, vm.currentState.creditsIntro)

        vm.dismissCreditsIntro(used = false)
        assertNull(vm.currentState.creditsIntro)
    }

    @Test
    fun `a day earns credits once until the month is full`() {
        val reward = StudyReward(credits = 1, earnedToday = false, earnedThisMonth = 11, monthlyLimit = 12)
        assertTrue(reward.canEarnToday)
        assertFalse(reward.copy(earnedToday = true).canEarnToday)
        assertFalse(reward.copy(earnedThisMonth = 12).canEarnToday)
    }

    @Test
    fun `a day with nothing due is not celebrated`() = runTest {
        val later = word(1, Language.GERMAN)
            .copy(lastReviewDate = now - 3 * DAY_MS, nextReviewDate = now + DAY_MS, interval = 3, level = 2)
        val vm = createViewModel(words = flowOf(listOf(later)))

        assertEquals(true, vm.currentState.path?.isDayDone)
        vm.effects.test { expectNoEvents() }
    }

    @Test
    fun `the moved note shows until it is dismissed`() = runTest {
        val vm = createViewModel(words = flowOf(listOf(word(1, Language.GERMAN))))
        assertTrue(vm.currentState.showMovedNote)

        vm.dismissMovedNote()

        assertFalse(vm.currentState.showMovedNote)
    }

    @Test
    fun `single language hides switcher`() = runTest {
        val vm = createViewModel(words = flowOf(listOf(word(1, Language.GERMAN))))
        assertFalse(vm.currentState.showFocusSwitcher)
        assertEquals(LearningFocus.All, vm.currentState.focus)
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val TWO_DAYS_MS = 2 * 24 * 60 * 60 * 1000L
    }
}
