# Lexicon App — Critical Functionality Reference

> Use before implementing any feature, fix, or refactor. Cross-reference with skills in `.claude/skills/` for implementation patterns.

---

## What the App Is

Lexicon = **offline-first, multilingual vocabulary learning app** for Android, iOS and web (KMP, wasmJs). Users add words, study via 7-level spaced repetition, track progress through analytics. Supports Google/Apple Sign-In, cloud sync, leaderboards, TTS, AI-powered import, subscriptions (RevenueCat), push notifications.

---

## App Startup Flow

```
App Launch
  └─ AppNavigationViewModel (initial AppUiState.Auth(phase = AuthPhase.Verifying))
       ├─ DetermineAppStartupStateUseCase → AppStartupDestination
       │    ├─ Ready        → AppUiState.Ready (Today | Practice | Words | You tabs)
       │    ├─ FirstRun     → AppUiState.Onboarding(stage = Guest) — nobody has used the app on this device
       │    ├─ SaveProgress → AppUiState.Auth(LoginRequired, progress) — a guest learned words, now asked to sign in
       │    └─ RequiresAuth → AppUiState.Auth(LoginRequired) — signed out after finishing onboarding
       ├─ Guest first run → words picked → AppUiState.FirstSession → Auth(progress) → sign in → Onboarding(Setup) | Ready
       └─ Signed in, onboarding not completed → DeterminePostAuthDestinationUseCase (word count) → Onboarding(SignedIn) | Ready
```

**Key files**: `presentation/src/commonMain/kotlin/presentation/viewmodel/AppNavigationViewModel.kt`, `domain/src/commonMain/kotlin/domain/startup/usecase/`

---

## Feature Areas

### 1. Study / Spaced Repetition

**How it works (7-bucket SM2-like algorithm):**

| Level | Name | Review interval |
|-------|------|----------------|
| 0 | Fresh | 1 minute |
| 1 | Learning | 10 minutes |
| 2 | Familiar | 1 day |
| 3 | Building | 3 days |
| 4 | Almost | 7 days |
| 5 | Strong | 14 days |
| 6 | Mastered | 30+ days (grows exponentially) |

**Review result logic:**
- **Remembered** → increment repetitions; advance level when `repetitions >= successesToAdvance`; ease factor +0.1 (max 2.5)
- **Forgot** → drop by `forgotPenalty` levels; reset repetitions; ease factor -0.2 (min 1.3)

**Presets**: `ReviewSettings.EASY / BALANCED / RIGOROUS / EXPERT` exist, but `SpacedRepetition.kt` and `GetReviewSettingsUseCase` hard-code `BALANCED` (successesToAdvance 1, forgotPenalty 2) — not user-configurable today
**Key use case**: `ReviewWordUseCase`
**ViewModels**: `ReviewViewModel`, `StudyProgressViewModel`

Study sessions tracked: start time, end time, cards reviewed, accuracy, completion status.

---

### 2. Authentication

**Providers**: Google OAuth, Apple Sign-In
**Storage**: JWT tokens in platform secure storage (Android Keystore / iOS Keychain)
**Subscription statuses**: FREE, TRIAL, ACTIVE, EXPIRED, CANCELLED

**Use cases**: `LoginWithGoogleUseCase`, `LoginWithAppleUseCase`, `VerifySessionUseCase`, `LogoutUseCase`, `DeleteAccountUseCase`, `GetFeatureAccessUseCase`

On login: sync words from backend → init push notifications → init RevenueCat.

---

### 3. Word Management

**Word model fields**: `id`, `originalWord`, `translation`, `description`, `sourceLanguage`, `targetLanguage`, `level` (0–6), `easeFactor`, `interval`, `repetitions`, `lastReviewDate`, `nextReviewDate`, `dateAdded`, `tagIds` (List<Long>)

**Key operations**:
- CRUD: `GetAllWordsUseCase`, `UpdateWordUseCase`, `DeleteWordUseCase`, `DeleteWordsUseCase`
- Filtering: `GetDueWordsUseCase`, `GetWordsByStageUseCase`, `GetDueWordsByTagUseCase` (filter due cards by tag)
- Bulk: `BatchUpdateLanguagesUseCase`, `DeleteWordsUseCase` (with progress)
- Duplicate detection: `WordDraft.key` (`DraftKey` of lowercased term + translation), applied in `AddWordsUseCase`
- Progress stats: `GetProgressStatsUseCase` → counts per level, due count

**Sync**: `SyncRemoteToLocalUseCase` (backend = source of truth on fresh sync)

**Tags**: Words carry `tagIds: List<Long>` populated by joining `WordTagEntity` at query time. Tag assignment separate — use `AssignWordTagsUseCase`.

