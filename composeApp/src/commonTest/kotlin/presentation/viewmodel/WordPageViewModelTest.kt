package presentation.viewmodel

import core.common.Try
import core.error.DomainError
import domain.credits.model.CreditAction
import domain.credits.usecase.ObserveCreditsUseCase
import domain.support.usecase.ReportAiAnswerUseCase
import domain.support.usecase.SendSupportMessageUseCase
import domain.tts.usecase.GetSpokenLanguagesUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.model.Word
import domain.word.usecase.AddExampleSentenceUseCase
import domain.word.usecase.UpdateWordUseCase
import fakes.FakeAiRepository
import fakes.FakeAnalyticsTracker
import fakes.FakeCreditsRepository
import fakes.FakeSupportRepository
import fakes.FakeTtsRepository
import fakes.FakeWordRepository
import fakes.creditBalance
import feature.words.WordPageViewModel
import feature.words.model.ExampleRequest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import utils.Language

class WordPageViewModelTest {

    private val tts = FakeTtsRepository()
    private val ai = FakeAiRepository()
    private val support = FakeSupportRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel() = WordPageViewModel(
        getSpokenLanguages = GetSpokenLanguagesUseCase(tts),
        observeTtsState = ObserveTtsStateUseCase(tts),
        observeCredits = ObserveCreditsUseCase(
            FakeCreditsRepository(creditBalance(costs = mapOf(CreditAction.EXAMPLE_SENTENCE to 2))),
        ),
        speakWord = SpeakWordUseCase(tts),
        stopSpeaking = StopSpeakingUseCase(tts),
        addExampleSentence = AddExampleSentenceUseCase(ai, UpdateWordUseCase(FakeWordRepository())),
        analytics = FakeAnalyticsTracker(),
        reportAnswer = ReportAiAnswerUseCase(SendSupportMessageUseCase(support)),
    )

    private fun word(id: Int = 1, language: Language = Language.ENGLISH, note: String = "") = Word(
        id = id,
        originalWord = "tree",
        translation = "Baum",
        description = note,
        sourceLanguage = Language.GERMAN,
        targetLanguage = language,
        nextReviewDate = 0L,
    )

    @Test
    fun `speak says the word in the language being learned`() {
        createViewModel().speak(word())

        assertEquals(listOf("tree" to "en"), tts.spoken)
    }

    @Test
    fun `only languages with a voice can be spoken`() {
        val state = createViewModel().currentState

        assertTrue(state.canSpeak(word(language = Language.ENGLISH)))
        assertFalse(state.canSpeak(word(language = Language.JAPANESE)))
    }

    @Test
    fun `addExample writes one for a word without a note only`() {
        val vm = createViewModel()

        vm.addExample(word(note = "A tree."))
        assertTrue(ai.examplesFor.isEmpty())

        vm.addExample(word())
        assertEquals(1, ai.examplesFor.size)
        assertNull(vm.currentState.example)
        assertEquals(2, vm.currentState.exampleCost)
    }

    @Test
    fun `a failed example says why on that word only`() {
        val vm = createViewModel()

        ai.example = Try.failure(DomainError.Commerce.InsufficientCredits)
        vm.addExample(word(id = 1))
        assertEquals(ExampleRequest.Status.NoCredits, vm.currentState.exampleStatusOf(1))
        assertNull(vm.currentState.exampleStatusOf(2))

        ai.example = Try.failure(RuntimeException("offline"))
        vm.addExample(word(id = 2))
        assertEquals(ExampleRequest.Status.Failed, vm.currentState.exampleStatusOf(2))
    }

    @Test
    fun `report sends the word with its note to support`() {
        createViewModel().report(word(note = "A tall tree."))

        assertEquals(listOf("[Report] Word\n\ntree = Baum\nA tall tree."), support.sent)
    }
}
