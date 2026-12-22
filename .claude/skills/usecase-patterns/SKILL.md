---
name: usecase-patterns
description: Create use cases following Lexicon's UseCase/FlowUseCase base interfaces with Try<T> return types and stateless contracts
argument-hint: "<usecase-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Use Case Patterns

Use this skill when creating or modifying use cases.

## Base Interfaces

Every use case implements one of two `fun interface` contracts (`core/src/commonMain/kotlin/core/common/UseCase.kt`):

```kotlin
// One-shot suspend operations — always return Try<R>
fun interface UseCase<in P, out R> {
    suspend operator fun invoke(params: P): Try<R>
}

// Reactive stream operations — return Flow<R>
fun interface FlowUseCase<in P, out R> {
    operator fun invoke(params: P): Flow<R>
}

// Convenience aliases for parameterless use cases
typealias NoParamUseCase<R> = UseCase<Unit, R>
typealias NoParamFlowUseCase<R> = FlowUseCase<Unit, R>
```

Use cases live in `domain/src/commonMain/kotlin/domain/<area>/usecase/`.

## Return Type Rules

| Operation type | Return type | Example |
|---|---|---|
| One-shot that can fail | `Try<T>` | `BatchAssignTagsUseCase : UseCase<BatchAssignTagsParams, Int>` |
| One-shot returning Unit | `Try<Unit>` | `DeleteWordUseCase : UseCase<Int, Unit>` |
| One-shot returning Boolean | `Try<Boolean>` | `IsAuthenticatedUseCase : NoParamUseCase<Boolean>` |
| Reactive stream | `Flow<T>` | `GetDueWordsUseCase : NoParamFlowUseCase<List<Word>>` |
| Stream with errors | `Flow<T>` | errors handled in VM via `.catch {}` |

**Never** return bare `Unit`, `Boolean`, `String`, or `sealed class` from suspend use cases. Always wrap in `Try<T>`.

**Never** return `Flow<Try<T>>` — use `Flow<T>` and let the ViewModel handle errors via `.catch {}`.

Some older use cases (e.g. `UpdateWordUseCase`) are plain classes with an `operator fun invoke(word)` and don't implement `UseCase` — don't copy that; implement the interface in new code.

## Examples

```kotlin
// Suspend use case with params (domain/word/usecase/ReviewWordUseCase.kt, simplified)
class ReviewWordUseCase(
    private val wordRepository: IWordRepository,
    private val reviewSyncRepository: IReviewSyncRepository,
) : UseCase<ReviewWordUseCase.Params, ReviewWordResult> {

    data class Params(val word: Word, val quality: Int)   // quality: 0 = forgot, 1 = remembered

    override suspend fun invoke(params: Params): Try<ReviewWordResult> {
        val updated = applySpacedRepetition(params.word, params.quality)  // new level / nextReviewDate
        return wordRepository.updateWordLocal(updated)
            .flatMap { reviewSyncRepository.enqueue(updated.id) }
            .map { ReviewWordResult(updatedWord = updated, previousLevel = params.word.level) }
    }
}

// Suspend use case without params (domain/auth/usecase/IsAuthenticatedUseCase.kt)
class IsAuthenticatedUseCase(
    private val authRepository: IAuthRepository,
) : NoParamUseCase<Boolean> {
    override suspend fun invoke(params: Unit): Try<Boolean> = /* ... */
}

// Flow use case (domain/word/usecase/GetDueWordsUseCase.kt)
class GetDueWordsUseCase(
    private val wordRepository: IWordRepository,
) : NoParamFlowUseCase<List<Word>> {

    operator fun invoke(): Flow<List<Word>> = wordRepository.getDueCards()

    override operator fun invoke(params: Unit) = invoke()
}
```

## Stateless Contract

Use cases must be **stateless** — no mutable fields, no `var`, no caching. If state is needed, it belongs in the repository or a dedicated state holder.

```kotlin
// WRONG — stateful use case
class SomeUseCase(...) : NoParamUseCase<Unit> {
    private var hasRun = false  // violation!
    ...
}

// RIGHT — stateless, the repository owns the "already done" flag
class SomeUseCase(
    private val repository: ISomeRepository,
) : NoParamUseCase<Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = repository.runIfNeeded()
}
```

Existing code still breaks this: `ScheduleNotificationsUseCase` keeps `private var hasScheduled`. Treat it as legacy to migrate, not as the pattern.

## Integration with BaseViewModel

Use cases return `Try<T>`, which integrates with `BaseViewModel.reduce`:

```kotlin
// In ViewModel
fun reviewWord(word: Word, quality: Int) {
    viewModelScope.launch {
        reviewWordUseCase(ReviewWordUseCase.Params(word, quality)).reduce(
            onSuccess = { result -> copy(reviewedCount = reviewedCount + 1, lastLevel = result.newLevel) },
            onFailure = { copy(error = it.message) }
        )
    }
}
```

## DI Registration

Register in the module that owns the area, e.g. `composeApp/src/commonMain/kotlin/di/WordModule.kt` for word use cases or `feature/<name>/.../di/<Name>Module.kt` for feature-local ones:

```kotlin
factoryOf(::ReviewWordUseCase)  // factory — new instance per injection
```

Use `factory` (not `single`) for new use cases so they stay lightweight and can't accumulate state. Existing modules differ: many use cases (including `ReviewWordUseCase` and `GetDueWordsUseCase` in `WordModule.kt`) are still `singleOf` — don't copy that.

## Checklist

1. Implements `UseCase<P, R>` or `FlowUseCase<P, R>`
2. Suspend use cases return `Try<T>` — never bare types
3. Flow use cases return `Flow<T>` — never `Flow<Try<T>>`
4. Stateless — no mutable fields
5. Single responsibility — one business operation per class
6. Dependencies injected via constructor
7. Registered via `factoryOf(::UseCaseName)` in the owning `di/*Module.kt`