---

### 3b. Tag System

Tags let users organise vocabulary and do focused study sessions on specific word groups.

**Domain model** (`domain/src/commonMain/kotlin/domain/tag/model/Tag.kt`):
```kotlin
data class Tag(val id: Long, val name: String, val wordCount: Long, val createdAt: Long, val updatedAt: Long)
```

**Database schema** (migration `5.sqm`):
- `TagEntity` — primary tag record
- `WordTagEntity (wordId, tagId)` — many-to-many junction table (composite PK)
- `wordCount` computed in SQL via `LEFT JOIN + COUNT()` on every tag read

**Repository**: `ITagRepository` (domain) / `TagRepositoryImpl` (data)
```
getTags(): Flow<List<Tag>>
createTag(name): Try<Tag>
renameTag(id, name): Try<Tag>
deleteTag(id): Try<Unit>           // cascades: deletes WordTagEntity rows first
assignWordTags(wordId, tagIds): Try<Unit>
addTagToWord(wordId, tagId): Try<Unit>
syncTagsFromRemote(): Try<Unit>
```

**Use cases** (all in `domain/src/commonMain/kotlin/domain/tag/usecase/`):
| Use case | Type | Purpose |
|----------|------|---------|
| `GetTagsUseCase` | `NoParamFlowUseCase<List<Tag>>` | Live tag list stream |
| `CreateTagUseCase` | `UseCase<String, Tag>` | Create new tag |
| `RenameTagUseCase` | `UseCase<RenameTagParams, Tag>` | Rename existing tag |
| `DeleteTagUseCase` | `UseCase<Long, Unit>` | Delete tag (cascades) |
| `AssignWordTagsUseCase` | `UseCase<AssignWordTagsParams, Unit>` | Atomically replace all tags on word |
| `GetDueWordsByTagUseCase` | `FlowUseCase<Long, List<Word>>` | Due cards filtered by tag |

**ViewModels** (in `feature/words/`):
- `TagManagerViewModel` — CRUD for tags; state: `TagManagerState(tags, isLoading, errorMessage)`
- `WordTagAssignmentViewModel` — tag assignment for single word; state: `WordTagAssignmentState(wordId, tags, selectedTagIds, isLoading, isSaving)`

**Screens/components** (in `presentation/`):
- `TagManagerScreen.kt` (`OverlayHost.showTagManagerScreen()`, opened from `WordManagerScreen`) — manager: create / rename / delete tags
- `TagAssignmentSheet.kt` (`TagChecklistContent`) — assign tags to a word (a `WordDetailPage` in `WordManagerScreen`; also used by `BatchTagAssignmentContent`)
- `TagsSection` (in `feature/study/ui/study/`) — tags as chips with word counts on the Practice tab (a tap launches tag-filtered review)

**Study integration**:
- `StudyProgressViewModel` subscribes to `GetTagsUseCase` → `state.tags` shown in `TagsSection`
- `ReviewSource.ByTag` → `LoadReviewQueueUseCase` (uses `GetDueWordsByTagUseCase`) — tapping a tag on the Practice tab launches review filtered to that tag's due words
- Word list flows (`getAllWords`, `getDueCards`) use `combine()` to re-emit when `WordTagEntity` rows change — tag assignment instantly refreshes all dependent screens

---

### 4. Import

One pipeline: source → `WordDraft` candidates → shared review → `AddWordsUseCase` (the single write path) → local DB + upload queue. Full details in `doc/import-export.md`.

| Path | Producer | Notes |
|------|----------|-------|
| **Manual** | `ManualEntryViewModel` | One word at a time, no review |
| **File** | `ParseWordFileUseCase` + `VocabularyTextParser` | Any text file, ≤ 1 MB; CSV/TSV/;/\|, quoting, header, comments |
| **Photo** (premium) | `ExtractWordsFromImageUseCase` | v2 `/ai/extract-words`; Rotate button turns sideways photos upright first |
| **AI suggestions** (premium) | `SuggestWordsUseCase` | Level + topics → `/ai/suggest-vocabulary` |
| **Onboarding** | `AddStarterWordsUseCase` | Suggested words after sign-up |

**Before touching it:**
- Every add carries an explicit `LanguagePair`. There is no settings language; it was removed.
- The default pair comes from `ResolveAddWordsLanguagesUseCase`: last used, else the most common pair, else ask.
- Dedupe is (term, translation, learning language), ignoring case and spaces.
- Offline adds are queued and flushed on app start (`UploadPendingWordsUseCase`).
- UI: `AddWordsSheet` (sheet-scoped VMs via `ScopedViewModelStore`); host VM is `AddWordsViewModel` in `:feature:import`.

