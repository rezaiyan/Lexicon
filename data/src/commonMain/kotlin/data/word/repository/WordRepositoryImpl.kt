package data.word.repository

import core.common.Try
import core.common.flatMap
import core.common.fold
import core.common.getOrThrow
import core.common.map
import core.common.onSuccess
import data.settings.local.ISettingsLocalDataSource
import data.word.local.IWordLocalDataSource
import data.word.mapper.toDomain
import data.word.remote.model.RemoteWord
import data.word.sync.IWordConflictResolver
import data.word.sync.IWordRemoteSyncHandler
import domain.auth.session.ISessionManager
import domain.word.add.model.AddWordsOutcome
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import domain.word.model.Word
import domain.word.repository.DeleteWordsProgress
import domain.word.repository.IWordRepository
import domain.word.repository.UpdateWordsLanguagesProgress
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class WordRepositoryImpl(
    private val localDataSource: IWordLocalDataSource,
    private val remoteSyncHandler: IWordRemoteSyncHandler,
    private val conflictResolver: IWordConflictResolver,
    private val sessionManager: ISessionManager,
    private val settingsLocalDataSource: ISettingsLocalDataSource,
    private val scope: CoroutineScope,
) : IWordRepository {

    private val uploadMutex = Mutex()

    companion object {
        private const val SYNC_FRESH_THRESHOLD_MS = 30_000L

        // The server compares its own clock with this device's last-sync time. Asking from a bit
        // earlier keeps a fast device clock from skipping changes; re-pulled words just overwrite.
        private const val SYNC_CLOCK_SKEW_MS = 10 * 60_000L
        private const val FIRST_SYNC_WAIT_MS = 4_000L
    }

    override suspend fun getAllWordsAsync(): Try<List<Word>> {
        return Try { localDataSource.getAllWordsAsync() }
    }

    override fun getAllWords(): Flow<List<Word>> {
        return localDataSource.getAllWords()
    }

    override fun getDueCards(): Flow<List<Word>> {
        return localDataSource.getDueCards()
    }

    override fun getDueCardsByTag(tagId: Long): Flow<List<Word>> {
        return localDataSource.getDueCardsByTag(tagId)
    }

    override fun getWordsByStage(stage: LearningStage): Flow<List<Word>> {
        return localDataSource.getWordsByStage(stage)
    }

    override suspend fun addWords(words: List<Word>): Try<AddWordsOutcome> {
        if (words.isEmpty()) return Try.success(AddWordsOutcome(added = 0, duplicates = 0))
        return Try { localDataSource.addNewWords(words) }
            .onSuccess { outcome -> if (outcome.added > 0) scope.launch { uploadPendingWords() } }
    }

    override suspend fun uploadPendingWords(): Try<Int> {
        if (!sessionManager.isAuthenticated()) return Try.success(0)
        // The first sync sends them too. This also repeats one that was cut short after signing in.
        if (isNeverSynced()) return firstSync()
        return uploadMutex.withLock { sendPendingWords() }
    }

    /** Caller holds [uploadMutex]. */
    private suspend fun sendPendingWords(): Try<Int> =
        Try { localDataSource.getPendingUploads() }.flatMap { pending ->
            if (pending.isEmpty()) return@flatMap Try.success(0)
            // Local ids mean nothing to the server; it matches new words by content.
            remoteSyncHandler.syncWordsToRemote(pending.map { it.copy(id = 0) })
                .flatMap { saved ->
                    // Move each word to its server id so later edits and deletes address the right word.
                    Try { localDataSource.completeUpload(pending.map { it.id }, serverIdsOf(pending, saved)) }
                }
                .map { pending.size }
        }

    /** Nothing may be pushed before the first pull: see [firstSync]. */
    private suspend fun isNeverSynced(): Boolean = settingsLocalDataSource.getWordSyncTimestamp() == 0L

    override suspend fun getWordById(id: Int): Word? {
        return localDataSource.getWordById(id)
    }

    override suspend fun updateWord(word: Word): Try<Unit> {
        return Try {
            localDataSource.updateWord(word)
            remoteSyncHandler.syncWordUpdateToRemote(word.id.toLong(), word)
        }
    }

    override suspend fun updateWordLocal(word: Word): Try<Unit> = Try {
        localDataSource.updateWord(word)
    }

    override suspend fun batchSyncWords(words: List<Word>): Try<Unit> {
        if (words.isEmpty()) return Try.success(Unit)
        if (isNeverSynced()) return Try.failure(IllegalStateException("Reviews wait for the first sync"))
        return remoteSyncHandler.syncWordsToRemote(words).map { }
    }

    override suspend fun deleteWord(id: Int): Try<Unit> {
        return remoteSyncHandler.syncWordDeletionToRemote(id.toLong())
            .fold(
                onSuccess = { Try { localDataSource.deleteWord(id) } },
                onFailure = { Try.failure(it) }
            )
    }

    override fun deleteWords(ids: List<Int>): Flow<DeleteWordsProgress> {
        if (ids.isEmpty()) {
            return flow { emit(DeleteWordsProgress.Failed("No words to delete")) }
        }

        return flow {
            emit(DeleteWordsProgress.DeletingFromBackend(ids.size))

            val remoteResult = remoteSyncHandler.syncWordsDeletionToRemote(ids.map { it.toLong() })
            remoteResult.fold(
                onSuccess = {
                    emit(DeleteWordsProgress.DeletingFromLocal(ids.size))
                    val deletedCount = localDataSource.deleteWords(ids)
                    emit(DeleteWordsProgress.Completed(deletedCount))
                },
                onFailure = { error ->
                    emit(DeleteWordsProgress.Failed(error.message ?: "Failed to delete from server"))
                }
            )
        }.catch { error ->
            emit(DeleteWordsProgress.Failed(error.message ?: "Failed to delete words"))
        }
    }

    override fun updateWordsLanguages(
        ids: List<Int>,
        sourceLanguage: String,
        targetLanguage: String
    ): Flow<UpdateWordsLanguagesProgress> {
        if (ids.isEmpty()) {
            return flow { emit(UpdateWordsLanguagesProgress.Failed("No words to update")) }
        }

        return flow {
            emit(UpdateWordsLanguagesProgress.UpdatingBackend(ids.size))
        }
            .flatMapConcat {
                flow {
                    val result = remoteSyncHandler.syncBatchLanguageUpdateToRemote(
                        ids = ids.map { it.toLong() },
                        sourceLanguage = sourceLanguage,
                        targetLanguage = targetLanguage
                    )
                    result.fold(
                        onSuccess = { emit(UpdateWordsLanguagesProgress.UpdatingLocal(ids.size)) },
                        onFailure = { error ->
                            emit(UpdateWordsLanguagesProgress.Failed(error.message ?: "Failed to update languages"))
                        }
                    )
                }
            }
            .flatMapConcat { state ->
                flow {
                    if (state is UpdateWordsLanguagesProgress.Failed) {
                        emit(state)
                        return@flow
                    }
                    emit(state)
                    val updatedCount = localDataSource.updateWordsLanguages(
                        ids = ids,
                        sourceLanguage = sourceLanguage,
                        targetLanguage = targetLanguage
                    )
                    emit(UpdateWordsLanguagesProgress.Completed(updatedCount))
                }
            }
            .catch { error ->
                emit(UpdateWordsLanguagesProgress.Failed(error.message ?: "Failed to update languages"))
            }
    }

    override suspend fun syncWithRemote(): Try<Unit> {
        if (!sessionManager.isAuthenticated()) return Try.success(Unit)
        val lastSyncedAt = settingsLocalDataSource.getWordSyncTimestamp()
        if (lastSyncedAt == 0L) return firstSync().map { }
        // Push before pull: words added offline reach the server even when the pull is skipped as fresh.
        uploadPendingWords()
        val syncStartedAt = Clock.System.now().toEpochMilliseconds()
        if (syncStartedAt - lastSyncedAt < SYNC_FRESH_THRESHOLD_MS) return Try.success(Unit)
        return Try {
            val updatedAfter = (lastSyncedAt - SYNC_CLOCK_SKEW_MS).coerceAtLeast(1)
            storePulledWords(remoteSyncHandler.syncFromRemote(updatedAfter = updatedAfter).getOrThrow())
            // A failure skips the timestamp, so the next sync asks again instead of missing these
            // deletions for good.
            removeWordsDeletedElsewhere(since = updatedAfter)
            settingsLocalDataSource.setWordSyncTimestamp(syncStartedAt)
        }
    }

    /**
     * The first sync after signing in pulls before it pushes. The server overwrites the progress of a
     * word it already has with whatever is uploaded, so a returning learner who tried the app as a guest
     * would lose what they knew. Words the account already has are dropped here; only the rest go up.
     */
    private suspend fun firstSync(): Try<Int> = uploadMutex.withLock {
        if (!isNeverSynced()) return@withLock Try.success(0)
        val syncStartedAt = Clock.System.now().toEpochMilliseconds()
        Try {
            val remoteWords = remoteSyncHandler.syncFromRemote(updatedAfter = 0L).getOrThrow()
            val known = remoteWords.mapTo(mutableSetOf()) { it.contentKey }
            val duplicates = localDataSource.getPendingUploads().filter { it.contentKey in known }
            if (duplicates.isNotEmpty()) localDataSource.deleteWords(duplicates.map { it.id })
            val upload = sendPendingWords()
            // After a failed upload the unsent words still sit on local ids, which a pulled word may
            // share. Those pulled words wait: the timestamp stays unset, so the next sync starts over.
            val unsentIds = localDataSource.getPendingUploads().mapTo(mutableSetOf()) { it.id.toLong() }
            storePulledWords(remoteWords.filterNot { it.id in unsentIds })
            val sent = upload.getOrThrow()
            settingsLocalDataSource.setWordSyncTimestamp(syncStartedAt)
            sent
        }
    }

    private suspend fun storePulledWords(remoteWords: List<RemoteWord>) {
        val resolved = conflictResolver.resolveConflicts(
            localWords = localDataSource.getAllWordsOnce(),
            remoteWords = remoteWords,
        )
        if (resolved.localIdMoves.isNotEmpty()) {
            localDataSource.completeUpload(uploaded = emptyList(), serverIds = resolved.localIdMoves)
        }
        if (resolved.entities.isNotEmpty()) {
            localDataSource.insertWords(resolved.entities.map { it.toDomain() })
        }
    }

    /**
     * Drops words deleted on another device or by a connected app. Words still waiting to upload
     * keep their local ids, which can coincide with a deleted server id, so they're never touched.
     */
    private suspend fun removeWordsDeletedElsewhere(since: Long) {
        val deleted = remoteSyncHandler.deletedSince(since).getOrThrow()
        if (deleted.isEmpty()) return
        val unsent = localDataSource.getPendingUploads().map { it.id }.toSet()
        val toRemove = deleted.filter { it in 1..Int.MAX_VALUE }.map { it.toInt() }.filterNot { it in unsent }
        if (toRemove.isNotEmpty()) localDataSource.deleteWords(toRemove)
    }

    override suspend fun syncRemoteToLocal(clearFirst: Boolean): Try<Unit> {
        return syncWithRemote()
    }

    override fun getProgressStats(): Flow<ProgressStats> {
        return channelFlow {
            // Sync in background — don't block initial emission
            val sync = launch { syncWithRemote() }
            // Except the first sync of an account: until it lands, the few words learned as a guest look like
            // the whole day, and Today would say "done" for a moment.
            if (sessionManager.isAuthenticated() && isNeverSynced()) {
                withTimeoutOrNull(FIRST_SYNC_WAIT_MS) { sync.join() }
            }
            // Immediately emit local stats; DB changes from sync trigger re-emission
            localDataSource.getProgressStats().collect { send(it) }
        }
            .catch { emit(ProgressStats()) }
            .flowOn(Dispatchers.Default)
    }

    override suspend fun getTotalCount(): Try<Int> {
        return Try { localDataSource.getTotalCount() }
    }

    override suspend fun getDueCount(): Try<Int> {
        return Try { localDataSource.getDueCount() }
    }

    override suspend fun getNextDueAt(): Try<Long?> {
        return Try { localDataSource.getNextDueAt() }
    }

    override suspend fun deleteAllWords(): Try<Unit> {
        return Try {
            localDataSource.deleteAllWords()
        }
    }

    override suspend fun getMostCommonSourceLanguage(): Try<String?> {
        return Try { localDataSource.getMostCommonSourceLanguage() }
    }
}

/** What makes two words the same: the identity adding words uses. */
private typealias WordContentKey = Triple<String, String, String>

private fun contentKey(term: String, translation: String, learningLanguage: String): WordContentKey =
    Triple(term.trim().lowercase(), translation.trim().lowercase(), learningLanguage)

private val Word.contentKey: WordContentKey get() = contentKey(originalWord, translation, targetLanguage.code)

private val RemoteWord.contentKey: WordContentKey get() = contentKey(originalWord, translation, targetLanguage)

/** Local id → server id for each uploaded word, paired by content. */
private fun serverIdsOf(pending: List<Word>, saved: List<RemoteWord>): Map<Int, Int> {
    val serverIdByKey = saved.mapNotNull { remote -> remote.id?.let { remote.contentKey to it.toInt() } }.toMap()
    return pending.mapNotNull { word -> serverIdByKey[word.contentKey]?.let { word.id to it } }.toMap()
}
