package presentation.feature.onboarding

import domain.onboarding.model.SuggestedVocabulary
import domain.tts.usecase.GetSpokenLanguagesUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import fakes.FakeAnalyticsTracker
import fakes.FakeTtsRepository
import feature.onboarding.StarterAudioViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import utils.Language

class StarterAudioViewModelTest {

    private val tts = FakeTtsRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel() = StarterAudioViewModel(
        getSpokenLanguages = GetSpokenLanguagesUseCase(tts),
        observeTtsState = ObserveTtsStateUseCase(tts),
        speakWord = SpeakWordUseCase(tts),
        stopSpeaking = StopSpeakingUseCase(tts),
        analytics = FakeAnalyticsTracker(),
    )

    private fun word(language: Language) = SuggestedVocabulary(
        originalWord = "tree",
        translation = "Baum",
        description = "",
        sourceLanguage = Language.GERMAN,
        targetLanguage = language,
    )

    @Test
    fun `a starter word is said in the language being learned`() {
        createViewModel().speak(word(Language.ENGLISH))

        assertEquals(listOf("tree" to "en"), tts.spoken)
    }

    @Test
    fun `only languages with a voice show a speaker`() {
        val state = createViewModel().currentState

        assertTrue(state.canSpeak(word(Language.ENGLISH)))
        assertFalse(state.canSpeak(word(Language.JAPANESE)))
    }
}
