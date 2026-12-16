package data.conversation

import core.common.Try
import core.common.map
import data.conversation.remote.ConversationOptionsDto
import data.conversation.remote.ConversationTurnRequest
import data.conversation.remote.CorrectionDto
import data.conversation.remote.IConversationRemoteDataSource
import data.conversation.remote.PartnerReplyDto
import data.conversation.remote.StartConversationRequest
import domain.conversation.model.ConversationCorrection
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationSetup
import domain.conversation.model.ConversationStart
import domain.conversation.model.PartnerReply
import domain.conversation.model.RecapWord
import domain.conversation.repository.IConversationRepository

/** Online only: a conversation needs the model on the server, so nothing is stored locally. */
class ConversationRepositoryImpl(
    private val remote: IConversationRemoteDataSource,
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
        ).map { ConversationStart(it.sessionId, it.opening.toDomain(), it.focusWords) }

    override suspend fun sendTurn(sessionId: Long, clientTurnId: String, text: String): Try<PartnerReply> =
        remote.turn(sessionId, ConversationTurnRequest(clientTurnId, text)).map { it.toDomain() }

    override suspend fun end(sessionId: Long): Try<ConversationRecap?> =
        remote.end(sessionId).map { response ->
            response.recap?.let { recap ->
                ConversationRecap(
                    summary = recap.summary,
                    mistakes = recap.mistakes.map { it.toDomain() },
                    newWords = recap.newWords.map { RecapWord(it.term, it.translation) },
                )
            }
        }
}

private fun PartnerReplyDto.toDomain() = PartnerReply(reply, correction?.toDomain())

private fun CorrectionDto.toDomain() = ConversationCorrection(original, corrected, note)
