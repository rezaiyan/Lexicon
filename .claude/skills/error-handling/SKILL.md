---
name: error-handling
description: Complete error handling guide — DomainError hierarchy, Try<T> propagation from DataSource to UI, UiState<T> for screen display, and what never to do
argument-hint: "<context — e.g. 'auth flow' or 'sync errors'>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Error Handling

Error handling is the most common source of silent failures. Follow this guide exactly.

---

## The Error Propagation Stack

```
Remote DataSource (Try<T>, mapped to DomainError) → Repository (Try<T>) → UseCase (Try<T>) → ViewModel (.reduce()) → Screen (UiState.Error)
Local DataSource (throws)  ─┘
```

Each layer has one job. Never let errors leak past the layer boundary they belong to.

---

## Layer 1: Data Source

**Remote** data sources go through `ApiClient` (`data/core/network/client/ApiClient.kt`), which already returns `Try<T>` and maps failures with `Throwable.toDomainError()` (`data/core/error/DomainErrorMapper.kt`) — 401/403 → `DomainError.Auth.*`, 429 → `Network.RateLimited`, timeouts/IO → `Network.Timeout`/`NoConnection`, etc.

```kotlin
class TagRemoteDataSource(private val apiClient: ApiClient) : ITagRemoteDataSource {
    override suspend fun getTags(): Try<List<RemoteTag>> =
        apiClient.get<List<RemoteTag>>("/tags").map { it ?: emptyList() }
}
```

**Local** (SQLDelight) data sources return plain values and let exceptions throw; the repository wraps them.

---

## Layer 2: Repository — Always Return Try<T>

Repositories wrap local throws with `Try { }` and unwrap remote `Try` with `.getOrThrow()` inside the block (or chain with `flatMap`/`fold`).

```kotlin
class TagRepositoryImpl(
    private val localDataSource: ITagLocalDataSource,
    private val remoteDataSource: ITagRemoteDataSource,
) : ITagRepository {

    override suspend fun syncTagsFromRemote(): Try<Unit> = Try {
        val remoteTags = remoteDataSource.getTags().getOrThrow()   // failure → Try.Failure
        localDataSource.replaceAllTags(remoteTags.map { it.toDomain() })  // may throw
    }
}

// Non-fallible reads return T? directly — no Try needed (IWordRepository)
suspend fun getWordById(id: Int): Word?
```

### Rules
- `suspend fun` returns `Try<T>` — never bare type, never throws
- `fun` returning `Flow<T>` — errors surface via Flow `.catch {}`, not Try
- `T?` is allowed only for reads that structurally cannot fail (e.g., local DB lookup)

---

## Layer 3: Use Case — Thread Through Try<T>

Use cases don't catch — they compose. Return whatever the repository gives you.

```kotlin
// domain/word/usecase/SyncRemoteToLocalUseCase.kt
class SyncRemoteToLocalUseCase(
    private val wordRepository: IWordRepository,
) : UseCase<Boolean, Unit> {
    override suspend operator fun invoke(clearFirst: Boolean): Try<Unit> =
        wordRepository.syncRemoteToLocal(clearFirst)  // just thread through
}

// Multi-step use case: chain with flatMap (domain/word/usecase/ReviewWordUseCase.kt)
suspend operator fun invoke(word: Word, quality: Int): Try<ReviewWordResult> {
    val previousLevel = word.level
    val computed = applySpacedRepetition(word, quality)
    return wordRepository.updateWordLocal(computed)
        .flatMap { reviewSyncRepository.enqueue(computed.id) }
        .flatMap { Try.success(ReviewWordResult(computed, previousLevel)) }
}
```

---

## Layer 4: ViewModel — Fold into State with .reduce()

```kotlin
fun syncWords() {
    viewModelScope.launch {
        updateState { copy(isLoading = true) }
        syncRemoteToLocalUseCase(false).reduce(
            onSuccess = { copy(isLoading = false) },
            onFailure = { copy(isLoading = false, error = it.toUserMessage()) }
        )
    }
}

// For Flow use cases — errors go via .catch {}
private fun observeWords() {
    getAllWordsUseCase(Unit)
        .onEach { words -> updateState { copy(words = words) } }
        .catch { e -> updateState { copy(error = e.toUserMessage()) } }
        .launchIn(viewModelScope)
}
```

