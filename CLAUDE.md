# CLAUDE.md

Guides Claude Code in this repo.

## Project Overview

Lexicon = Kotlin Multiplatform (KMP) vocabulary app: Android, iOS and Web (wasmJs). Compose Multiplatform for UI, Clean Architecture + Event Sink MVVM.

## Build & Run Commands

```bash
./gradlew composeApp:assembleDebug                          # Android debug APK
./gradlew composeApp:linkDebugFrameworkIosSimulatorArm64     # iOS framework (simulator)
./gradlew composeApp:compileKotlinMetadata                   # Compile common code
./gradlew composeApp:cleanAllTests composeApp:allTests       # All tests, every target
./gradlew composeApp:testDebugUnitTest                       # Android (JVM) unit tests — what CI runs
./gradlew composeApp:wasmJsBrowserTest                       # Web tests — also in CI
./gradlew detekt                                             # Lint (root task, scans every module)
./gradlew checkModuleBoundaries                              # Module dependency rules (part of `check`)
./scripts/bump-version.sh --hotfix|--minor|--major           # Version bump
```

## Setup

Copy `local.defaults.properties` → `local.properties`. Fill backend URL, OAuth client IDs, RevenueCat keys, signing config. iOS: also run `./scripts/sync-ios-config.sh`.

## Module Architecture

### Current (mid-migration to feature modules)

```
composeApp        -> App entry, DI wiring (Koin), platform hooks
presentation      -> App shell: NavHost, tabs, remaining legacy screens; depends on every :feature:*
feature/*         -> :feature:{auth,subscription,leaderboard,profile,onboarding,study,settings,
                     words,import,insights,support} — screens, ViewModels, navigation, own Koin module
domain            -> Use cases, domain models, repository interfaces (`domain/<area>/{model,repository,usecase}`)
data              -> Repository impls, data source interfaces + impls, SQLDelight DB, Ktor, HttpClientProvider
core              -> Try<T>, UseCase/FlowUseCase, DomainError, BaseViewModel, UiState, OnEvents
platforms         -> expect/actual bridges (Firebase, notifications, SecureStorage)
design-system     -> Reusable Compose components, theming, OverlayHost
resources         -> Compose Multiplatform strings and assets
utils             -> Shared helpers
test              -> Shared fakes (`test/src/commonMain/kotlin/fakes/`) and test helpers
build-logic       -> Convention plugins (`lexicon.kmp.feature-ui` for new feature modules)
iosApp            -> Swift iOS entry
```

New feature code goes in a `:feature:*` module (plugin `lexicon.kmp.feature-ui` gives it `:domain`, `:core`,
`:design-system`, `:resources`), not in `presentation`.

Data flow: **View -> ViewModel -> UseCase -> Repository -> DataSource**
State flows back via Compose `mutableStateOf` snapshot state.

### Target (not built yet)

```
:app -> :feature:*
     -> :domain
     -> :core:{common,network,database,design-system,testing}
     -> :platforms, :resources
```

`:app` and the `:core:*` split don't exist yet — today it's `composeApp` + `presentation` and one `:core`.

## Key Technical Details

- Dependency versions in `gradle/libs.versions.toml`
- **Android SDK**: minSdk 24, compileSdk 37, targetSdk 36
- **DI**: Koin — `appModule()` in `composeApp/src/commonMain/kotlin/di/AppModule.kt` composes per-area modules (`wordModule()`, `supportModule()`, …; feature ones live in `feature/*/di/`)
- **Database**: SQLDelight (multiplatform)
- **Networking**: Ktor with auth interceptor + error interceptor + auto token refresh/retry on 401/403
- **Auth**: KMPAuth + Firebase Auth (Google OAuth, Apple Sign-In)
- **Subscriptions**: RevenueCat KMP
- **Navigation**: `org.jetbrains.androidx.navigation:navigation-compose` with bottom tabs
- **App versioning**: `versioning.properties`
- **Architecture vision**: `doc/architecture-vision.html`

## Architecture Rules

Patterns in `.claude/skills/` — load relevant skill for implementation. Guardrails:

| Layer | Contract | Skill |
|---|---|---|
| **ViewModel** | `BaseViewModel<State, Effect>`, single data class state, event sink (public methods), `updateState`/`emitEffect`/`.reduce()` | `viewmodel-patterns` |
| **Screen** | `viewModel.state()` (Compose-native), `OnEvents`, `LexiconColumn`, content composable with data+lambdas | `screen-patterns` |
| **UseCase** | `UseCase<P,R>` -> `Try<T>`, `FlowUseCase<P,R>` -> `Flow<T>`, stateless | `usecase-patterns` |
| **Repository** | suspend -> `Try<T>`, stream -> `Flow<T>`, interface in domain, impl in data | `repository-patterns` |
| **Data Source** | `I*DataSource` interface + impl both in `data/<area>/{local,remote}/` (domain sees only repository interfaces), mappers as extension functions | `repository-patterns` |
| **Error Handling** | `DomainError` sealed hierarchy, `Try<T>` propagation DataSource→Repository→UseCase→ViewModel, `UiState<T>` for async sections | `error-handling` |
| **DI** | `singleOf`/`factoryOf`/`viewModelOf`, interface binding, UseCase=factory, Repository=single (target for new code; existing modules still register many use cases with `singleOf`) | `di-patterns` |
| **Domain Model** | `@JvmInline value class` for invariants, pure data class, zero framework imports, domain events | `domain-model-patterns` |
| **State Machine** | `sealed interface` states, pure `Reducer.reduce(state, command)` function, ViewModel dispatches side effects | `state-machines` |
| **Navigation** | Type-safe `@Serializable` routes, `OverlayHost` for dialogs/sheets | `navigation-overlays` |
| **Design System** | Check existing components first, use `Theme.*` tokens, never hardcode | `design-system` |
| **Testing** | Turbine for VM, fakes over mocks, MockEngine for DataSource | `testing-patterns` |

