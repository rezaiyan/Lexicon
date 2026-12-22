package data.sharing

import core.common.Try
import core.common.map
import core.common.onSuccess
import domain.sharing.model.InviteOverview
import domain.sharing.model.ShareLink
import domain.sharing.model.SharedList
import domain.sharing.model.SharedWord
import domain.sharing.repository.ISharingRepository
import domain.word.add.model.LanguagePair
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import utils.Language

class SharingRepositoryImpl(private val remote: ISharingRemoteDataSource) : ISharingRepository {

    // shortcut: in memory, so a code is lost when the app is closed before sign-in; the link still works
    private val _pendingInvite = MutableStateFlow<String?>(null)
    override val pendingInvite: StateFlow<String?> = _pendingInvite.asStateFlow()

    override suspend fun tagLink(tagId: Long): Try<ShareLink?> = remote.tagLink(tagId).map { it?.toDomain() }

    override suspend fun shareTag(tagId: Long): Try<ShareLink> = remote.shareTag(tagId).map { it.toDomain() }

    override suspend fun stopSharingTag(tagId: Long): Try<Unit> = remote.stopSharingTag(tagId)

    override suspend fun openList(token: String): Try<SharedList> = remote.sharedList(token).map { it.toDomain() }

    override suspend fun invites(): Try<InviteOverview?> = remote.invites().map { it.toDomain() }

    override fun rememberInvite(code: String) {
        _pendingInvite.value = code
    }

    override suspend fun acceptPendingInvite(): Try<Boolean> {
        val code = _pendingInvite.value ?: return Try.success(false)
        // Kept when the call fails, so the next start of the app shell tries again
        return remote.acceptInvite(code).onSuccess { _pendingInvite.compareAndSet(code, null) }
    }
}

private fun RemoteShareLink.toDomain() = ShareLink(url, wordCount)

private fun RemoteSharedList.toDomain() = SharedList(name, words.map { it.toDomain() })

private fun RemoteSharedWord.toDomain(): SharedWord {
    val learning = Language.entries.find { it.code == targetLanguage }
    val native = Language.entries.find { it.code == sourceLanguage }
    return SharedWord(
        term = originalWord,
        translation = translation,
        languages = if (learning != null && native != null) LanguagePair.orNull(learning, native) else null,
    )
}

private fun RemoteInviteOverview.toDomain(): InviteOverview? =
    url?.takeIf { enabled }?.let { InviteOverview(it, credits, joined, rewarded, remaining) }
