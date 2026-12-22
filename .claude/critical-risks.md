# Critical Risks & Invariants — Handle With Care

> Areas where small mistake causes outsized damage: data loss, broken learning progress, silent failures, stuck app state. Read relevant section before touching these systems.

---

## 1. Spaced Repetition Algorithm (`ReviewWordUseCase`)

**Must never break:**
- `repetitions` MUST reset to 0 when word advances level
- Ease factor bounds: min 1.3, max 2.5 — tuned for algorithm convergence
- Level 6 interval grows exponentially via `(word.interval * easeFactor).toInt()` capped at 365 days
- Only `quality == 0` is FORGOT — any quality ≥ 1 is treated as REMEMBERED (intentional)

**Traps:**
- `word.interval` must never be 0 at level 6. If it is, `0 * easeFactor = 0` → word reviews every minute forever
- Float-to-Int truncation on interval calc loses fractional days — don't add rounding without testing convergence
- `LEVEL_INTERVALS[level] ?: 1` silently falls back to 1 minute if level key missing from map — never remove entries

**Invariant:** `interval > 0` and `easeFactor > 0` must hold at all times on every Word in DB.

---

## 2. Analytics Session Lifecycle — MOST CRITICAL

**Fundamental risk:** An **open** session's review events exist **only in memory** (`AnalyticsRecorderImpl.sessions`). App killed mid-session → that session's buffered events are permanently lost. Ended sessions are persisted (see below).

**In `AnalyticsRecorderImpl`:**
- `startSession()` / `recordReviewEvent()` write to an in-memory Mutex-protected `sessions` map
- `endSession()` removes the session from the map, skips empty sessions (0 cards, 0 events), and persists the request to the SQLDelight-backed `LexiconAnalyticsLocalQueue` **before** syncing; the queue is cleared only on sync success
- Pending queue is retried via `retryPendingSync()` (`RetryAnalyticsSyncUseCase`, called from `AppNavigationViewModel` on startup)
- `recordReviewEvent()` on non-existent session ID = **silent no-op** — no error, no warning

**In `ReviewViewModel`:**
- `startSession()` awaits `startSessionUseCase(...)` inline before the review becomes `Active` — events can't race session creation
- Events are guarded by `sessionContext`: `buildEventParams()` returns null when `sessionContext` is null, so no event is recorded without a session
- `onCleared()` ends an open session via `viewModelScope.launch(NonCancellable) { endSessionInternal(...) }`

**Do not:**
- Move `startSessionUseCase(...)` into a separate fire-and-forget `launch`
- Record events outside the `sessionContext` / `buildEventParams()` guard
- Remove Mutex from `AnalyticsRecorderImpl.sessions`
- Persist to `localQueue` after (instead of before) the sync attempt
- Change `endSession` to throw on network failure (must succeed locally even when sync fails)

**Resolved: level divergence** — `ReviewViewModel` now sends `result.newLevel` from `ReviewWordUseCase` to analytics, so recorded levels match the DB.

---

## 3. Auth Token Refresh — Race Conditions

**In `TokenRefreshManager`:**
- Uses Mutex for single-flight refresh (only one refresh in-flight at a time)
- After acquiring Mutex, double-checks if another caller already refreshed — do not remove this double-check
- Distinguishes `AuthenticationException` (clears tokens → forces logout) from transient errors (keeps tokens) — must preserve this distinction

**In `AuthInterceptor`:**
- Proactive refresh triggers when token expires in < 5 minutes — awaited **inline** (`tokenRefreshManager.refresh()`); on failure the request continues with the current token
- Concurrent requests are serialized by `TokenRefreshManager`'s Mutex + double-check, so only one refresh hits the backend

**In `RefreshAndRetryInterceptor`:**
- Refreshes and retries the request on 401/403 — the safety net when proactive refresh didn't happen in time

**Resolved: token expiry trap** — the backend returns `expiresIn` (`AuthDto` / `TokenService`), and `TokenManager.saveTokens` stores `tokenExpiresAt` only when `expiresInMs > 0`. If `expiresAt` is 0, proactive refresh is skipped and `RefreshAndRetryInterceptor` covers it.

