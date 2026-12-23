package domain.support.usecase

import core.common.FlowUseCase
import core.common.Try
import core.common.UseCase
import core.common.flatMap
import core.error.DomainError
import domain.support.model.MAX_SUPPORT_MESSAGE_LENGTH
import domain.support.model.SupportMessage
import domain.support.model.SupportUnread
import domain.support.repository.ISupportRepository
import kotlinx.coroutines.flow.Flow

class ObserveSupportMessagesUseCase(
    private val repository: ISupportRepository,
) : FlowUseCase<Unit, List<SupportMessage>> {
    override fun invoke(params: Unit): Flow<List<SupportMessage>> = repository.observeMessages()
}

class RefreshSupportMessagesUseCase(
    private val repository: ISupportRepository,
) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = repository.refresh()
}

/** Sends a trimmed message; blank text is rejected, overlong text is cut to the backend limit. */
class SendSupportMessageUseCase(
    private val repository: ISupportRepository,
) : UseCase<String, Unit> {
    override suspend fun invoke(params: String): Try<Unit> {
        val body = params.trim()
        if (body.isEmpty()) return Try.failure(DomainError.Validation.BlankField("message"))
        return repository.send(body.take(MAX_SUPPORT_MESSAGE_LENGTH))
    }
}

class RetrySupportMessageUseCase(
    private val repository: ISupportRepository,
) : UseCase<String, Unit> {
    override suspend fun invoke(params: String): Try<Unit> = repository.retry(params)
}

class ObserveSupportUnreadUseCase(
    private val repository: ISupportRepository,
) : FlowUseCase<Unit, SupportUnread> {
    override fun invoke(params: Unit): Flow<SupportUnread> = repository.observeUnread()
}

class MarkSupportReadUseCase(
    private val repository: ISupportRepository,
) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = repository.markRead()
}

class MarkSupportSeenInSettingsUseCase(
    private val repository: ISupportRepository,
) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = repository.markSeenInSettings()
}

/**
 * Background pull of new replies (app resume, reply push). Skipped for users who never wrote to
 * support, so the common case costs no request.
 */
class SyncSupportRepliesUseCase(
    private val repository: ISupportRepository,
) : UseCase<Unit, Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> =
        repository.hasConversation().flatMap { has -> if (has) repository.refresh() else Try.success(Unit) }
}

/** What kind of AI text the learner reports. The label is for the support team, so it isn't translated. */
enum class AiAnswerKind(val label: String) {
    PartnerReply("Partner reply"),
    PartnerCorrection("Partner correction"),
    ConversationRecap("Conversation recap"),
    WordList("Word list"),
    Word("Word"),
}

data class AiReport(val kind: AiAnswerKind, val text: String)

/** Sends a bad AI answer to support as a message, so the learner sees it, and our reply, in the support chat. */
class ReportAiAnswerUseCase(
    private val sendMessage: SendSupportMessageUseCase,
) : UseCase<AiReport, Unit> {
    override suspend fun invoke(params: AiReport): Try<Unit> {
        if (params.text.isBlank()) return Try.failure(DomainError.Validation.BlankField("text"))
        return sendMessage("[Report] ${params.kind.label}\n\n${params.text.trim()}")
    }
}
