# Voice Conversation Partner — Plan

**Date:** 2026-12-16 (revised: limits moved last) · **Status:** draft, not started · **Repos:** `Lexicon` (KMP app) + `lexicon.server`

A session-based speaking partner. The learner picks a language (plus optional scenario, level and
helpers), then talks out loud. The partner answers in that language with the voice we already ship.

**Build order:** the feature first, with **no credit, plan, turn-cap or rate-limit checks**.
All of that is one self-contained final phase (§12, Phase 8), added once the feature works.

---

## 1. Decisions taken (2026-12-16)

| Topic | Decision |
|---|---|
| Limits | **None until the last phase.** Phases 0–7 ship the feature open to every signed-in user with unlimited turns. |
| Pricing (last phase) | **Per session block.** Starting a session spends one block (proposed **5 credits ≈ 20 exchanges**). "Keep talking" spends another block. A block where the partner never replied is refunded. Details in §12. |
| Speech-to-text | **On-device sherpa-onnx ASR**, the same library as our Piper TTS. Audio never leaves the phone; only text reaches the server. |
| Partner helpers | **All on by default, each can be unchecked per session:** gentle corrections, weave in my due words, scenario/topic + level, end-of-session recap. |
| Turn-taking | **Hands-free.** The app listens on its own after each reply; voice-activity detection (VAD) ends the learner's turn. |
| Voice out | Existing on-device Piper TTS (`ITtsEngine` / `TtsRepositoryImpl`). |
| Platforms | Android + iOS. **Hidden on Web**: TTS there is a no-op, same as listening mode. |

## 2. What already exists (reuse, don't rebuild)

| Piece | Where | Use here |
|---|---|---|
| Credits, prices, balance UI | server `credits/*`, client `domain/credits/*`, `CreditsContent.kt` | **Last phase only** (§12). |
| LLM calls + cost metering | server `ai/AiClient`, `OpenRouterClient`, `AiUsage` (Haiku 4.5 via OpenRouter) | Add a multi-turn `chat()` call. `ai_usage` gives the real cost per turn for pricing. |
| Prompt-safe labels | server `ai/PromptLabel.asPromptLabel()` | Language, level and scenario labels. |
| Instruction screening | server `ai/instructions/InstructionGuard` | Only if custom free-text topics ship (v2). |
| Session persistence pattern | server `listening/ListeningSession` (`client_session_id` unique per user) | Same idempotency shape. |
| On-device TTS, 13 languages, 2-engine LRU | `platforms/tts/*`, `data/tts/TtsRepositoryImpl`, `LanguageModelMapping` | Speak replies. `synthesizeAndPlay` blocks until audio ends, which the turn loop relies on. |
| Model download + `.tar.bz2` extract | `platforms/.../AndroidModelFileManager`, `IosModelFileManager` | Download the ASR and VAD models the same way. |
| sherpa-onnx native libs | Android `libs/sherpa-onnx-1.13.8.aar`, iOS `sherpa-onnx.xcframework` cinterop | Same libs include the offline recognizer (Whisper) and Silero VAD APIs. **No new dependency.** |
| Add words | `domain/word/add/usecase/AddWordsUseCase` | "Save these words" from the recap. |
| Foreground hands-free audio session | `feature/study/listening/` | Lifecycle model: foreground only, pause on background. |

**Missing today:** speech-to-text, microphone capture, mic permissions (no `RECORD_AUDIO` /
`NSMicrophoneUsageDescription`), multi-turn LLM calls, and any server-side conversation state.

## 3. Architecture

```
 ┌──────────────────────── phone (Android / iOS) ────────────────────────┐
 │ mic ─► Silero VAD ─► utterance PCM ─► Whisper (sherpa-onnx) ─► text ─┐ │
 │                                                                      │ │
 │ speaker ◄─ Piper TTS (existing) ◄─ reply text ◄──────────────┐       │ │
 └──────────────────────────────────────────────────────────────│───────│─┘
                                                                │ HTTPS │ (text only)
 ┌──────────────────────── lexicon.server ──────────────────────│───────▼─┐
 │ ConversationController ─► ConversationService                          │
 │    ├─ conversation_sessions + conversation_turns (history)             │
 │    ├─ words module (due words for the session, read only)             │
 │    └─ AiClient.chat(system, history) ─► OpenRouter (Haiku 4.5)         │
 └────────────────────────────────────────────────────────────────────────┘
```

