---
name: analytics-feature
description: Build features on top of Lexicon's study analytics infrastructure — insights screens, motivational features, data visualizations, share cards, and coaching using the backend /api/v1/analytics endpoints (sync, 16 stat reads, insights-screen)
argument-hint: "<feature-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Analytics Feature Patterns

Use this skill when building any feature that consumes study analytics data (insights, milestones, coaching, share cards, charts, reports).

## Analytics Data Infrastructure

All analytics data lives on the **backend** (PostgreSQL). During a session the client records review events through `AnalyticsRecorderImpl`, which persists unsent sync requests in a local queue (`LexiconAnalyticsLocalQueue`) and POSTs them on session end; `RetryAnalyticsSyncUseCase` resends anything left in the queue. All stat reads come from backend API calls. The You tab reads one precomputed payload (`/insights-screen`) and caches it locally so it shows offline.

### Available Backend Endpoints

`lexicon.server` → `analytics/AnalyticsController.kt` (+ `analytics/insightsscreen/InsightsScreenController.kt`), all under `/api/v1/analytics`:

```
POST /api/v1/analytics/sync              → Bulk upload sessions + events
GET  /api/v1/analytics/insights          → Aggregate overview (cards, accuracy, time, sessions, mastered)
GET  /api/v1/analytics/daily-stats       → Daily breakdown (date range)
GET  /api/v1/analytics/difficult-words   → Highest error rate words
GET  /api/v1/analytics/most-reviewed     → Most frequently reviewed
GET  /api/v1/analytics/accuracy-by-level → Per-SRS-level accuracy
GET  /api/v1/analytics/accuracy-by-hour  → Hour-of-day accuracy
GET  /api/v1/analytics/accuracy-by-day-of-week → Day-of-week accuracy
GET  /api/v1/analytics/sessions          → Recent session history
GET  /api/v1/analytics/heatmap           → Activity calendar data
GET  /api/v1/analytics/level-transitions → Level change matrix
GET  /api/v1/analytics/words-mastered    → Recently mastered words
GET  /api/v1/analytics/language-stats    → Per-language-pair breakdown
GET  /api/v1/analytics/monthly-stats     → Monthly rollup
GET  /api/v1/analytics/response-time-trend → Weekly response time trend
GET  /api/v1/analytics/comeback-words    → Words recovered from big drops
GET  /api/v1/analytics/weekly-report     → This week vs last week summary
GET  /api/v1/analytics/insights-screen?tz= → Whole You tab payload (hero, coach cards, sections), computed server-side
```

### Client Data Flow

```
ReviewViewModel → Start/RecordReviewEvent/EndStudySessionUseCase → AnalyticsRecorderImpl (+ local queue) → POST /analytics/sync
InsightsCoachViewModel → Observe/RefreshInsightsScreenUseCase → IInsightsScreenRepository (local cache) ← GET /analytics/insights-screen
Other reads → IAnalyticsStatsRepository / IAnalyticsWordRepository → GET /analytics/*
```

### Existing Client Classes

```
domain/analytics/model/          → 18 models (StudyInsights, WordDifficulty, AccuracyByLevel, WeeklyReport, StudySession, ...)
domain/analytics/repository/     → IAnalyticsRecorder (write), IAnalyticsStatsRepository + IAnalyticsWordRepository (reads)
domain/analytics/usecase/        → 4 use cases: StartStudySession, RecordReviewEvent, EndStudySession, RetryAnalyticsSync
domain/insights/                 → InsightsScreen model, IInsightsScreenRepository, IDismissedCoachCardsRepository, InsightsScreenUseCases.kt
data/analytics/remote/           → IAnalyticsStatsDataSource / AnalyticsStatsRemoteDataSource, IAnalyticsWordDataSource / AnalyticsWordRemoteDataSource
data/analytics/remote/model/     → AnalyticsRemoteModels.kt (Serializable DTOs matching backend responses)
data/analytics/local/            → IAnalyticsLocalQueue / LexiconAnalyticsLocalQueue (unsent sync requests)
data/analytics/repository/       → AnalyticsRecorderImpl, AnalyticsStatsRepositoryImpl, AnalyticsWordRepositoryImpl
data/insights/                   → InsightsScreenDto, InsightsScreenRemoteDataSource, InsightsScreenLocalDataSource, InsightsScreenRepositoryImpl
feature/insights/                → coach/InsightsCoachViewModel, coach/InsightsUiMapper, coach/ui/YouScreen (+ sections), navigation/YouRoute, di/InsightsModule
composeApp/.../di/AnalyticsModule.kt → DI for analytics + insights data/domain components
```

## Adding a New Analytics Feature

### Step 1: Check if the backend endpoint already exists

The endpoints above are deployed. If your feature needs data that an existing endpoint provides, skip to Step 3. Something that belongs on the You tab usually goes into the `insights-screen` payload instead (backend `analytics/insightsscreen/` — `InsightsScreenService`, `InsightsScreenDtos.kt`, `SectionBuilders.kt`, coach `rules/`; client `data/insights/remote/InsightsScreenDto.kt` → `InsightsUiMapper`).

