---
name: testing-patterns
description: Write tests following Lexicon's test pyramid — ViewModel tests with Turbine, repository tests with fakes, DataSource tests with MockEngine
argument-hint: "<test-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep", "Bash"]
agent: test-writer
---

# Lexicon Testing Patterns

Use this skill when writing or reviewing tests.

## Test Pyramid

```
  ViewModel Tests (Turbine)        <- state transitions, effects, event sink
  Repository Tests (fake DS)       <- mapping, local+remote coordination
  DataSource Tests (MockEngine)    <- HTTP serialization, error mapping
  Domain / Use Case Tests          <- business logic in isolation
  SQLDelight / Integration         <- real in-memory DB (JdbcSqliteDriver) in data/src/androidUnitTest
```

## Stack

- `kotlin-test` for assertions
- `kotlinx-coroutines-test` for `runTest`, `TestDispatcher`
- `Turbine` for Flow testing (effects, repository flows)
- Ktor `MockEngine` for HTTP client testing
- Manual fakes (not mocking libraries) for all dependencies

## Shared Test Utilities (`:test` module)

Reusable fakes live in the `:test` module, `test/src/commonMain/kotlin/fakes/` (package `fakes`: `FakeWordRepository`, `FakeReviewSyncRepository`, `FakeTagRepository`, `FakeSettingsRepository`, `FakeAnalyticsTracker`, …). Fakes expose result vars and call recorders you set/inspect from the test:

```kotlin
// test/src/commonMain/kotlin/fakes/FakeWordRepository.kt (excerpt)
class FakeWordRepository : IWordRepository {
    var storedWords = mutableListOf<Word>()
    var dueWords: List<Word> = emptyList()
    var updateLocalResult: Try<Unit> = Try.success(Unit)
    var lastUpdatedLocalWord: Word? = null

    override fun getDueCards(): Flow<List<Word>> = flowOf(dueWords)
    override suspend fun updateWordLocal(word: Word): Try<Unit> {
        lastUpdatedLocalWord = word
        return updateLocalResult
    }
    // ... all interface methods
}
```

Test data is built with a small private helper per test class (there is no shared builder):

```kotlin
private fun word(id: Int, level: Int = 0) = Word(
    id = id,
    originalWord = "Hund$id",
    translation = "dog$id",
    description = "",
    sourceLanguage = Language.ENGLISH,   // utils.Language
    targetLanguage = Language.GERMAN,
    level = level,
    nextReviewDate = 0L,
)
```

## ViewModel Tests

Extend `ViewModelTestBase` (`composeApp/src/commonTest/kotlin/presentation/ViewModelTestBase.kt`, sets `Dispatchers.Main` to `UnconfinedTestDispatcher`). Read state via `vm.currentState` — `state()` is `@Composable` and can't be collected. Use Turbine for `effects`:

```kotlin
class FeatureViewModelTest : ViewModelTestBase() {

    private val wordRepository = FakeWordRepository()
    private val reviewUseCase = ReviewWordUseCase(wordRepository, FakeReviewSyncRepository())

    @Test
    fun `reviewWord increments reviewed count`() = runTest {
        wordRepository.dueWords = listOf(word(1))
        val vm = FeatureViewModel(GetDueWordsUseCase(wordRepository), reviewUseCase)

        assertEquals(1, vm.currentState.words.size)

        vm.reviewWord(word(1), quality = 1)   // 0 = forgot, 1 = remembered

        assertEquals(1, vm.currentState.reviewedCount)
    }

    @Test
    fun `startReview emits ShowReviewSheet`() = runTest {
        val vm = FeatureViewModel(GetDueWordsUseCase(wordRepository), reviewUseCase)

        vm.effects.test {
            vm.startReview()
            assertIs<FeatureEffect.ShowReviewSheet>(awaitItem())
        }
    }
}
```