**Why the server keeps the history:** the client sends only the new utterance. The server owns the
transcript, so the client can't forge partner messages, and the turn cap can be added in the last
phase without changing the app's turn call. This makes the feature **server-authoritative and online-only**, a documented exception to
offline-first, like credits.

## 4. API contract (define first, build server first)

Base `/api/v1/conversations`, JWT auth, all responses wrapped in `ApiResponse<T>`.

### 4.1 `POST /api/v1/conversations` — start a session

```jsonc
// request
{
  "clientSessionId": "uuid",          // idempotency: a retry returns the same session
  "language": "de",                   // must be a language the user studies
  "nativeLanguage": "en",             // used for corrections and recap explanations
  "level": "A2",                      // A1..C2, optional (default: inferred B1)
  "scenario": "CAFE",                 // fixed list or "FREE_TALK"; null when the helper is off
  "options": { "corrections": true, "dueWords": true, "recap": true }
}
// 201 response
{
  "sessionId": 123,
  "opening": { "reply": "Hallo! Was darf es sein?" },
  "focusWords": ["bestellen", "die Rechnung"]    // empty when dueWords is off
}
```

Errors: `400` for an unsupported language or invalid scenario, `502` when the model fails.

### 4.2 `POST /api/v1/conversations/{id}/turns` — one exchange

```jsonc
// request
{ "clientTurnId": "uuid", "text": "Ich möchte einen Kaffee, bitte." }   // 1..500 chars after trim
// 200 response
{
  "reply": "Gern! Mit Milch oder ohne?",
  "correction": null                  // or { "original": "...", "corrected": "...", "note": "..." } in nativeLanguage
}
```

- Idempotent on `clientTurnId`: a retry after a dropped connection returns the stored reply and
  makes no second model call.
- `410 CONVERSATION_EXPIRED` for a session that is ended, or idle longer than 30 minutes.
- `404` when the session belongs to someone else (never leak that it exists).

### 4.3 `POST /api/v1/conversations/{id}/end` — finish (+ recap)

```jsonc
// 200 response (recap is null when the option was off or there were no learner turns)
{
  "recap": {
    "summary": "You ordered coffee and asked for the bill.",
    "mistakes": [{ "original": "...", "corrected": "...", "note": "..." }],
    "newWords": [{ "term": "die Rechnung", "translation": "the bill" }]
  }
}
```

Idempotent: a second call returns the stored recap. If it fails, the session still ends and
`recap` is null.

**Not in v1:** `GET` list or history of past sessions, and resuming after the app is killed.
Sessions are short and foreground-only.

## 5. Server design (`lexicon.server`)

### 5.1 Package and modularity

New feature package `conversation/` with `ConversationController`, `ConversationService`,
`ConversationSession`, `ConversationTurn`, repositories, DTOs, `ConversationPrompts` and
`ConversationReplyParser`.

`ModularityTest.allowedDependencies` gets `"conversation" to setOf("ai", "user", "words")`
(`credits` is added in the last phase). The `mcp`-never-reaches-`ai` rule is unaffected.

### 5.2 Cost visibility (no limits)

No credits are spent and nothing is capped. Every model call is still recorded in `ai_usage`
(`CONVERSATION_TURN`, `CONVERSATION_RECAP`), so real cost per session is known before pricing is
chosen in the last phase.

### 5.3 Data model — Flyway `V58__conversations.sql`

Check `origin/main` first; it ends at V57 today.

```sql
conversation_sessions(
  id bigserial pk, user_id fk users on delete cascade, client_session_id varchar(64),
  language varchar(16), native_language varchar(16), level varchar(8), scenario varchar(32),
  opt_corrections bool, opt_due_words bool, opt_recap bool,
  focus_words jsonb, status varchar(16) /* ACTIVE, ENDED, EXPIRED */,
  turns_used int, recap jsonb, started_at, last_turn_at, ended_at,
  unique(user_id, client_session_id)
)
conversation_turns(
  id bigserial pk, session_id fk on delete cascade, seq int,
  client_turn_id varchar(64), user_text text, reply text, correction jsonb, created_at,
  unique(session_id, client_turn_id), unique(session_id, seq)
)
```

