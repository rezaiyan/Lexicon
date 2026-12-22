package presentation.feature.study

import domain.word.add.model.AddWordsOutcome
import app.cash.turbine.test
import core.common.Try
import domain.analytics.model.ReviewEventParams
import domain.analytics.repository.IAnalyticsRecorder
import domain.analytics.usecase.EndStudySessionUseCase
import domain.analytics.usecase.RecordReviewEventUseCase
import domain.analytics.usecase.StartStudySessionUseCase
import domain.notifications.repository.INotificationEngagementRepository
import domain.notifications.usecase.ReportRescueCompletedUseCase
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import domain.settings.usecase.ObserveSpeechRateUseCase
import domain.settings.usecase.SetTtsSpeechRateUseCase
import domain.streak.model.StreakData
import domain.streak.repository.IStreakRepository
import domain.streak.usecase.RecordStreakActivityUseCase
import domain.tts.model.TtsModelInfo
import domain.tts.model.TtsState
import domain.tts.repository.ITtsRepository
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import domain.word.model.ReviewSource
import domain.word.model.Word
import domain.word.repository.DeleteWordsProgress
import domain.word.repository.IReviewSyncRepository
import domain.word.repository.IWordRepository
import domain.word.repository.UpdateWordsLanguagesProgress
import domain.study.usecase.GenerateSessionIdUseCase
import domain.study.usecase.ResolveCardLanguageUseCase
import domain.word.usecase.DeleteWordUseCase
import domain.word.usecase.FlushReviewSyncQueueUseCase
import domain.word.usecase.GetDueWordsByTagUseCase
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.word.usecase.GetWordsByStageUseCase
import domain.word.usecase.LoadReviewQueueUseCase
import domain.word.usecase.GetNextDueDateUseCase
import domain.word.usecase.ReviewWordUseCase
import domain.word.usecase.UpdateWordUseCase
import domain.focus.usecase.ObserveLearningFocusUseCase
import fakes.FakeAnalyticsTracker
import fakes.FakeLearningFocusRepository
import fakes.FakeWidgetRefresher
import fakes.fakeGetDailyWidgetDataUseCase
import core.error.DomainError
import domain.credits.usecase.ObserveCreditsUseCase
import domain.word.usecase.AddExampleSentenceUseCase
import fakes.FakeAiRepository
import fakes.FakeCreditsRepository
import fakes.creditBalance
import feature.study.CardExample
import feature.study.ReviewCardUseCases
import feature.study.ReviewEffect
import feature.study.ReviewState
import domain.word.usecase.UndoReviewUseCase
import domain.word.usecase.GetReviewRoundUseCase
import domain.tts.usecase.HasVoiceUseCase
import domain.word.model.CardKind
import domain.word.model.ReviewRound
import feature.study.ReviewedWord
import feature.study.ReviewViewModel
import feature.study.model.ReviewError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import presentation.ViewModelTestBase
import utils.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("LargeClass") // one ViewModel, one test class
class ReviewViewModelTest : ViewModelTestBase() {

    // ---------------------------------------------------------------------------
    // Shared test data
    // ---------------------------------------------------------------------------

    private fun testWord(id: Int) = Word(
        id = id,
        originalWord = "word$id",
        translation = "trans$id",
        description = "desc$id",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = Language.GERMAN,
        nextReviewDate = 0L,
    )

    private fun List<ReviewedWord>.missedWords() = filterNot { it.wasCorrect }.map { it.word }

    private var dueWords: List<Word> = listOf(testWord(1), testWord(2))
    private var stageWords: List<Word> = listOf(testWord(3))
    private var allWords: List<Word> = emptyList()
    private val engagementRepo = FakeRescueEngagementRepository()
    private val ai = FakeAiRepository()

    private class FakeRescueEngagementRepository : INotificationEngagementRepository {
        val completedRescues = mutableListOf<Long>()
        override suspend fun reportOpened(notificationLogId: Long): Try<Unit> = Try.success(Unit)
        override suspend fun reportRescueCompleted(rescueId: Long): Try<Unit> {
            completedRescues += rescueId
            return Try.success(Unit)
        }
    }
    private var deleteResult: Try<Unit> = Try.success(Unit)
    private var updateResult: Try<Unit> = Try.success(Unit)
    private var throwOnLoad: Boolean = false
    private val savedWords = mutableListOf<Word>()
    private val recordedEvents = mutableListOf<ReviewEventParams>()
    private val spoken = mutableListOf<String>()
    private var voiceReady = false
    private var nextDueAt: Long? = null