---

### 5. Analytics & Insights

**Events recorded per review**: sessionId, wordId, word/translation text, languages, rating (correct/incorrect), previousLevel, newLevel, responseTimeMs, timestamp.

**Session-level metrics**: totalCards, correctCount, incorrectCount, durationMs, reviewType, completedNormally.

**Insight reads** — no per-query use cases; these are repository methods (each backed by a `GET /analytics/...` endpoint):

| Repository | Methods |
|------------|---------|
| `IAnalyticsStatsRepository` | `getStudyInsights`, `getDailyStats`, `getStudyHeatmap`, `getRecentSessions`, `getWeeklyReport`, `getMonthlyStats`, `getResponseTimeTrend`, `syncToBackend` |
| `IAnalyticsWordRepository` | `getDifficultWords`, `getMostReviewedWords`, `getAccuracyByLevel`, `getAccuracyByHourOfDay`, `getAccuracyByDayOfWeek`, `getWordsMastered`, `getLanguagePairStats`, `getComebackWords`, `getLevelTransitions` |

**You tab** (`feature/insights/coach/` — `InsightsCoachViewModel` / `YouScreen`) reads `domain/insights` (`ObserveInsightsScreenUseCase`, `RefreshInsightsScreenUseCase`, `DismissCoachCardUseCase`), backed by `GET /analytics/insights-screen`; coach cards come from the backend `CoachEngine`.

`domain/analytics/usecase/` holds only the write side: `StartStudySessionUseCase`, `RecordReviewEventUseCase`, `EndStudySessionUseCase`, `RetryAnalyticsSyncUseCase`.

Analytics split across two repository interfaces: `IAnalyticsRecorder` (write) and `IAnalyticsStatsRepository` + `IAnalyticsWordRepository` (read).

---

### 6. Profile & Streaks

**ProfileStats**: `currentStreak`, `longestStreak`, `memberSince`, `weeklyActivity` (List<DayActivity>), `languages` (List<LanguagePair>).

**Avatar**: backend has `POST/DELETE /users/me/avatar`; no client avatar use cases exist.

**Streaks**: `GetStreakUseCase`, `RecordStreakActivityUseCase` (called on session completion).

---

### 7. Settings

All stored locally via `ISettingsRepository`:

| Setting | Type | Notes |
|---------|------|-------|
| App language | String | UI language |
| Theme mode | Light / Dark / System | |
| Notifications enabled | Boolean | Master toggle |
| Review reminders | Boolean | |
| Motivational messages | Boolean | |
| Daily reminder time | Time | |
| Min due cards threshold | Int | Minimum before reminder fires |
| Review difficulty | successesToAdvance (1–3), forgotPenalty (1–3) | Not persisted — hard-coded to `ReviewSettings.BALANCED` |
| TTS speech rate | Float 0.5–2.0 | |
| Per-language TTS voice | Map<lang, voice> | |

---

### 8. Text-to-Speech (TTS)

**States**: Idle → Downloading(code, progress) / Loading / Speaking → Idle or Error

**Operations**: `SpeakWordUseCase`, `DownloadTtsModelUseCase`, `DeleteTtsModelUseCase`, `GetTtsModelsInfoUseCase`

Language models downloaded on demand. Each platform uses own engine:
- Android: on-device TTS engine
- iOS: AVFoundation
- WASM: Web Speech API

Per-language voice selection and global speech rate (0.5–2.0×).

---

### 9. Notifications

**Types**: Review reminders, motivational messages, push via FCM (Android) / APNs (iOS).

**Setup flow**: `InitializePushNotificationsUseCase` → `RequestNotificationPermissionUseCase` → `RegisterPushTokenUseCase` (sends token to backend) → `ScheduleNotificationsUseCase`.

---

### 10. Leaderboard

Global ranking by streak / mastered words. Each `LeaderboardEntry`: rank, displayName, currentStreak, longestStreak, masteredWords, isCurrentUser, profileImageUrl.

---

### 11. Subscriptions (RevenueCat)

**Statuses**: FREE, TRIAL, ACTIVE, EXPIRED, CANCELLED (stored in `AuthUser.subscriptionStatus`)
**Plans**: Monthly, Annual, Lifetime
**Feature access**: `GetFeatureAccessUseCase` → `FeatureFlags` (e.g., `pushNotificationsEnabled`)

---

### 12. Onboarding

Collected: `targetLanguage`, `nativeLanguage`, `level`, `interests` → submitted via `SubmitPreferencesUseCase` → backend returns suggested vocabulary → user previews/approves → `AddStarterWordsUseCase` (through `AddWordsUseCase`, saves the pair as last used).

