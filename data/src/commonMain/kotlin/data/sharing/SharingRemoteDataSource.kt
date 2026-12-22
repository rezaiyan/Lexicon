package data.sharing

import core.common.Try
import core.common.map
import data.core.network.client.ApiClient
import kotlinx.serialization.Serializable

@Serializable
data class RemoteShareLink(val url: String, val wordCount: Int)

@Serializable
data class RemoteSharedList(val name: String, val words: List<RemoteSharedWord> = emptyList())

@Serializable
data class RemoteSharedWord(
    val originalWord: String,
    val translation: String,
    /** The learner's own language, as on a word. */
    val sourceLanguage: String,
    /** The language being learned: [originalWord] is written in it. */
    val targetLanguage: String,
)

@Serializable
data class RemoteInviteOverview(
    val enabled: Boolean = false,
    val url: String? = null,
    val credits: Int = 0,
    val joined: Int = 0,
    val rewarded: Int = 0,
    val remaining: Int = 0,
)

@Serializable
data class AcceptInvitePayload(val code: String)

@Serializable
data class RemoteAcceptInvite(val accepted: Boolean = false)

interface ISharingRemoteDataSource {
    suspend fun tagLink(tagId: Long): Try<RemoteShareLink?>
    suspend fun shareTag(tagId: Long): Try<RemoteShareLink>
    suspend fun stopSharingTag(tagId: Long): Try<Unit>
    suspend fun sharedList(token: String): Try<RemoteSharedList>
    suspend fun invites(): Try<RemoteInviteOverview>
    suspend fun acceptInvite(code: String): Try<Boolean>
}

class SharingRemoteDataSource(private val apiClient: ApiClient) : ISharingRemoteDataSource {

    override suspend fun tagLink(tagId: Long): Try<RemoteShareLink?> =
        apiClient.get<RemoteShareLink>("/tags/$tagId/share")

    override suspend fun shareTag(tagId: Long): Try<RemoteShareLink> =
        apiClient.postNotNull("/tags/$tagId/share")

    override suspend fun stopSharingTag(tagId: Long): Try<Unit> = apiClient.delete("/tags/$tagId/share")

    override suspend fun sharedList(token: String): Try<RemoteSharedList> =
        apiClient.getNotNull("/shared-lists/$token")

    override suspend fun invites(): Try<RemoteInviteOverview> = apiClient.getNotNull("/invites")

    override suspend fun acceptInvite(code: String): Try<Boolean> =
        apiClient.postNotNull<RemoteAcceptInvite>("/invites/accept", AcceptInvitePayload(code)).map { it.accepted }
}
