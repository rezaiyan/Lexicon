---
name: lexicon-project
description: Lexicon KMP operational snapshot — tech stack, build commands, key paths. Architectural contracts live in /CLAUDE.md.
---

# Project: Lexicon

**Last Updated:** 2026-11-10
**Canonical architecture rules:** `/CLAUDE.md` (module layout, layer contracts, anti-patterns)
**Patterns:** `.claude/skills/` (viewmodel-patterns, screen-patterns, usecase-patterns, repository-patterns, error-handling, testing-patterns, di-patterns, state-machines, navigation-overlays, design-system, domain-model-patterns, analytics-feature, motion, recomposition)

## Overview

Kotlin Multiplatform vocabulary learning app for Android, iOS and Web (wasmJs). Compose Multiplatform UI, Clean Architecture + Event Sink MVVM.

## Technology Stack

**Versions: read `gradle/libs.versions.toml`** — this file deliberately lists none, so it can't go stale.

| Category | Tool (version key in `libs.versions.toml`) |
|----------|------|
| Language | Kotlin (`kotlin`) |
| Build | AGP (`agp`) + Gradle KTS, convention plugins in `build-logic/` |
| UI | Compose Multiplatform (`compose-plugin`) |
| DI | Koin (`koin`) |
| Networking | Ktor (`ktor`) |
| Database | SQLDelight (`sqldelight`) |
| Navigation | org.jetbrains.androidx.navigation-compose (`navigationCompose`) |
| Auth | KMPAuth (`kmpauth`) + Firebase Auth (`firebaseAuth`), passkeys via PassKi |
| Subscriptions | RevenueCat KMP (`revenuecat-kmp`) |
| Serialization | kotlinx.serialization (`kotlinxSerialization`) |
| Testing | kotlin-test + coroutines-test + Turbine (`turbine`) |
| Lint | detekt (`detekt`) |
| Coverage | kover (`kover`) |

**Android SDK:** in `libs.versions.toml` (`android-minSdk`, `android-compileSdk`, `android-targetSdk`).

## Directory Structure

```
composeApp/      App entry, DI wiring (appModule()), commonTest/ holds almost all tests
presentation/    App shell: NavHost, tabs, remaining legacy screens
feature/         :feature:{auth,subscription,leaderboard,profile,onboarding,study,settings,words,import,insights,support}
domain/          Use cases, domain models, repository interfaces
data/            Repo impls, data source interfaces + impls, SQLDelight, Ktor, HttpClientProvider + interceptors
core/            Try<T>, UseCase, DomainError, BaseViewModel, UiState, OnEvents
design-system/   Reusable Compose components, theme tokens, OverlayHost
platforms/       expect/actual bridges (Firebase, notifications, SecureStorage)
resources/       Compose Multiplatform strings and assets
utils/           Shared helpers
test/            Shared fakes (test/src/commonMain/kotlin/fakes/)
build-logic/     Convention plugins (lexicon.kmp.feature-ui, lexicon.compose-app, …)
iosApp/          Swift iOS entry
doc/             Architecture docs (INDEX.md, architecture-vision.html, per-layer notes)
docs/            plans/, specs/, marketing/
maestro/         E2E flows
fastlane/        Android/iOS release automation
```

**Migration target** (see `/CLAUDE.md` → Target): `:app` → `:feature:*` → `:domain` → `:core:{common,network,database,design-system,testing}` → `:platforms`, `:resources`. `:app` and the `:core:*` split don't exist yet.

## Development Commands

| Task | Command |
|------|---------|
| Android debug APK | `./gradlew composeApp:assembleDebug` |
| iOS simulator framework | `./gradlew composeApp:linkDebugFrameworkIosSimulatorArm64` |
| Compile common code | `./gradlew composeApp:compileKotlinMetadata` |
| All tests, every target | `./gradlew composeApp:cleanAllTests composeApp:allTests` |
| Android unit tests (CI) | `./gradlew composeApp:testDebugUnitTest` |
| Web tests (CI) | `./gradlew composeApp:wasmJsBrowserTest` |
| Lint (detekt, all modules) | `./gradlew detekt` |
| Module boundary check | `./gradlew checkModuleBoundaries` |
| Coverage report | `./gradlew koverHtmlReport` (CI also runs `koverVerify`) |
| Version bump | `./scripts/bump-version.sh --hotfix\|--minor\|--major` |
| Sync iOS config | `./scripts/sync-ios-config.sh` |
| Deploy web | `./scripts/deploy-web.sh` |

## Setup

Copy `local.defaults.properties` → `local.properties` and fill in backend URL (`vokab.backend.url`), OAuth client IDs, RevenueCat keys, signing config. For iOS, also run `./scripts/sync-ios-config.sh`.

## Key Files

- **Config:** `gradle/libs.versions.toml`, `versioning.properties`, `local.properties`, `detekt.yml`, `detekt-baseline.xml`
- **DI entry:** `composeApp/src/commonMain/kotlin/di/AppModule.kt`
- **Architecture docs:** `doc/INDEX.md`, `doc/architecture-vision.html`
- **Plans:** `docs/plans/` (committed spec plans) and `.claude/plans/` (local, untracked)
- **App context (READ FIRST):** `.claude/app-context.md` — full feature map, domain rules, "what to know before touching any feature"
- **Critical risks:** `.claude/critical-risks.md`
- **Infra (local-only, gitignored):** `.claude/infra.local.md`

## CI/CD

Branches follow git flow (`/CLAUDE.md` → Branches): work on `develop`; `main` is only what is live on the stores; CI deploys from `release/*` and `hotfix/*`.

GitHub Actions in `.github/workflows/`: `ci.yml` (detekt → Android + web tests → kover; iOS tests; build + deploy Android, Web, iOS; Maestro), `maestro.yml`, `release.yml`, `release-appstore.yml`. Secrets via `.github/actions/init-config/action.yml`.
