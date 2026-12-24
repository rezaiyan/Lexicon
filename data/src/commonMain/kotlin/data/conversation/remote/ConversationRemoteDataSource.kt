package data.conversation.remote

import core.common.Try
import core.common.doOnFailure
import data.core.network.client.ApiClient
import expects.logNetwork
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable

@Serializable
data class ConversationOptionsDto(
    val corrections: Boolean,
    val dueWords: Boolean,
    val recap: Boolean,
)

@Serializable
data class StartConversationRequest(
    val clientSessionId: String,
    val language: String,
    val nativeLanguage: String,
    val level: String,
    val scenario: String,
    val options: ConversationOptionsDto,
)

@Serializable
data class ConversationTurnRequest(val clientTurnId: String, val text: String, val extendBlock: Boolean = false)

@Serializable
data class CorrectionDto(val original: String, val corrected: String, val note: String = "")

@Serializable
data class PartnerReplyDto(val reply: String, val correction: CorrectionDto? = null, val turnsLeft: Int? = null)

@Serializable
data class StartConversationResponse(
    val sessionId: Long,
    val opening: PartnerReplyDto,
    val focusWords: List<String> = emptyList(),
    val turnsLeft: Int? = null,
)

@Serializable
data class PastTurnDto(val text: String, val reply: String, val correction: CorrectionDto? = null)

@Serializable
data class OpenConversationDto(
    val sessionId: Long,
    val language: String,
    val nativeLanguage: String,
    val level: String,
    val scenario: String,
    val options: ConversationOptionsDto,
    val opening: String,
    val focusWords: List<String> = emptyList(),
    val turnsLeft: Int? = null,
    val turns: List<PastTurnDto> = emptyList(),
)

@Serializable
data class CurrentConversationResponse(val conversation: OpenConversationDto? = null)

@Serializable
data class RecapWordDto(val term: String, val translation: String)

@Serializable
data class RecapDto(
    val summary: String,
    val mistakes: List<CorrectionDto> = emptyList(),
    val newWords: List<RecapWordDto> = emptyList(),
)

@Serializable
data class EndConversationResponse(val recap: RecapDto? = null)

@Serializable
data class MistakePatternDto(val pattern: String, val example: String = "", val count: Int = 0)

@Serializable
data class LearnerMemoryDto(
    val language: String,
    val level: String? = null,
    val facts: List<String> = emptyList(),
    val patterns: List<MistakePatternDto> = emptyList(),
    val nextFocus: String? = null,
    val sessions: Int = 0,
    val firstConversationFree: Boolean = false,
)

@Serializable
data class ForgetMemoryRequest(val language: String, val fact: String? = null, val pattern: String? = null)

interface IConversationRemoteDataSource {
    suspend fun start(request: StartConversationRequest): Try<StartConversationResponse>
    suspend fun current(): Try<CurrentConversationResponse>
    suspend fun turn(sessionId: Long, request: ConversationTurnRequest): Try<PartnerReplyDto>
    suspend fun end(sessionId: Long): Try<EndConversationResponse>
    suspend fun memory(language: String): Try<LearnerMemoryDto>
    suspend fun forget(request: ForgetMemoryRequest): Try<LearnerMemoryDto>
    suspend fun clearMemory(language: String): Try<Unit>
}

class ConversationRemoteDataSource(
    private val apiClient: ApiClient,
) : IConversationRemoteDataSource {

    override suspend fun start(request: StartConversationRequest): Try<StartConversationResponse> =
        apiClient.postNotNull<StartConversationResponse>("/conversations", body = request)
            .doOnFailure { logNetwork(TAG, "Start failed: ${it.message}") }

    override suspend fun current(): Try<CurrentConversationResponse> =
        apiClient.getNotNull<CurrentConversationResponse>("/conversations/current")
            .doOnFailure { logNetwork(TAG, "Current failed: ${it.message}") }

    override suspend fun turn(sessionId: Long, request: ConversationTurnRequest): Try<PartnerReplyDto> =
        apiClient.postNotNull<PartnerReplyDto>("/conversations/$sessionId/turns", body = request)
            .doOnFailure { logNetwork(TAG, "Turn failed: ${it.message}") }

    override suspend fun end(sessionId: Long): Try<EndConversationResponse> =
        apiClient.postNotNull<EndConversationResponse>("/conversations/$sessionId/end", body = null)
            .doOnFailure { logNetwork(TAG, "End failed: ${it.message}") }

    override suspend fun memory(language: String): Try<LearnerMemoryDto> =
        apiClient.getNotNull<LearnerMemoryDto>("/conversations/memory") { parameter("language", language) }
            .doOnFailure { logNetwork(TAG, "Memory failed: ${it.message}") }

    override suspend fun forget(request: ForgetMemoryRequest): Try<LearnerMemoryDto> =
        apiClient.postNotNull<LearnerMemoryDto>("/conversations/memory/forget", body = request)
            .doOnFailure { logNetwork(TAG, "Forget failed: ${it.message}") }

    override suspend fun clearMemory(language: String): Try<Unit> =
        apiClient.delete("/conversations/memory") { parameter("language", language) }
            .doOnFailure { logNetwork(TAG, "Clear memory failed: ${it.message}") }

    private companion object {
        const val TAG = "ConversationRemote"
    }
}
