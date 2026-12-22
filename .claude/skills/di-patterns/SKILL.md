---
name: di-patterns
description: Koin DI registration patterns for every layer — single vs factory vs viewModelOf, interface binding, module organization, and scope rules
argument-hint: "<layer or component to register>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon DI Patterns (Koin)

Registrations are split by area. `composeApp/src/commonMain/kotlin/di/AppModule.kt` only `includes(...)` them:

| Where | What |
|---|---|
| `composeApp/src/commonMain/kotlin/di/<Area>Module.kt` (`WordModule.kt`, `AuthModule.kt`, `AnalyticsModule.kt`, `NetworkModule.kt`, …) | Data sources, repositories, domain use cases for that area |
| `composeApp/src/commonMain/kotlin/di/PresentationModule.kt` | App-level presentation objects (`AppNavigationViewModel`, managers) + `includes(...)` of every feature module |
| `feature/<name>/src/commonMain/kotlin/feature/<name>/di/<Name>Module.kt` | That feature's ViewModels and feature-local use cases |
| `composeApp/src/{androidMain,iosMain,wasmJsMain,mobileMain}/kotlin/di/*PlatformModule.kt` / `MobileModule.kt` | Platform objects: DB driver + `LexiconDatabase`, platform `SecureStorage`, … |

Put a new registration in the module that owns the area — never straight into `AppModule.kt`.

---

## Scope Rules

| Layer | Scope | Reason |
|---|---|---|
| `DataSource` (remote) | `single` | Shared HTTP client; one instance per app |
| `DataSource` (local) | `single` | Shared DB connection; one instance per app |
| `Repository` | `single` | Stateless; safe to share across VMs |
| `UseCase` | `factory` | Stateless; cheap to create; avoids accidental state |
| `ViewModel` | `viewModel` | Tied to screen lifecycle; one per screen |
| `HttpClient` | `single` | One configured Ktor client for the whole app |

Existing modules differ on use cases: most are still `singleOf` (e.g. `ReviewWordUseCase`, `GetDueWordsUseCase` in `WordModule.kt`). That is legacy — new use cases use `factoryOf`.

---

## Registration Syntax

### Single (one instance, app-scoped)

```kotlin
// Bind implementation to its interface (preferred for new code)
singleOf(::AnalyticsStatsRemoteDataSource) bind IAnalyticsStatsDataSource::class   // AnalyticsModule.kt
singleOf(::ListeningRecorderImpl) bind IListeningRecorder::class                   // ListeningModule.kt

// With manual constructor args (when Koin can't auto-resolve, e.g. a scope or a non-injected value)
single<IWordRepository> {
    val uploadScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    WordRepositoryImpl(get(), get(), get(), get(), get(), uploadScope)            // WordModule.kt
}
```

Most existing modules use `single<IX> { Impl(param = get()) }` even where `singleOf(::Impl) bind IX::class` would work (e.g. `single<IWordLocalDataSource> { WordLocalDataSource(queries = get()) }`). Don't copy that for new code.

### Factory (new instance per injection)

```kotlin
factoryOf(::GetWordRushWordsUseCase)   // feature/study/.../di/StudyModule.kt
factoryOf(::ParseWordFileUseCase)      // Koin resolves constructor params automatically
```

### ViewModel

```kotlin
viewModelOf(::ReviewViewModel)          // feature/study/.../di/StudyModule.kt
viewModelOf(::AddWordsViewModel)        // feature/import/.../di/AddWordsPresentationModule.kt

// When params need grouping or explicit wiring
viewModel {
    StudyProgressViewModel(
        analyticsTracker = get(),
        /* ... */
        tagUseCases = StudyTagUseCases(getSkipTagSelector = get(), setSkipTagSelector = get()),
    )
}
```

---

## Full Layer Registration Example

```kotlin
// One area's DI block — order: DataSources → Repository → UseCases
fun fooModule() = module {
    // Data sources
    singleOf(::FooRemoteDataSource) bind IFooRemoteDataSource::class
    singleOf(::FooLocalDataSource) bind IFooLocalDataSource::class

    // Repository
    singleOf(::FooRepositoryImpl) bind IFooRepository::class

    // Use cases — factory, not single
    factoryOf(::GetFooUseCase)
    factoryOf(::SaveFooUseCase)
}

// feature/foo/.../di/FooModule.kt — ViewModels
fun fooFeatureModule() = module {
    viewModelOf(::FooViewModel)
}
```

Modules are functions (`fun wordModule() = module { }`, some take args like `networkModule(backendUrl)`), included from `appModule(...)` or `presentationModule()`.

