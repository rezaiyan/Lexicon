---
name: repository-patterns
description: Create repositories following Lexicon's consistent Try<T>/Flow<T> contracts, interface-driven testability, and extension function mappers
argument-hint: "<repository-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Repository Patterns

Use this skill when creating or modifying repositories and data sources.

## Two Contract Rules

Every repository method follows exactly one of two rules:

### Rule 1: Suspend -> always Try<T>

```kotlin
suspend fun updateWord(word: Word): Try<Unit>
suspend fun deleteWord(id: Int): Try<Unit>
suspend fun addWords(words: List<Word>): Try<AddWordsOutcome>
suspend fun syncWithRemote(): Try<Unit>
```

**Never** return bare `Unit` or throw exceptions from suspend methods. The return type tells callers whether it can fail.

### Rule 2: Streaming -> always Flow<T>

```kotlin
fun getAllWords(): Flow<List<Word>>
fun getDueCards(): Flow<List<Word>>
fun getProgressStats(): Flow<ProgressStats>

// Multi-step operations: sealed progress inside Flow
fun deleteWords(ids: List<Int>): Flow<DeleteWordsProgress>
```

### Exception: Non-fallible reads

Reads that can't fail return `T?` directly — no wrapping needed:

```kotlin
suspend fun getWordById(id: Int): Word?
```

## Repository Interface (in :domain)

`domain/src/commonMain/kotlin/domain/word/repository/IWordRepository.kt` (excerpt):

```kotlin
interface IWordRepository {
    // Reactive streams
    fun getAllWords(): Flow<List<Word>>
    fun getDueCards(): Flow<List<Word>>

    // One-shot operations — always Try<T>
    suspend fun updateWord(word: Word): Try<Unit>
    suspend fun deleteWord(id: Int): Try<Unit>
    suspend fun addWords(words: List<Word>): Try<AddWordsOutcome>
    suspend fun syncWithRemote(): Try<Unit>

    // Non-fallible reads
    suspend fun getWordById(id: Int): Word?
}
```

## Data Source Interfaces (in :data)

Data source interfaces (`I*DataSource`) live next to their implementations in `:data` — repositories depend on the interface, so tests can swap in fakes. (None live in `:domain`.)

Remote data sources wrap the shared `ApiClient` and return `Try<T>`; local data sources wrap SQLDelight queries and return plain values / `Flow`.

```kotlin
// data/src/commonMain/kotlin/data/tag/remote/ITagRemoteDataSource.kt
interface ITagRemoteDataSource {
    suspend fun getTags(): Try<List<RemoteTag>>
    suspend fun createTag(name: String): Try<RemoteTag>
    suspend fun deleteTag(id: Long): Try<Unit>
    suspend fun batchUpdateWordTags(wordIds: List<Long>, tagIds: List<Long>): Try<Unit>
}

// data/src/commonMain/kotlin/data/tag/remote/TagRemoteDataSource.kt — implementation
class TagRemoteDataSource(
    private val apiClient: ApiClient,
) : ITagRemoteDataSource {
    override suspend fun getTags(): Try<List<RemoteTag>> =
        apiClient.get<List<RemoteTag>>("/tags").map { it ?: emptyList() }
    // ...
}

// data/src/commonMain/kotlin/data/tag/local/ITagLocalDataSource.kt
interface ITagLocalDataSource {
    fun getTags(): Flow<List<Tag>>
    suspend fun replaceAllTags(tags: List<Tag>)
    suspend fun batchSetWordTags(wordIds: List<Long>, tagIds: List<Long>)
}
```

## Mapper Pattern

Use extension functions for all remote/entity <-> domain mapping, in a `mapper/` package. Consistent, discoverable, testable:

```kotlin
// data/src/commonMain/kotlin/data/tag/mapper/TagMapper.kt
fun RemoteTag.toDomain(): Tag = Tag(
    id = id,
    name = name,
    wordCount = wordCount,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

// data/src/commonMain/kotlin/data/word/mapper/WordMapper.kt
fun WordEntity.toDomain(fallbackLanguage: Language = Language.ENGLISH, tagIds: List<Long> = emptyList()): Word = Word(...)
fun Word.toEntityData(): WordEntityData = WordEntityData(...)
```

