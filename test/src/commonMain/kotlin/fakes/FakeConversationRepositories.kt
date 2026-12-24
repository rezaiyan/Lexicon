package fakes

import core.common.Try
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.OpenConversation
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.SpeechEvent
import domain.conversation.repository.IConversationRepository
import domain.conversation.repository.ISpeechRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import utils.Language

class FakeConversationRepository : IConversationRepository {
    var startResult: Try<ConversationStart> =
        Try.success(ConversationStart(sessionId = 1L, opening = PartnerReply("Hallo!"), focusWords = emptyList()))

    /** Answers for successive starts; once empty, every start gets [startResult]. */
    val startResults = ArrayDeque<Try<ConversationStart>>()

    /** While set, start() hangs until it completes, like a server still working on the opening. */
    var startGate: CompletableDeferred<Unit>? = null

    /** Answers for successive turns; once empty, every turn gets "Okay.". */
    val turnResults = ArrayDeque<Try<PartnerReply>>()
    var endResult: Try<ConversationRecap?> = Try.success(null)

    /** What the server still has open from an earlier visit. */
    var open: OpenConversation? = null

    /** While set, sendTurn() hangs until it completes, like a server still thinking. */
    var turnGate: CompletableDeferred<Unit>? = null

    val starts = mutableListOf<ConversationSetup>()

    /** The clientSessionId of each of [starts]. */
    val startIds = mutableListOf<String>()

    /** (clientTurnId, text) of every turn sent, retries included. */
    val turns = mutableListOf<Pair<String, String>>()

    /** The clientTurnIds sent with extendBlock. */
    val extended = mutableListOf<String>()
    val ended = mutableListOf<Long>()

    override suspend fun start(clientSessionId: String, setup: ConversationSetup): Try<ConversationStart> {
        starts += setup
        startIds += clientSessionId
        startGate?.await()
        return startResults.removeFirstOrNull() ?: startResult
    }

    override suspend fun current(): Try<OpenConversation?> = Try.success(open)

    override suspend fun sendTurn(
        sessionId: Long,
        clientTurnId: String,
        text: String,
        extendBlock: Boolean,
    ): Try<PartnerReply> {
        turns += clientTurnId to text
        if (extendBlock) extended += clientTurnId
        turnGate?.await()
        return turnResults.removeFirstOrNull() ?: Try.success(PartnerReply("Okay."))
    }

    override suspend fun end(sessionId: Long): Try<ConversationRecap?> {
        ended += sessionId
        return endResult
    }

    var memory = PartnerMemory()

    override suspend fun memory(language: Language): Try<PartnerMemory> = Try.success(memory)

    override suspend fun forget(language: Language, fact: String?, pattern: String?): Try<PartnerMemory> {
        memory = memory.copy(
            facts = memory.facts.filterNot { it == fact },
            mistakes = memory.mistakes.filterNot { it.pattern == pattern },
        )
        return Try.success(memory)
    }

    override suspend fun clearMemory(language: Language): Try<Unit> {
        memory = PartnerMemory()
        return Try.success(Unit)
    }
}

class FakeSpeechRepository : ISpeechRepository {
    var modelReady = true
    var prepareResult: Try<Unit> = Try.success(Unit)

    /** What each listen() reports, in order; with none left, listen waits like a quiet open mic. */
    val utterances = ArrayDeque<List<SpeechEvent>>()
    var released = 0
    var prepared = 0

    /** The next listen() fails, like a microphone taken by a phone call. */
    var micFails = false

    fun say(text: String) {
        utterances += listOf(SpeechEvent.Listening, SpeechEvent.Hearing(), SpeechEvent.Transcribing, SpeechEvent.Heard(text))
    }

    override suspend fun isModelReady(): Boolean = modelReady

    override fun downloadModel(): Flow<Float> = flowOf(0.5f, 1f).also { modelReady = true }

    override suspend fun prepare(): Try<Unit> = prepareResult.also { prepared++ }

    override fun listen(languageCode: String): Flow<SpeechEvent> = flow {
        if (micFails) {
            micFails = false
            error("Microphone went silent")
        }
        val events = utterances.removeFirstOrNull()
        if (events == null) {
            emit(SpeechEvent.Listening)
            awaitCancellation()
        }
        events.forEach { emit(it) }
    }

    override suspend fun release() {
        released++
    }
}