**Do not:**
- Remove the Mutex/double-check in `TokenRefreshManager` (inline refresh relies on it to avoid N parallel refreshes)
- Remove `AuthenticationException` vs. transient-error distinction
- Change `getTokenExpiresAt()` to suspend function (called from synchronous context)

---

## 4. App Navigation State Machine (`AppNavigationViewModel`)

**State transitions:**
```
Auth(Verifying) → Ready | Onboarding(Guest) | Auth(LoginRequired) | Auth(LoginRequired, progress)
Onboarding(Guest) → FirstSession(isGuest = true) → Auth(LoginRequired, progress)
Onboarding(Guest) ⇄ Auth(LoginRequired, fromFirstRun = true)   ["I have an account" / back]
Auth(progress) → Onboarding(Setup) | Ready                     [sign-in; Ready if the account already had words]
Auth(no progress) → Ready | Onboarding(SignedIn)               [sign-in; onboarding flag, then word count]
Onboarding(SignedIn) → FirstSession(isGuest = false) → Onboarding(Setup)
Onboarding → VocabularyPreview → Ready
Any → Auth(LoginRequired)  [on logout]
```

Startup/post-auth decisions live in `DetermineAppStartupStateUseCase` and `DeterminePostAuthDestinationUseCase` (`domain/startup/usecase/`); the ViewModel maps their `AppStartupDestination` to `AppUiState`.

**Traps:**
- `hasCompletedOnboarding()` (read in `DetermineAppStartupStateUseCase`) is persisted flag — can be true even when user has no auth tokens (e.g., reinstall with Keychain surviving). Code handles this edge case explicitly; don't remove it.
- `getTotalCount()` (in `DeterminePostAuthDestinationUseCase`) failing returns 0 by default — sends user to Onboarding instead of skipping. Safe fallback.
- `markOnboardingCompleted()` called in multiple branches — if fails, subsequent logic assumes success. No compensation.

**Invariant:** `AppUiState.Ready` reached only if user authenticated AND onboarding complete. Never transition to Ready without both checks.

---

## 5. Word Sync & Deletion

**Sync strategy:** Backend = source of truth. `syncRemoteToLocal()` fetches remote words and resolves conflicts. Conflict resolver must remain deterministic — same inputs always pick same winner.

**Delete ordering:** Delete from backend FIRST, then local. Intentional — local delete fails after backend success → word re-appears on next sync (safe). Reverse (local first) → permanent phantom word.

**Partial failure risk:** `BatchUpdateLanguagesUseCase` updates words one by one. Fails on word #3 → words 1–2 updated and synced, 3–N not. No rollback. Code touching batch updates must tolerate partial success.

**Widget:** `DeleteWordsUseCase` refreshes daily widget after deletion via fire-and-forget. Widget refresh failure doesn't roll back deletion.

---

## 9. Tag System — Cascades & Reactivity

**Cascade ordering in `deleteTag()`:**
`TagLocalDataSource.deleteTag()` runs SQLDelight transaction: `deleteWordTagsForTag(id)` first, then `deleteTag(id)`. Reversing violates implicit FK constraint and leaves orphan `WordTagEntity` rows that can never be cleaned up.

**Atomic assignment in `setWordTags()`:**
`deleteWordTagsForWord(wordId)` followed by per-tag `insertWordTag()` calls — all inside one SQLDelight transaction. Adding error handling that returns early inside this transaction without rollback → words end up with no tags instead of previous assignment.

**Reactivity blast radius:**
Word list flows (`getAllWords`, `getDueCards`) use `combine()` with `countWordTags()` trigger. Every tag assignment/unassignment re-emits entire word list to all subscribers. Batch-assign operations must use `setWordTags()` (single transaction) not repeated `addTagToWord()` calls.

**Remote sync divergence risk:**
`syncTagsFromRemote()` calls `replaceAllTags()` (delete-all + re-insert). Wipes all local tag metadata but does NOT touch `WordTagEntity`. If remote sync succeeds but subsequent remote call to re-fetch word-tag mappings fails → local DB has tags with no associations — silent data loss.