    // ---------------------------------------------------------------------------
    // Fakes
    // ---------------------------------------------------------------------------

    /**
     * A ReviewSyncRepository fake that tracks how many times dequeueAll is called.
     * FlushReviewSyncQueueUseCase calls dequeueAll once per flush invocation, so
     * dequeueAllCallCount is a reliable proxy for flush call count.
     */
    private class FakeReviewSyncRepository : IReviewSyncRepository {
        var enqueueCallCount = 0
        var dequeueAllCallCount = 0

        override suspend fun enqueue(wordId: Int): Try<Unit> {
            enqueueCallCount++
            return Try.success(Unit)
        }

        override suspend fun dequeueAll(): Try<List<Int>> {
            dequeueAllCallCount++
            return Try.success(emptyList())
        }
    }

    private inner class FakeWordRepo : IWordRepository {
        override fun getDueCards(): Flow<List<Word>> = if (throwOnLoad) {
            flow { throw RuntimeException("network connect failed") }
        } else {
            flowOf(dueWords)
        }
        override fun getDueCardsByTag(tagId: Long): Flow<List<Word>> = if (throwOnLoad) {
            flow { throw RuntimeException("network connect failed") }
        } else { flowOf(emptyList()) }
        override fun getWordsByStage(stage: LearningStage): Flow<List<Word>> = if (throwOnLoad) {
            flow { throw RuntimeException("network connect failed") }
        } else { flowOf(stageWords) }
        override suspend fun deleteWord(id: Int): Try<Unit> = deleteResult
        override suspend fun updateWord(word: Word): Try<Unit> = updateResult
        override suspend fun updateWordLocal(word: Word): Try<Unit> {
            savedWords += word
            return Try.success(Unit)
        }
        override suspend fun batchSyncWords(words: List<Word>): Try<Unit> = Try.success(Unit)
        override suspend fun getAllWordsAsync(): Try<List<Word>> = Try.success(emptyList())
        // Due cards come from today's plan over all words, so the due list is part of "all".
        override fun getAllWords(): Flow<List<Word>> = if (throwOnLoad) {
            flow { throw RuntimeException("network connect failed") }
        } else {
            flowOf(allWords + dueWords.filter { due -> allWords.none { it.id == due.id } })
        }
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
        override suspend fun getNextDueAt(): Try<Long?> = Try.success(nextDueAt)
        override suspend fun getMostCommonSourceLanguage(): Try<String?> = Try.success(null)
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
        override suspend fun getDailyReminderTime(): Try<String> = Try.success("09:00")
        override suspend fun setDailyReminderTime(time: String): Try<Unit> = Try.success(Unit)
        override suspend fun getMinimumDueCards(): Try<Int> = Try.success(5)
        override suspend fun setMinimumDueCards(count: Int): Try<Unit> = Try.success(Unit)
    }

    private fun fakeStreakRepo() = object : IStreakRepository {
        override suspend fun getStreak(): Try<StreakData> = Try.success(StreakData(0))
        override suspend fun recordActivity(count: Int): Try<StreakData> = Try.success(StreakData(1))
    }

    private fun fakeTtsRepo() = object : ITtsRepository {
        override val ttsState: MutableStateFlow<TtsState> = MutableStateFlow(TtsState.Idle)
        override suspend fun speak(text: String, languageCode: String): Try<Unit> {
            spoken += text
            return Try.success(Unit)
        }
        override suspend fun stop(): Try<Unit> = Try.success(Unit)
        override suspend fun isModelDownloaded(languageCode: String): Try<Boolean> = Try.success(voiceReady)
        override suspend fun downloadModel(languageCode: String): Flow<Float> = flowOf(1f)
        override fun isLanguageSupported(languageCode: String): Boolean = true
        override fun getSupportedLanguageCodes(): Set<String> = setOf("en")
        override suspend fun getModelInfo(languageCode: String, displayName: String): Try<TtsModelInfo> =
            Try.success(TtsModelInfo(languageCode, displayName, false, 0L))
        override suspend fun deleteModel(languageCode: String): Try<Unit> = Try.success(Unit)
    }