### Module Boundaries (STRICT)

`./gradlew checkModuleBoundaries` (root `build.gradle.kts`, runs in `check`) catches forbidden `project(...)` dependencies of `:domain`, `:presentation` and `:design-system`. It does **not** check `:feature:*` or library dependencies — review those by hand.

- `domain` may depend only on `:core` (for `Try<T>`, `UseCase`, `DomainError`) and `:utils`
- `domain` must NEVER import from: `data`, `presentation`, `platforms`, `composeApp`
- `domain` must NEVER reference: SQLDelight, Ktor, Koin, Compose, Android, iOS APIs
- `presentation` and `:feature:*` must NEVER import from: `data` (only through `domain`)
- `design-system` must NEVER import from: `domain`, `data`, `presentation`

### Anti-patterns (NEVER use in new code)

- `!!` (non-null assertion) — use safe calls, Elvis, `requireNotNull` with justification
- `try-catch` for control flow — use Flow `.catch {}` or `Try<T>`
- Unnecessary `runCatching` — prefer `Try<T>`-returning APIs
- Sealed Event/Intent classes — use event sink pattern (public ViewModel methods)
- `collectAsStateWithLifecycle()` — use `viewModel.state()` (Compose-native)
- `LaunchedEffect` for effects — use `OnEvents(viewModel.effects)`
- Fragmented StateFlows — single `data class` state per screen
- Stateful use cases — no mutable fields
- Bare-throwing suspend methods — always return `Try<T>`
- `"format".format(args)` in common code — `String.format` is JVM-only; use `kotlin.math.round` + manual string construction or arithmetic formatting

## Testing

Test pyramid: ViewModel (Turbine) -> Repository (fakes) -> DataSource (MockEngine) -> UseCase

- Common tests: `composeApp/src/commonTest/kotlin/` — kotlin-test + coroutines-test + Turbine (nearly all tests live here, feature modules included)
- Android-only tests: `data/src/androidUnitTest/` (there is no `composeApp/src/androidTest`)
- E2E: Maestro flows in `maestro/`
- **Fakes over mocks** — manual fakes for all deps
- **Shared fakes**: `:test` module, `test/src/commonMain/kotlin/fakes/` (there is no `:core:testing` yet)
- Tests required for all new code: ViewModel + UseCase minimum

## Branches (git flow)

| Branch | Holds | Who writes to it |
|---|---|---|
| `main` | Only the code live on the stores | Fast-forwarded to a `vX.Y.Z` tag once that version is live |
| `develop` | Everything finished and merged; the default branch | Day-to-day commits, feature merges and PRs |
| `release/X.Y.Z` | A version in testing or store review | Created by `bump-version.sh` on `develop`; fixes for that version only |
| `hotfix/*` | An urgent fix for the live version | Cut from `main` |

- Start work from `develop` and merge back into `develop`. PRs target `develop`. Never commit to `main`.
- `release/*` and `hotfix/*` are the only branches CI deploys from.
- Release, go-live and hotfix steps: `bump-version` skill.
- `lexicon.server` is not on a store and still works on `main`.

## CI/CD

GitHub Actions, `.github/workflows/`:
- `ci.yml` — main pipeline, runs on `develop`, `release/*`, `hotfix/*` and PRs; deploys only from `release/*` and `hotfix/*`: detekt → `testDebugUnitTest` + `wasmJsBrowserTest` → kover; `test-ios`; build/deploy Android, Web, iOS; Maestro
- `maestro.yml`, `release.yml`, `release-appstore.yml`

Secrets via `.github/actions/init-config/action.yml` (iOS signing: `.github/actions/ios-cert-setup`).

## Telegram

The app never talks to Telegram directly; support chat goes through lexicon.server, which relays to the Ops HQ
Support topic. Anything Telegram (admin notifications, support relay, webhook, bots, topics, tokens) is governed by the Telegram handbook: `~/projects/telegram-hub/README.md` (registry: `registry.json`, CLI: `tg`). Read it before changing any of it.

## Conventions

- All new code follows target patterns — never perpetuate legacy
- Old code migrates gradually (see `doc/architecture-vision.html`)
- Register new DI components in the area's Koin module (e.g. `feature/support/di/SupportModule.kt`) and make sure `appModule()` in `AppModule.kt` includes it
- Conventional commits, SOLID principles

## Workflow

- **Plan first**: Plan mode for tasks touching 3+ files or needing architectural decisions
- **Commit often**: One logical unit per commit, on `develop` (see Branches)
- **Use skills**: Auto-trigger on context, contain canonical patterns
- **Use agents**: `architecture-reviewer` (boundary checks), `test-writer` (generate tests), `kmp-navigator` (trace flows), `migrator` (migrate patterns), `screen-redesigner` (redesign screens), `e2e-feature` (full-stack features), `domain-designer` (design value objects/interfaces), `analytics-auditor` (analytics session lifecycle correctness)
- **Break large tasks**: Delegate independent work to subagents
- **Custom commands**: `/test`, `/build`, `/review`, `/new-feature`, `/plan` (plan before coding), `/migrate` (legacy→target patterns), `/risk-check` (pre-merge safety check)