package data.conversation

import core.common.Try
import core.common.map
import data.conversation.remote.ConversationOptionsDto
import data.conversation.remote.ConversationTurnRequest
import data.conversation.remote.CorrectionDto
import data.conversation.remote.ForgetMemoryRequest
import data.conversation.remote.LearnerMemoryDto
import data.conversation.remote.IConversationRemoteDataSource
import data.conversation.remote.OpenConversationDto
import data.conversation.remote.PartnerReplyDto
import data.conversation.remote.StartConversationRequest
import domain.conversation.model.ConversationCorrection
import domain.conversation.model.ConversationLevel
import domain.conversation.model.ConversationOptions
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationScenario
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.OpenConversation
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.PastTurn
import domain.conversation.model.RecapWord
import domain.conversation.model.RememberedMistake
import domain.conversation.repository.IConversationRepository
import domain.credits.ICreditsRepository
import utils.Language

/**
 * Online only: a conversation needs the model on the server, so nothing is stored locally.
 * Starting and extending spend credits and ending may refund them, so they refresh the balance.
 */
class ConversationRepositoryImpl(
    private val remote: IConversationRemoteDataSource,
    private val credits: ICreditsRepository,
) : IConversationRepository {

    override suspend fun start(clientSessionId: String, setup: ConversationSetup): Try<ConversationStart> =
        remote.start(
            StartConversationRequest(
                clientSessionId = clientSessionId,
                language = setup.language.code,
                nativeLanguage = setup.nativeLanguage.code,
                level = setup.level.name,
                scenario = setup.scenario.wire,
                options = ConversationOptionsDto(
                    corrections = setup.options.corrections,
                    dueWords = setup.options.dueWords,
                    recap = setup.options.recap,
                ),
            ),
        ).map { ConversationStart(it.sessionId, it.opening.toDomain(), it.focusWords, it.turnsLeft) }
            .also { credits.invalidate() }

    override suspend fun current(): Try<OpenConversation?> = remote.current().map { it.conversation?.toDomain() }

    override suspend fun sendTurn(
        sessionId: Long,
        clientTurnId: String,
        text: String,
        extendBlock: Boolean,
    ): Try<PartnerReply> =
        remote.turn(sessionId, ConversationTurnRequest(clientTurnId, text, extendBlock)).map { it.toDomain() }
            .also { if (extendBlock) credits.invalidate() }

    override suspend fun end(sessionId: Long): Try<ConversationRecap?> =
        remote.end(sessionId).map { response ->
            response.recap?.let { recap ->
                ConversationRecap(
                    summary = recap.summary,
                    mistakes = recap.mistakes.map { it.toDomain() },
                    newWords = recap.newWords.map { RecapWord(it.term, it.translation) },
                )
            }
        }.also { credits.invalidate() }

    override suspend fun memory(language: Language): Try<PartnerMemory> =
        remote.memory(language.code).map { it.toDomain() }

    override suspend fun forget(language: Language, fact: String?, pattern: String?): Try<PartnerMemory> =
        remote.forget(ForgetMemoryRequest(language.code, fact, pattern)).map { it.toDomain() }

    override suspend fun clearMemory(language: Language): Try<Unit> = remote.clearMemory(language.code)
}

private fun LearnerMemoryDto.toDomain() = PartnerMemory(
    level = ConversationLevel.entries.firstOrNull { it.name == level },
    facts = facts,
    mistakes = patterns.map { RememberedMistake(it.pattern, it.example, it.count) },
    nextFocus = nextFocus,
    sessions = sessions,
    firstConversationFree = firstConversationFree,
)

/** Null when this app version doesn't know the conversation's languages. */
private fun OpenConversationDto.toDomain(): OpenConversation? {
    val spoken = Language.entries.firstOrNull { it.code == language } ?: return null
    return OpenConversation(
        sessionId = sessionId,
        setup = ConversationSetup(
            language = spoken,
            nativeLanguage = Language.entries.firstOrNull { it.code == nativeLanguage } ?: return null,
            level = ConversationLevel.entries.firstOrNull { it.name == level } ?: ConversationLevel.B1,
            scenario = ConversationScenario.entries.firstOrNull { it.wire == scenario }
                ?: ConversationScenario.FreeTalk,
            options = ConversationOptions(options.corrections, options.dueWords, options.recap),
        ),
        opening = opening,
        turns = turns.map { PastTurn(it.text, PartnerReply(it.reply, it.correction?.toDomain())) },
        focusWords = focusWords,
        turnsLeft = turnsLeft,
    )
}

private fun PartnerReplyDto.toDomain() = PartnerReply(reply, correction?.toDomain(), turnsLeft)

private fun CorrectionDto.toDomain() = ConversationCorrection(original, corrected, note)
