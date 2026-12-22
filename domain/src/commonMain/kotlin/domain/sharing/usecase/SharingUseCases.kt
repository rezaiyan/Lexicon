package domain.sharing.usecase

import core.common.FlowUseCase
import core.common.Try
import core.common.UseCase
import core.common.fold
import core.common.getOrNull
import domain.sharing.model.InviteOverview
import domain.sharing.model.ShareLink
import domain.sharing.model.SharedList
import domain.sharing.repository.ISharingRepository
import domain.word.add.model.AddWordsCommand
import domain.word.add.model.AddWordsOutcome
import domain.word.add.model.WordDraft
import domain.word.add.model.WordOrigin
import domain.word.add.usecase.AddWordsUseCase
import kotlinx.coroutines.flow.Flow

class GetTagLinkUseCase(private val repository: ISharingRepository) : UseCase<Long, ShareLink?> {
    override suspend fun invoke(params: Long): Try<ShareLink?> = repository.tagLink(params)
}

class ShareTagUseCase(private val repository: ISharingRepository) : UseCase<Long, ShareLink> {
    override suspend fun invoke(params: Long): Try<ShareLink> = repository.shareTag(params)
}

class StopSharingTagUseCase(private val repository: ISharingRepository) : UseCase<Long, Unit> {
    override suspend fun invoke(params: Long): Try<Unit> = repository.stopSharingTag(params)
}

class OpenSharedListUseCase(private val repository: ISharingRepository) : UseCase<String, SharedList> {
    override suspend fun invoke(params: String): Try<SharedList> = repository.openList(params)
}

/**
 * Adds a shared list under a tag with its name. A list can mix languages, so each pair is added on its own.
 * Words the learner has, and ones this app can't store, are skipped.
 */
class AddSharedListUseCase(private val addWords: AddWordsUseCase) : UseCase<SharedList, AddWordsOutcome> {
    override suspend fun invoke(params: SharedList): Try<AddWordsOutcome> {
        var total = AddWordsOutcome(added = 0, duplicates = 0)
        params.words.groupBy { it.languages }.forEach { (languages, words) ->
            if (languages == null) return@forEach
            val drafts = words.mapNotNull {
                WordDraft.of(it.term, it.translation, tags = listOf(params.name)).getOrNull()
            }
            if (drafts.isEmpty()) return@forEach
            addWords(AddWordsCommand(drafts, languages, tagIds = emptySet(), WordOrigin.SharedList)).fold(
                onSuccess = { total = AddWordsOutcome(total.added + it.added, total.duplicates + it.duplicates) },
                onFailure = { return Try.failure(it) },
            )
        }
        return Try.success(total)
    }
}

class GetInvitesUseCase(private val repository: ISharingRepository) : UseCase<Unit, InviteOverview?> {
    override suspend fun invoke(params: Unit): Try<InviteOverview?> = repository.invites()
}

class ObservePendingInviteUseCase(private val repository: ISharingRepository) : FlowUseCase<Unit, String?> {
    override fun invoke(params: Unit): Flow<String?> = repository.pendingInvite
}

class AcceptPendingInviteUseCase(private val repository: ISharingRepository) : UseCase<Unit, Boolean> {
    override suspend fun invoke(params: Unit): Try<Boolean> = repository.acceptPendingInvite()
}
