package data.word.repository

import core.common.getOrThrow
import domain.word.add.model.AddWordsOutcome
import domain.word.model.Word
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import utils.Language

class WordRepositoryAddWordsTest {

    private fun newWord(term: String, translation: String, learning: Language = Language.GERMAN) =
        Word.newCard(term, translation, "", learning, Language.ENGLISH, emptyList(), nowMillis = 1L)

    @Test
    fun `addWords stores new words and skips existing ones without touching them`() = runTest {
        val local = FakeWordLocalDataSource()
        val repository = makeRepository(local = local)
        repository.addWords(listOf(newWord("Hund", "dog")))

        val outcome = repository.addWords(listOf(newWord("hund", "Dog"), newWord("Katze", "cat"))).getOrThrow()

        assertEquals(AddWordsOutcome(1, 1, listOf("Katze")), outcome)
        assertTrue(local.updatedWords.isEmpty())
    }

    @Test
    fun `addWords uploads the new words in the background with server-assigned ids`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler()
        val repository = makeRepository(local = local, remote = remote, settings = syncedSettings())

        repository.addWords(listOf(newWord("Hund", "dog")))

        assertEquals(listOf("Hund"), remote.syncedWords.map { it.originalWord })
        assertTrue(remote.syncedWords.all { it.id == 0 })
        assertTrue(local.pendingUploadIds.isEmpty())
    }

    @Test
    fun `addWords succeeds offline and keeps the words queued`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncWordsToRemote = true }
        val repository = makeRepository(local = local, remote = remote, settings = syncedSettings())

        val outcome = repository.addWords(listOf(newWord("Hund", "dog"))).getOrThrow()

        assertEquals(1, outcome.added)
        assertEquals(1, local.pendingUploadIds.size)
    }

    @Test
    fun `uploadPendingWords sends queued words once the connection is back`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncWordsToRemote = true }
        val repository = makeRepository(local = local, remote = remote, settings = syncedSettings())
        repository.addWords(listOf(newWord("Hund", "dog")))
        remote.shouldFailSyncWordsToRemote = false

        val sent = repository.uploadPendingWords().getOrThrow()

        assertEquals(1, sent)
        assertTrue(local.pendingUploadIds.isEmpty())
    }

    @Test
    fun `uploadPendingWords moves uploaded words to the ids the server saved them under`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply {
            shouldFailSyncWordsToRemote = true
            savedWordsToReturn = listOf(
                makeRemoteWord(id = 77L, originalWord = "hund ", translation = "Dog", sourceLanguage = "en", targetLanguage = "de"),
                // Same term in another learning language: not this upload's word.
                makeRemoteWord(id = 78L, originalWord = "Katze", translation = "cat", sourceLanguage = "en", targetLanguage = "fr"),
            )
        }
        val repository = makeRepository(local = local, remote = remote, settings = syncedSettings())
        repository.addWords(listOf(newWord("Hund", "dog"), newWord("Katze", "cat")))
        val (hund, katze) = local.pendingUploadIds.toList()
        remote.shouldFailSyncWordsToRemote = false

        repository.uploadPendingWords().getOrThrow()

        assertEquals(mapOf(hund to 77), local.idMoves)
        assertEquals(setOf(77, katze), local.storedWords.map { it.id }.toSet())
        assertTrue(local.pendingUploadIds.isEmpty())
    }

    @Test
    fun `uploadPendingWords keeps local ids when the server does not return saved words`() = runTest {
        val local = FakeWordLocalDataSource()
        val repository = makeRepository(local = local, settings = syncedSettings())

        repository.addWords(listOf(newWord("Hund", "dog")))

        assertTrue(local.idMoves.isEmpty())
        assertTrue(local.pendingUploadIds.isEmpty())
    }

    @Test
    fun `uploadPendingWords waits while signed out`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler()
        val repository = makeRepository(local = local, remote = remote, session = FakeSessionManager(authenticated = false))

        repository.addWords(listOf(newWord("Hund", "dog")))

        assertEquals(0, remote.syncWordsToRemoteCallCount)
        assertEquals(1, local.pendingUploadIds.size)
    }

    @Test
    fun `syncWithRemote pushes queued words even when the pull is skipped as fresh`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncWordsToRemote = true }
        val settings = FakeSettingsLocalDataSource().apply { wordSyncTimestamp = Long.MAX_VALUE / 2 }
        val repository = makeRepository(local = local, remote = remote, settings = settings)
        repository.addWords(listOf(newWord("Hund", "dog")))
        remote.shouldFailSyncWordsToRemote = false

        repository.syncWithRemote()

        assertTrue(local.pendingUploadIds.isEmpty())
        assertEquals(0, remote.syncFromRemoteCallCount)
    }

    @Test
    fun `addWords does not move the remote sync timestamp`() = runTest {
        val settings = FakeSettingsLocalDataSource().apply { wordSyncTimestamp = 1_000L }
        val repository = makeRepository(settings = settings)
        val before = settings.getWordSyncTimestamp()

        repository.addWords(listOf(newWord("Hund", "dog")))

        assertEquals(before, settings.getWordSyncTimestamp())
    }

    @Test
    fun `addWords reports local failure`() = runTest {
        val local = FakeWordLocalDataSource().apply { shouldThrowOnInsert = true }

        assertTrue(makeRepository(local = local).addWords(listOf(newWord("Hund", "dog"))).isFailure)
    }

    // First sync after trying the app as a guest

    @Test
    fun `uploadPendingWords runs a first sync that was cut short`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncFromRemote = true }
        val settings = FakeSettingsLocalDataSource()
        val repository = makeRepository(local = local, remote = remote, settings = settings)
        repository.addWords(listOf(newWord("Hund", "dog"), newWord("Katze", "cat")))
        // Nothing goes up before the account's words came down
        assertEquals(0, remote.syncWordsToRemoteCallCount)

        remote.shouldFailSyncFromRemote = false
        remote.remoteWordsToReturn = listOf(
            makeRemoteWord(id = 50L, originalWord = "Hund", translation = "dog", targetLanguage = "de"),
        )

        assertEquals(1, repository.uploadPendingWords().getOrThrow())
        assertEquals(listOf("Katze"), remote.syncedWords.map { it.originalWord })
        assertTrue(settings.wordSyncTimestamp > 0)
    }

    @Test
    fun `batchSyncWords fails before the first sync so reviews stay queued`() = runTest {
        val remote = FakeWordRemoteSyncHandler()

        val result = makeRepository(remote = remote).batchSyncWords(listOf(makeWord()))

        assertTrue(result.isFailure)
        assertEquals(0, remote.syncWordsToRemoteCallCount)
    }

    @Test
    fun `first sync uploads only words the account does not have`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply {
            remoteWordsToReturn = listOf(makeRemoteWord(id = 50L, originalWord = "Hund", translation = "dog", targetLanguage = "de"))
        }
        val settings = FakeSettingsLocalDataSource()
        val repository = makeRepository(local = local, remote = remote, settings = settings)
        repository.addWords(listOf(newWord("hund", "Dog"), newWord("Katze", "cat")))

        val result = repository.syncWithRemote()

        assertTrue(result.isSuccess)
        assertEquals(listOf("Katze"), remote.syncedWords.map { it.originalWord })
        assertEquals(listOf("Katze"), local.storedWords.map { it.originalWord })
        assertTrue(settings.wordSyncTimestamp > 0)
    }

    @Test
    fun `first sync that cannot pull sends nothing`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncFromRemote = true }
        val repository = makeRepository(local = local, remote = remote)
        repository.addWords(listOf(newWord("Hund", "dog")))

        assertTrue(repository.syncWithRemote().isFailure)

        assertEquals(0, remote.syncWordsToRemoteCallCount)
        assertEquals(1, local.pendingUploadIds.size)
    }

    @Test
    fun `first sync with a failed upload stores the pulled words and starts over next time`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncWordsToRemote = true }
        val resolver = FakeWordConflictResolver()
        val settings = FakeSettingsLocalDataSource()
        val repository = makeRepository(local = local, remote = remote, resolver = resolver, settings = settings)
        repository.addWords(listOf(newWord("Hund", "dog")))
        val unsentId = local.pendingUploadIds.single()
        remote.remoteWordsToReturn = listOf(
            makeRemoteWord(id = 50L, originalWord = "gato"),
            makeRemoteWord(id = unsentId.toLong(), originalWord = "perro"),
        )

        assertTrue(repository.syncWithRemote().isFailure)

        // The one sharing the unsent word's id waits, so it can't overwrite it
        assertEquals(listOf("gato"), resolver.lastRemoteWords.map { it.originalWord })
        assertEquals(1, local.pendingUploadIds.size)
        assertEquals(0L, settings.wordSyncTimestamp)
    }
}