---

## Layer 5: Screen — UiState<T> for async sections

```kotlin
@Composable
fun FeatureScreen(viewModel: FeatureViewModel = koinViewModel()) {
    val state by viewModel.state()
    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is FeatureEffect.ShowError -> /* snackbarHostState.showError(effect.message) */
        }
    }
    when (val words = state.words) {
        is UiState.Loading -> LoadingScreen()
        is UiState.Loaded -> if (words.value.isEmpty()) EmptyScreen(title = "No words yet") else WordList(words.value)
        is UiState.Error -> ErrorScreen(message = words.message, onRetry = viewModel::loadWords)
    }
}
```

---

## DomainError Hierarchy

When error type matters to the UI (e.g., show paywall on `Commerce.PremiumRequired`), use the typed `DomainError` instead of raw `Throwable`. It already exists in `core/src/commonMain/kotlin/core/error/DomainError.kt` (package `core.error`) — extend it there, don't redefine it. Abridged:

```kotlin
sealed class DomainError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    sealed class Network(message: String? = null) : DomainError(message) {
        data object NoConnection : Network("No internet connection")
        data object Timeout : Network("Connection timed out")
        data class ServerError(val code: Int, val body: String? = null) : Network("Server error: $code")
        data object RateLimited : Network("Too many requests")
    }
    sealed class Auth(message: String? = null) : DomainError(message) {
        data object NotAuthenticated : Auth()
        data object SessionExpired : Auth()
        data object Unauthorized : Auth()
    }
    sealed class Passkey(...)  : DomainError(message) { /* Cancelled, NoPasskeys, AlreadyRegistered, Unavailable, SetupProblem, Rejected, Removed, Failed(reason) */ }
    sealed class Commerce : DomainError() {
        data object PremiumRequired : Commerce()
        data object InsufficientCredits : Commerce()
        data object PurchaseFailed : Commerce()
        data object PurchaseCancelled : Commerce()
        // PaymentPending, RestoreFailed, ManagementUnavailable
    }
    sealed class Learning : DomainError() {
        data object NoDueCards : Learning()
        data object SessionNotActive : Learning()
    }
    sealed class Data : DomainError() {
        data class NotFound(val type: String, val id: String) : Data()
        data class DuplicateEntry(val identifier: String) : Data()
    }
    sealed class Validation(message: String) : DomainError(message) { /* BlankField(fieldName) */ }
    sealed class AddWords(message: String? = null) : DomainError(message) { /* EmptyInput, InvalidDraft, UnsupportedFile, FileTooLarge, ImageTooLarge, ImageUnreadable, NothingRecognized, InstructionsRefused */ }
}
```

### Where to throw DomainError

```kotlin
// Data layer returns a typed failure (data/word/add/ImagePreparer.kt)
override suspend fun prepare(image: ByteArray, quarterTurns: Int): Try<ByteArray> = withContext(dispatcher) {
    if (image.size < ImageLimits.MIN_UPLOAD_BYTES) {
        return@withContext Try.failure(DomainError.AddWords.ImageUnreadable)
    }
    // ... re-encode attempts ...
    Try.failure(DomainError.AddWords.ImageTooLarge(ImageLimits.MAX_UPLOAD_BYTES))
}
// Inside a Try { } block, `throw DomainError.X` works the same way.

// ViewModel branches on typed error
reviewUseCase(params).reduce(
    onSuccess = { copy(lastLevel = it.newLevel) },
    onFailure = { error ->
        when (error) {
            is DomainError.Commerce.PremiumRequired ->
                copy(showPaywall = true)
            is DomainError.Learning.NoDueCards ->
                copy(words = emptyList(), message = "All caught up!")
            else ->
                copy(errorMessage = error.toUserMessage())
        }
    }
)
```

---

## Error → User Message Mapping

Already exists: `Throwable.toUserMessage()` in `core/src/commonMain/kotlin/core/error/DomainErrorExt.kt` maps every `DomainError` subtype to a user-facing string (fallback: `message` or a generic text). Add a branch there when you add a subtype — don't write a second mapper.

