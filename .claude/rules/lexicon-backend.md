---
description: Spring Boot backend quick reference for Lexicon — path, stack, architecture, conventions, build commands
---

# Lexicon Backend (lexicon.server)

**Path:** `~/projects/lexicon.server`
**Full docs:** `~/projects/lexicon.server/CLAUDE.md` and `~/projects/lexicon.server/.claude/` — `api.md`, `architecture.md`, `tech-stack.md`, `configuration.md`, `email.md`

---

## Tech Stack

Versions live in `~/projects/lexicon.server/gradle/libs.versions.toml` — check there, not here.

| Layer | Tool |
|-------|------|
| Framework | Spring Boot 4.x (Tomcat pinned in `build.gradle.kts` for CVEs) |
| Language / JVM | Kotlin 2.x, Java 21 toolchain (Gradle needs `JAVA_HOME` = JDK 21) |
| DB | PostgreSQL (prod + tests via Testcontainers), H2 only for the local `h2` profile; Flyway |
| Auth | JWT RS256 via JJWT (`RS256JwtTokenProvider`), stateless sessions; passkeys (WebAuthn) |
| Push | Firebase Admin SDK |
| Rate limit | Bucket4j |
| Testing | JUnit 5 + MockK |
| Coverage | JaCoCo (`jacocoTestReport` runs after `test`, prints line coverage) |

---

## Architecture

**Package by feature**, 3 layers inside each: Controller → Service → Repository. No shortcuts.
Packages under `src/main/kotlin/com/alirezaiyan/vokab/server/`: `admin`, `ai`, `analytics`, `auth`, `conversation`,
`credits`, `email`, `listening`, `mcp`, `notification`, `shared`, `study`, `subscription`, `support`, `user`, `wordrush`, `words`.
Entity, repository, service, DTO and controller for a feature sit side by side in its package (e.g. `words/Word.kt`,
`WordRepository.kt`, `WordService.kt`, `WordDto.kt`, `WordController.kt`). Cross-cutting code is in `shared/`.

```
Controllers   → @RestController, @RequestMapping("/api/v1/...")
Services      → @Service, @Transactional on writes
Repositories  → Spring Data JPA + custom JPQL/native SQL
```

**All responses wrapped** (`shared/ApiResponse.kt`):
```kotlin
data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String? = null,
    val code: String? = null,   // machine-readable ApiErrorCode, omitted when null
)
```

**Auth:** `JwtAuthenticationFilter` reads `Authorization: Bearer <token>` (RS256). Controllers take
`@AuthenticationPrincipal user: AuthUser`. Admin paths: `AdminAuthenticationFilter`, `X-Admin-Key` header.

---

## Key Conventions

**Error handling:** Throw exceptions → `shared/GlobalExceptionHandler` maps them, e.g.:
```kotlin
IllegalArgumentException, MethodArgumentNotValidException → 400
UserFacingException             → 400, message shown to the user
InsufficientCreditsException    → 402
RateLimitExceededException      → 429
UpstreamServiceException        → 502
AuthenticationException, AuthRejectedException, BadCredentialsException → 401
NoSuchElementException          → 404
DataIntegrityViolationException → 409
```
Read the handler for exact statuses before relying on one. Never return error details in body — use `message` (+ `code`).

**Transactions:** `@Transactional` on writes, `@Transactional(readOnly = true)` on reads. Avoid long transactions with external API calls.

**Database migrations:** Flyway manages schema — `ddl-auto: validate` (NEVER create/update). New schema change = new `.sql` file in `src/main/resources/db/migration/` with the next sequential V-number. `git fetch` first and check the last V-number on `origin/main` too. No H2 copy needed: the `h2` profile builds its schema from the entities.

**Analytics:** `EventService.track()` must never throw — fire-and-forget. Failures don't fail the primary operation.

**Security:** NEVER log sensitive data (passwords, tokens, emails). Validate webhook signatures. Rate-limit sensitive endpoints.

**Testing:** MockK (not Mockito). Backtick test names. Private factory functions for test data.

---

## Build Commands

```bash
cd ~/projects/lexicon.server

export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # default JDK 25 fails

./gradlew build                  # Full build + tests (Docker must be running)
./scripts/start-dev.sh           # Local dev server, in-memory H2 (`h2` profile)

./gradlew test                   # All tests (also writes JaCoCo report)
./gradlew test --tests "*.WordServiceTest"  # Single class
./gradlew test -PupdateOpenApi=true         # Rewrite openapi.json instead of failing on a diff
```

**Deploy:** `ali server` (git push + Docker rebuild on VPS)

---

## API Base URL

- **Local:** `http://localhost:8080/api/v1`
- **Production:** see `.claude/infra.local.md` (gitignored, not committed)
- **Health:** `/api/v1/health`

---

## Test Profile

Tests use Testcontainers PostgreSQL 17 + the real Flyway migrations (`ddl-auto: validate`); Docker must be running. New schema = new migration only, no test schema file. Config in `src/test/resources/application-test.yml`. Test security: `ControllerTestSecurityConfig` for controller tests (inject auth via `SecurityMockMvcRequestPostProcessors.authentication()`).
