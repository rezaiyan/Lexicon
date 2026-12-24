package domain.conversation.usecase

import core.common.FlowUseCase
import core.common.Try
import core.common.UseCase
import core.common.getOrNull
import core.common.getOrThrow
import core.common.map
import core.error.DomainError
import domain.conversation.model.CONVERSATION_LANGUAGES
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.OpenConversation
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.RecapWord
import domain.conversation.model.SpeechEvent
import domain.conversation.repository.IConversationRepository
import domain.conversation.repository.ISpeechRepository
import domain.word.add.model.AddWordsCommand
import domain.word.add.model.LanguagePair
import domain.word.add.model.WordDraft
import domain.word.add.model.WordOrigin
import domain.word.add.usecase.AddWordsUseCase
import domain.word.repository.IWordRepository
import domain.tts.repository.ITtsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import utils.Language

/** Same cap as the server; longer speech is cut, not rejected. */
const val MAX_UTTERANCE_LENGTH = 2000

data class StartConversationParams(val clientSessionId: String, val setup: ConversationSetup)

class StartConversationUseCase(
    private val repository: IConversationRepository,
) : UseCase<StartConversationParams, ConversationStart> {
    override suspend fun invoke(params: StartConversationParams): Try<ConversationStart> =
        repository.start(params.clientSessionId, params.setup)
}

class GetOpenConversationUseCase(
    private val repository: IConversationRepository,
) : UseCase<Unit, OpenConversation?> {
    override suspend fun invoke(params: Unit): Try<OpenConversation?> = repository.current()
}

data class ConversationTurnParams(
    val sessionId: Long,
    val clientTurnId: String,
    val text: String,
    /** The learner agreed to pay for another block. */
    val extendBlock: Boolean = false,
)

class SendConversationTurnUseCase(
    private val repository: IConversationRepository,
) : UseCase<ConversationTurnParams, PartnerReply> {
    override suspend fun invoke(params: ConversationTurnParams): Try<PartnerReply> {
        val text = params.text.trim()
        if (text.isEmpty()) return Try.failure(DomainError.Validation.BlankField("text"))
        val utterance = text.take(MAX_UTTERANCE_LENGTH)
        return repository.sendTurn(params.sessionId, params.clientTurnId, utterance, params.extendBlock)
    }
}

class EndConversationUseCase(
    private val repository: IConversationRepository,
) : UseCase<Long, ConversationRecap?> {
    override suspend fun invoke(params: Long): Try<ConversationRecap?> = repository.end(params)
}

/** Languages offered on the setup screen, the one to preselect, and the learner's native language. */
data class ConversationDefaults(
    val languages: List<Language>,
    val selected: Language,
    /** The learner's own languages, most used first. */
    val nativeLanguages: List<Language>,
) {
    /** Never the language being practised: a learner of two languages may have words from one to the other. */
    fun nativeFor(language: Language): Language =
        nativeLanguages.firstOrNull { it != language } ?: Language.ENGLISH
}

/**
 * Offers the learning languages the user has words in (most words first) that speech recognition
 * supports; with none, every supported language. Native language is the most common one of their words.
 */
class GetConversationDefaultsUseCase(
    private val wordRepository: IWordRepository,
) : UseCase<Unit, ConversationDefaults> {
    override suspend fun invoke(params: Unit): Try<ConversationDefaults> =
        wordRepository.getAllWordsAsync().map { words ->
            val learned = words.groupingBy { it.targetLanguage }.eachCount()
                .filterKeys { it in CONVERSATION_LANGUAGES }
                .entries.sortedByDescending { it.value }
                .map { it.key }
            val languages = learned.ifEmpty { CONVERSATION_LANGUAGES.sortedBy { it.ordinal } }
            val natives = words.groupingBy { it.sourceLanguage }.eachCount()
                .entries.sortedByDescending { it.value }
                .map { it.key }
            ConversationDefaults(
                languages = languages,
                selected = languages.first(),
                nativeLanguages = natives,
            )
        }
}

data class SaveRecapWordsParams(val words: List<RecapWord>, val languages: LanguagePair)

/** Adds recap words to the collection through the normal add path (duplicates are skipped). */
class SaveRecapWordsUseCase(
    private val addWords: AddWordsUseCase,
) : UseCase<SaveRecapWordsParams, Int> {
    override suspend fun invoke(params: SaveRecapWordsParams): Try<Int> {
        val drafts = params.words.mapNotNull { WordDraft.of(it.term, it.translation).getOrNull() }
        val command = AddWordsCommand(drafts, params.languages, tagIds = emptySet(), origin = WordOrigin.AiSuggestion)
        return addWords(command).map { it.added }
    }
}

/** Whether the speech model and the partner's voice for one language are on the device. */
data class ConversationModels(val speechReady: Boolean, val voiceReady: Boolean) {
    val ready: Boolean get() = speechReady && voiceReady
}

class CheckConversationModelsUseCase(
    private val speech: ISpeechRepository,
    private val tts: ITtsRepository,
) : UseCase<String, ConversationModels> {
    override suspend fun invoke(params: String): Try<ConversationModels> = Try {
        // A language without a voice is shown as text only, so it never blocks the start.
        val voiceReady = !tts.isLanguageSupported(params) || tts.isModelDownloaded(params).getOrThrow()
        ConversationModels(speechReady = speech.isModelReady(), voiceReady = voiceReady)
    }
}

/** Downloads whatever of the speech model and the voice for [params] is missing; one 0..1 progress. */
class DownloadConversationModelsUseCase(
    private val speech: ISpeechRepository,
    private val tts: ITtsRepository,
) : FlowUseCase<String, Float> {
    override fun invoke(params: String): Flow<Float> = flow {
        val speechNeeded = !speech.isModelReady()
        val voiceNeeded = tts.isLanguageSupported(params) && tts.isModelDownloaded(params).getOrNull() != true
        // The speech model is ~360 MB, a voice ~60 MB.
        val speechShare = when {
            speechNeeded && voiceNeeded -> SPEECH_SHARE
            speechNeeded -> 1f
            else -> 0f
        }
        if (speechNeeded) emitAll(speech.downloadModel().map { it * speechShare })
        if (voiceNeeded) emitAll(tts.downloadModel(params).map { speechShare + it * (1f - speechShare) })
        emit(1f)
    }

    private companion object {
        const val SPEECH_SHARE = 0.85f
    }
}

class PrepareSpeechUseCase(private val speech: ISpeechRepository) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = speech.prepare()
}

class ListenForUtteranceUseCase(private val speech: ISpeechRepository) : FlowUseCase<String, SpeechEvent> {
    override fun invoke(params: String): Flow<SpeechEvent> = speech.listen(params)
}

class ReleaseSpeechUseCase(private val speech: ISpeechRepository) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = Try.success(speech.release())
}

class GetPartnerMemoryUseCase(private val repository: IConversationRepository) : UseCase<Language, PartnerMemory> {
    override suspend fun invoke(params: Language): Try<PartnerMemory> = repository.memory(params)
}

/** One thing to forget: a fact, a mistake pattern, or both. */
data class ForgetParams(val language: Language, val fact: String? = null, val pattern: String? = null)

class ForgetPartnerMemoryUseCase(
    private val repository: IConversationRepository,
) : UseCase<ForgetParams, PartnerMemory> {
    override suspend fun invoke(params: ForgetParams): Try<PartnerMemory> =
        repository.forget(params.language, params.fact, params.pattern)
}

class ClearPartnerMemoryUseCase(private val repository: IConversationRepository) : UseCase<Language, Unit> {
    override suspend fun invoke(params: Language): Try<Unit> = repository.clearMemory(params)
}
