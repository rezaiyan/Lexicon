package feature.words

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.getOrDefault
import core.common.onFailure
import core.common.onSuccess
import core.error.DomainError
import domain.credits.model.CreditAction
import domain.credits.usecase.ObserveCreditsUseCase
import domain.support.usecase.AiAnswerKind
import domain.support.usecase.AiReport
import domain.support.usecase.ReportAiAnswerUseCase
import domain.tts.usecase.GetSpokenLanguagesUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.model.Word
import domain.word.usecase.AddExampleSentenceUseCase
import feature.words.model.ExampleRequest
import feature.words.model.WordPageState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Speaks words and writes their example sentences, for the word list and the word sheet. */
@Suppress("LongParameterList") // one use case per thing the page can do
class WordPageViewModel(
    getSpokenLanguages: GetSpokenLanguagesUseCase,
    observeTtsState: ObserveTtsStateUseCase,
    observeCredits: ObserveCreditsUseCase,
    private val speakWord: SpeakWordUseCase,
    private val stopSpeaking: StopSpeakingUseCase,
    private val addExampleSentence: AddExampleSentenceUseCase,
    private val analytics: IAnalyticsTracker,
    private val reportAnswer: ReportAiAnswerUseCase,
) : BaseViewModel<WordPageState, Nothing>() {

    private var speechJob: Job? = null

    override fun initialState() = WordPageState()

    init {
        viewModelScope.launch {
            val languages = getSpokenLanguages(Unit).getOrDefault(emptySet())
            updateState { copy(spokenLanguages = languages) }
        }
        observeTtsState(Unit)
            .onEach { state -> updateState { copy(tts = state) } }
            .catch { }
            .launchIn(viewModelScope)
        observeCredits()
            .onEach { credits -> updateState { copy(exampleCost = credits?.costOf(CreditAction.EXAMPLE_SENTENCE)) } }
            .catch { }
            .launchIn(viewModelScope)
    }

    fun speak(word: Word) {
        updateState { copy(spokenWordId = word.id) }
        speechJob?.cancel()
        speechJob = viewModelScope.launch {
            stopSpeaking()
            speakWord(word.originalWord, word.targetLanguage.code)
        }
        analytics.logEvent("word_spoken_in_library")
    }

    /** Words don't remember whether AI wrote them, so any word can be reported. A failed send waits in the support chat. */
    fun report(word: Word) {
        val text = listOf("${word.originalWord} = ${word.translation}", word.description)
            .filter { it.isNotBlank() }.joinToString("\n")
        viewModelScope.launch { reportAnswer(AiReport(AiAnswerKind.Word, text)) }
    }

    /** Writes an example sentence (a credit) and saves it as the word's note; the list then brings it back. */
    fun addExample(word: Word) {
        if (word.description.isNotBlank() || currentState.example?.status == ExampleRequest.Status.Loading) return
        updateState { copy(example = ExampleRequest(word.id, ExampleRequest.Status.Loading)) }
        viewModelScope.launch {
            addExampleSentence(word)
                .onSuccess {
                    analytics.logEvent("word_example_added")
                    updateState { copy(example = null) }
                }
                .onFailure { error ->
                    val status = if (error is DomainError.Commerce.InsufficientCredits) {
                        ExampleRequest.Status.NoCredits
                    } else {
                        ExampleRequest.Status.Failed
                    }
                    updateState { copy(example = ExampleRequest(word.id, status)) }
                }
        }
    }
}