A new user picks words and does a first session as a guest, before signing in (`GetGuestProgressUseCase` tracks what they learned; signing in keeps it).

After sign-in, onboarding is skipped if the user already has words in local DB.

---

## Navigation Structure

**Main navigation**: Bottom tabs — Today | Practice | Words | You (`presentation/ui/AppShell.kt`). Settings, Account (`ProfileRoute`) and Subscription are pushed on top of a tab.

**Feature graphs**: `youGraph` (`YouRoute`), `profileGraph` (`ProfileRoute`), `subscriptionGraph` (`SubscriptionRoute`)

**App-level states** (AppNavigationViewModel):
- `Auth`, `Onboarding` (stage `Guest` / `SignedIn` / `Setup`), `FirstSession`, `VocabularyPreview`, `Ready` — transitions in `critical-risks.md` §4

**Key file**: `presentation/src/commonMain/kotlin/presentation/ui/NavigationGraph.kt`

---

## Backend API Surface (Summary)

| Domain | Endpoints |
|--------|-----------|
| Words | GET/POST `/words`, PATCH/DELETE `/words/{id}`, GET `/words/deleted`, POST `/words/batch-delete`, POST `/words/batch-update`, POST `/words/batch-assign-tags`, PUT `/words/{id}/tags` |
| Tags | GET `/tags`, POST `/tags`, PUT `/tags/{id}`, DELETE `/tags/{id}` |
| Auth | POST `/auth/google`, POST `/auth/apple`, POST `/auth/refresh`, POST `/auth/logout`, DELETE `/auth/delete-account`; passkeys under `/auth/passkeys` |
| Analytics | POST `/analytics/sync`; GET `/analytics/{insights,daily-stats,difficult-words,most-reviewed,accuracy-by-level,accuracy-by-hour,accuracy-by-day-of-week,sessions,heatmap,level-transitions,words-mastered,language-stats,monthly-stats,response-time-trend,comeback-words,weekly-report}`; GET `/analytics/insights-screen` |
| Users / Profile | `/users/me`, POST/DELETE `/users/me/avatar`, GET `/users/profile-stats`, GET `/users/feature-access`, GET `/users/feature-flags` |
| Notifications | POST `/notifications/register-token`, DELETE `/notifications/token/{token}`, GET/DELETE `/notifications/tokens`, POST `/notifications/{notificationLogId}/opened`; rescue under `/notifications/rescue` |
| Leaderboard | GET `/leaderboard` |
| Onboarding | POST `/onboarding/preferences` |
| Streak | GET `/streak`, POST `/streak/record` |
| AI | POST `/ai/extract-words`, `/ai/extract-vocabulary`, `/ai/suggest-vocabulary`, `/ai/translate-text`; GET `/ai/generate-insight` |
| Other | `/settings`, `/subscriptions`, `/credits`, `/listening`, `/word-rush`, `/support`, `/mcp/connections`, `/email`, `/events` |

---

## DI Entry Point

All modules registered in:
`composeApp/src/commonMain/kotlin/di/AppModule.kt`

Analytics split: `AnalyticsModule.kt` in same package.

---

## What Claude Should Know Before Touching Any Feature

1. **Study flow** touches `ReviewViewModel`, `StudyProgressViewModel`, `ReviewWordUseCase`, `IWordRepository`, `IAnalyticsRecorder` — all must stay in sync.
2. **Analytics** has **write side** (`IAnalyticsRecorder` / `AnalyticsRecorderImpl`) and separate **read side** (`IAnalyticsStatsRepository`, `IAnalyticsWordRepository`). Don't conflate.
3. **Auth state** drives entire app shell — changes to `AppNavigationViewModel` affect all feature entry points.
4. **Word model level field** = SR bucket (0–6), not UI display level — arithmetic has direct learning consequences.
5. **Sync** treats backend as source of truth. Local DB primary for offline reads; writes queued and synced.
6. **TTS state** = `StateFlow` on `ITtsRepository` — UI observes to show download progress, speaking indicator, etc.
7. **FeatureFlags** gate premium features — check `GetFeatureAccessUseCase` before adding subscription-gated features.
8. **Tags** = cross-cutting concern on `Word`. Word list flows re-emit on `WordTagEntity` changes — any operation touching `WordTagEntity` fires all word list collectors. Keep tag-assignment transactional (`setWordTags` = atomic: delete-all then insert-all).
9. **Tag deletion** cascades synchronously in SQLDelight (delete `WordTagEntity` rows first, then `TagEntity`) — words unaffected, `tagIds` simply empty on next query.