**Never** use in-class methods or companion object methods for mapping in new code. (Existing exception: `Word.toRemote()` is a private member of `WordRemoteSyncHandler` — don't copy it.)

## Repository Implementation (in :data)

```kotlin
// data/src/commonMain/kotlin/data/tag/repository/TagRepositoryImpl.kt
class TagRepositoryImpl(
    private val localDataSource: ITagLocalDataSource,
    private val remoteDataSource: ITagRemoteDataSource,
) : ITagRepository {

    override fun getTags(): Flow<List<Tag>> = localDataSource.getTags()   // reads from local

    override suspend fun syncTagsFromRemote(): Try<Unit> = Try {
        val remoteTags = remoteDataSource.getTags().getOrThrow()
        localDataSource.replaceAllTags(remoteTags.map { it.toDomain() })
    }
}
```

## Testability

With interfaces for data sources, tests can swap in fakes. Shared repository fakes live in the `:test` module (`test/src/commonMain/kotlin/fakes/`, e.g. `FakeTagRepository`, `FakeWordRepository`); data-source fakes go next to the test that needs them:

```kotlin
class FakeTagRemoteDataSource : ITagRemoteDataSource {
    private val tags = mutableListOf<RemoteTag>()
    var failure: Throwable? = null

    fun seed(vararg tag: RemoteTag) { tags.addAll(tag) }

    override suspend fun getTags() = failure?.let { Try.failure(it) } ?: Try.success(tags.toList())
    // ... remaining interface methods
}
```

## DI Registration

In the module that owns the area (tags/words: `composeApp/src/commonMain/kotlin/di/WordModule.kt`):

```kotlin
// Data source
singleOf(::TagRemoteDataSource) bind ITagRemoteDataSource::class

// Repository
singleOf(::TagRepositoryImpl) bind ITagRepository::class
```

That's the target for new code. Existing modules mostly write `single<ITagRemoteDataSource> { TagRemoteDataSource(apiClient = get()) }` — equivalent, but don't copy it where `singleOf` works.

## Batch Operations

**Anti-pattern — N sequential HTTP requests:**
```kotlin
// NEVER do this — partial failure leaves state inconsistent
wordIds.forEach { wordId ->
    remoteDataSource.updateWordTags(wordId, tagIds).getOrThrow() // fails on word #3? 1–2 are done, 3–N are not
}
```

**Correct pattern — single batch endpoint:**
```kotlin
// UseCase (domain/tag/usecase/BatchAssignTagsUseCase.kt)
override suspend fun invoke(params: BatchAssignTagsParams): Try<Int> = Try {
    tagRepository.batchAssignWordTags(
        wordIds = params.wordIds.map { it.toLong() },
        tagIds = params.tagIds
    ).getOrThrow()
    params.wordIds.size
}

// Repository (TagRepositoryImpl)
override suspend fun batchAssignWordTags(wordIds: List<Long>, tagIds: List<Long>): Try<Unit> = Try {
    remoteDataSource.batchUpdateWordTags(wordIds, tagIds).getOrThrow()  // single HTTP request
    localDataSource.batchSetWordTags(wordIds, tagIds)                    // single SQLDelight transaction
}

// Local data source (TagLocalDataSource) — wrap entire batch in ONE transaction
override suspend fun batchSetWordTags(wordIds: List<Long>, tagIds: List<Long>) {
    queries.transaction {                         // ← one transaction wraps all words
        wordIds.forEach { wordId ->
            queries.deleteWordTagsForWord(wordId)
            tagIds.forEach { tagId -> queries.insertWordTag(wordId, tagId) }
        }
    }
}
```

**Backend rule — never save() a parent entity just to modify a join table:**

If you only need to modify a join table (e.g., `word_tags`), use native `@Modifying @Query` directly on that table. Calling `wordRepository.save(word)` bumps `@Version` and causes `OptimisticLockingFailureException` under concurrent load.

```kotlin
// NEVER: loads Word entity, bumps @Version — breaks under concurrent sync
fun updateWordTags(wordId: Long, tagIds: List<Long>) {
    val word = wordRepository.findById(wordId).orElseThrow()
    word.tags = tagRepository.findAllById(tagIds).toMutableSet()
    wordRepository.save(word) // ← @Version bump — unnecessary, dangerous
}

// CORRECT: native SQL on join table, no @Version involved
@Modifying
@Query("DELETE FROM word_tags WHERE word_id IN :wordIds AND ...", nativeQuery = true)
fun deleteWordTagsByWordIdsAndUserId(wordIds: List<Long>, userId: Long)

@Modifying
@Query("INSERT INTO word_tags (word_id, tag_id) SELECT ... ON CONFLICT DO NOTHING", nativeQuery = true)
fun insertWordTagsByWordIdsAndUserId(wordIds: List<Long>, tagId: Long, userId: Long)
```

## Checklist

1. Repository interface in `:domain` — implementation in `:data`
2. Suspend methods return `Try<T>` — never throw
3. Stream methods return `Flow<T>`
4. Data source has an `I*DataSource` interface in `:data`, next to its impl
5. Mappers are extension functions in a `mapper/` package: `Remote*.toDomain()`, `Entity.toDomain()`, `Domain.toEntityData()`
6. No platform imports in repository interfaces
7. Registered in the owning `di/<Area>Module.kt` with `singleOf(::Impl) bind IInterface::class`
8. Batch mutations use a single dedicated endpoint — never loop N sequential HTTP requests
9. Join table modifications use native `@Modifying @Query` — never `save()` the parent entity just for join table changes