- Turn writes lock the session row (`SELECT … FOR UPDATE`), so two concurrent turns get distinct
  `seq` numbers.
- Long model calls stay **outside** the transaction (same rule as `CreditCharger`): read the
  history, call the model, then store the turn in a short transaction.
- **Retention:** transcripts are deleted with the account (cascade). A nightly job deletes turns
  older than 90 days and keeps the session row and recap. Confirm the window (§10).

### 5.4 Multi-turn LLM call

- Add `fun chat(system: String, messages: List<ChatMessage>, operation: AiOperation): String?` to
  `AiClient`. `OpenRouterClient` already sends `messages`; it only needs a `system` message and a
  list instead of the single user message.
- New `AiOperation`s: `CONVERSATION_TURN(maxTokens = 400)`, `CONVERSATION_RECAP(maxTokens = 1500)`.
- History window: the last 24 messages, so a long session keeps a bounded prompt.

### 5.5 Prompt design (`ConversationPrompts`)

- **System prompt:** a friendly conversation partner who speaks only the target language at the
  given level. Replies are 1–3 short sentences, end with a question to keep the learner talking,
  never use lists or markdown (this is spoken), and the partner stays in the scenario. When asked
  something off-topic or harmful, the partner steers back in character.
- **Focus words (when on):** "Use these naturally when they fit, at most one per reply: …". The
  server picks up to 8 due words in that language with the existing `WordQueryService.listDue`
  (it needs a language filter added).
- **Corrections (when on):** the reply is JSON
  `{"reply": "...", "correction": {"original","corrected","note"} | null}`. Correct only real
  errors that matter at this level, with the note in `nativeLanguage`. Corrections are shown as text
  and never spoken.
- **Output parsing:** `ConversationReplyParser` is lenient. If the output isn't JSON, the whole text
  becomes `reply` with no correction. Strip markdown and emoji before returning, because Piper reads
  symbols out loud.
- **Learner text** goes inside a fenced user message, never into the system prompt. Labels go
  through `asPromptLabel()`. Scenarios come from a fixed enum (`FREE_TALK, CAFE, TRAVEL, SHOPPING,
  DOCTOR, JOB_INTERVIEW, SMALL_TALK, …`), so no free text reaches the system prompt in v1.
- **Recap prompt:** the transcript goes in; the JSON recap above comes out. `newWords` are only
  words the partner used that the learner probably doesn't know, with a translation into
  `nativeLanguage`. Words already in the user's list are filtered out on the server.

### 5.6 Input validation (not limits)

Trust-boundary checks only; these stay from the start because they protect data and prompts, not usage:

- `text` is 1–500 characters. Language must be one the user studies and is checked on the server.
- Sessions idle for more than 30 minutes become `EXPIRED` when next touched (lazy, like credit
  period settling), and the nightly job sweeps the rest.

### 5.7 Server tests

- `ConversationServiceTest` (MockK): start returns the opening, a failed opening leaves no active
  session, turns append in order, idempotent retries make no second model call, expiry, someone
  else's session returns 404.
- `ConversationReplyParserTest`: valid JSON, plain text, fenced JSON, markdown stripping.
- `ConversationControllerTest` with `ControllerTestSecurityConfig`: validation, error codes.
- Repository or integration test on Testcontainers: the `FOR UPDATE` path and the unique keys.
- OpenAPI snapshot: `./gradlew test -PupdateOpenApi=true`.
- Prompt eval: a script that runs about 30 scripted learner lines per language through the real
  model and checks reply length, target language, valid JSON and no markdown, the same idea as the
  existing guidance eval. Run it by hand before launch and whenever the prompt changes.

## 6. Client design (`Lexicon`)

### 6.1 Speech input on the device (`platforms`)

Thin primitives in `platforms`, each an expect/actual factory. **Orchestration stays in common
code** so it can be tested with fakes.