If you need a **new aggregation** (e.g., "words learned per week by language"):
1. Add a new `@Query` to `ReviewEventRepository.kt` or `StudySessionRepository.kt` on the backend
2. Add a method to the matching query class (`StudyActivityQueries.kt`, `AccuracyQueries.kt` or `WordProgressQueries.kt`)
3. Add an endpoint to `AnalyticsController.kt`
4. Add the response DTO to backend `AnalyticsDto.kt`
5. Add matching `@Serializable` response class to client `AnalyticsRemoteModels.kt`
6. Add method to `IAnalyticsStatsDataSource` + `AnalyticsStatsRemoteDataSource` (or the `Word` pair)

### Step 2: Add domain model + use case (if new data shape)

```kotlin
// domain/analytics/model/NewMetric.kt
data class NewMetric(val value: Int, val trend: Double)

// domain/analytics/usecase/GetNewMetricUseCase.kt
class GetNewMetricUseCase(
    private val statsRepository: IAnalyticsStatsRepository,
) : NoParamUseCase<NewMetric> {
    override suspend fun invoke(params: Unit): Try<NewMetric> =
        statsRepository.getNewMetric()   // add to IAnalyticsStatsRepository + AnalyticsStatsRepositoryImpl
}
```

If reusing existing endpoints, call the repository methods that already exist (`getStudyInsights()`, `getWeeklyReport()`, `getAccuracyByLevel()`, …).

### Step 3: Add to the Insights screen OR create a new screen

**Option A: Extend the You tab**

`InsightsCoachViewModel` renders the cached `insights-screen` payload (`InsightsCoachState.content: InsightsUiModel?`, plus `isRefreshing`, `error`, `isStale`, local `forecast`/`stages`). To add a card or section: extend the backend payload, `InsightsScreenDto`, the domain `InsightsScreen` model and `InsightsUiMapper`, then render it in `coach/ui/`. For a separately loaded async value, add a `UiState` field:

```kotlin
data class InsightsCoachState(
    // ... existing fields ...
    val newMetric: UiState<NewMetric> = UiState.Loading,
)

private fun loadNewMetric() {
    viewModelScope.launch {
        updateState { copy(newMetric = UiState.Loading) }
        getNewMetricUseCase(Unit).reduce(
            onSuccess = { copy(newMetric = UiState.Loaded(it)) },
            onFailure = { copy(newMetric = UiState.Error(it.toUserMessage(), it)) },
        )
    }
}
```

**Option B: New feature module** (for standalone screens like Wrapped, Share Cards)

Follow the `:feature:insights` module structure:
```
feature/newfeature/
├── build.gradle.kts                     # id("lexicon.kmp.feature-ui")
├── src/commonMain/kotlin/feature/newfeature/
│   ├── NewFeatureViewModel.kt           # BaseViewModel<State, Nothing>
│   ├── di/NewFeatureModule.kt           # viewModel { } + register in PresentationModule
│   ├── navigation/NewFeatureRoute.kt    # @Serializable route + NavGraphBuilder extension
│   └── ui/NewFeatureScreen.kt           # koinViewModel + state() + LexiconColumn
```

### Step 4: Register DI

New use cases → `composeApp/src/commonMain/kotlin/di/AnalyticsModule.kt`:
```kotlin
factoryOf(::GetNewMetricUseCase)
```
(The existing analytics use cases there are `singleOf` — legacy; new use cases use `factoryOf`, see `di-patterns`.)

New ViewModel → feature's `di/` module + include in `PresentationModule.kt`.

## Data Visualization Patterns

### Visual Style for Analytics

Analytics screens must feel **calm and informative** — data should be easy to scan without visual noise:
- Use generous whitespace between stat cards and sections
- Neutral surface colors as base — accent color only for key metrics or positive trends
- Numbers are the hero content — use `headlineMedium` Bold for primary values, `bodySmall` for labels
- Green (`Theme.colors.success`) for positive trends, `onSurfaceVariant` for neutral
- Cards with `Theme.elevation.low` (1dp) subtle shadow — data-heavy screens stay calm with minimal elevation
- Maximum 4 stat cards visible at once — avoid overwhelming the user

### Stat Cards

There is no shared `StatCard` composable — the old Insights screen and its `StatCard` were deleted; the You tab builds its cards in `feature/insights/coach/ui/` (`WeekCard.kt`, `WordsKnownCard.kt`, `CoachCardItem.kt`, …). Base pattern for a new one (extract it into `:design-system` once a second screen needs it):
```kotlin
// Clean stat card — label on top, large value, optional trend subtitle
@Composable
fun StatCard(icon: ImageVector, title: String, value: String, subtitle: String?, modifier: Modifier = Modifier) = Card(
    modifier = modifier,
    shape = RoundedCornerShape(Theme.shapes.medium),  // 12dp
    elevation = CardDefaults.cardElevation(defaultElevation = Theme.elevation.low),
) {
    Column(Modifier.padding(Theme.spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Theme.dimensions.iconSizeMedium))
            Spacer(Modifier.width(Theme.spacing.xs))
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(Theme.spacing.xs))
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        subtitle?.let {
            Spacer(Modifier.height(Theme.spacing.xxs))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Theme.colors.success)
        }
    }
}
```