**Do not:**
- Split `setWordTags()` transaction into separate suspend calls
- Add tag reads outside `getTagIdsForWord()` path (bypasses reactive trigger)
- Remove `countWordTags()` combine trigger from word flows — breaks live tag-count updates on word list screen

---

## 6. Settings Persistence (`SettingsLocalDataSourceImpl`)

**Type conversion traps:**
- DB stores Boolean as `Long` (0L or 1L). Equality check is `!= 0L` — any non-zero reads as true. Never write value other than 0 or 1 for boolean fields.
- DB stores `Int` fields as `Long`. `.toInt()` casts without bounds checks. TTS speaker IDs, minimumDueCards, ID fields must fit in 32-bit signed range.
- TTS speech rate: DB stores as `Double`, domain uses `Float`. Round-trip loses precision — don't compare persisted and in-memory values with `==`.

**Race condition:** TTS voice preference upsert is read-then-write with no transaction. Concurrent `setVoice()` calls for same language can lose data.

---

## 7. iOS Keychain (`IOSKeychainSecureStorage`)

**Memory safety:**
- All CF allocations scoped inside `memScoped {}` blocks — don't lift CF object creation outside these blocks
- `CFDataRef` created by `toCFData()` NOT manually released — known minor leak per save operation
- Never call `CFRelease()` on pointer that could be null — `requireNotNull` calls before release are load-bearing

**Token loss risk:**
- Migration from NSUserDefaults to Keychain runs on every token read until migration flag saved. Flag fails to persist → migration re-runs (idempotent but causes redundant writes)
- Keychain reads have no timeout — if Keychain locked (OS update, backup), app blocks
- `tokenExpiresAt` stored in NSUserDefaults (not Keychain) — not encrypted, not available during OS backup restrictions

**Invariant:** `ensureMigrationCompleted()` must be called before any Keychain read. Don't add Keychain reads that bypass this call.

---

## 8. `Try<T>` Error Handling (`core/common/Try.kt`)

**Non-obvious contracts:**
- `CancellationException` **always re-thrown**, never wrapped in `Failure` — coroutine cancellation works because of this. Never catch `CancellationException` inside `Try` transform.
- `Error` (JVM fatal) also re-thrown — don't catch `Error` and wrap in `Failure`
- `map()` and `flatMap()` catch all `Throwable` except above — bug in transform lambda becomes silent `Failure`, not crash
- `recover()` swallows original exception — stack trace of original failure not preserved in new `Failure`

**Do not:**
- Use `getOrThrow()` without handling `CancellationException` at call site
- Chain `.map { }.map { }.map { }` deeply — any lambda throws, original context lost
- Catch `CancellationException` inside lambda passed to `Try` operators

---

## 10. Batch Remote Operations — Sequential Request Anti-Pattern

**Bug this section prevents:** Batch tag assignment originally looped `assignWordTags(wordId)` for each selected word, sending N sequential HTTP requests. Two failure modes caused partial updates:

1. **Fail-fast partial failure:** `forEach { remoteDataSource.updateWordTags(wordId, tagIds).getOrThrow() }` — word #3 fails → words 1–2 updated and synced, 3–N not. No rollback. Client and backend inconsistent.
2. **JPA `@Version` optimistic locking failure:** Original `updateWordTags` endpoint loaded `Word` entity, called `wordRepository.save(word)` to persist tag changes. `save()` bumps `@Version`. Under concurrent load (sync + batch-assign), version mismatch → `OptimisticLockingFailureException` → random words silently fail.

**Rules:**

- **Never loop N sequential HTTP requests for batch mutations.** Always add dedicated batch endpoint (e.g., `POST /words/batch-assign-tags`) that processes all items in single `@Transactional` on server.
- **Never modify join table data by loading + saving parent entity.** Use native `@Modifying @Query` directly on join table — bypasses parent entity's `@Version` entirely.
- **Client batch local writes must also be single transaction.** Use SQLDelight `queries.transaction { wordIds.forEach { ... } }` — not `wordIds.forEach { queries.transaction { ... } }` (one transaction per word).