| Interface | Android actual | iOS actual | Web |
|---|---|---|---|
| `IMicrophone`: `fun capture(): Flow<FloatArray>` (16 kHz mono) | `AudioRecord`, source `VOICE_COMMUNICATION` (hardware echo cancellation) | `AVAudioEngine` input tap, converted to 16 kHz mono; `AVAudioSession` `.playAndRecord` + `.voiceChat` + `defaultToSpeaker` | unsupported |
| `IVoiceActivityDetector`: `accept(samples)`, `isSpeech()`, `popSegment(): FloatArray?` | sherpa-onnx `Vad` (Silero) | C API `SherpaOnnxCreateVoiceActivityDetector` | unsupported |
| `ISpeechRecognizer`: `initialize(modelDir)`, `transcribe(samples, language): String` | sherpa-onnx `OfflineRecognizer` (Whisper) | C API `SherpaOnnxCreateOfflineRecognizer` | unsupported |

- **Whisper is forced to the target language and the `transcribe` task.** Otherwise it tends to
  translate or switch language on accented speech.
- **Audio session handover on iOS:** `IosTtsEngine` plays through `AVAudioPlayer`. Check that it
  still plays at full volume under `.playAndRecord`. Set the session when the conversation starts
  and restore it when it ends, so listening mode and the review screen are unaffected.

### 6.2 Models

- **ASR (Phase 0 decision):** Whisper **small** int8, about 369 MB, downloaded once for every
  language. Each stream sets `max_tokens_per_second = 25`, which needs sherpa-onnx **2.0.4** (the
  1.13.8 build ignores it). Phase 4 upgrades the aar and rebuilds the iOS xcframework, then retests
  TTS. v1 languages: en de es fr it pt nl ru zh ar tr. Hindi stays off unless a real-voice test
  passes; Persian is untested.
- **Hallucination filter:** a transcript that is only a bracketed caption ("(Zuruf)") or repeats
  one token more than 3 times is dropped like an empty one.
- **VAD:** `silero_vad.onnx`, a small file.
- Generalize `ModelFileManager` (it is keyed by language today) with an `asr/` folder, or add a
  sibling `AsrModelFileManager` that reuses its download and extract code. Pick whichever diff is
  smaller.
- **Before a session can start,** both the TTS model for the language and the ASR + VAD models must
  be on the device. Otherwise the setup screen offers one combined download with progress and the
  size, and a Wi-Fi hint. Models appear in the existing voice-model settings so they can be deleted.

### 6.3 Turn loop (common, `data/conversation/voice/VoiceTurnLoop` behind a domain interface)

```
PartnerSpeaking ─(TTS done + 300 ms tail)─► Listening ─(VAD speech start)─► UserSpeaking
     ▲                                                                           │
     │                                                       (silence ≥ ~900 ms, tunable)
  Thinking ◄─(POST /turns)─ Transcribing ◄─────────────────────────────────────────┘
```

- **Half-duplex:** microphone samples are dropped while the partner speaks, plus a short tail.
  Interrupting the partner mid-reply (barge-in) is v2.
- **Silence timeout:** after about 20 s of no speech, go to `Paused` ("Tap to continue"), so an
  open phone on a table doesn't keep a session alive. Paused never calls the server.
- An empty or noise-only transcript (blank, or under 2 characters) is discarded locally. It never
  spends a turn.
- **"I'm done" button** ends the learner's turn at once for people who pause mid-sentence.
- **Faster first audio:** split the reply into sentences and speak them one after another, so the
  first sentence starts while later ones are still being synthesized. This uses the existing
  blocking `speak()`.
- **Latency budget:** VAD end of turn about 0.9 s, Whisper 0.5–2 s, LLM 1–2 s, Piper first sentence
  under 1 s, so about 3–5 s per exchange. The UI shows each phase so the wait reads as "thinking".
  Streaming LLM output is v2.

### 6.4 Domain (`domain/conversation/{model,repository,usecase}`)

- **Models:** `ConversationSetup(language, nativeLanguage, level, scenario, options)`,
  `ConversationOptions(corrections, dueWords, scenario, recap)` (all default `true`),
  `ConversationSession(id, focusWords)`, `PartnerReply(text, correction)`,
  `Correction`, `ConversationRecap`, `Scenario` (enum mirroring the server), and `VoiceInputEvent`
  (`Listening, SpeechStarted, Transcribing, Transcript(text), Silence, Error`).
