package feature.onboarding

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.getOrDefault
import domain.onboarding.model.SuggestedVocabulary
import domain.tts.model.TtsState
import domain.tts.usecase.GetSpokenLanguagesUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class StarterAudioState(
    val spokenLanguages: Set<String> = emptySet(),
    /** The term last asked for, so only its speaker shows [tts]. */
    val spokenTerm: String? = null,
    val tts: TtsState = TtsState.Idle,
) {
    fun canSpeak(word: SuggestedVocabulary): Boolean = word.targetLanguage.code in spokenLanguages

    fun ttsOf(word: SuggestedVocabulary): TtsState = if (word.originalWord == spokenTerm) tts else TtsState.Idle
}

/** Says the starter words, before they are anyone's words. */
class StarterAudioViewModel(
    getSpokenLanguages: GetSpokenLanguagesUseCase,
    observeTtsState: ObserveTtsStateUseCase,
    private val speakWord: SpeakWordUseCase,
    private val stopSpeaking: StopSpeakingUseCase,
    private val analytics: IAnalyticsTracker,
) : BaseViewModel<StarterAudioState, Nothing>() {

    private var speechJob: Job? = null

    override fun initialState() = StarterAudioState()

    init {
        viewModelScope.launch {
            val languages = getSpokenLanguages(Unit).getOrDefault(emptySet())
            updateState { copy(spokenLanguages = languages) }
        }
        observeTtsState(Unit)
            .onEach { state -> updateState { copy(tts = state) } }
            .catch { }
            .launchIn(viewModelScope)
    }

    fun speak(word: SuggestedVocabulary) {
        updateState { copy(spokenTerm = word.originalWord) }
        speechJob?.cancel()
        speechJob = viewModelScope.launch {
            stopSpeaking()
            speakWord(word.originalWord, word.targetLanguage.code)
        }
        analytics.logEvent("onboarding_word_spoken")
    }
}
