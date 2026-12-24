package domain.conversation.repository

import core.common.Try
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.OpenConversation
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.SpeechEvent
import kotlinx.coroutines.flow.Flow
import utils.Language

interface IConversationRepository {
    /**
     * Idempotent on [clientSessionId]: a retry returns the same session, paid for once. Fails with a 410
     * server error when that session has ended meanwhile.
     */
    suspend fun start(clientSessionId: String, setup: ConversationSetup): Try<ConversationStart>

    /** The conversation the learner left open and can still continue, or null. */
    suspend fun current(): Try<OpenConversation?>

    /**
     * Idempotent on [clientTurnId]. Fails with a 410 server error once the session has ended, and
     * with ConversationBlockUsedUp when the paid turns are used up: resend with [extendBlock] to buy the next block.
     */
    suspend fun sendTurn(sessionId: Long, clientTurnId: String, text: String, extendBlock: Boolean): Try<PartnerReply>

    /**
     * Ends the session; the recap is null when switched off or nothing was said. Safe to repeat after a
     * failure: an ended session answers with the same recap.
     */
    suspend fun end(sessionId: Long): Try<ConversationRecap?>

    suspend fun memory(language: Language): Try<PartnerMemory>

    /** Erases one remembered fact and/or mistake pattern; returns what is left. */
    suspend fun forget(language: Language, fact: String?, pattern: String?): Try<PartnerMemory>

    /** Erases everything remembered for [language]. */
    suspend fun clearMemory(language: Language): Try<Unit>
}

/** On-device speech-to-text: microphone, voice detection and the Whisper model. */
interface ISpeechRepository {
    suspend fun isModelReady(): Boolean

    /** Downloads the speech model; emits progress 0..1 and completes when it is on disk. */
    fun downloadModel(): Flow<Float>

    /** Loads the model into memory. Slow the first time, then a no-op. */
    suspend fun prepare(): Try<Unit>

    /** Captures one utterance in [languageCode]; ends with [SpeechEvent.Heard] or [SpeechEvent.Silence]. */
    fun listen(languageCode: String): Flow<SpeechEvent>

    /** Frees the model's memory. */
    suspend fun release()
}
