---
description: Scaffold an end-to-end feature across Lexicon client (KMP) and Vokab backend (Spring Boot)
argument-hint: "<feature-name>"
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep", "Bash", "Agent"]
---

Scaffold the files for a new feature named "$ARGUMENTS" end-to-end across both the **Vokab backend** and **Lexicon client**.

## Project Locations

Read `.claude/infra.local.md` for project paths, build commands, and deployment details. Always read this file first.

## Phase 1: Research & Plan (DO NOT WRITE CODE YET)

You MUST complete this entire phase before writing any code.

1. **Clarify requirements** — ask the user what the feature needs to do
2. **Determine scope** — does this feature need:
   - Backend only? (new API endpoint, DB change, background job)
   - Client only? (UI feature using existing API)
   - Both? (new API + client integration)
3. **Find a reference feature** — use Glob/Grep to find a similar existing feature in both backend and client. Read all its files to understand the real patterns
4. **Check existing infrastructure** — can this extend existing endpoints, tables, services?
5. **Present the plan** as a structured list:
   - **Backend files** to create/modify (with full paths)
   - **Client files** to create/modify (with full paths)
   - **API contract** — HTTP method, path, request/response bodies
   - **DB changes** — new tables/columns/migrations or none
   - **DI registrations** — backend (Spring) and client (Koin)
   - **Navigation** — where the screen lives (if UI involved)
6. **STOP and wait for approval** before proceeding

## Phase 2: Backend (Spring Boot)

Work in the backend path from `infra.local.md`.

Build bottom-up:

### 2a. Database Migration (if new table/columns)
- Add Flyway migration: `src/main/resources/db/migration/V{next_number}__{description}.sql`
- `git fetch` and check the last V-number locally **and** on `origin/main` before picking one
- No H2 copy: tests use Testcontainers PostgreSQL; the local `h2` profile builds its schema from the entities

The backend is **packaged by feature**: everything for a feature lives side by side in
`src/main/kotlin/com/alirezaiyan/vokab/server/<feature>/` (see `words/`: `Word.kt`, `WordRepository.kt`,
`WordService.kt`, `WordDto.kt`, `WordController.kt`). Cross-cutting code is in `shared/`. Use an existing
package if the feature fits one; otherwise create a new package.

### 2b. Entity
- Location: `<feature>/<Name>.kt`
- JPA `@Entity` extending `shared/JpaEntity` (its KDoc explains the equals/toString rules)
- Relationships via `@ManyToOne(fetch = FetchType.LAZY)` with `@JoinColumn`

### 2c. Repository
- Location: `<feature>/<Name>Repository.kt`
- Extend `JpaRepository<Entity, Long>`
- Custom query methods follow Spring Data naming conventions
- Complex queries: `@Query` annotation with JPQL

### 2d. Service
- Location: `<feature>/<Name>Service.kt`
- `@Service` with constructor injection
- Business logic lives here, not in controllers
- Throw exceptions — `shared/GlobalExceptionHandler` maps them (`UserFacingException` for messages the user should see)

### 2e. DTOs
- Location: `<feature>/<Name>Dto.kt`
- Separate request and response data classes
- Validation: `@field:NotBlank`, `@field:Size`, `@field:Valid` on request DTOs

### 2f. Controller
- Location: `<feature>/<Name>Controller.kt`
- `@RestController` with `@RequestMapping("/api/v1/{feature}")`
- All endpoints return `ApiResponse<T>` wrapper (`success`, `data`, `message`, optional `code`)
- Auth: `@AuthenticationPrincipal user: AuthUser` (just `id`)
- Validate: `@Valid @RequestBody`
- Premium gates: `featureAccessService.hasActivePremiumAccess(user.id)`
- Rate limiting: add a named bucket to `shared/RateLimitConfig` (e.g. `getAiBucket`, `getSupportBucket`) and call `.consumeOrThrow { … }`
- No business logic — delegate to services
- An endpoint change also changes `openapi.json`: run `./gradlew test -PupdateOpenApi=true`

### Backend Patterns
```kotlin
// Controller pattern
@RestController
@RequestMapping("/api/v1/feature")
class FeatureController(
    private val featureService: FeatureService,
) {
    @GetMapping
    fun getFeature(@AuthenticationPrincipal user: AuthUser): ApiResponse<FeatureResponse> {
        val result = featureService.getFeature(user.id)
        return ApiResponse(success = true, data = result)
    }

    @PostMapping
    fun createFeature(
        @AuthenticationPrincipal user: AuthUser,
        @Valid @RequestBody request: CreateFeatureRequest,
    ): ApiResponse<FeatureResponse> {
        val result = featureService.createFeature(user.id, request)
        return ApiResponse(success = true, data = result)
    }
}

// Service pattern
@Service
class FeatureService(
    private val featureRepository: FeatureRepository,
) {
    fun getFeature(userId: Long): FeatureResponse { /* ... */ }
    fun createFeature(userId: Long, request: CreateFeatureRequest): FeatureResponse { /* ... */ }
}
```

### 2g. Security Configuration (if needed)
- Public endpoints: add to `SecurityConfig.kt` permitAll list
- Webhook endpoints: verify signatures in controller/service