### Stat Card Grid

Arrange stat cards in a 2-column grid with consistent spacing:
```kotlin
// 2-column grid with 16dp gap
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
    StatCard(modifier = Modifier.weight(1f), ...)
    StatCard(modifier = Modifier.weight(1f), ...)
}
Spacer(Modifier.height(Theme.spacing.md))
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
    StatCard(modifier = Modifier.weight(1f), ...)
    StatCard(modifier = Modifier.weight(1f), ...)
}
```

### Progress Bars (accuracy, completion)

```kotlin
// Rounded progress bar matching card radius
LinearProgressIndicator(
    progress = { (accuracyPercent / 100.0).toFloat() },
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Theme.shapes.small)),
    trackColor = MaterialTheme.colorScheme.surfaceVariant,
)
```

### Charts

For richer charts (line, bar, heatmap), evaluate:
1. **Compose Canvas** — custom drawing for simple charts (bar charts, sparklines)
2. **Vico** (`com.patrykandpatrick.vico`) — KMP charting library if complex charts needed
3. **Custom Compose** — heatmap grids, streak calendars using `LazyVerticalGrid`

Chart visual rules:
- Minimal gridlines — use light `outlineVariant` color, no heavy borders
- Data points and lines in `primary` color — keep charts monochromatic unless comparing categories
- Axis labels in `labelSmall`, `onSurfaceVariant` color
- Generous padding around charts: `Theme.spacing.md` (16dp) inside the card
- Wrap charts in cards with same 12dp radius as all other cards

### Shareable Image Cards

```kotlin
// Render Compose content to Bitmap for sharing
val imageBitmap = remember { ImageBitmap(width, height) }
Canvas(imageBitmap) { /* draw card content */ }
// Share via platform share sheet
```

## Motivational Feature Patterns

### Milestone Detection

Check milestones after each session end:
```kotlin
// Proposed — Milestone / CheckMilestonesUseCase don't exist yet
class CheckMilestonesUseCase(
    private val repository: IAnalyticsStatsRepository,
) : NoParamUseCase<List<Milestone>> {
    override suspend fun invoke(params: Unit): Try<List<Milestone>> =
        repository.getStudyInsights().map { insights ->
            buildList {
                if (insights.totalCardsReviewed >= 100 && !wasPreviouslyAchieved("100_cards"))
                    add(Milestone.CardsReviewed100)
                if (insights.wordsMasteredCount >= 10 && !wasPreviouslyAchieved("10_mastered"))
                    add(Milestone.WordsMastered10)
                // ...
            }
        }
}
```

### Weekly Report Push Notification

Computed on the backend (`WeeklyReportService`) → push notification with summary data; the same data is readable via `GET /analytics/weekly-report` (`IAnalyticsStatsRepository.getWeeklyReport()`).
Client receives notification → deep link `vokab://insights` (handled in `composeApp/.../notification/NotificationTapHandler.kt`) opens the You tab.

### Coaching Tips

Derive tips from pattern analysis:
```kotlin
// Proposed — server-side coach cards (insightsscreen/CoachEngine.kt + rules/) already cover most tips
class GetStudyTipsUseCase(
    private val statsRepository: IAnalyticsStatsRepository,
    private val wordRepository: IAnalyticsWordRepository,
) : NoParamUseCase<List<StudyTip>> {
    override suspend fun invoke(params: Unit): Try<List<StudyTip>> {
        val insights = statsRepository.getStudyInsights().getOrNull() ?: return Try.success(emptyList())
        val byLevel = wordRepository.getAccuracyByLevel().getOrNull().orEmpty()
        val byHour = wordRepository.getAccuracyByHourOfDay().getOrNull().orEmpty()
        return Try.success(deriveTips(insights, byLevel, byHour))
    }
}
```

## Feature Proposals Reference

See `doc/analytics-feature-proposals.md` for the full list of 10 proposed features with priority matrix and rollout phases.

## Error Handling

All analytics features must handle the offline case gracefully:
```kotlin
state.overview
    .onLoading { LoadingScreen(message = "Loading insights...") }
    .onError { msg, _ ->
        // Show friendly message — analytics are "nice to have"
        ErrorScreen(
            message = "Connect to the internet to see your study insights",
            retryLabel = "Try Again",
            onRetry = { viewModel.refresh() },
        )
    }
    .onLoaded { insights -> /* render */ }
```

Analytics features should **never block** the core study flow. If a GET fails, show empty state with retry. If a POST fails, silently drop (events are best-effort).