### Key rules for VM tests:
- Use `runTest` for coroutine context
- Assert state through `vm.currentState`; test `effects` via Turbine `.test {}`
- Call public methods (event sink) to trigger state changes
- Assert on `UiState` transitions where used: `Loading` -> `Loaded` / `Error`
- Never access private VM fields

## Repository Tests

Test with fake data sources (real example: `composeApp/src/commonTest/kotlin/data/word/repository/` — `FakeWordLocalDataSource`, `FakeWordRemoteSyncHandler`, `makeRepository(...)` in `WordRepositoryTestFixtures.kt`):

```kotlin
class WordRepositoryImplTest {

    @Test
    fun `updateWord syncs to remote then updates locally`() = runTest {
        val local = FakeWordLocalDataSource()
        val remote = FakeWordRemoteSyncHandler()
        val repo = makeRepository(local = local, remote = remote)

        val result = repo.updateWord(makeWord(id = 5))

        assertTrue(result.isSuccess)
        assertEquals(5L, remote.lastSyncedUpdateId)
        assertEquals(1, local.updatedWords.size)
    }

    @Test
    fun `updateWord with remote failure returns failure`() = runTest {
        val remote = FakeWordRemoteSyncHandler().apply { shouldFailSyncWordUpdate = true }
        val repo = makeRepository(local = FakeWordLocalDataSource(), remote = remote)

        assertTrue(repo.updateWord(makeWord(id = 7)).isFailure)
    }
}
```

## DataSource Tests (Ktor MockEngine)

Remote data sources take an `ApiClient`; build one around a `MockEngine` (helpers in `composeApp/src/commonTest/kotlin/data/word/remote/WordRemoteDataSourceTestHelpers.kt`). Responses use the backend envelope `{"success":true,"data":…}`:

```kotlin
class WordRemoteDataSourceGetTest {

    @Test
    fun `getWords returns the decoded words`() = runTest {
        val engine = MockEngine {
            respond(
                content = successEnvelope("[${remoteWordJson(id = 1L, original = "hello")}]"),
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val dataSource = buildDataSource(engine)   // WordRemoteDataSource(ApiClient(baseUrl, HttpClient(engine) { json }, ApiResponseMapper()))

        val result = dataSource.getWords()

        assertTrue(result is Try.Success)
        assertEquals("hello", result.value[0].originalWord)
    }
}
```

## Use Case Tests

Test business logic with fake repositories:

```kotlin
class ReviewWordUseCaseTest {

    private val wordRepository = FakeWordRepository()
    private val reviewSyncRepository = FakeReviewSyncRepository()
    private val useCase = ReviewWordUseCase(wordRepository, reviewSyncRepository)

    @Test
    fun `remembered moves word up a level`() = runTest {
        val result = useCase(word(id = 7, level = 2), quality = 1)

        assertTrue(result.isSuccess)
        assertEquals(3, result.getOrThrow().newLevel)        // ReviewWordResult
        assertEquals(listOf(7), reviewSyncRepository.pendingIds)
    }
}
```

## Conventions

- Test class name: `{ClassName}Test`
- Test function name: `` fun `descriptive name with backticks`() `` — no commas (Kotlin/Native rejects them)
- Use `runTest` for all coroutine tests
- No `!!` in tests
- No try-catch — use assertions
- Fakes over mocks — manual fakes for full control
- Tests go in `composeApp/src/commonTest/kotlin/` (shared). Android/JVM-only tests (e.g. SQLDelight with `JdbcSqliteDriver`) go in `data/src/androidUnitTest/kotlin/`. There is no `composeApp/src/androidTest`.

## Checklist

1. Uses `runTest` for coroutines
2. Uses Turbine `.test {}` for Flow / effect assertions; `vm.currentState` for state
3. Uses manual fakes (shared ones from `:test`), not mocking libraries
4. Tests state transitions (Loading -> Loaded, Loading -> Error)
5. Tests effects/events separately from state
6. Tests error cases, not just happy path
7. No `!!`, no try-catch for control flow
8. Test file in correct source set
