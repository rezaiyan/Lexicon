package feature.study.listening

import domain.focus.model.LearningFocus
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.listening.model.ListeningOrder
import domain.listening.model.ListeningSelection
import domain.listening.model.ListeningSettings
import domain.listening.model.ListeningSource
import domain.listening.usecase.BuildListeningQueueUseCase
import domain.listening.usecase.CheckListeningVoicesUseCase
import domain.listening.usecase.ObserveListeningOptionsUseCase
import domain.listening.usecase.ObserveListeningSettingsUseCase
import domain.listening.usecase.RecordListeningSessionUseCase
import domain.listening.usecase.SaveListeningSettingsUseCase
import domain.settings.usecase.ObserveSpeechRateUseCase
import domain.settings.usecase.SetTtsSpeechRateUseCase
import domain.study.usecase.GenerateSessionIdUseCase
import domain.tag.model.Tag
import domain.tts.usecase.DownloadTtsModelUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.model.DailyPlan
import domain.word.model.Word
import fakes.FakeAnalyticsTracker
import fakes.FakeLearningFocusRepository
import fakes.FakeListeningRecorder
import fakes.FakeListeningSettingsRepository
import fakes.FakeSettingsRepository
import fakes.FakeTagRepository
import fakes.FakeTtsRepository
import fakes.FakeWordRepository
import feature.study.listening.playback.ListeningPlaybackController
import feature.study.listening.playback.ListeningPlayerVisibility
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import utils.Language

class ListeningViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val wordRepository = FakeWordRepository()
    private val ttsRepository = FakeTtsRepository()
    private val listeningSettings = FakeListeningSettingsRepository()
    private val analytics = FakeAnalyticsTracker()
    private val tagRepository = FakeTagRepository()
    private val recorder = FakeListeningRecorder()

    private val pauseMs = ListeningSettings.DEFAULT_PAUSE_MS
    private val playbackScope = CoroutineScope(SupervisorJob() + dispatcher)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        playbackScope.cancel()
        Dispatchers.resetMain()
    }

    private fun word(id: Int, tagIds: List<Long> = emptyList()) = Word(
        id = id,
        originalWord = "Hund$id",
        translation = "dog$id",
        description = "",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = Language.GERMAN,
        nextReviewDate = 0L,
        dateAdded = id.toLong(),
        tagIds = tagIds,
    )

    private fun givenDueWords(vararg ids: Int) {
        val words = ids.map(::word)
        wordRepository.dueWords = words
        wordRepository.storedWords = words.toMutableList()
    }

    private fun TestScope.createController(): ListeningPlaybackController {
        val settings = FakeSettingsRepository()
        return ListeningPlaybackController(
            // Not backgroundScope: advanceUntilIdle must drive playback like foreground work.
            scope = playbackScope,
            speakWord = SpeakWordUseCase(ttsRepository),
            stopSpeaking = StopSpeakingUseCase(ttsRepository),
            observeSettings = ObserveListeningSettingsUseCase(listeningSettings),
            observeSpeechRate = ObserveSpeechRateUseCase(settings),
            analyticsTracker = analytics,
            recordSession = RecordListeningSessionUseCase(recorder),
            generateSessionId = GenerateSessionIdUseCase(Random(2)),
            now = { testScheduler.currentTime },
        )
    }

    private fun TestScope.createViewModel(): ListeningViewModel {
        val settings = FakeSettingsRepository()
        val observeFocus = ObserveLearningFocusUseCase(wordRepository, FakeLearningFocusRepository(LearningFocus.All))
        return ListeningViewModel(
            buildQueue = BuildListeningQueueUseCase(wordRepository, observeFocus, random = Random(1)),
            checkVoices = CheckListeningVoicesUseCase(ttsRepository),
            downloadVoice = DownloadTtsModelUseCase(ttsRepository),
            playback = createController(),
            visibility = ListeningPlayerVisibility(),
            observeSettings = ObserveListeningSettingsUseCase(listeningSettings),
            observeOptions = ObserveListeningOptionsUseCase(wordRepository, tagRepository, observeFocus),
            saveSettings = SaveListeningSettingsUseCase(listeningSettings),
            observeSpeechRate = ObserveSpeechRateUseCase(settings),
            setTtsSpeechRate = SetTtsSpeechRateUseCase(settings),
        )
    }

    private fun TestScope.startedViewModel(): ListeningViewModel =
        createViewModel().also {
            runCurrent()
            it.start()
            runCurrent()
        }

    private val ListeningViewModel.active get() = currentState.screen as ListeningScreenState.Active

    @Test
    fun `start speaks word then translation after the pause`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        assertTrue(viewModel.active.isPlaying)
        assertEquals(listOf("Hund1" to "de"), ttsRepository.spoken)

        advanceTimeBy(pauseMs - 1)
        runCurrent()
        assertEquals(1, ttsRepository.spoken.size)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("Hund1" to "de", "dog1" to "en"), ttsRepository.spoken)
        assertTrue(viewModel.active.session.isAnswerRevealed)
    }

    @Test
    fun `start speaks the example after the translation when the word has one`() = runTest(dispatcher) {
        val words = listOf(word(1).copy(description = "Der Hund bellt."), word(2))
        wordRepository.dueWords = words
        wordRepository.storedWords = words.toMutableList()
        val viewModel = startedViewModel()

        advanceTimeBy(pauseMs)
        runCurrent()

        assertEquals(
            listOf("Hund1" to "de", "dog1" to "en", "Der Hund bellt." to "de"),
            ttsRepository.spoken,
        )
        assertTrue(viewModel.active.session.isAnswerRevealed)
    }

    @Test
    fun `full session finishes with every word heard and logs completion`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        advanceUntilIdle()

        val finished = assertIs<ListeningScreenState.Finished>(viewModel.currentState.screen)
        assertEquals(2, finished.wordsHeard)
        assertEquals(
            listOf("Hund1" to "de", "dog1" to "en", "Hund2" to "de", "dog2" to "en"),
            ttsRepository.spoken,
        )
        assertTrue(analytics.events.any { it.first == "listening_session_complete" })
    }

    @Test
    fun `listening never grades words or changes scheduling`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        startedViewModel()

        advanceUntilIdle()

        assertEquals(0, wordRepository.updateCallCount)
        assertEquals(0, wordRepository.updateLocalCallCount)
        assertEquals(0, wordRepository.batchSyncCallCount)
        assertTrue(wordRepository.updatedWords.isEmpty())
    }

    @Test
    fun `translation-first order speaks the translation as the prompt`() = runTest(dispatcher) {
        givenDueWords(1)
        listeningSettings.settings.value = ListeningSettings(order = ListeningOrder.TRANSLATION_FIRST)
        startedViewModel()

        advanceUntilIdle()

        assertEquals(listOf("dog1" to "en", "Hund1" to "de"), ttsRepository.spoken)
    }

    @Test
    fun `repeat count plays each word that many times`() = runTest(dispatcher) {
        givenDueWords(1)
        listeningSettings.settings.value = ListeningSettings(repeatCount = 2)
        startedViewModel()

        advanceUntilIdle()

        assertEquals(4, ttsRepository.spoken.size)
    }

    @Test
    fun `pausing stops speech and holds position until resumed`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        viewModel.togglePlayback()
        runCurrent()
        advanceTimeBy(pauseMs * 10)
        runCurrent()

        assertFalse(viewModel.active.isPlaying)
        assertEquals(1, ttsRepository.spoken.size)
        assertTrue(ttsRepository.stopCount > 0)

        viewModel.togglePlayback()
        advanceTimeBy(pauseMs)
        runCurrent()
        assertEquals("dog1" to "en", ttsRepository.spoken.last())
    }

    @Test
    fun `next skips to the next word prompt`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        viewModel.next()
        runCurrent()

        assertEquals(1, viewModel.active.session.index)
        assertEquals("Hund2" to "de", ttsRepository.spoken.last())
    }

    @Test
    fun `next while paused moves without speaking`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()
        viewModel.togglePlayback()
        runCurrent()

        viewModel.next()
        advanceUntilIdle()

        assertEquals(1, viewModel.active.session.index)
        assertEquals(1, ttsRepository.spoken.size)
    }

    @Test
    fun `previous replays the earlier word`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()
        viewModel.next()
        runCurrent()

        viewModel.previous()
        runCurrent()

        assertEquals(0, viewModel.active.session.index)
        assertEquals("Hund1" to "de", ttsRepository.spoken.last())
    }

    @Test
    fun `missing voice requires download before playback`() = runTest(dispatcher) {
        givenDueWords(1)
        ttsRepository.missingLanguages += "de"
        val viewModel = startedViewModel()

        val needs = assertIs<ListeningScreenState.NeedsVoices>(viewModel.currentState.screen)
        assertEquals(listOf("de"), needs.check.missing.map { it.languageCode })
        assertTrue(ttsRepository.spoken.isEmpty())

        viewModel.downloadMissingVoices()
        advanceUntilIdle()

        assertIs<ListeningScreenState.Finished>(viewModel.currentState.screen)
        assertTrue("Hund1" to "de" in ttsRepository.spoken)
    }

    @Test
    fun `failed voice download stays in pre-flight with an error`() = runTest(dispatcher) {
        givenDueWords(1)
        ttsRepository.missingLanguages += "de"
        ttsRepository.downloadShouldFail = true
        val viewModel = startedViewModel()

        viewModel.downloadMissingVoices()
        advanceUntilIdle()

        val needs = assertIs<ListeningScreenState.NeedsVoices>(viewModel.currentState.screen)
        assertTrue(needs.downloadFailed)
        assertEquals(null, needs.download)
    }

    @Test
    fun `retrying a failed download skips voices that already finished`() = runTest(dispatcher) {
        givenDueWords(1)
        ttsRepository.missingLanguages += setOf("de", "en")
        ttsRepository.failingDownloads += "en"
        val viewModel = startedViewModel()

        viewModel.downloadMissingVoices()
        advanceUntilIdle()

        val needs = assertIs<ListeningScreenState.NeedsVoices>(viewModel.currentState.screen)
        assertTrue(needs.downloadFailed)
        assertEquals(listOf("en"), needs.check.missing.map { it.languageCode })

        ttsRepository.failingDownloads.clear()
        ttsRepository.downloadRequests.clear()
        viewModel.downloadMissingVoices()
        advanceUntilIdle()

        assertEquals(listOf("en"), ttsRepository.downloadRequests)
        assertIs<ListeningScreenState.Finished>(viewModel.currentState.screen)
    }

    @Test
    fun `voice download progress covers every missing voice in one pass`() {
        val first = VoiceDownload(languageCode = "de", position = 1, total = 2, progress = 0.5f)
        val second = VoiceDownload(languageCode = "en", position = 2, total = 2, progress = 0.5f)

        assertEquals(0.25f, first.overallProgress)
        assertEquals(0.75f, second.overallProgress)
        assertEquals(1f, second.copy(progress = 1f).overallProgress)
    }

    @Test
    fun `starting without missing voices skips only those lines`() = runTest(dispatcher) {
        givenDueWords(1)
        ttsRepository.missingLanguages += "de"
        val viewModel = startedViewModel()

        viewModel.startWithoutMissingVoices()
        advanceUntilIdle()

        assertEquals(listOf("dog1" to "en"), ttsRepository.spoken)
        assertIs<ListeningScreenState.Finished>(viewModel.currentState.screen)
    }

    @Test
    fun `no supported voices shows NoVoices`() = runTest(dispatcher) {
        givenDueWords(1)
        ttsRepository.languageSupported = false

        val viewModel = startedViewModel()

        assertIs<ListeningScreenState.NoVoices>(viewModel.currentState.screen)
    }

    @Test
    fun `hasWords reflects whether there is anything to listen to`() = runTest(dispatcher) {
        val empty = createViewModel()
        runCurrent()
        assertFalse(empty.currentState.hasWords)

        givenDueWords(1)
        val withWords = createViewModel()
        runCurrent()
        assertTrue(withWords.currentState.hasWords)
    }

    @Test
    fun `no words shows Empty`() = runTest(dispatcher) {
        val viewModel = startedViewModel()

        assertIs<ListeningScreenState.Empty>(viewModel.currentState.screen)
    }

    @Test
    fun `abandon stops playback and logs an abandoned session`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        viewModel.abandon()
        advanceUntilIdle()

        assertIs<ListeningScreenState.Idle>(viewModel.currentState.screen)
        assertEquals(1, ttsRepository.spoken.size)
        assertTrue(ttsRepository.stopCount > 0)
        assertTrue(analytics.events.any { it.first == "listening_session_abandoned" })
    }

    @Test
    fun `changing settings persists them`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.setPause(5_000L)
        viewModel.setOrder(ListeningOrder.TRANSLATION_FIRST)
        viewModel.setRepeatCount(2)
        runCurrent()

        assertEquals(
            ListeningSettings(pauseMs = 5_000L, order = ListeningOrder.TRANSLATION_FIRST, repeatCount = 2),
            listeningSettings.settings.value,
        )
    }

    // --- Setup ---

    @Test
    fun `open shows setup and plays nothing until started`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = createViewModel()
        runCurrent()

        viewModel.open()
        advanceUntilIdle()

        assertIs<ListeningScreenState.Setup>(viewModel.currentState.screen)
        assertTrue(ttsRepository.spoken.isEmpty())
        assertEquals(2, viewModel.currentState.sessionSize)
    }

    @Test
    fun `default session is exactly the words of today`() = runTest(dispatcher) {
        givenDueWords(*(1..25).toList().toIntArray())
        val viewModel = startedViewModel()

        assertEquals(DailyPlan.DEFAULT_PACE, viewModel.active.session.words.size)
    }

    @Test
    fun `chosen word limit sets the session size`() = runTest(dispatcher) {
        givenDueWords(*(1..60).toList().toIntArray())
        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectSource(ListeningSource.All)
        viewModel.setWordLimit(50)
        runCurrent()
        assertEquals(50, viewModel.currentState.sessionSize)

        viewModel.setWordLimit(ListeningSelection.LIMIT_ALL)
        viewModel.start()
        runCurrent()

        assertEquals(60, viewModel.active.session.words.size)
        assertEquals(ListeningSelection.LIMIT_ALL, listeningSettings.settings.value.selection.limit)
    }

    @Test
    fun `selecting a tag plays only that tag's words`() = runTest(dispatcher) {
        val words = listOf(word(1, listOf(7L)), word(2), word(3, listOf(7L)))
        wordRepository.storedWords = words.toMutableList()
        wordRepository.dueWords = words
        tagRepository.tags = listOf(Tag(7L, "animals", createdAt = 0L, updatedAt = 0L))
        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectSource(ListeningSource.Tag(7L))
        viewModel.start()
        runCurrent()

        assertEquals(setOf(1, 3), viewModel.active.session.words.map { it.id }.toSet())
        assertEquals(ListeningSource.Tag(7L), listeningSettings.settings.value.selection.source)
    }

    @Test
    fun `a finished day falls back to every word`() = runTest(dispatcher) {
        wordRepository.storedWords = mutableListOf(word(1), word(2))
            .mapTo(mutableListOf()) { it.copy(lastReviewDate = 1L, nextReviewDate = Long.MAX_VALUE) }
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(ListeningSource.All, viewModel.currentState.selection.source)

        viewModel.start()
        runCurrent()
        assertEquals(2, viewModel.active.session.words.size)
    }

    @Test
    fun `shuffle is saved with the selection`() = runTest(dispatcher) {
        givenDueWords(1)
        val viewModel = createViewModel()
        runCurrent()

        viewModel.setShuffle(true)
        runCurrent()

        assertTrue(listeningSettings.settings.value.selection.shuffle)
    }

    @Test
    fun `change words from the finished screen returns to setup`() = runTest(dispatcher) {
        givenDueWords(1)
        val viewModel = startedViewModel()
        advanceUntilIdle()
        assertIs<ListeningScreenState.Finished>(viewModel.currentState.screen)

        viewModel.open()

        assertIs<ListeningScreenState.Setup>(viewModel.currentState.screen)
    }

    // ---------------------------------------------------------------------------
    // Session recording (study insights)
    // ---------------------------------------------------------------------------

    @Test
    fun `finished session is recorded with every heard word`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        startedViewModel()

        advanceUntilIdle()

        val record = recorder.recorded.single()
        assertTrue(record.completedNormally)
        assertEquals(listOf(1, 2), record.heardWords.map { it.wordId })
        assertEquals(listOf("en" to "de", "en" to "de"), record.heardWords.map { it.sourceLanguage to it.targetLanguage })
        assertEquals(2, record.plannedWords)
        assertEquals(ListeningSource.Today, record.selection.source)
        assertEquals(0, record.wordsSkipped)
        assertEquals(0, record.pauseCount)
    }

    @Test
    fun `abandoned session is recorded as not completed`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()
        advanceTimeBy(pauseMs)
        runCurrent()

        viewModel.abandon()
        advanceUntilIdle()

        val record = recorder.recorded.single()
        assertFalse(record.completedNormally)
        assertEquals(listOf(1), record.heardWords.map { it.wordId })
        assertEquals(2, record.plannedWords)
    }

    @Test
    fun `leaving before any answer is spoken records nothing`() = runTest(dispatcher) {
        givenDueWords(1, 2)
        val viewModel = startedViewModel()

        viewModel.abandon()
        advanceUntilIdle()

        assertTrue(recorder.recorded.isEmpty())
    }

    @Test
    fun `pauses and skips are counted in the recorded session`() = runTest(dispatcher) {
        givenDueWords(1, 2, 3)
        val viewModel = startedViewModel()

        viewModel.togglePlayback()
        viewModel.togglePlayback()
        runCurrent()
        viewModel.next()
        advanceUntilIdle()

        val record = recorder.recorded.single()
        assertEquals(1, record.pauseCount)
        assertEquals(1, record.wordsSkipped)
        assertEquals(listOf(2, 3), record.heardWords.map { it.wordId })
        assertTrue(record.completedNormally)
    }

    @Test
    fun `session is recorded once even when abandoned after finishing`() = runTest(dispatcher) {
        givenDueWords(1)
        val viewModel = startedViewModel()
        advanceUntilIdle()

        viewModel.abandon()
        advanceUntilIdle()

        assertEquals(1, recorder.recorded.size)
    }
}
