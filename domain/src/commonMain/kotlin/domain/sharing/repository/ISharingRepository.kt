package domain.sharing.repository

import core.common.Try
import domain.sharing.model.InviteOverview
import domain.sharing.model.ShareLink
import domain.sharing.model.SharedList
import kotlinx.coroutines.flow.StateFlow

interface ISharingRepository {
    /** The tag's link, or null when it isn't shared. */
    suspend fun tagLink(tagId: Long): Try<ShareLink?>

    /** Shares the tag's current words; a tag that is shared already keeps its link. */
    suspend fun shareTag(tagId: Long): Try<ShareLink>
    suspend fun stopSharingTag(tagId: Long): Try<Unit>

    /** Fails with [core.error.DomainError.Data.NotFound] when the link was stopped or never existed. */
    suspend fun openList(token: String): Try<SharedList>

    /** Null when invites are switched off. */
    suspend fun invites(): Try<InviteOverview?>

    /** Code of the invite link the app was opened with, until it was handed in. */
    val pendingInvite: StateFlow<String?>
    fun rememberInvite(code: String)

    /** Hands in the pending code; true when this account counts as the friend's. */
    suspend fun acceptPendingInvite(): Try<Boolean>
}