### 2h. Backend Build & Verify
- Build command: `./gradlew build` (from backend path in `infra.local.md`)

## Phase 3: Client (KMP Lexicon)

Work in the Lexicon client project.

Build bottom-up:

Reference layout (copy it): the support feature — `domain/support/{model,repository,usecase}/`,
`data/support/{SupportRepositoryImpl.kt,local/,remote/}`, `composeApp/.../di/SupportModule.kt`,
`feature/support/` (screen, ViewModel, navigation, `di/SupportModule.kt`).

### 3a. API DTO
- Location: `data/src/commonMain/kotlin/data/<area>/remote/` (next to the remote data source)
- `@Serializable` data classes matching backend request/response DTOs

### 3b. Remote Data Source Interface (in data, same file or folder as the impl)
```kotlin
interface IFeatureRemoteDataSource {
    suspend fun getFeature(): FeatureDto
    suspend fun createFeature(request: CreateFeatureRequest): FeatureDto
}
```

### 3c. Remote Data Source Implementation (in data)
```kotlin
class FeatureRemoteDataSourceImpl(
    private val client: HttpClient,
) : IFeatureRemoteDataSource {
    override suspend fun getFeature(): FeatureDto = client.get("feature").body()
    override suspend fun createFeature(request: CreateFeatureRequest): FeatureDto =
        client.post("feature") { setBody(request) }.body()
}
```

### 3d. Domain Model
- Location: `domain/src/commonMain/kotlin/domain/<area>/model/`
- Pure Kotlin data class — no serialization annotations, no framework imports

### 3e. Mapper
- Extension functions: `fun FeatureDto.toDomain(): Feature`
- Located with data source or repository implementation

### 3f. Repository Interface (in domain)
- Suspend methods return `Try<T>`, streaming methods return `Flow<T>`

### 3g. Repository Implementation (in data)
- Depends on `IFeatureRemoteDataSource` (interface, not impl)
- Maps DTOs to domain models via extension function mappers
- Wraps calls in Try

### 3h. Use Case
- Implements `UseCase<P, R>` (suspend -> `Try<T>`) or `FlowUseCase<P, R>` (-> `Flow<T>`)
- Stateless — no mutable fields

### 3i. ViewModel
- Extends `BaseViewModel<FeatureState, FeatureEffect>`
- Single `data class` state, event sink pattern (public methods)
- `updateState { copy(...) }`, `emitEffect()`, `.reduce()`

### 3j. Screen
- `koinViewModel` + `viewModel.state()` + `OnEvents(viewModel.effects)`
- `LexiconColumn` scaffold
- Content composable: data + lambdas, VM method references as event sink

### 3k. DI Registration
Data + domain bindings in `composeApp/src/commonMain/kotlin/di/<Area>Module.kt`, added to `appModule()` in
`AppModule.kt`; the ViewModel in the feature module's `feature/<area>/di/` module (wired via `PresentationModule.kt`).
```kotlin
singleOf(::FeatureRemoteDataSourceImpl) { bind<IFeatureRemoteDataSource>() }
singleOf(::FeatureRepositoryImpl) { bind<IFeatureRepository>() }
factoryOf(::GetFeatureUseCase)
viewModelOf(::FeatureViewModel)
```

### 3l. Screen location
- New UI goes in a `:feature:<area>` module (plugin `lexicon.kmp.feature-ui`), not in `presentation`

### 3m. Navigation
- Add `@Serializable` route object/class
- Register in NavHost (or feature subgraph)

### 3n. Client Build & Verify
```bash
./gradlew composeApp:compileKotlinMetadata
```

## Phase 4: Tests

Delegate to `test-writer` agent for:
1. **Backend**: Service tests with MockK, integration tests with Spring Boot Test
2. **Client**: ViewModel tests with Turbine, UseCase tests with fake repositories, Repository tests with fake data sources, DataSource tests with MockEngine

Run all tests:
- Backend: `./gradlew test` (from backend path in `infra.local.md`)
- Client: `./gradlew composeApp:cleanAllTests composeApp:allTests`

## Phase 5: Deploy & Verify

Refer the user to `infra.local.md` for deployment commands (deploy backend, check status, tail logs, stream errors).

## Phase 6: Summary

After implementation, provide:
- All files created/modified (both projects, with full paths)
- API endpoint(s): HTTP method + path + request/response shape
- DB migrations applied (if any)
- How to test manually (curl examples or app flow)
- Tests written

## Rules

### Backend (Spring Boot)
- All endpoints return `ApiResponse<T>` wrapper
- No business logic in controllers — services only
- Validate request bodies with `@Valid`
- Use constructor injection (no `@Autowired`)
- Flyway migrations for all schema changes (both PostgreSQL and H2)

### Client (KMP Lexicon)
- Domain module: pure Kotlin — no Ktor, Compose, platform imports
- No `!!`, no try-catch for control flow, no `runCatching`
- All new code follows target patterns — BaseViewModel, UseCase<P,R>, Try<T>
- Design-system first — check existing components before creating new ones

### Both
- **Plan first, code second** — always get user approval
- **Reference feature** — read a similar existing feature before scaffolding
- **Commit often** — one logical unit per commit (backend commit, then client commit)
