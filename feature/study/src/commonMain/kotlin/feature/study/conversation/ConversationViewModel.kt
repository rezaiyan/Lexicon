package feature.study.conversation

import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.Try
import core.common.exceptionOrNull
import core.common.getOrNull
import core.common.onFailure
import core.common.onSuccess
import core.error.DomainError
import domain.conversation.model.CONVERSATION_LANGUAGES
import domain.conversation.model.ConversationCorrection
import domain.conversation.model.ConversationLevel
import domain.conversation.model.ConversationOptions
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationScenario
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.SpeechEvent
import domain.conversation.usecase.CheckConversationModelsUseCase
import domain.conversation.usecase.ClearPartnerMemoryUseCase
import domain.conversation.usecase.ConversationTurnParams
import domain.conversation.usecase.DownloadConversationModelsUseCase
import domain.conversation.usecase.EndConversationUseCase
import domain.conversation.usecase.ForgetParams
import domain.conversation.usecase.ForgetPartnerMemoryUseCase
import domain.conversation.usecase.GetConversationDefaultsUseCase
import domain.conversation.usecase.GetPartnerMemoryUseCase
import domain.conversation.usecase.ListenForUtteranceUseCase
import domain.conversation.usecase.PrepareSpeechUseCase
import domain.conversation.usecase.ReleaseSpeechUseCase
import domain.conversation.usecase.SaveRecapWordsParams
import domain.conversation.usecase.SaveRecapWordsUseCase
import domain.conversation.usecase.SendConversationTurnUseCase
import domain.conversation.usecase.StartConversationParams
import domain.conversation.usecase.StartConversationUseCase
import domain.credits.model.CreditAction
import domain.credits.model.CreditBalance
import domain.credits.usecase.ObserveCreditsUseCase
import domain.credits.usecase.RefreshCreditsUseCase
import domain.support.usecase.AiAnswerKind
import domain.support.usecase.AiReport
import domain.support.usecase.ReportAiAnswerUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.add.model.LanguagePair
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import utils.Language

sealed interface ConversationPhase {
    data object Loading : ConversationPhase
    data object Setup : ConversationPhase

    /** Loading the speech model and opening the session. */
    data object Starting : ConversationPhase
    data object Talking : ConversationPhase

    /** Waiting for the recap. */
    data object Ending : ConversationPhase
    data class Recap(val recap: ConversationRecap?, val savedWords: Int? = null) : ConversationPhase
    data class Failed(val error: ConversationError) : ConversationPhase
}

/** Who has the floor while [ConversationPhase.Talking]. */
enum class TalkState {
    PartnerThinking, PartnerSpeaking, Listening, Hearing, Transcribing, Paused, TurnFailed,

    /** The paid turns ran out; the learner decides whether to buy the next block. */
    BlockUsedUp,

    /** They wanted the next block but can't pay for it; only ending is left. */
    OutOfCredits,
}

enum class ConversationError { Network, Microphone, Download, Expired, NoCredits, Generic }

data class ConversationLine(
    val fromPartner: Boolean,
    val text: String,
    /** On a learner line: the partner's fix for it, when corrections are on. */
    val correction: ConversationCorrection? = null,
)

data class ConversationState(
    val phase: ConversationPhase = ConversationPhase.Loading,
    val languages: List<Language> = emptyList(),
    val language: Language = Language.ENGLISH,
    val nativeLanguage: Language = Language.ENGLISH,
    val level: ConversationLevel = ConversationLevel.B1,
    val scenario: ConversationScenario = ConversationScenario.FreeTalk,
    val options: ConversationOptions = ConversationOptions(),
    val modelsReady: Boolean = false,
    /** Download progress 0..1 while the speech model or voice is downloading. */
    val download: Float? = null,
    val downloadFailed: Boolean = false,
    val microphoneDenied: Boolean = false,
    val lines: List<ConversationLine> = emptyList(),
    val focusWords: List<String> = emptyList(),
    val talk: TalkState = TalkState.PartnerThinking,
    /** How loud the learner is right now, 0..1; only while [TalkState.Hearing]. */
    val voiceLevel: Float = 0f,
    /** What the partner remembers about the learner in [language]; erasable from setup. */
    val memory: PartnerMemory = PartnerMemory(),
    /** Paid turns left in the current block; null until the server says. */
    val turnsLeft: Int? = null,
    val credits: CreditBalance? = null,
) {
    /** Price of a block of turns; null while the balance is unknown. */
    val blockCost: Int? get() = credits?.costOf(CreditAction.CONVERSATION_BLOCK)

    /** The learner's first conversation ever costs nothing (the server decides; this only shows it). */
    val firstConversationFree: Boolean get() = memory.firstConversationFree

    /** False only when the balance is known to be short; the server has the final say. */
    val canAffordBlock: Boolean
        get() = firstConversationFree || (credits?.canAfford(CreditAction.CONVERSATION_BLOCK) ?: true)

    /** A download that is already running stays visible even if the credits run out meanwhile. */
    val offersDownload: Boolean get() = !modelsReady && (canAffordBlock || download != null)
}

