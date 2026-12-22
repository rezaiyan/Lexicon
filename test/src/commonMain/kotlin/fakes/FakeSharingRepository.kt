package fakes

import core.common.Try
import domain.sharing.model.InviteOverview
import domain.sharing.model.ShareLink
import domain.sharing.model.SharedList
import domain.sharing.repository.ISharingRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSharingRepository : ISharingRepository {
    /** Links of shared tags, by tag id. */
    val links = mutableMapOf<Long, ShareLink>()
    val lists = mutableMapOf<String, SharedList>()
    var overview: InviteOverview? = null
    var acceptsInvites = true

    /** When set, every call fails with it. */
    var failure: Throwable? = null

    override val pendingInvite = MutableStateFlow<String?>(null)

    private fun <T> answer(block: () -> T): Try<T> = failure?.let { Try.failure(it) } ?: Try { block() }

    override suspend fun tagLink(tagId: Long): Try<ShareLink?> = answer { links[tagId] }
    override suspend fun shareTag(tagId: Long): Try<ShareLink> =
        answer { links.getOrPut(tagId) { ShareLink("https://lexicon.test/l/$tagId", wordCount = 3) } }

    override suspend fun stopSharingTag(tagId: Long): Try<Unit> = answer { links.remove(tagId) }
    override suspend fun openList(token: String): Try<SharedList> = answer { lists.getValue(token) }
    override suspend fun invites(): Try<InviteOverview?> = answer { overview }

    override fun rememberInvite(code: String) {
        pendingInvite.value = code
    }

    override suspend fun acceptPendingInvite(): Try<Boolean> = answer {
        pendingInvite.value = null
        acceptsInvites
    }
}
