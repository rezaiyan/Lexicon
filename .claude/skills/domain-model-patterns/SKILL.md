---
name: domain-model-patterns
description: Design domain models — value objects, aggregates, pure data classes, domain events, and the rules that keep :domain free of all framework dependencies
argument-hint: "<domain concept to model>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Domain Model Patterns

Domain is the heart of the app. It has zero dependencies on Ktor, SQLDelight, Koin, Compose, or any platform code. If you find yourself importing any of those, you're in the wrong layer.

---

## The Absolute Rule

```
:domain must NEVER import from:
  data, presentation, platforms, composeApp, feature/*
  Ktor, SQLDelight, Koin, Compose, Android, iOS APIs

:domain MAY import:
  :core  — core.common (Try, UseCase/FlowUseCase, helpers) and core.error (DomainError)
  :utils — e.g. utils.Language
  kotlinx.coroutines (Flow), kotlinx.datetime, kotlin.time
```

`domain/build.gradle.kts` also lists `koin-core` and `kotlinx-serialization-json`, but no domain file imports Koin — keep it that way.

Domain models are pure Kotlin. No annotations except `@Suppress` / `@JvmInline` when needed. (One existing exception: `domain/auth/model/FeatureAccess.kt` uses `@Serializable` — don't copy it.)

---

## 1. Plain Domain Models (most common)

Data classes with only standard Kotlin (and `:utils`) types:

```kotlin
// domain/src/commonMain/kotlin/domain/word/model/Word.kt
data class Word(
    val id: Int,
    val originalWord: String,
    val translation: String,
    val description: String,
    val sourceLanguage: Language,   // utils.Language
    val targetLanguage: Language,
    val level: Int = 0,             // 0–6 SRS bucket — validate at boundaries
    val easeFactor: Float = 2.5f,
    val interval: Int = 0,
    val repetitions: Int = 0,
    val lastReviewDate: Long = 0L,
    val nextReviewDate: Long,
    val dateAdded: Long = kotlin.time.Clock.System.now().toEpochMilliseconds(),
    val tagIds: List<Long> = emptyList(),
) {
    val identity: WordIdentity get() = /* normalized term + translation + learning language */
}
```

**Rules:**
- No `@Serializable`, `@Entity`, `@Parcelize` on domain models — those belong in data layer remote models/entities
- No nullable fields unless `null` carries real domain meaning (not "loading" or "unset")
- Prefer `Long` for timestamps (epoch millis), `Language` for languages, `Int` for DB IDs

---

## 2. Value Objects (for concepts with invariants)

Use `@JvmInline value class` when the underlying type isn't enough — when you need validation, methods, or type safety. Real example:

```kotlin
// domain/src/commonMain/kotlin/domain/ai/model/AiGuidance.kt
@JvmInline
value class AiInstruction private constructor(val text: String) {
    companion object {
        const val MAX_LENGTH = 300
        private val WHITESPACE = Regex("""\s+""")

        /** Single-spaced and trimmed; null when nothing is left. Longer text is cut to [MAX_LENGTH]. */
        fun of(raw: String): AiInstruction? =
            raw.replace(WHITESPACE, " ").trim().take(MAX_LENGTH).ifEmpty { null }?.let(::AiInstruction)
    }
}
```

The private constructor + factory makes an invalid value impossible. Candidates that don't exist yet (`Word` still uses raw `Int`/`Float`): an SRS level bounded to 0..6, an ease factor bounded to 1.3..2.5, type-safe ids. Shape for an `init`-validated one:

```kotlin
@JvmInline
value class SrsLevel(val value: Int) {
    init { require(value in 0..6) { "SRS level must be 0–6, got $value" } }
    fun isMastered(): Boolean = value == 6
}
```

**When to use value objects:**
- The raw type (Int, String, Float) has domain rules (e.g., 0..6, must be positive)
- The value has behavior (`.isMastered()`)
- You need compile-time prevention of swapping similar types

**When NOT to use:**
- Simple data bags — use data class
- Things that are just stored and displayed — plain type is fine

---

## 3. Enumerations and Presets for Fixed Domains

```kotlin
// domain/auth/model/AuthUser.kt
enum class SubscriptionStatus { FREE, TRIAL, ACTIVE, EXPIRED, CANCELLED }

// domain/settings/model/ReviewSettings.kt — validated data class with named presets
data class ReviewSettings(
    val successesToAdvance: Int = 1, // 1–3
    val forgotPenalty: Int = 2,      // 1–3
) {
    init {
        require(successesToAdvance in 1..3) { "Successes to advance must be between 1 and 3" }
        require(forgotPenalty in 1..3) { "Forgot penalty must be between 1 and 3" }
    }
    companion object {
        val EASY = ReviewSettings(successesToAdvance = 1, forgotPenalty = 1)
        val BALANCED = ReviewSettings(successesToAdvance = 1, forgotPenalty = 2)
        val RIGOROUS = ReviewSettings(successesToAdvance = 2, forgotPenalty = 3)
        val EXPERT = ReviewSettings(successesToAdvance = 3, forgotPenalty = 3)
    }
}
```

Review quality is a plain `Int` today: `0` = forgot, `1` = remembered (see `ReviewWordUseCase`).

---

## 4. Sealed Interfaces for State Machines

When a concept has mutually exclusive states with different data, use a sealed type. Real domain example — `domain/listening/model/ListeningSession.kt`:

```kotlin
sealed interface ListeningStep {
    data object Prompt : ListeningStep
    data object Pause : ListeningStep
    data object Answer : ListeningStep
    data object Example : ListeningStep
    data object Gap : ListeningStep
}

sealed interface ListeningTransition {
    data class Continue(val session: ListeningSession) : ListeningTransition
    data object Finished : ListeningTransition
}
```

See the `state-machines` skill for the reducer (`ListeningReducer`) and screen-state (`ReviewState`) patterns.

---

## 5. Domain Events (Target Architecture)

Not in the codebase yet — no `DomainEvent` type exists. If you introduce one, capture "something happened" with plain domain types so reactions stay decoupled:

```kotlin
// domain/src/commonMain/kotlin/domain/event/DomainEvent.kt (proposed)
sealed interface DomainEvent {
    val occurredAt: Long

    data class CardReviewed(
        override val occurredAt: Long,
        val wordId: Int,
        val sessionId: String,
        val quality: Int,          // 0 forgot, 1 remembered
        val previousLevel: Int,
        val newLevel: Int,
        val responseTimeMs: Long,
    ) : DomainEvent

    data class CardAdded(
        override val occurredAt: Long,
        val wordId: Int,
        val word: String,
        val translation: String,
    ) : DomainEvent

    data class StreakUpdated(
        override val occurredAt: Long,
        val newStreak: Int,
        val longestStreak: Int,
    ) : DomainEvent
}
```

---

## 6. Repository Interfaces (in :domain)

Repository interfaces live in domain. They depend only on domain types:

```kotlin
// domain/src/commonMain/kotlin/domain/word/repository/IWordRepository.kt (excerpt)
interface IWordRepository {
    // Streams — reactive, never fail directly (errors surface in VM via .catch)
    fun getAllWords(): Flow<List<Word>>
    fun getDueCards(): Flow<List<Word>>

    // Commands — suspend, always Try<T>
    suspend fun updateWord(word: Word): Try<Unit>
    suspend fun deleteWord(id: Int): Try<Unit>
    suspend fun addWords(words: List<Word>): Try<AddWordsOutcome>
    suspend fun syncWithRemote(): Try<Unit>
    suspend fun getTotalCount(): Try<Int>

    // Non-fallible queries
    suspend fun getWordById(id: Int): Word?
}
```

---

## 7. Data Source Interfaces (in :data, not :domain)

Data source interfaces are **not** in domain. They live in `:data` next to their implementations (e.g. `data/src/commonMain/kotlin/data/word/remote/IWordRemoteDataSource.kt`, `data/word/local/WordLocalDataSource.kt` → `IWordLocalDataSource`), because they speak data-layer types (`RemoteWord`, `WordEntity`). Repositories in `:data` depend on them; domain only sees repository interfaces.

---

## 8. Mapper Extension Functions (in :data)

Mappers convert between data layer types (remote models, DB entities) and domain models. Always in the data layer, in a `mapper/` package:

```kotlin
// data/src/commonMain/kotlin/data/word/mapper/WordMapper.kt

// DB Entity → Domain
fun WordEntity.toDomain(fallbackLanguage: Language = Language.ENGLISH, tagIds: List<Long> = emptyList()): Word = Word(
    id = id.toInt(),
    originalWord = originalWord,
    translation = translation,
    sourceLanguage = resolveLanguage(sourceLanguage, fallbackLanguage),   // sanitize at boundary
    level = level.toInt(),
    // ...
)

// Domain → Entity data (for writes)
fun Word.toEntityData(): WordEntityData = WordEntityData(...)

// data/src/commonMain/kotlin/data/tag/mapper/TagMapper.kt — Remote → Domain
fun RemoteTag.toDomain(): Tag = Tag(id = id, name = name, wordCount = wordCount, createdAt = createdAt, updatedAt = updatedAt)
```

**Rules:**
- Always sanitize/coerce values at the boundary (remote/entity → domain is the trust boundary)
- Mapper functions are extension functions, not classes
- Named `toDomain()` / `toEntityData()` / `toRemote()` — consistent naming
- Never call mappers from domain layer — only from data layer

---

## File Organization

```
domain/src/commonMain/kotlin/domain/
├── word/
│   ├── model/          Word.kt, ReviewWordResult.kt, ProgressStats.kt, LearningStage.kt, ...
│   ├── repository/     IWordRepository.kt, IReviewSyncRepository.kt
│   ├── add/            add-words pipeline models + use cases
│   └── usecase/        GetDueWordsUseCase.kt, ReviewWordUseCase.kt, ...
├── listening/
│   └── model/          ListeningSession.kt (ListeningReducer), ...
├── analytics/
│   ├── model/          StudyInsights.kt, StudySession.kt, ...
│   ├── repository/     IAnalyticsRecorder.kt, IAnalyticsStatsRepository.kt, IAnalyticsWordRepository.kt
│   └── usecase/
└── ... (ai, auth, settings, tag, study, subscription, ...)

core/src/commonMain/kotlin/core/error/DomainError.kt   ← DomainError lives in :core, not :domain
```

---

## Checklist

1. Zero imports from: data, presentation, platforms, composeApp, Ktor, SQLDelight, Koin, Compose (`:core` and `:utils` are allowed)
2. Domain models are plain `data class` with standard Kotlin types
3. Value objects use `@JvmInline value class` with `init { require(...) }` or a private constructor + factory
4. Sealed interfaces for mutually exclusive states with different data
5. Repository interfaces: suspend → `Try<T>`, stream → `Flow<T>`, non-fallible → `T?`
6. Mappers are extension functions in `:data` (`mapper/` package), named `toDomain()` / `toEntityData()` / `toRemote()`
7. Sanitize values at the remote/entity → domain boundary (coerce, clamp)
8. If you add domain events, use a sealed type with `occurredAt` and plain domain types
