---
name: state-machines
description: Model complex screens and flows as sealed-type state machines — sealed screen states (ReviewState), pure reducers returning a transition result (ListeningReducer → ListeningTransition), and how ViewModels/controllers run the side effects
argument-hint: "<screen or flow to model as a state machine>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon State Machine Patterns

Use state machines when a screen has mutually exclusive states with different data (not just different boolean flags). Two real references in the codebase:

| Reference | File | What it shows |
|---|---|---|
| `ReviewState` | `feature/study/src/commonMain/kotlin/feature/study/ReviewViewModelState.kt` | Sealed screen state held inside the ViewModel's state data class |
| `ListeningReducer` | `domain/src/commonMain/kotlin/domain/listening/model/ListeningSession.kt` | Pure reducer: session + command → `ListeningTransition` |

---

## When to Use a State Machine vs Flags

**Use a state machine when:**
- Two or more states are mutually exclusive (can't be Loading AND showing results)
- Each state has different associated data
- Illegal state combinations are possible with flat flags (e.g., `isLoading = true` AND `error != null`)

**Use flat state (`data class` with fields) when:**
- States can be combined (e.g., `isRefreshing` while still showing results)
- The screen always shows the same structure, just with different data

---

## Sealed Screen State (ReviewState)

The ViewModel state stays one `data class`; the mutually exclusive part is a sealed field:

```kotlin
// feature/study/ReviewViewModelState.kt
data class ReviewViewModelState(
    val review: ReviewState = ReviewState.Idle,
    val ttsState: TtsState = TtsState.Idle,                  // orthogonal to the review phase
    val speechRate: Float = TtsSettings.DEFAULT_SPEECH_RATE,
)

sealed class ReviewState {
    data object Idle : ReviewState()
    data object Loading : ReviewState()
    data class Error(val error: ReviewError, val source: ReviewSource) : ReviewState()   // source → retry
    data class Empty(val nextDueAt: Long? = null) : ReviewState()

    data class Active(
        val words: List<Word>,
        val currentIndex: Int = 0,
        val isFlipped: Boolean = false,
        val reviewType: ReviewType,
        val knownCount: Int = 0,
        val unknownCount: Int = 0,
        val isAutoPlayEnabled: Boolean = false,
        val missedWords: List<Word> = emptyList(),
    ) : ReviewState() {
        val currentWord: Word get() = words[currentIndex]
        val isLastCard: Boolean get() = currentIndex == words.size - 1
    }

    data class Completed(
        val knownCount: Int,
        val unknownCount: Int,
        val missedWords: List<Word> = emptyList(),
        val newStreak: Int? = null,
        val outro: String? = null,
    ) : ReviewState()
}
```

Transitions that only make sense in one state go through a guarded helper (`ReviewViewModel`):

```kotlin
private fun updateActiveState(reducer: ReviewState.Active.() -> ReviewState.Active) {
    val active = currentState.review as? ReviewState.Active ?: return   // ignored outside Active
    updateState { copy(review = active.reducer()) }
}

fun flipCard() {
    updateActiveState { copy(isFlipped = !isFlipped) }
}
```

---

## Pure Reducer (ListeningReducer)

When the transition logic is non-trivial, put it in a pure reducer in `:domain` — no `suspend`, no I/O, no clock, no DI. Given state + command → a transition result:

```kotlin
// domain/listening/model/ListeningSession.kt
data class ListeningSession(
    val words: List<Word>,
    val index: Int = 0,
    val step: ListeningStep = ListeningStep.Prompt,
    val repetition: Int = 0,
) {
    val currentWord: Word get() = words[index]
    val isLastWord: Boolean get() = index == words.lastIndex
    fun example(): Utterance? = /* description in the learned language, or null */
}

sealed interface ListeningStep {
    data object Prompt : ListeningStep
    data object Pause : ListeningStep
    data object Answer : ListeningStep
    data object Example : ListeningStep
    data object Gap : ListeningStep
}

sealed interface ListeningCommand {
    data object StepCompleted : ListeningCommand
    data object Next : ListeningCommand
    data object Previous : ListeningCommand
    data object Restart : ListeningCommand
}

sealed interface ListeningTransition {
    data class Continue(val session: ListeningSession) : ListeningTransition
    data object Finished : ListeningTransition
}

/** Pure state machine for a listening session. No I/O, no clock. */
object ListeningReducer {

    fun reduce(
        session: ListeningSession,
        command: ListeningCommand,
        repeatCount: Int,
    ): ListeningTransition = when (command) {
        ListeningCommand.StepCompleted -> completeStep(session, repeatCount)
        ListeningCommand.Next -> advance(session)
        ListeningCommand.Previous -> ListeningTransition.Continue(
            session.copy(index = (session.index - 1).coerceAtLeast(0), step = ListeningStep.Prompt, repetition = 0)
        )
        ListeningCommand.Restart -> ListeningTransition.Continue(
            session.copy(step = ListeningStep.Prompt, repetition = 0)
        )
    }

    private fun completeStep(session: ListeningSession, repeatCount: Int): ListeningTransition =
        when (session.step) {
            ListeningStep.Prompt -> ListeningTransition.Continue(session.copy(step = ListeningStep.Pause))
            ListeningStep.Pause -> ListeningTransition.Continue(session.copy(step = ListeningStep.Answer))
            ListeningStep.Answer -> ListeningTransition.Continue(
                session.copy(step = if (session.example() != null) ListeningStep.Example else ListeningStep.Gap)
            )
            ListeningStep.Example -> ListeningTransition.Continue(session.copy(step = ListeningStep.Gap))
            ListeningStep.Gap -> if (session.repetition + 1 < repeatCount) {
                ListeningTransition.Continue(session.copy(step = ListeningStep.Prompt, repetition = session.repetition + 1))
            } else {
                advance(session)
            }
        }

    private fun advance(session: ListeningSession): ListeningTransition =
        if (session.isLastWord) ListeningTransition.Finished
        else ListeningTransition.Continue(session.copy(index = session.index + 1, step = ListeningStep.Prompt, repetition = 0))
}
```

**Rules:**
- Pure function: no `suspend`, no side effects, no DI
- Return a sealed transition result when a command can end the machine (`Continue(session)` vs `Finished`) — the caller handles each case exhaustively
- Inputs that vary at runtime (e.g. `repeatCount`) are parameters, not globals
- Each valid `state × command` pair produces exactly one output
- Anything time- or I/O-related (speaking, delays, clock) stays outside the reducer

---

## Driving the Reducer (side effects outside)

The caller performs the side effects for the current step, then asks the reducer what comes next. In listening mode that caller is `ListeningPlaybackController` (`feature/study/.../listening/playback/`, app-scoped so playback survives the screen), which `ListeningViewModel` talks to:

```kotlin
// ListeningPlaybackController (simplified)
private fun play() {
    playJob = scope.launch {
        while (true) {
            val current = active ?: return@launch
            performStep(current)                       // speak / delay — side effects
            when (val transition = ListeningReducer.reduce(
                current.session, ListeningCommand.StepCompleted, settings.repeatCount,
            )) {
                is ListeningTransition.Continue -> updateActive { copy(session = transition.session) }
                ListeningTransition.Finished -> { finish(current); return@launch }
            }
        }
    }
}
```

In a `BaseViewModel`, do the same: read `currentState`, call the reducer synchronously, `updateState { }` with the result, and launch side effects in `viewModelScope`.

---

## Screen Rendering

Map states to UI with an exhaustive `when` — the compiler catches a missing state (`feature/study/ui/review/ReviewScreen.kt`):

```kotlin
when (reviewState) {
    ReviewState.Idle,
    ReviewState.Loading -> LoadingState()

    is ReviewState.Error -> ErrorState(
        error = reviewState.error,
        onRetry = { viewModel.startSession(reviewState.source) },
    )

    is ReviewState.Empty -> EmptyState(nextDueAt = reviewState.nextDueAt, onDismiss = onDismiss)

    is ReviewState.Active -> ReviewContent(words = reviewState.words, /* ... */)

    is ReviewState.Completed -> ReviewCompletionContent(
        knownCount = reviewState.knownCount,
        unknownCount = reviewState.unknownCount,
        onDismiss = viewModel::acknowledgeCompletion,
        /* ... */
    )
}
```

---

## Testing the Reducer (Pure Function = Easy Tests)

Real example: `composeApp/src/commonTest/kotlin/domain/listening/ListeningReducerTest.kt`.

```kotlin
class ListeningReducerTest {

    private fun word(id: Int) = Word(
        id = id, originalWord = "Hund$id", translation = "dog$id", description = "",
        sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN, nextReviewDate = 0L,
    )

    private val twoWords = ListeningSession(listOf(word(1), word(2)))

    private fun ListeningTransition.session() = (this as ListeningTransition.Continue).session

    @Test
    fun `StepCompleted walks prompt pause answer gap then next word`() {
        var session = twoWords
        repeat(4) {
            session = ListeningReducer.reduce(session, ListeningCommand.StepCompleted, repeatCount = 1).session()
        }
        assertEquals(ListeningStep.Prompt, session.step)
        assertEquals(1, session.index)
    }

    @Test
    fun `Next on the last word finishes`() {
        val last = twoWords.copy(index = 1)
        assertIs<ListeningTransition.Finished>(ListeningReducer.reduce(last, ListeningCommand.Next, repeatCount = 1))
    }
}
```

---

## Other State Machine Candidates in Lexicon

| Screen / Flow | States |
|---|---|
| Import wizard | `Idle → FileSelected → Extracting → Preview → Importing → Done / Failed` |
| TTS download | `Idle → Downloading(progress) → Available / Failed` |
| Auth flow | `Auth(Verifying) → Ready / Auth(LoginRequired) / Onboarding` (`AppUiState`) |
| Avatar upload | `Idle → Picking → Uploading(progress) → Done / Failed` |

---

## Checklist

1. Sealed type with one subtype per exclusive state
2. Each subtype carries exactly the data it needs (no shared nullable fields)
3. Non-trivial transitions live in a pure reducer in `:domain` (`fun reduce(state, command, …): Transition`)
4. Transitions that apply to one state only are guarded (`as? State.Active ?: return`), never crash
5. Caller (ViewModel or controller) calls the reducer synchronously and runs side effects outside it
6. Screen rendering uses exhaustive `when` on the sealed type
7. Tests for the reducer are pure unit tests — no coroutines, no mocks