    private fun fakeAnalyticsRecorder() = object : IAnalyticsRecorder {
        override suspend fun startSession(sessionId: String, reviewType: String, startedAt: Long): Try<Unit> =
            Try.success(Unit)
        override suspend fun endSession(
            sessionId: String, endedAt: Long, durationMs: Long,
            totalCards: Int, correctCount: Int, incorrectCount: Int, completedNormally: Boolean,
        ): Try<Unit> = Try.success(Unit)
        override suspend fun recordReviewEvent(params: ReviewEventParams): Try<Unit> {
            recordedEvents += params
            return Try.success(Unit)
        }
        override suspend fun retryPendingSync(): Try<Unit> = Try.success(Unit)
    }

    // ---------------------------------------------------------------------------
    // ViewModel factory
    // ---------------------------------------------------------------------------

    // Captured so individual tests can inspect flush call counts via dequeueAllCallCount.
    private lateinit var syncRepo: FakeReviewSyncRepository

    private fun createViewModel(): ReviewViewModel {
        val wordRepo = FakeWordRepo()
        syncRepo = FakeReviewSyncRepository()
        val settingsRepo = fakeSettingsRepo()
        val ttsRepo = fakeTtsRepo()
        val recorder = fakeAnalyticsRecorder()
        return ReviewViewModel(
            loadQueueUseCase = LoadReviewQueueUseCase(
                getWordsByStage = GetWordsByStageUseCase(wordRepo),
                getDueWordsByTag = GetDueWordsByTagUseCase(wordRepo),
                getDailyGoalWords = GetDailyGoalWordsUseCase(settingsRepo),
                observeLearningFocus = ObserveLearningFocusUseCase(wordRepo, FakeLearningFocusRepository()),
                wordRepository = wordRepo,
            ),
            reviewWordUseCase = ReviewWordUseCase(wordRepo, syncRepo),
            flushReviewSyncQueueUseCase = FlushReviewSyncQueueUseCase(syncRepo, wordRepo),
            updateWordUseCase = UpdateWordUseCase(wordRepo),
            deleteWordUseCase = DeleteWordUseCase(
                wordRepo, FakeWidgetRefresher(), fakeGetDailyWidgetDataUseCase(wordRepo),
            ),
            startSessionUseCase = StartStudySessionUseCase(recorder),
            endSessionUseCase = EndStudySessionUseCase(recorder),
            recordEventUseCase = RecordReviewEventUseCase(recorder),
            recordStreakUseCase = RecordStreakActivityUseCase(fakeStreakRepo()),
            speakWordUseCase = SpeakWordUseCase(ttsRepo),
            observeTtsState = ObserveTtsStateUseCase(ttsRepo),
            observeSpeechRate = ObserveSpeechRateUseCase(settingsRepo),
            setSpeechRateUseCase = SetTtsSpeechRateUseCase(settingsRepo),
            generateSessionIdUseCase = GenerateSessionIdUseCase(),
            resolveCardLanguageUseCase = ResolveCardLanguageUseCase(),
            getNextDueDateUseCase = GetNextDueDateUseCase(wordRepo),
            stopSpeakingUseCase = StopSpeakingUseCase(ttsRepo),
            analyticsTracker = FakeAnalyticsTracker(),
            reportRescueCompletedUseCase = ReportRescueCompletedUseCase(engagementRepo),
            cardUseCases = ReviewCardUseCases(
                addExample = AddExampleSentenceUseCase(ai, UpdateWordUseCase(wordRepo)),
                observeCredits = ObserveCreditsUseCase(FakeCreditsRepository(creditBalance())),
                undoReview = UndoReviewUseCase(wordRepo, syncRepo),
                hasVoice = HasVoiceUseCase(ttsRepo),
                getRound = GetReviewRoundUseCase(
                    getDailyGoalWords = GetDailyGoalWordsUseCase(settingsRepo),
                    observeLearningFocus = ObserveLearningFocusUseCase(wordRepo, FakeLearningFocusRepository()),
                    wordRepository = wordRepo,
                ),
            ),
        )
    }

    // ---------------------------------------------------------------------------
    // Initial state
    // ---------------------------------------------------------------------------

    @Test
    fun `initial review state is Idle`() {
        val vm = createViewModel()
        assertIs<ReviewState.Idle>(vm.currentState.review)
    }