**Correct backend pattern (Spring Boot):**
```kotlin
// In WordRepository.kt
@Modifying
@Query(
    "DELETE FROM word_tags WHERE word_id IN :wordIds " +
        "AND word_id IN (SELECT id FROM words WHERE user_id = :userId)",
    nativeQuery = true
)
fun deleteWordTagsByWordIdsAndUserId(wordIds: List<Long>, userId: Long)

@Modifying
@Query(
    "INSERT INTO word_tags (word_id, tag_id) " +
        "SELECT w.id, :tagId FROM words w WHERE w.id IN :wordIds AND w.user_id = :userId " +
        "ON CONFLICT DO NOTHING",
    nativeQuery = true
)
fun insertWordTagsByWordIdsAndUserId(wordIds: List<Long>, tagId: Long, userId: Long)

// In WordService.kt
@Transactional
fun batchAssignTags(userId: Long, wordIds: List<Long>, tagIds: List<Long>): Int {
    if (wordIds.isEmpty()) return 0
    wordRepository.deleteWordTagsByWordIdsAndUserId(wordIds, userId)
    if (tagIds.isNotEmpty()) {
        wordRepository.insertWordTagsBulkByWordIdsAndUserId(wordIds, tagIds, userId)
    }
    wordRepository.touchByIdInAndUserId(wordIds, userId, Instant.now(clock))
    return wordIds.size
}
```

**Correct client pattern (KMP):**
```kotlin
// UseCase — single batch call, not a loop
override suspend fun invoke(params: BatchAssignTagsParams): Try<Int> = Try {
    tagRepository.batchAssignWordTags(
        wordIds = params.wordIds.map { it.toLong() },
        tagIds = params.tagIds
    ).getOrThrow()
    params.wordIds.size
}

// Local data source — single SQLDelight transaction
override suspend fun batchSetWordTags(wordIds: List<Long>, tagIds: List<Long>) {
    queries.transaction {
        wordIds.forEach { wordId ->
            queries.deleteWordTagsForWord(wordId)
            tagIds.forEach { tagId -> queries.insertWordTag(wordId, tagId) }
        }
    }
}
```

**Do not:**
- Use `forEach { singleItemRepository.doX(id).getOrThrow() }` for any remote batch operation
- Call `wordRepository.save(entity)` just to persist join table changes — use native SQL `@Modifying @Query` on join table directly
- Wrap each item in its own `queries.transaction {}` inside loop

---

## Risk Summary

| Area | Risk | Impact |
|------|------|--------|
| Analytics open session (in-memory until endSession) | **CRITICAL** | Silent loss of the in-progress session's events on crash |
| ReviewViewModel startSession ordering | **HIGH** | Events orphaned if startSessionUseCase is made fire-and-forget again |
| ReviewWordUseCase interval=0 at level 6 | **HIGH** | Mastered word reviews every minute forever |
| Token refresh single-flight (Mutex) | **HIGH** | Parallel refreshes / forced logout if Mutex or AuthenticationException distinction removed |
| Tag cascade delete ordering | **HIGH** | Orphan WordTagEntity rows that can never be cleaned up |
| Tag syncTagsFromRemote divergence | **HIGH** | Tag assignments silently lost if word-tag re-fetch fails |
| AppNavigationViewModel onboarding flag | **MEDIUM** | User stuck in wrong screen after reinstall |
| Batch remote op N sequential requests | **HIGH** | Partial failure leaves client/server inconsistent, no rollback |
| JPA @Version bump on join-table-only save() | **HIGH** | OptimisticLockingFailureException under concurrent load, random items silently fail |
| Batch word update partial failure | **MEDIUM** | Inconsistent local/remote state |
| Tag setWordTags partial transaction | **MEDIUM** | Words left with no tags instead of previous assignment |
| Tag reactivity blast radius (N re-emissions) | **MEDIUM** | UI lag when bulk-assigning tags via addTagToWord loop |
| Settings Long→Int cast | **MEDIUM** | Corrupted speaker ID on large ID values |
| iOS Keychain CFDataRef leak | **LOW** | Memory accumulation over many sessions |
| Try<T> transform error masking | **LOW** | Hard-to-debug silent failures |