```kotlin
fun Throwable.toUserMessage(): String = when (this) {
    is DomainError.Network.NoConnection -> "No internet connection"
    is DomainError.Network.Timeout      -> "Request timed out. Try again."
    is DomainError.Auth.SessionExpired  -> "Your session expired. Please sign in again."
    is DomainError.Commerce.PremiumRequired -> "This feature requires a subscription."
    is DomainError.Learning.NoDueCards  -> "No cards due for review."
    // ...
}
```

---

## Try<T> Rules (from core/common/Try.kt)

```kotlin
// SAFE — wrap code that can throw
val result: Try<Word?> = Try { localDataSource.getWordById(id) }

// SAFE — chain without losing cancellation safety
remoteDataSource.getTags()
    .map { list -> list.map { it.toDomain() } }
    .flatMap { tags -> Try { localDataSource.replaceAllTags(tags) } }

// SAFE — fold at call site
result.fold(
    onSuccess = { word -> /* use word */ },
    onFailure = { e -> /* handle error */ }
)

// SAFE — recover to a default value (the lambda returns T, not Try<T>)
val tags: Try<List<RemoteTag>> = remoteDataSource.getTags().recover { emptyList() }
```

Also available: `getOrNull`, `getOrDefault`, `getOrElse`, `getOrThrow`, `exceptionOrNull`, `isSuccess` / `isFailure`, `onSuccess` / `onFailure`, `mapFailure`, `zipWith`, `Try.zipUnit(...)`.

### Critical: CancellationException is always re-thrown

`Try {}` catches `Throwable` but **re-throws `CancellationException` and `Error`** automatically. This means coroutine cancellation always works. Never catch `CancellationException` yourself inside a `Try` transform.

```kotlin
// BAD — breaks coroutine cancellation
val result = Try {
    try { remoteCall() }
    catch (e: CancellationException) { null }  // NEVER DO THIS
}

// GOOD — let Try handle it
val result = Try { remoteCall() }
```

---

## Anti-Patterns

```kotlin
// BAD — bare throw from suspend function (breaks caller contract)
override suspend fun syncWords(): Unit = remoteDataSource.getWords().getOrThrow().let { local.save(it) }

// BAD — try-catch for control flow
suspend fun getWords(): List<Word> {
    return try { local.getAllWordsAsync() } catch (e: Exception) { emptyList() }
}

// BAD — wrapping in runCatching unnecessarily (use Try<T> instead)
suspend fun getWords(): Result<List<Word>> = runCatching { local.getAllWordsAsync() }

// BAD — swallowing errors silently
.catch { /* empty */ }

// BAD — Flow<Try<T>> — callers can't use .catch {} correctly
fun observeWords(): Flow<Try<List<Word>>>

// GOOD
fun observeWords(): Flow<List<Word>>  // errors via .catch {} in VM
```

---

## UiState<T> Reference

From `core/src/commonMain/kotlin/core/common/UiState.kt`:

```kotlin
@Stable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Error(val message: String, val throwable: Throwable? = null) : UiState<Nothing>
    data class Loaded<T>(val value: T) : UiState<T>
}
// helpers: isLoading()/isError()/isLoaded(), onLoading { } / onError { msg, t -> } / onLoaded { value -> }

// In state
data class FeatureState(
    val stats: UiState<StudyInsights> = UiState.Loading,
)

// In ViewModel
statsUseCase(Unit).reduce(
    onSuccess = { copy(stats = UiState.Loaded(it)) },
    onFailure = { copy(stats = UiState.Error(it.toUserMessage(), it)) }
)
```

---

## Checklist

1. Remote data sources: return `Try<T>` via `ApiClient` (failures already mapped to `DomainError`); local data sources may throw
2. Repository suspend methods: always return `Try<T>`
3. Repository Flow methods: errors via `.catch {}` in VM — no `Flow<Try<T>>`
4. Use cases: thread `Try<T>` through — use `flatMap` for multi-step
5. ViewModels: `.reduce()` for Try, `.catch {}` for Flow
6. Never catch `CancellationException` inside a `Try` block
7. Use `DomainError` subtypes (`core.error`) when UI needs to branch on error type
8. `UiState<T>` for async sections: `Loading` / `Loaded` / `Error`
9. Never use `!!` — use `requireNotNull(x) { "reason" }` or safe calls