    @Test
    fun `initial ttsState is Idle`() {
        val vm = createViewModel()
        assertEquals(TtsState.Idle, vm.currentState.ttsState)
    }

    // ---------------------------------------------------------------------------
    // startSession
    // ---------------------------------------------------------------------------

    @Test
    fun `startSession DueCards transitions to Active with due words`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(2, state.words.size)
        assertEquals(0, state.currentIndex)
    }

    @Test
    fun `new words are met one by one before the quiz starts at the first of them`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertTrue((vm.currentState.review as ReviewState.Active).isMeeting)

        vm.meetNext()
        val second = vm.currentState.review as ReviewState.Active
        assertEquals(1, second.currentIndex)
        assertTrue(second.isMeeting)

        vm.meetNext()
        val quiz = vm.currentState.review as ReviewState.Active
        assertEquals(0, quiz.currentIndex)
        assertFalse(quiz.isMeeting)
        assertFalse(quiz.isFlipped)
    }

    @Test
    fun `startSession ByStage transitions to Active with stage words`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.ByStage(LearningStage.NEW))
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(1, state.words.size)
        assertEquals(testWord(3).id, state.words.first().id)
    }

    @Test
    fun `startSession with empty word list transitions to Empty`() = runTest {
        dueWords = emptyList()
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertIs<ReviewState.Empty>(vm.currentState.review)
    }

    @Test
    fun `startSession empty queue with next due date sets nextDueAt on Empty state`() = runTest {
        dueWords = emptyList()
        nextDueAt = 9_999_999_000L
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val state = vm.currentState.review
        assertIs<ReviewState.Empty>(state)
        assertEquals(9_999_999_000L, state.nextDueAt)
    }

    @Test
    fun `startSession empty queue with no scheduled words has null nextDueAt`() = runTest {
        dueWords = emptyList()
        nextDueAt = null
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val state = vm.currentState.review
        assertIs<ReviewState.Empty>(state)
        assertEquals(null, state.nextDueAt)
    }

    @Test
    fun `startSession load failure transitions to Error`() = runTest {
        throwOnLoad = true
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val state = vm.currentState.review
        assertIs<ReviewState.Error>(state)
        assertIs<ReviewError.Network>(state.error)
        assertEquals(ReviewSource.DueCards, state.source)
    }

    @Test
    fun `startSession error source is preserved for retry`() = runTest {
        throwOnLoad = true
        val vm = createViewModel()
        val source = ReviewSource.ByStage(LearningStage.LEARNING)
        vm.startSession(source)
        val state = vm.currentState.review as ReviewState.Error
        assertEquals(source, state.source)
    }

    @Test
    fun `startSession flushes the sync queue before loading words`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        // dequeueAll is called exactly once per FlushReviewSyncQueueUseCase invocation
        assertEquals(1, syncRepo.dequeueAllCallCount)
    }

    @Test
    fun `startSession flushes queue even when no words are due`() = runTest {
        dueWords = emptyList()
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertEquals(1, syncRepo.dequeueAllCallCount)
        assertIs<ReviewState.Empty>(vm.currentState.review)
    }

    @Test
    fun `startSession flushes queue even when load fails`() = runTest {
        throwOnLoad = true
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertEquals(1, syncRepo.dequeueAllCallCount)
        assertIs<ReviewState.Error>(vm.currentState.review)
    }

    // ---------------------------------------------------------------------------
    // reviewWord
    // ---------------------------------------------------------------------------

    @Test
    fun `reviewWord correct counts as known and advances index`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1)
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(1, state.results.count { it.wasCorrect })
        assertEquals(0, state.results.count { !it.wasCorrect })
        assertEquals(1, state.currentIndex)
    }

    @Test
    fun `reviewWord incorrect counts as missed and advances index`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 0)
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(0, state.results.count { it.wasCorrect })
        assertEquals(1, state.results.count { !it.wasCorrect })
        assertEquals(1, state.currentIndex)
    }

    @Test
    fun `reviewWord on last card transitions to Completed`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1)
        assertIs<ReviewState.Completed>(vm.currentState.review)
    }

    @Test
    fun `completed session tracks known and unknown counts correctly`() = runTest {
        val vm = createViewModel() // 2 words
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1) // correct → knownCount=1, advance to index 1
        vm.reviewWord(quality = 0) // incorrect → unknownCount=1, last card → Completed
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals(1, state.results.count { it.wasCorrect })
        assertEquals(1, state.results.count { !it.wasCorrect })
    }

    @Test
    fun `completion offers the next batch and keepGoing starts it`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        dueWords = listOf(testWord(2), testWord(3)) // still due after this session

        vm.reviewWord(quality = 1)
        assertEquals(2, assertIs<ReviewState.Completed>(vm.currentState.review).moreDue)
        vm.keepGoing()

        val next = assertIs<ReviewState.Active>(vm.currentState.review)
        assertEquals(listOf(testWord(2).id, testWord(3).id), next.words.map { it.id })
    }

    @Test
    fun `completion with nothing more due offers no next batch`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        dueWords = emptyList()

        vm.reviewWord(quality = 1)
        vm.keepGoing()

        assertEquals(0, assertIs<ReviewState.Completed>(vm.currentState.review).moreDue)
    }

    // ---------------------------------------------------------------------------
    // Comeback rescue
    // ---------------------------------------------------------------------------

    private fun rescue(outroWin: String? = "win", outroSoft: String? = "soft") =
        ReviewSource.ComebackRescue(rescueId = 42L, wordIds = listOf(2L, 1L), outroWin = outroWin, outroSoft = outroSoft)

    @Test
    fun `rescue session reviews the planned words in order`() = runTest {
        allWords = listOf(testWord(1), testWord(2))
        val vm = createViewModel()
        vm.startSession(rescue())
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(listOf(testWord(2).id, testWord(1).id), state.words.map { it.id })
    }

    @Test
    fun `clean rescue run shows the win outro and reports completion once`() = runTest {
        allWords = listOf(testWord(1), testWord(2))
        val vm = createViewModel()
        vm.startSession(rescue())
        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 1)
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals("win", state.outro)
        assertEquals(listOf(42L), engagementRepo.completedRescues)
    }

    @Test
    fun `rescue run with a miss shows the soft outro`() = runTest {
        allWords = listOf(testWord(1), testWord(2))
        val vm = createViewModel()
        vm.startSession(rescue())
        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 0)
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals("soft", state.outro)
    }

    @Test
    fun `rescue without outros still reports completion`() = runTest {
        allWords = listOf(testWord(1), testWord(2))
        val vm = createViewModel()
        vm.startSession(rescue(outroWin = null, outroSoft = null))
        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 1)
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals(null, state.outro)
        assertEquals(listOf(42L), engagementRepo.completedRescues)
    }

    @Test
    fun `abandoned rescue is not reported`() = runTest {
        allWords = listOf(testWord(1), testWord(2))
        val vm = createViewModel()
        vm.startSession(rescue())
        vm.reviewWord(quality = 1)
        vm.abandonSession()
        assertEquals(emptyList(), engagementRepo.completedRescues)
    }

    @Test
    fun `regular sessions have no outro and are not reported`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1)
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals(null, state.outro)
        assertEquals(emptyList(), engagementRepo.completedRescues)
    }

    // ---------------------------------------------------------------------------
    // Session completion — flush
    // ---------------------------------------------------------------------------

    @Test
    fun `completing session by reviewing last word flushes the sync queue`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards) // flush call 1 (dequeueAll = 1)
        vm.reviewWord(quality = 1)             // last card → completeSession → flush call 2
        // Two flush invocations: startSession + completeSession
        assertEquals(2, syncRepo.dequeueAllCallCount)
    }

    @Test
    fun `completing session transitions to Completed and flush was called`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val dequeueCountBeforeComplete = syncRepo.dequeueAllCallCount
        vm.reviewWord(quality = 1) // triggers completeSession
        assertIs<ReviewState.Completed>(vm.currentState.review)
        assertTrue(syncRepo.dequeueAllCallCount > dequeueCountBeforeComplete)
    }

    // ---------------------------------------------------------------------------
    // abandonSession — flush
    // ---------------------------------------------------------------------------

    @Test
    fun `abandonSession resets review state to Idle`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertIs<ReviewState.Active>(vm.currentState.review)
        vm.abandonSession()
        assertIs<ReviewState.Idle>(vm.currentState.review)
    }

    @Test
    fun `abandonSession before startSession is a no-op`() = runTest {
        val vm = createViewModel()
        vm.abandonSession() // no session context — should not throw
        assertIs<ReviewState.Idle>(vm.currentState.review)
    }

    @Test
    fun `abandonSession flushes the sync queue`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards) // flush call 1 (dequeueAll = 1)
        val dequeueBeforeAbandon = syncRepo.dequeueAllCallCount
        vm.abandonSession()                    // flush call 2
        assertTrue(syncRepo.dequeueAllCallCount > dequeueBeforeAbandon)
    }

    @Test
    fun `abandonSession without active session does not flush`() = runTest {
        val vm = createViewModel()
        // abandonSession is a no-op when sessionContext is null (never started)
        vm.abandonSession()
        assertEquals(0, syncRepo.dequeueAllCallCount)
    }

    // ---------------------------------------------------------------------------
    // flipCard
    // ---------------------------------------------------------------------------

    @Test
    fun `flipCard toggles isFlipped`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertFalse((vm.currentState.review as ReviewState.Active).isFlipped)
        vm.flipCard()
        assertTrue((vm.currentState.review as ReviewState.Active).isFlipped)
        vm.flipCard()
        assertFalse((vm.currentState.review as ReviewState.Active).isFlipped)
    }

    // ---------------------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------------------

    @Test
    fun `navigateForward increments currentIndex and resets isFlipped`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.flipCard()
        vm.navigateForward()
        val state = vm.currentState.review as ReviewState.Active
        assertEquals(1, state.currentIndex)
        assertFalse(state.isFlipped)
    }

    @Test
    fun `navigateBack decrements currentIndex and resets isFlipped`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.navigateForward()
        vm.flipCard()
        vm.navigateBack()
        val state = vm.currentState.review as ReviewState.Active
        assertEquals(0, state.currentIndex)
        assertFalse(state.isFlipped)
    }

    @Test
    fun `navigateBack at index 0 is a no-op`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.navigateBack()
        assertEquals(0, (vm.currentState.review as ReviewState.Active).currentIndex)
    }

    @Test
    fun `navigateForward at last index is a no-op`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.navigateForward()
        assertEquals(0, (vm.currentState.review as ReviewState.Active).currentIndex)
    }

    // ---------------------------------------------------------------------------
    // deleteWord
    // ---------------------------------------------------------------------------

    @Test
    fun `deleteWord removes word from list and stays Active`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.deleteWord(1)
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(1, state.words.size)
        assertEquals(2, state.words.first().id)
    }

    @Test
    fun `deleteWord adjusts currentIndex when deleting at last position`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.navigateForward() // move to index 1
        vm.deleteWord(2)     // delete the word at index 1
        val state = vm.currentState.review as ReviewState.Active
        assertEquals(1, state.words.size)
        assertEquals(0, state.currentIndex) // coerced back to 0
    }

    @Test
    fun `deleteWord on last remaining word transitions to Completed`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.deleteWord(1)
        assertIs<ReviewState.Completed>(vm.currentState.review)
    }

    @Test
    fun `deleteWord failure does not modify word list`() = runTest {
        deleteResult = Try.failure(RuntimeException("fail"))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.deleteWord(1)
        val state = vm.currentState.review
        assertIs<ReviewState.Active>(state)
        assertEquals(2, state.words.size)
    }

    // ---------------------------------------------------------------------------
    // updateWord
    // ---------------------------------------------------------------------------

    @Test
    fun `updateWord replaces the matching word in the list`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        val updated = testWord(1).copy(originalWord = "updated")
        vm.updateWord(updated)
        val state = vm.currentState.review as ReviewState.Active
        assertEquals("updated", state.words.first { it.id == 1 }.originalWord)
    }

    @Test
    fun `updateWord failure does not modify word list`() = runTest {
        updateResult = Try.failure(RuntimeException("fail"))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.updateWord(testWord(1).copy(originalWord = "should-not-appear"))
        val state = vm.currentState.review as ReviewState.Active
        assertEquals("word1", state.words.first { it.id == 1 }.originalWord)
    }

    // ---------------------------------------------------------------------------
    // Typing the answer and example sentences
    // ---------------------------------------------------------------------------

    @Test
    fun `a typed answer is checked against the translation and turns the card`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)

        vm.startTyping()
        vm.typeAnswer("Trans1")
        vm.checkAnswer()

        val state = vm.currentState.review as ReviewState.Active
        assertTrue(state.isFlipped)
        assertEquals(true, state.currentTyped?.correct)
    }

    @Test
    fun `a typed answer belongs to its card only`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.startTyping()
        vm.typeAnswer("bus")
        vm.checkAnswer()

        assertEquals(false, (vm.currentState.review as ReviewState.Active).currentTyped?.correct)
        vm.navigateForward()
        assertEquals(null, (vm.currentState.review as ReviewState.Active).currentTyped)
    }

    @Test
    fun `an example sentence is saved as the note of a word without one`() = runTest {
        dueWords = listOf(testWord(1).copy(description = ""))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)

        vm.addExample()

        val state = vm.currentState.review as ReviewState.Active
        assertEquals("Ein Beispiel.\nAn example.", state.currentWord.description)
        assertEquals(null, state.currentExample)
    }

    @Test
    fun `without credits the example shows why and the note stays empty`() = runTest {
        dueWords = listOf(testWord(1).copy(description = ""))
        ai.example = Try.failure(DomainError.Commerce.InsufficientCredits)
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)

        vm.addExample()

        val state = vm.currentState.review as ReviewState.Active
        assertEquals("", state.currentWord.description)
        assertEquals(CardExample.Status.NoCredits, state.currentExample?.status)
    }

    // ---------------------------------------------------------------------------
    // Missed words tracking (Improvement 1)
    // ---------------------------------------------------------------------------

    @Test
    fun `reviewWord with quality 0 adds current word to missedWords`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 0) // incorrect
        val state = vm.currentState.review as ReviewState.Active
        assertEquals(1, state.results.missedWords().size)
        assertEquals(testWord(1).id, state.results.missedWords().first().id)
    }

    @Test
    fun `reviewWord with quality 1 does not add word to missedWords`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1) // correct
        val state = vm.currentState.review as ReviewState.Active
        assertEquals(0, state.results.missedWords().size)
    }

    @Test
    fun `reviewWord accumulates multiple missed words across reviews`() = runTest {
        val vm = createViewModel() // 2 words
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 0) // miss word 1
        vm.reviewWord(quality = 0) // miss word 2 → triggers completion
        val state = vm.currentState.review
        assertIs<ReviewState.Completed>(state)
        assertEquals(2, state.results.missedWords().size)
    }

    @Test
    fun `completed state contains only missed words not correct ones`() = runTest {
        val vm = createViewModel() // 2 words
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1) // correct — word1 NOT in missedWords
        vm.reviewWord(quality = 0) // incorrect — word2 IN missedWords
        val state = vm.currentState.review as ReviewState.Completed
        assertEquals(1, state.results.missedWords().size)
        assertEquals(testWord(2).id, state.results.missedWords().first().id)
    }

    @Test
    fun `completed state has empty missedWords when all cards were correct`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 1)
        val state = vm.currentState.review as ReviewState.Completed
        assertEquals(0, state.results.missedWords().size)
    }

    // ---------------------------------------------------------------------------
    // Streak in Completed state (Improvement 1)
    // ---------------------------------------------------------------------------

    @Test
    fun `completed state carries newStreak from streak repository`() = runTest {
        dueWords = listOf(testWord(1))
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1) // triggers completeSession → recordStreakUseCase
        val state = vm.currentState.review as ReviewState.Completed
        // fakeStreakRepo().recordActivity returns StreakData(1) → currentStreak = 1
        assertEquals(1, state.newStreak)
    }

    @Test
    fun `acknowledgeCompletion resets state to Idle after Completed with missedWords`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 0)
        vm.reviewWord(quality = 0) // Completed with 2 missed words
        assertIs<ReviewState.Completed>(vm.currentState.review)
        vm.acknowledgeCompletion()
        assertIs<ReviewState.Idle>(vm.currentState.review)
    }

    // ---------------------------------------------------------------------------
    // acknowledgeCompletion
    // ---------------------------------------------------------------------------

    @Test
    fun `acknowledgeCompletion emits SessionComplete and resets to Idle`() = runTest {
        dueWords = listOf(testWord(1)) // single word for quick completion
        val vm = createViewModel()
        vm.effects.test {
            vm.startSession(ReviewSource.DueCards)
            vm.reviewWord(quality = 1) // last card → Completed
            vm.acknowledgeCompletion()
            assertEquals(ReviewEffect.SessionComplete, awaitItem())
        }
        assertIs<ReviewState.Idle>(vm.currentState.review)
    }

    // ---------------------------------------------------------------------------
    // Undo
    // ---------------------------------------------------------------------------

    @Test
    fun `undo puts the word and its card back and the study history keeps only the final answer`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 0)

        vm.undoReview()

        val undone = assertIs<ReviewState.Active>(vm.currentState.review)
        assertEquals(0, undone.currentIndex)
        assertTrue(undone.isFlipped)
        assertFalse(undone.canUndo)
        assertEquals(emptyList(), undone.results)
        assertEquals(testWord(1).copy(dateAdded = savedWords.last().dateAdded), savedWords.last())

        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 1)

        assertEquals(listOf(1 to 1, 2 to 1), recordedEvents.map { it.wordId to it.rating })
        assertEquals(2, assertIs<ReviewState.Completed>(vm.currentState.review).results.size)
    }

    @Test
    fun `a rating goes into the study history when the session is left`() = runTest {
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        vm.reviewWord(quality = 1)
        assertEquals(0, recordedEvents.size)

        vm.abandonSession()

        assertEquals(1, recordedEvents.size)
    }

    // ---------------------------------------------------------------------------
    // Card kinds
    // ---------------------------------------------------------------------------

    @Test
    fun `a listening card is said aloud and can be turned into a reading card`() = runTest {
        voiceReady = true
        dueWords = listOf(testWord(1), testWord(2)).map { it.copy(level = 2, lastReviewDate = 1L) }
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertEquals(CardKind.Read, assertIs<ReviewState.Active>(vm.currentState.review).currentKind)
        assertEquals(emptyList(), spoken)

        vm.reviewWord(quality = 1)
        assertEquals(CardKind.Listen, assertIs<ReviewState.Active>(vm.currentState.review).currentKind)
        assertEquals(1, spoken.size)

        vm.skipListening()
        assertEquals(CardKind.Read, assertIs<ReviewState.Active>(vm.currentState.review).currentKind)
    }

    @Test
    fun `browsing only shows reading cards`() = runTest {
        voiceReady = true
        stageWords = List(3) { testWord(it).copy(level = 6) }
        val vm = createViewModel()
        vm.startSession(ReviewSource.ByStage(LearningStage.entries.last()))

        assertEquals(emptyMap(), assertIs<ReviewState.Active>(vm.currentState.review).kinds)
    }

    // ---------------------------------------------------------------------------
    // Rounds and the summary
    // ---------------------------------------------------------------------------

    @Test
    fun `the next round counts on from the one before`() = runTest {
        allWords = List(30) { testWord(it).copy(level = 2, lastReviewDate = 1L) }
        dueWords = emptyList()
        val vm = createViewModel()
        vm.startSession(ReviewSource.DueCards)
        assertEquals(ReviewRound(1, 3), assertIs<ReviewState.Active>(vm.currentState.review).round)
        val round = assertIs<ReviewState.Active>(vm.currentState.review).words.map { it.id }.toSet()

        repeat(round.size) { vm.reviewWord(quality = 1) }
        assertEquals(10, assertIs<ReviewState.Completed>(vm.currentState.review).results.size)
        allWords = allWords.filterNot { it.id in round }
        vm.keepGoing()

        assertEquals(ReviewRound(2, 3), assertIs<ReviewState.Active>(vm.currentState.review).round)
    }

    @Test
    fun `the summary counts stage changes and offers the missed words again`() = runTest {
        dueWords = listOf(testWord(1).copy(level = 2), testWord(2).copy(level = 5)).map { it.copy(lastReviewDate = 1L) }
        allWords = dueWords
        val vm = createViewModel()
        vm.startSession(ReviewSource.ByWords(listOf(1L, 2L)))
        vm.reviewWord(quality = 1)
        vm.reviewWord(quality = 0)

        val done = assertIs<ReviewState.Completed>(vm.currentState.review)
        assertEquals(1, done.movedUp)
        assertEquals(1, done.missed.size)
        vm.reviewMissed()

        assertEquals(
            done.missed.map { it.word.id },
            assertIs<ReviewState.Active>(vm.currentState.review).words.map { it.id },
        )
    }
}
