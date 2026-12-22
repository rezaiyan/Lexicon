---
description: Compose Multiplatform performance rules — recomposition guards, remember, stability under strong skipping, derivedStateOf for Lexicon KMP
---

# Compose Multiplatform Performance

**Goal:** Minimize recompositions. Every unnecessary recomposition wastes battery and causes jank.
Deeper guide: the `recomposition` skill.

---

## Recomposition Basics

A composable recomposes when its inputs change. Inputs = parameters + read `State<T>`. **Control what changes.**

```kotlin
// ✅ Pass only what the composable needs — minimal surface
@Composable
fun WordCard(value: String, translation: String, onClick: () -> Unit)

// ❌ Pass the whole object — any Word field change triggers recomposition
@Composable
fun WordCard(word: Word, onClick: () -> Unit)
```

---

## Stability — Strong Skipping Is On

Lexicon builds with the Kotlin 2.x Compose compiler, where **strong skipping is the default** (no stability config
file in the repo). What that means:

- Every restartable composable is skippable, even with unstable params (`List<T>`, external classes).
- Stable params are compared with `equals`; **unstable params are compared by instance (`===`)**.
- Lambdas are remembered automatically by the compiler, keyed on what they capture.

So the risk is no longer "`List<T>` always recomposes" — it's **producing a new instance when nothing changed**:

```kotlin
// ❌ New list instance every recomposition → child never skips
WordList(words = state.words.filter { it.isDue })

// ✅ Same instance until the input changes
val due = remember(state.words) { state.words.filter { it.isDue } }
WordList(words = due)

// ✅ Better: derive it in the ViewModel and keep it in state
```

`kotlinx.collections.immutable` is **not** a dependency. Don't add `ImmutableList` just for stability; plain
`List<T>` in an immutable `data class` state (replaced via `updateState { copy(...) }`) is the project norm.
Use `@Immutable` / `@Stable` only on UI models where `equals` skipping clearly matters.

---

## `remember` — Cache Expensive Work

```kotlin
// ✅ Cache derived value — only recalculates when words changes
@Composable
fun WordStats(words: List<Word>) {
    val masteredCount = remember(words) { words.count { it.level == 6 } }
    Text("Mastered: $masteredCount")
}

// ❌ Recalculates on every recomposition
@Composable
fun WordStats(words: List<Word>) {
    val masteredCount = words.count { it.level == 6 }
    Text("Mastered: $masteredCount")
}
```

**Rules:**
- `remember { }` — no key, cached for the composable's lifetime
- `remember(key) { }` — recalculate when `key` changes
- `rememberUpdatedState(value)` — for long-lived effects/callbacks that must see the latest value (avoid stale closures)

---

## `derivedStateOf` — Derive State from Other State

Use when a **`State` you read** changes often but the derived result changes rarely. It only tracks snapshot
state reads — a plain parameter captured inside it goes stale.

```kotlin
// ✅ Scroll position changes every frame; showFab flips rarely
val listState = rememberLazyListState()
val showFab by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

// ❌ `words` is a parameter, not State — derivedStateOf never sees the new list
@Composable
fun StudyButton(words: List<Word>) {
    val hasDueWords by remember { derivedStateOf { words.any { it.level < 6 } } }
}

// ✅ For parameters, key the remember instead
val hasDueWords = remember(words) { words.any { it.level < 6 } }
```

---

## `key()` — Stable Identity in Lists

```kotlin
// ✅ Stable key — Compose reuses existing composables on reorder/insert
LazyColumn {
    items(words, key = { it.id }) { word ->
        WordCard(word.value, word.translation)
    }
}

// ❌ No key — items are matched by position
LazyColumn {
    items(words) { word -> WordCard(word.value, word.translation) }
}
```

Always provide `key` for `items()`, `itemsIndexed()`, and animated lists.

---

## Lambdas

Strong skipping auto-remembers lambdas, so `{ viewModel.deleteWord(word.id) }` is fine. Method references
(`viewModel::deleteWord`) remain the event-sink default because they read cleanly. Use
`rememberUpdatedState` when a lambda is handed to a long-lived effect:

```kotlin
val currentOnTimeout by rememberUpdatedState(onTimeout)
LaunchedEffect(Unit) { delay(3_000); currentOnTimeout() }
```

---

## Heavy Work Off the Main Thread

```kotlin
// ✅ Move filtering/sorting to ViewModel — not inside composables
class WordListViewModel(...) : BaseViewModel<...>() {
    init {
        viewModelScope.launch {
            repository.observeWords()
                .map { it.sortedBy(Word::value) }      // off main thread
                .flowOn(Dispatchers.Default)
                .collect { updateState { copy(words = it) } }
        }
    }
}

// ❌ Sorting inside composable — runs on every recomposition on main thread
@Composable
fun WordList(words: List<Word>) {
    val sorted = words.sortedBy { it.value }
    ...
}
```

---

## Anti-Patterns

| ❌ Never | ✅ Instead |
|---------|-----------|
| Building new lists/objects inline as params | `remember(key) { }` or derive in ViewModel |
| Computation in composable body | `remember(key) { }` or ViewModel |
| Missing `key` in `LazyColumn` items | `items(list, key = { it.id })` |
| Reading whole state object | Pass only the fields the composable needs |
| `derivedStateOf` without `remember` | Always wrap: `remember { derivedStateOf { } }` |
| `derivedStateOf` over plain parameters | `remember(param) { }` |