/**
 * Hands-free voice conversation: the partner speaks, then the mic listens until the learner pauses,
 * the speech is transcribed on the device and sent to the server for the partner's next reply.
 */
@Suppress(
    "TooManyFunctions", // each public method is an event-sink entry point of the screen
    "LongParameterList", // use cases injected by Koin
)
@OptIn(ExperimentalUuidApi::class)
class ConversationViewModel(
    private val getDefaults: GetConversationDefaultsUseCase,
    private val checkModels: CheckConversationModelsUseCase,
    private val downloadModels: DownloadConversationModelsUseCase,
    private val prepareSpeech: PrepareSpeechUseCase,
    private val releaseSpeech: ReleaseSpeechUseCase,
    private val listen: ListenForUtteranceUseCase,
    private val startConversation: StartConversationUseCase,
    private val sendTurn: SendConversationTurnUseCase,
    private val endConversation: EndConversationUseCase,
    private val saveRecapWords: SaveRecapWordsUseCase,
    private val speak: SpeakWordUseCase,
    private val stopSpeaking: StopSpeakingUseCase,
    private val getMemory: GetPartnerMemoryUseCase,
    private val forgetMemory: ForgetPartnerMemoryUseCase,
    private val clearMemory: ClearPartnerMemoryUseCase,
    private val observeCredits: ObserveCreditsUseCase,
    private val refreshCredits: RefreshCreditsUseCase,
    private val reportAnswer: ReportAiAnswerUseCase,
) : BaseViewModel<ConversationState, Nothing>() {

    override fun initialState() = ConversationState()

    init {
        viewModelScope.launch {
            observeCredits().catch { emit(null) }.collect { updateState { copy(credits = it) } }
        }
    }

    private var sessionId: Long? = null
    private var loopJob: Job? = null
    private var downloadJob: Job? = null

    /** The learner's last utterance when sending it failed, so a retry reuses its id. */
    private var failedTurn: Pair<String, String>? = null

    /**
     * Id and setup of a start whose answer never arrived. The server may have opened and charged that
     * session, so the same setup asks for it again instead of paying for another.
     */
    private var unansweredStart: Pair<String, ConversationSetup>? = null

    /** Resets to setup; called each time the screen opens. */
    fun open() {
        viewModelScope.launch {
            shutDown(endSession = true)
            updateState { ConversationState(credits = credits) }
            refreshCredits()
            getDefaults(Unit)
                .onSuccess { defaults ->
                    updateState {
                        copy(
                            phase = ConversationPhase.Setup,
                            languages = defaults.languages,
                            language = defaults.selected,
                            nativeLanguage = defaults.nativeLanguage,
                        )
                    }
                    refreshModels()
                    loadMemory()
                }
                .onFailure { updateState { copy(phase = ConversationPhase.Failed(ConversationError.Generic)) } }
        }
    }

    fun selectLanguage(language: Language) {
        if (language !in CONVERSATION_LANGUAGES) return
        updateState { copy(language = language, downloadFailed = false, memory = PartnerMemory()) }
        viewModelScope.launch {
            refreshModels()
            loadMemory()
        }
    }

    fun selectLevel(level: ConversationLevel) = updateState { copy(level = level) }

    fun selectScenario(scenario: ConversationScenario) = updateState { copy(scenario = scenario) }

    fun setCorrections(on: Boolean) = updateState { copy(options = options.copy(corrections = on)) }

    fun setDueWords(on: Boolean) = updateState { copy(options = options.copy(dueWords = on)) }

    fun setRecap(on: Boolean) = updateState { copy(options = options.copy(recap = on)) }

    fun downloadModels() {
        if (downloadJob?.isActive == true) return
        val language = currentState.language.code
        downloadJob = viewModelScope.launch {
            updateState { copy(download = 0f, downloadFailed = false) }
            downloadModels(language)
                .catch { updateState { copy(downloadFailed = true) } }
                .collect { progress -> updateState { copy(download = progress) } }
            updateState { copy(download = null) }
            refreshModels()
            if (!currentState.modelsReady) updateState { copy(downloadFailed = true) }
        }
    }

    fun forgetFact(fact: String) = forget(ForgetParams(currentState.language, fact = fact))

    fun forgetMistake(pattern: String) = forget(ForgetParams(currentState.language, pattern = pattern))

    /** Erases everything the partner remembers in the selected language. */
    fun clearMemory() {
        val language = currentState.language
        viewModelScope.launch {
            clearMemory(language).onSuccess {
                if (currentState.language == language) updateState { copy(memory = PartnerMemory()) }
            }
        }
    }

    private fun forget(params: ForgetParams) {
        viewModelScope.launch {
            forgetMemory(params).onSuccess { left ->
                if (currentState.language == params.language) updateState { copy(memory = left) }
            }
        }
    }

    /** Memory is a nice-to-have on setup: offline, it just stays empty. */
    private suspend fun loadMemory() {
        val language = currentState.language
        val memory = getMemory(language).getOrNull() ?: return
        if (currentState.language != language) return
        updateState { copy(memory = memory, level = memory.level ?: level) }
    }

    /** Flags something the partner said or wrote; a failed send waits in the support chat. */
    fun report(kind: AiAnswerKind, text: String) {
        viewModelScope.launch { reportAnswer(AiReport(kind, text)) }
    }

    fun onMicrophoneDenied() = updateState { copy(microphoneDenied = true) }

    /** Call once microphone access is granted. */
    fun start() {
        val state = currentState
        if (!state.modelsReady || !state.canAffordBlock || state.phase != ConversationPhase.Setup) return
        updateState { copy(phase = ConversationPhase.Starting, microphoneDenied = false, lines = emptyList()) }
        loopJob = viewModelScope.launch {
            val prepared = prepareSpeech(Unit)
            if (prepared.getOrNull() == null) {
                updateState { copy(phase = ConversationPhase.Failed(ConversationError.Download)) }
                return@launch
            }
            val setup = ConversationSetup(
                language = state.language,
                nativeLanguage = state.nativeLanguage,
                level = state.level,
                scenario = state.scenario,
                options = state.options,
            )
            startSession(setup)
                .onSuccess { start ->
                    sessionId = start.sessionId
                    updateState {
                        copy(
                            phase = ConversationPhase.Talking,
                            focusWords = start.focusWords,
                            turnsLeft = start.turnsLeft,
                            lines = listOf(ConversationLine(fromPartner = true, text = start.opening.text)),
                        )
                    }
                    say(start.opening)
                    converse()
                }
                .onFailure { updateState { copy(phase = ConversationPhase.Failed(it.toConversationError())) } }
        }
    }

    private suspend fun startSession(setup: ConversationSetup): Try<ConversationStart> {
        val earlierId = unansweredStart?.takeIf { it.second == setup }?.first
        val result = startWithId(earlierId ?: Uuid.random().toString(), setup)
        val expired = result.exceptionOrNull()?.toConversationError() == ConversationError.Expired
        // The server closed the earlier session while nobody was there, and gives its credits back
        return if (earlierId != null && expired) startWithId(Uuid.random().toString(), setup) else result
    }

    private suspend fun startWithId(id: String, setup: ConversationSetup): Try<ConversationStart> {
        unansweredStart = id to setup
        return startConversation(StartConversationParams(id, setup)).onSuccess { unansweredStart = null }
    }

    /** Stops listening or speaking; [resume] picks up with the learner's turn. */
    fun pause() {
        if (currentState.phase != ConversationPhase.Talking) return
        viewModelScope.launch {
            loopJob?.cancelAndJoin()
            stopSpeaking()
            updateState { copy(talk = TalkState.Paused) }
        }
    }

    fun resume() {
        val state = currentState
        if (state.phase != ConversationPhase.Talking || loopJob?.isActive == true) return
        // A used-up block needs the learner's yes (keepTalking), never a plain retry
        if (state.talk == TalkState.BlockUsedUp || state.talk == TalkState.OutOfCredits) return
        loopJob = viewModelScope.launch {
            failedTurn?.let { (turnId, text) -> if (!reply(turnId, text)) return@launch }
            converse()
        }
    }

    /** "Keep talking": buys the next block with the learner's last line, then carries on. */
    fun keepTalking() {
        val (turnId, text) = failedTurn ?: return
        if (currentState.talk != TalkState.BlockUsedUp || loopJob?.isActive == true) return
        loopJob = viewModelScope.launch {
            if (reply(turnId, text, extendBlock = true)) converse()
        }
    }

    /** "I'm done": ends the session and shows the recap. */
    fun finish() {
        val id = sessionId ?: return
        viewModelScope.launch {
            loopJob?.cancelAndJoin()
            stopSpeaking()
            updateState { copy(phase = ConversationPhase.Ending) }
            val recap = endConversation(id)
            sessionId = null
            releaseSpeech(Unit)
            updateState { copy(phase = ConversationPhase.Recap(recap.getOrNull())) }
        }
    }

    fun saveRecapWords() {
        val phase = currentState.phase as? ConversationPhase.Recap ?: return
        val words = phase.recap?.newWords.orEmpty()
        val languages = LanguagePair.orNull(currentState.language, currentState.nativeLanguage)
        if (words.isEmpty() || languages == null || phase.savedWords != null) return
        viewModelScope.launch {
            saveRecapWords(SaveRecapWordsParams(words, languages))
                .onSuccess { added -> updateState { copy(phase = phase.copy(savedWords = added)) } }
        }
    }

    /** Leaving the screen: stop everything and close the session without a recap. */
    fun close() {
        viewModelScope.launch { shutDown(endSession = true) }
    }

    override fun onCleared() {
        loopJob?.cancel()
        downloadJob?.cancel()
        super.onCleared()
    }

    private suspend fun refreshModels() {
        val language = currentState.language.code
        val ready = checkModels(language).getOrNull()?.ready == true
        if (currentState.language.code == language) updateState { copy(modelsReady = ready) }
    }

    /** Learner turn, partner turn, repeat, until paused, ended, or nobody speaks. */
    private suspend fun converse() {
        while (true) {
            val text = hear() ?: return
            updateState { copy(lines = lines + ConversationLine(fromPartner = false, text = text)) }
            if (!reply(Uuid.random().toString(), text)) return
        }
    }

    /** The learner's next utterance, or null after silence (the conversation pauses). */
    private suspend fun hear(): String? {
        var heard: String? = null
        var micFailed = false
        listen(currentState.language.code)
            .catch { micFailed = true }
            .collect { event ->
                when (event) {
                    SpeechEvent.Listening -> updateState { copy(talk = TalkState.Listening) }
                    is SpeechEvent.Hearing ->
                        updateState { copy(talk = TalkState.Hearing, voiceLevel = event.level) }
                    SpeechEvent.Transcribing -> updateState { copy(talk = TalkState.Transcribing) }
                    is SpeechEvent.Heard -> heard = event.text
                    SpeechEvent.Silence -> Unit
                }
            }
        if (micFailed) updateState { copy(phase = ConversationPhase.Failed(ConversationError.Microphone)) }
        if (heard == null && !micFailed) updateState { copy(talk = TalkState.Paused) }
        return heard
    }

    /** Sends one learner turn and speaks the answer; false when it failed and the loop must stop. */
    private suspend fun reply(turnId: String, text: String, extendBlock: Boolean = false): Boolean {
        val id = sessionId ?: return false
        updateState { copy(talk = TalkState.PartnerThinking) }
        val result = sendTurn(ConversationTurnParams(id, turnId, text, extendBlock))
        val reply = result.getOrNull()
        if (reply == null) {
            val error = result.exceptionOrNull()
            if (error?.toConversationError() == ConversationError.Expired) {
                updateState { copy(phase = ConversationPhase.Failed(ConversationError.Expired)) }
            } else {
                failedTurn = turnId to text
                updateState { copy(talk = error.toTalkState()) }
            }
            return false
        }
        failedTurn = null
        reply.turnsLeft?.let { left -> updateState { copy(turnsLeft = left) } }
        updateState {
            val withCorrection = if (reply.correction != null && lines.lastOrNull()?.fromPartner == false) {
                lines.dropLast(1) + lines.last().copy(correction = reply.correction)
            } else {
                lines
            }
            copy(lines = withCorrection + ConversationLine(fromPartner = true, text = reply.text))
        }
        say(reply)
        return true
    }

    private suspend fun say(reply: PartnerReply) {
        updateState { copy(talk = TalkState.PartnerSpeaking) }
        // No voice (or it failed): the text is on screen, so the conversation goes on.
        speak(reply.text, currentState.language.code)
    }

    private suspend fun shutDown(endSession: Boolean) = withContext(NonCancellable) {
        loopJob?.cancelAndJoin()
        downloadJob?.cancelAndJoin()
        loopJob = null
        failedTurn = null
        stopSpeaking()
        val id = sessionId
        sessionId = null
        if (endSession && id != null) endConversation(id)
        releaseSpeech(Unit)
    }
}

private fun Throwable.toConversationError(): ConversationError = when (this) {
    is DomainError.Network.ServerError ->
        if (code == HTTP_GONE) ConversationError.Expired else ConversationError.Generic
    is DomainError.Network -> ConversationError.Network
    is DomainError.Commerce.InsufficientCredits -> ConversationError.NoCredits
    else -> ConversationError.Generic
}

/** What a failed turn leaves the learner with; a retry button for anything but the credit stops. */
private fun Throwable?.toTalkState(): TalkState = when {
    this is DomainError.Commerce.ConversationBlockUsedUp -> TalkState.BlockUsedUp
    this is DomainError.Commerce.InsufficientCredits -> TalkState.OutOfCredits
    else -> TalkState.TurnFailed
}

private const val HTTP_GONE = 410