---

## Current AppModule.kt Structure

```kotlin
fun appModule(
    backendUrl: String = "",
    platform: Platform,
): Module = module {
    includes(
        networkModule(backendUrl),          // HttpClient via HttpClientProvider
        authModule(backendUrl),
        wordModule(),
        notificationModule(backendUrl, platform),
        // ... tts, listening, addWords, credits, settings, onboarding, profile,
        // leaderboard, support, connectedApps, passkey, connectivity
        presentationModule(),               // includes every feature/*/di module
        analyticsModule(),
    )
}
```

`LexiconDatabase` and its driver are registered in the platform modules (`AndroidPlatformModule.kt`, `IOSPlatformModule.kt`, …), not here.

---

## Interface Binding Patterns

### One implementation per interface (most common)

```kotlin
singleOf(::AnalyticsWordRemoteDataSource) bind IAnalyticsWordDataSource::class
```

### Platform-specific

```kotlin
// composeApp/src/commonMain/kotlin/di/AuthModule.kt — common adapter over the platform storage
single<ISecureStorage> { SecureStorageAdapter(platformStorage = get()) }

// composeApp/src/androidMain/kotlin/di/AndroidPlatformModule.kt
single<SecureStorage> { AndroidSecureStorage(context) }

// composeApp/src/iosMain/kotlin/di/IOSPlatformModule.kt — Keychain
single<IOSPlatformSecureStorage> { IOSKeychainSecureStorage() }
single<SecureStorage> { get<IOSPlatformSecureStorage>() }
```

---

## Koin in Compose Screens

```kotlin
// Screen composable — get ViewModel via koinViewModel()
@Composable
fun FeatureScreen(
    onNavigateBack: () -> Unit,
    viewModel: FeatureViewModel = koinViewModel(),
) {
    val state by viewModel.state()
    // ...
}

// Pass non-ViewModel dependencies — inject via get() in composable only as last resort
// Prefer: pass through ViewModel constructor
```

---

## Anti-Patterns

```kotlin
// BAD — single for UseCase (hides accidental state, wrong lifecycle)
singleOf(::ReviewWordUseCase)  // should be factoryOf (existing WordModule still does this — legacy)

// BAD — factory for Repository (creates new DB connection per injection)
factoryOf(::WordRepositoryImpl)  // should be single

// BAD — manual get() chains inside single {} when singleOf works
single<IFooRepository> { FooRepositoryImpl(get(), get()) }  // prefer singleOf(::FooRepositoryImpl) bind IFooRepository::class

// BAD — registering in Screen composable directly
@Composable fun Screen() {
    val repo = KoinPlatform.getKoin().get<IWordRepository>()  // NEVER
}

// BAD — constructor property injection (field injection)
class ReviewViewModel : BaseViewModel<...>() {
    val useCase: ReviewWordUseCase by inject()  // NEVER — use constructor injection
}

// GOOD — constructor injection always
class FeatureViewModel(
    private val reviewWordUseCase: ReviewWordUseCase,
    private val getDueWordsUseCase: GetDueWordsUseCase,
) : BaseViewModel<FeatureState, FeatureEffect>()
```

---

## Feature Module DI

Each feature module already exports its own Koin module, included from `PresentationModule.kt`:

```kotlin
// feature/study/src/commonMain/kotlin/feature/study/di/StudyModule.kt
fun studyModule() = module {
    factoryOf(::GetWordRushWordsUseCase)
    viewModelOf(::ReviewViewModel)
    viewModel { StudyProgressViewModel(/* ... */) }
}

// composeApp/src/commonMain/kotlin/di/PresentationModule.kt
includes(authModule(), studyModule(), wordsModule(), profileModule(), settingsModule(), /* ... */)
```

---

## Checklist

1. DataSource → `singleOf(::Impl) bind IInterface::class`
2. Repository → `singleOf(::Impl) bind IInterface::class` (or `single<I> { Impl(...) }` when args can't be auto-resolved)
3. UseCase → `factoryOf`
4. ViewModel → `viewModelOf` (or `viewModel { }`), in the feature's `di/<Name>Module.kt`
5. Never field-inject with `by inject()` — always constructor inject
6. Never `get<T>()` inside a Compose composable — use `koinViewModel()` for VMs
7. New registrations go in the module that owns the area (`composeApp/.../di/<Area>Module.kt` or `feature/<name>/.../di/`), not `AppModule.kt`
8. `HttpClient` and DB driver are `single` — never `factory`