- **Repositories:** `IConversationRepository` with `start`, `sendTurn` and `end`, each
  returning `Try<T>`. `IVoiceInputRepository` with `listen(language): Flow<VoiceInputEvent>`,
  `pause()` and `resume()`. `IAsrModelRepository` with present, download progress `Flow<Float>`
  and delete.
- **Use cases:** `StartConversationUseCase`, `SendConversationTurnUseCase`,
  `EndConversationUseCase`, `EnsureConversationModelsUseCase` (TTS for the language plus ASR and
  VAD), `SaveRecapWordsUseCase` (delegates to `AddWordsUseCase`).
- `DomainError` gets `Conversation.Expired`, mapped from the new error code in `HttpErrorMapper`.

### 6.5 Data (`data/conversation/`)

- `remote/ConversationRemoteDataSource` (Ktor) and its DTOs, plus `ConversationRepositoryImpl`.
- No SQLDelight tables. The server owns the transcript; the screen keeps the live bubbles in memory.

### 6.6 Feature module `:feature:conversation` (`lexicon.kmp.feature-ui`)

Three screens, with type-safe `@Serializable` routes and their own Koin module included in `appModule()`.

1. **Setup:** language (from the user's languages, only those with TTS), level, scenario chips,
   four helper checkboxes (all on), and the model download card when it's needed.
2. **Session:** a large animated "partner orb" whose state is visible (speaking, listening, hearing
   you, thinking, paused), live transcript bubbles, correction chips under the learner's bubble,
   focus words as small chips that tick off when used, and pause, "I'm done" and end buttons.
3. **Recap:** summary, mistakes, and new words with checkboxes, then "Save N words", which goes to
   the user's list in that language.

- **ViewModel:** `BaseViewModel<ConversationState, ConversationEffect>` with a pure
  `ConversationReducer` (sealed states: `Preparing(download), Starting, PartnerSpeaking, Listening,
  UserSpeaking, Transcribing, Thinking, Paused, Ending, Recap, Failed`). Side effects
  (TTS, mic, network) run in the ViewModel, following the `state-machines` skill.
- **Permissions:** Android `RECORD_AUDIO` in the manifest, requested at runtime from Setup, with a
  rationale and a settings link when it's denied forever. iOS `NSMicrophoneUsageDescription` in
  `Info.plist`. No speech-recognition permission is needed, because recognition runs on device.
- **Lifecycle:** foreground only, like listening mode. On background, the mic is released, TTS
  stops, and the session goes to `Paused`. The screen stays awake during a session.
- **Entry point (proposed):** a "Speak with a partner" card on the Study tab. Not shown on Web.
- **Analytics:** `conversation_started`, `conversation_turn`, `conversation_ended` (with turn count, options and duration), `conversation_recap_words_saved`,
  and `conversation_asr_empty` (noise rate, for tuning VAD).

### 6.7 Client tests

- Reducer: every transition, including pause on silence and an error mid-turn.
- ViewModel (Turbine) with fakes for the conversation repo, voice input and TTS.
- `VoiceTurnLoop` with a fake mic, VAD and recognizer: segments, discarding empty transcripts,
  half-duplex drop, silence timeout.
- `ConversationRemoteDataSource` with `MockEngine`: each endpoint and error code.
- `ConversationReplyParser` lives on the server only; the client receives structured fields.
- Test names: no commas (Kotlin/Native).
- Maestro: the setup screen renders and the permission prompt is handled. A real voice loop can't run on CI emulators, so it is checked by hand on real devices.

## 7. Phases

Each phase ends green (tests, detekt, `checkModuleBoundaries`) and is committed on `main`.

| # | Phase | Repo | Done when |
|---|---|---|---|
| **0** | **Spike: on-device ASR** — desktop, Android emulator and iOS simulator done 2026-12-16: **Whisper small + Silero VAD, go**; real-phone and real-voice check still open ([findings](2026-12-16-voice-partner-phase0-findings.md)) | Lexicon (debug screen) | On a mid-range Android phone and an iPhone: VAD segments speech, and Whisper tiny/base/small transcribe learner-accented de/es/fr/en. Accuracy, latency and size are written down, and a model is picked. **Go/no-go gate:** if accuracy is unusable, fall back to platform STT behind the same `ISpeechRecognizer`. |
| 1 | Multi-turn `AiClient.chat`, prompts, parser, prompt eval | server | Eval passes in 3+ languages. |
| 2 | Conversation API: V58 migration, service, controller, retention job, tests, OpenAPI | server | `./gradlew test` green. Deployed with `ali server`; health OK. |
| 3 | Client domain + data: models, repos, use cases, DTOs, error mapping | Lexicon | Unit tests green; a debug call against local or prod API works. |
| 4 | `platforms`: mic, VAD and ASR actuals (Android, iOS), model download, audio session | Lexicon | Debug screen transcribes live speech on both platforms. |
| 5 | `VoiceTurnLoop` + reducer + ViewModel | Lexicon | Tests green; full loop works on a device with debug UI. |
| 6 | `:feature:conversation` UI (setup, session, recap), permissions, entry points, analytics | Lexicon | `ux-reviewer` pass; manual sessions in 3 languages on Android and iOS. |
| 7 | Beta + tuning | both | Internal track. Real cost per session read from `ai_usage`; VAD silence threshold and prompt tuned. |
| **8** | **Credits, plan checks and usage limits (last)** — §12 | both | Blocks charged and refunded, turn cap, rate limit, upgrade prompts; tests green; old app builds still work. |

Phase 0 runs first because everything else depends on on-device ASR being good enough.
Phases 1–2 (server) can run in parallel with Phase 0 (client spike).

## 8. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Whisper on device is too inaccurate or slow for accented learner speech | Feature feels broken | Phase 0 gate; a larger model on capable devices; platform STT fallback behind the same interface. |
| Download size (TTS about 64 MB per language plus ASR) | Users drop off at setup | One-time combined download with the size shown, a Wi-Fi hint, deletable in settings. |
| Partner's voice is picked up by the mic (echo) in hands-free mode | Partner "hears itself" and burns turns | Half-duplex drop plus a tail, `VOICE_COMMUNICATION` / `.voiceChat` echo cancellation, empty-transcript discard. |
| iOS audio session conflicts with existing TTS and listening mode | Silent or quiet playback, broken other features | Set and restore the session around conversations; manual test of review and listening after a conversation. |
| LLM output that Piper can't read (markdown, emoji, long text) | Garbled speech | Prompt rules, server-side cleanup, `maxTokens = 400`. |
| **Unlimited paid AI calls before Phase 8** | Open cost: every turn is a paid OpenRouter call with no cap | Keep the feature on the internal/beta track (or behind a server switch `app.conversation.enabled`, like `MCP_ENABLED`) until Phase 8 lands; watch `ai_usage` daily. History window bounds cost per turn. |
| Used as a free general chatbot | Cost | In-character steering and fixed scenarios now; credits, cap and rate limit in Phase 8. |
| Privacy | Trust, store review | Audio never leaves the device. Transcript text is stored on the server for a limited time; update the privacy policy and store data-safety forms. |
| Builds from Phases 3–7 meet Phase 8 server errors (402, 409) they don't know | Stuck or confusing session | Phase 8 ships server and app together; old builds show the generic error. Unknown cost keys are already dropped (`keyedBy`). |

## 9. Verification before release

- Server: `./gradlew test` (JDK 21, Docker), deploy, then call `/health` and each endpoint against
  prod with a test account. After Phase 8: check the credit ledger rows and the refund path.
- Client: `./gradlew detekt composeApp:testDebugUnitTest composeApp:wasmJsBrowserTest
  checkModuleBoundaries`, and the iOS framework link.
- Real devices (Android and iPhone): full sessions in 3 languages; end with recap and save words;
  (after Phase 8: block used up, then extend, and out of credits); airplane mode mid-turn and retry; app to background and back; deny
  then grant the mic permission; check that review TTS and listening mode still work afterwards.

## 10. Open questions

Before Phase 2 or 6:

1. **Entry point:** is the Study tab card right?
2. **Transcript retention:** 90 days for turns, with recaps kept? Or delete turns when the session ends?
3. **Level:** let the learner pick it, or infer it from their word levels (0–6) by default?

Before Phase 8 (answer with `ai_usage` data from the beta):

4. **Block size and price:** is 5 credits for about 20 exchanges right?
5. **Premium perks:** longer blocks for premium, or the same for everyone?

## 11. Explicitly out of v1

Barge-in (interrupting the partner), streaming LLM replies, pronunciation scoring, custom free-text
topics (would need `InstructionGuard`), session history list or resume after the app is killed, Web
support, voice cloning or new voices.

## 12. Phase 8 — Credits, plan checks and usage limits (last)

Everything that limits use, in one phase. Nothing before it depends on this; the only API change
to existing calls is new error codes and a few extra response fields.

**Starting price estimate (replace with beta `ai_usage` numbers):** Haiku 4.5 is about $1/M input
and $5/M output tokens; a turn is roughly 1.9k tokens in and 120 out, about $0.0025, so 20 turns
plus a recap is about $0.06 per block.

### 12.1 Server

- **Credit action:** `CreditAction.CONVERSATION_BLOCK`, config
  `CONVERSATION_BLOCK: ${CREDITS_COST_CONVERSATION:5}`, plus `app.conversation.turns-per-block: 20`.
  `ModularityTest`: add `credits` to `conversation`'s allowed dependencies.
- **Start:** wrap the opening in `creditCharger.charge(userId, CONVERSATION_BLOCK) { … }`, so a
  failed opening is refunded. `402 INSUFFICIENT_CREDITS` (existing) when the user can't pay.
- **Turn cap:** migration `V<next>__conversation_limits.sql` adds
  `conversation_sessions.turns_left int check (turns_left >= 0)` and
  `conversation_blocks(id, session_id fk cascade, credit_transaction_id, replies_delivered, refunded, created_at)`.
  The turn call takes a slot under the existing `FOR UPDATE` lock and gives it back if the model
  call fails. At 0 it returns `409 CONVERSATION_BLOCK_USED_UP`.
- **Extend:** `POST /api/v1/conversations/{id}/extend` (idempotent on `clientExtendId`) spends a
  block and returns `{ "turnsLeft": 20, "blockCost": 5 }`. A block that ends with zero delivered
  replies is refunded lazily when the session ends or expires.
- **Response fields:** start returns `turnsLeft` and `blockCost`; each turn returns `turnsLeft`.
  The recap is included in the block price.
- **Plan check:** none extra. Free, trial and premium differ only by monthly allowance, which the
  wallet already handles. Add a tier rule here only if open question 5 asks for one.
- **Rate limit:** Bucket4j `getConversationBucket(userId)` (for example 1 turn per 2 s, 120 per
  hour) so a runaway client loop stops even with credits left. `429` with `Retry-After`.
- **Tests:** charge, refund on failed opening, cap at 0, extend, empty-block refund, rate limit,
  and the concurrent last-slot case on Testcontainers.

### 12.2 App

- `CONVERSATION_BLOCK` in the client `CreditAction`. `ConversationRepositoryImpl` calls
  `ICreditsRepository.invalidate()` after start, extend and any 402.
- `DomainError.Conversation.BlockUsedUp`, mapped from the new error code; `ExtendConversationUseCase`.
- **Setup screen:** cost line ("5 credits · about 20 exchanges · you have 23"); start disabled
  when unaffordable, with the existing upgrade prompt.
- **Session screen:** turns-left counter; a `BlockUsedUp` reducer state with a sheet offering
  "Keep talking · 5 credits" or "End & recap".
- A row in `CreditsContent` listing the conversation price; analytics event `conversation_extended`.
- **Tests:** reducer and ViewModel paths for block used up, extend, and out of credits; Maestro
  checks the cost line.

### 12.3 Rollout

Deploy the server first. Builds from Phases 3–7 never sent `extend` and will show the generic
error at the cap, so release the Phase 8 app build right after the server, and keep the feature
off the public track until both are out.
