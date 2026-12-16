package data.conversation.remote

import core.common.Try
import core.common.doOnFailure
import data.core.network.client.ApiClient
import expects.logNetwork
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
data class ConversationTurnRequest(val clientTurnId: String, val text: String)

@Serializable
data class CorrectionDto(val original: String, val corrected: String, val note: String = "")

@Serializable
data class PartnerReplyDto(val reply: String, val correction: CorrectionDto? = null)

@Serializable
data class StartConversationResponse(
    val sessionId: Long,
    val opening: PartnerReplyDto,
    val focusWords: List<String> = emptyList(),
)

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

interface IConversationRemoteDataSource {
    suspend fun start(request: StartConversationRequest): Try<StartConversationResponse>
    suspend fun turn(sessionId: Long, request: ConversationTurnRequest): Try<PartnerReplyDto>
    suspend fun end(sessionId: Long): Try<EndConversationResponse>
}

class ConversationRemoteDataSource(
    private val apiClient: ApiClient,
) : IConversationRemoteDataSource {

    override suspend fun start(request: StartConversationRequest): Try<StartConversationResponse> =
        apiClient.postNotNull<StartConversationResponse>("/conversations", body = request)
            .doOnFailure { logNetwork(TAG, "Start failed: ${it.message}") }

    override suspend fun turn(sessionId: Long, request: ConversationTurnRequest): Try<PartnerReplyDto> =
        apiClient.postNotNull<PartnerReplyDto>("/conversations/$sessionId/turns", body = request)
            .doOnFailure { logNetwork(TAG, "Turn failed: ${it.message}") }

    override suspend fun end(sessionId: Long): Try<EndConversationResponse> =
        apiClient.postNotNull<EndConversationResponse>("/conversations/$sessionId/end", body = null)
            .doOnFailure { logNetwork(TAG, "End failed: ${it.message}") }

    private companion object {
        const val TAG = "ConversationRemote"
    }
}
