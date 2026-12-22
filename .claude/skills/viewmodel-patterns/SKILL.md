---
name: viewmodel-patterns
description: Create ViewModels following Lexicon's BaseViewModel<State, Effect> pattern with mutableStateOf, event sink methods, and Try<T>.reduce() integration
argument-hint: "<viewmodel-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon ViewModel Patterns

Use this skill when creating or modifying ViewModels.

## BaseViewModel

All ViewModels extend `BaseViewModel<S, F>` (`core/src/commonMain/kotlin/core/base/BaseViewModel.kt`) — one atomic Compose state, one effect channel:

```kotlin
abstract class BaseViewModel<S, F> : ViewModel() {
    private val _state = mutableStateOf(initialState())

    val currentState: S get() = _state.value   // non-composable reads (tests, handlers)

    @Composable
    fun state(): State<S> = _state  // Compose snapshot — auto-recompose on read

    private val _effects = Channel<F>(Channel.BUFFERED)
    val effects: Flow<F> = _effects.receiveAsFlow()

    protected abstract fun initialState(): S

    protected fun updateState(reducer: S.() -> S) {
        _state.value = _state.value.reducer()
    }

    protected fun emitEffect(effect: F) {
        viewModelScope.launch { _effects.send(effect) }
    }

    // Try<T> integration — fold result directly into state
    protected fun <T> Try<T>.reduce(
        onSuccess: S.(T) -> S,
        onFailure: S.(Throwable) -> S,
    ) {
        fold(
            onSuccess = { value -> updateState { onSuccess(value) } },
            onFailure = { error -> updateState { onFailure(error) } },
        )
    }

    // Also available for delegating to handler classes:
    // protected val effectsSendChannel: SendChannel<F>
    // protected val stateAccess: StateAccess<S>   (current + update(reducer))
}
```

## ViewModel Structure (Event Sink Pattern)

Public methods ARE the event sink — no sealed Event class needed. (`FeatureViewModel` is a template name; the use cases are real.)

```kotlin
class FeatureViewModel(
    private val getDueWordsUseCase: GetDueWordsUseCase,   // NoParamFlowUseCase<List<Word>>
    private val reviewWordUseCase: ReviewWordUseCase,     // UseCase<Params, ReviewWordResult>
) : BaseViewModel<FeatureState, FeatureEffect>() {

    override fun initialState() = FeatureState()

    init {
        loadWords()
    }

    // Event sink — public methods called directly from UI
    // quality: 0 = forgot, 1 = remembered (2-button SRS)
    fun reviewWord(word: Word, quality: Int) {
        viewModelScope.launch {
            reviewWordUseCase(ReviewWordUseCase.Params(word, quality)).reduce(
                onSuccess = { result -> copy(reviewedCount = reviewedCount + 1, lastLevel = result.newLevel) },
                onFailure = { copy(error = it.message) }
            )
        }
    }

    fun deleteWord(wordId: Int) { /* ... */ }

    fun startReview() {
        emitEffect(FeatureEffect.ShowReviewSheet)
    }

    private fun loadWords() {
        getDueWordsUseCase(Unit)
            .onEach { words -> updateState { copy(words = words, isLoading = false) } }
            .catch { e -> updateState { copy(error = e.message, isLoading = false) } }
            .launchIn(viewModelScope)
    }
}
```

## Screen State

One `data class` per screen — all fields in one atomic update:

```kotlin
@Stable  // @Stable (not @Immutable) because state contains collections
data class FeatureState(
    val words: List<Word> = emptyList(),
    val reviewedCount: Int = 0,
    val lastLevel: Int? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)
```

For screens with async sections, use `UiState<T>` within the state (real example, `feature/subscription/.../model/SubscriptionUiModel.kt`):

```kotlin
data class SubscriptionScreenState(
    val content: UiState<SubscriptionContent> = UiState.Loading,
    val selectedPlanId: String? = null,
    val isPurchasing: Boolean = false,
    val monthlyAiCredits: Int? = null,
)
```

## UiState<T> Sealed Interface

From `core/src/commonMain/kotlin/core/common/UiState.kt` (also `isLoading()/isError()/isLoaded()` and `onLoading/onError/onLoaded` helpers):

```kotlin
@Stable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Error(val message: String, val throwable: Throwable? = null) : UiState<Nothing>
    data class Loaded<T>(val value: T) : UiState<T>
}
```

There is no `Empty` case — model "nothing to show" inside the loaded value or as a separate state field.

## Effects

One-shot side effects (navigation, snackbar, etc.):

```kotlin
sealed interface FeatureEffect {
    data object ShowReviewSheet : FeatureEffect
    data class ShowSnackbar(val message: String) : FeatureEffect
    data object NavigateBack : FeatureEffect
}
```

## Data Flow

```
UI -> vm::method -> ViewModel -> updateState -> mutableStateOf<S> -> snapshot read -> UI
                             \-> emitEffect() -> OnEvents -> Navigate / Snackbar
```

## Why Not MVI?

- No sealed `Event` boilerplate — direct method calls are simpler and more discoverable
- Method references (`vm::reviewWord`) are type-safe — compiler checks arity and types
- Content composables receive lambdas — trivially previewable with no ViewModel dependency
- `OnEvents` already exists in `:core` (`core/src/commonMain/kotlin/OnEvents.kt`, package `events`) — just standardize its usage

## Error Handling Rules

- Use `.reduce()` for Try<T> results — folds success/failure into state atomically
- Use `.catch {}` on Flows — maps errors to state updates
- **Never** use try-catch for control flow
- **Never** use `!!`
- **Never** use unnecessary `runCatching`

## DI Registration

ViewModels are registered in the owning feature's Koin module (`feature/<name>/src/commonMain/kotlin/feature/<name>/di/<Name>Module.kt`, included from `composeApp/src/commonMain/kotlin/di/PresentationModule.kt`). App-level VMs stay in `PresentationModule.kt`.

```kotlin
viewModelOf(::FeatureViewModel)          // when Koin can resolve every constructor param
viewModel { FeatureViewModel(get(), get()) }  // when params need grouping or explicit wiring
```

## Checklist

1. Extends `BaseViewModel<State, Effect>`
2. Single `data class` state — no fragmented StateFlows
3. Public methods as event sink — no sealed Event class
4. `updateState { copy(...) }` for all state mutations
5. `emitEffect()` for one-shot side effects
6. `.reduce()` for Try<T> results
7. `.catch {}` for Flow errors — no try-catch
8. No `!!` anywhere
9. Use cases injected via constructor
10. Registered in the feature's `di/<Name>Module.kt` via `viewModelOf(::FeatureViewModel)` (or `viewModel { }`)
