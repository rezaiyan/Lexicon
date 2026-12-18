# Plan: Today revamp — from a word library to a daily path

**Date:** 2026-12-18 · **Branch:** `feature/voice-partner` (app), `main` (server) · **Status:** planned

## Why

Production data (2026-12-18):

- The median user with words has **never done a review**.
- Every big backlog (196–600 words) came from **one bulk add**; all 6 users with 100+ due quit for 14+ days.
- **69% of words** have no description: most cards are a bare word and a translation.

Already shipped toward this: daily pace (`add86e0e`), first 5-word review after onboarding and the
pace card after adding words (`18d14bbb`), example sentences and typed answers (`96180747`).

What is still wrong: the Study tab is a dashboard of options (ring, Start Review, tiles, tags,
stages) that assumes the learner knows what to do next. The Words tab calls brand-new words "Due".
Finishing a day has no moment. New words are quizzed before they were ever shown.

## Principles (each phase is checked against these)

1. **One obvious next step.** The home screen always has a single primary action.
2. **Today is finishable.** Show today's plan, never the whole pile. Done means done.
3. **Meet before test.** A new word is introduced before it is quizzed; first contact is not a failure.
4. **Use what you learn.** The words reviewed today are the words used in the game or the partner chat.
5. **Progress in words known and days, not percentages.**
6. **The learner sets the pace.** Every "how much" number is next to the control that changes it.

## Phases

Each phase ships on its own, behind no flag unless said, and ends with: detekt +
`checkModuleBoundaries` + `testDebugUnitTest` green, checked on the `showcase` emulator, committed.

### Phase 0 — Clickable mockup (decision gate)

An interactive page (artifact) of the Today path with real copy: home in its four states
(fresh day, mid-path, catching up, done), the Meet card, the Done screen with tomorrow's preview,
and the Words shelves. No Kotlin.

- **Done when:** Ali has reacted and the layout of Phases 3–4 is agreed. Changes to Phases 3–5 are
  made in this file before they start.

### Phase 1 — Visual fixes on today's screens (small, independent)

| # | Change | Where | Done when |
|---|--------|-------|-----------|
| 1.1 | **Words tab: no "Due" on new words.** Never-reviewed words show "Starts in N days" / "New today" (from `DailyPlan`); only learned words can say "Due". Add a **Lined up** filter chip next to the tags. | `presentation/.../settings/WordCard.kt` (`DueIn`, `word_due_now`), `VocabularyViewModel` (filter), `DailyPlan` (start day per waiting word) | A fresh import shows "Starts in…" rows; the Lined up chip lists exactly `plan.waiting` words. VM test for the chip count. |
| 1.2 | **Day done moment.** When the today bar fills: short confetti on the card, check icon, "Done for today · see you tomorrow". Played once per day. | `feature/study/ui/study/StatsSection.kt`, `ConfettiOverlay` (design-system), a "celebrated on" date in settings or VM state | Finishing the last word plays it once; reopening the tab the same day does not replay it. |
| 1.3 | **Catch-up as days.** Replace the two-line sentence with N dots (today highlighted) and "Back on track in N days". Tappable to the pace sheet as now. | `StatsSection.PaceNote` | Showcase account (catching up) shows dots; normal day shows the reserve line. |
| 1.4 | **First session title card.** Before the first card of `ReviewSource.FirstSession`: "Your first 5 words · about 2 min" for ~1 s; the completion screen says "Day 1 ✓". | `feature/study/ui/review/ReviewScreen.kt`, `ReviewCompletionContent.kt` | Seen on a fresh account (see Verification debt). |
| 1.5 | **Pace timeline.** On the add-words result, a row of small bars (words starting per day) under the pace selector; changing the pace reshapes it. | `ImportOutcomeContent.PaceCard`, `DailyPlan` (per-day starts) | 30-word add at 10/day shows 3 bars; switching to 30 shows 1. Unit test for the per-day split. |

### Phase 2 — The plan everywhere (app + server)

The pace exists only on the Study card. Everything else still counts the whole pile.

| # | Change | Where | Done when |
|---|--------|-------|-----------|
| 2.1 | **Widget** shows today's plan ("10 today · ~4 min"), not all due. | `domain/widget/usecase/GetDailyWidgetDataUseCase.kt` → `GetTodayPlanUseCase` (filter by focus), Android `DailyWordWidgetWorker`, `IosWidgetUpdater` | Widget count equals the Study badge. `GetDailyWidgetDataUseCaseTest` updated. |
| 2.2 | **Server due counting matches the plan.** Words never reviewed are not due; learned due words are capped like `DailyPlan`. Due pushes say "Your N for today · ~M min". | server `notification/DueBite.kt` (`DueWordQueries.dueWords`: `last_review_date > 0`), `NotificationContentBuilder` | A user with 400 fresh words and nothing learned gets no "due" push; integration test. **Check first** whether the daily goal is synced to the server; if not, use 10. |
| 2.3 | **Comeback push speaks in catch-up days**: "Back on track in 3 light days", not a raw number. | server comeback rescue copy (`notification/*Rescue*`, judge prompt) | Copy reviewed in the Monday digest; eval of 10 sample pushes. |
| 2.4 | **Reminder time after the first session.** On the Day 1 completion screen: "When should we remind you?" with 3 time chips, then the notification permission. | `ReviewCompletionContent`, settings `setDailyReminderTime` | Fresh account: picking a time stores it and asks permission once. |

### Phase 3 — Meet before test

| # | Change | Where | Done when |
|---|--------|-------|-----------|
| 3.1 | **Meet card.** First time a word appears in a session: word, audio (TTS), example sentence, translation, one "Got it" button. No rating. Then it joins the queue as a normal card later in the same session. | new `feature/study/ui/components/MeetCard.kt`; `ReviewViewModel` (queue: a fresh word yields Meet then Quiz); `LoadReviewQueueUseCase` unchanged | A session with 3 new words shows 3 Meet cards first-contact, then quizzes them. VM tests for queue order and that Meet does not count as a review. |
| 3.2 | **Automatic example sentence when a word starts** (only words in today's plan, so at most `pace` a day). | app: on plan load, enrich `plan.newToday` without description via `AddExampleSentenceUseCase`; server: batch endpoint `POST /ai/example-sentences` (max 30) | New words in today's plan have an example by the time they are met. **Decision needed: price** (see below). |
| 3.3 | **Recognition first, typed recall later.** Typed answer is offered from level ≥ 2 only. | `ReviewViewModel.startTyping` guard, `FlashCard` | Level 0–1 cards don't show "Type the answer". |

### Phase 4 — Today path home (the revamp)

Replaces the top of the Study tab with one path. Behind a local setting `today_path_enabled`
(default on for new installs, off for existing users until checked), removed once settled.

```
┌ Today · ~6 min ─────────────── 🔥 4 ┐
│ ① Review    8 words        ✓ done   │
│ ② Meet     10 new words    ▶ next   │
│ ③ Use      2-min chat with them     │
│ ④ Done     tomorrow: 7 + 10          │
│ [ Continue: Meet 10 new words ]      │
└──────────────────────────────────────┘
```

| # | Change | Where | Done when |
|---|--------|-------|-----------|
| 4.1 | **`TodayPath` domain model**: steps derived from `DailyPlan` + today's activity (reviewed today, met today, used today). Pure, tested. | `domain/word/model/TodayPath.kt` (or `domain/today/`) | Tests: fresh day, mid-path, catch-up (no Meet step), all done, empty library. |
| 4.2 | **Session chaining**: finishing a step's session returns to the path with the next step highlighted; "Continue" starts it. Review uses `ReviewSource.DueCards` limited to learned words; Meet uses a new `ReviewSource.MeetNew`. | `ReviewSource`, `LoadReviewQueueUseCase`, `ReviewViewModel.continuation()` | One tap per step from a fresh day to Done. |
| 4.3 | **Use step** rotates: partner chat seeded with today's words (when speech models are downloaded and the user has credits or the free first chat), otherwise Word Rush with today's words, otherwise listening. | app: `ConversationViewModel` start with word ids; server: `StartConversationRequest.options.focusWordIds` (today the server picks `focusWords` from due words when `options.dueWords`) | The chat's focus words are exactly today's words. Server integration test. Skippable: the path is done without it. |
| 4.4 | **Done screen**: streak tick, words known total, tomorrow's preview ("7 reviews + 10 new · ~6 min"), reminder time if unset. | new `feature/study/ui/today/TodayDone.kt` | Shown once per day after the last required step. |
| 4.5 | **Study tab re-layout**: path card on top; Practice tiles, tags and stages move below a "More practice" header. Mastery ring moves to Insights. | `presentation/.../StudyScreen.kt` (625 lines — split the path into `feature/study/ui/today/`), `StatsSection.kt` | Screenshot review on emulator: one primary button above the fold in every state. |

### Phase 5 — Library and progress in words

| # | Change | Where | Done when |
|---|--------|-------|-----------|
| 5.1 | **Words tab shelves**: Lined up / Learning / Known as the top filter (tags stay as chips). | `VocabularyViewModel`, words screen | Shelf counts add up to all words. |
| 5.2 | **Insights speaks in words known**: "You know 140 words · +23 this week"; milestones at 50 / 100 / 250 / 500 known, with the existing confetti. | `feature/insights/coach/ui/HeroSection.kt`, coach VM | Milestone fires once each, shown on the Done screen of that day. |

## Decisions needed (before the phase that needs them)

1. **Phase 3.2 — price of automatic example sentences.** Options: free for everyone at ≤ pace/day
   (cost ≈ 10 × 1 credit-equivalent per active user per day), free for premium only, or free for
   the first 50 words then 1 credit. Recommendation: free up to the pace for everyone, because
   bare cards are the 69% problem and the pace caps the cost.
2. **Phase 4 rollout** — on for existing users at once, or opt-in first.
3. **Phase 2.2** — confirm the daily goal reaches the server (settings sync); if not, sync it.

## Verification debt (carry until done)

- **First 5-word review after onboarding** (`18d14bbb`) is covered by unit tests only. It needs a
  wordless account to run onboarding: either the shared CI test account on production (its data
  feeds Maestro CI) or a local server (`./scripts/start-dev.sh`, app built against `10.0.2.2:8080`).
- Daily pace and today's changes not yet tried on iOS or web; web tests (`wasmJsBrowserTest`) not run.

## Order and size

| Phase | Size | Depends on |
|-------|------|------------|
| 0 Mockup | small | — |
| 1 Visual fixes | small, 5 independent pieces | — |
| 2 Plan everywhere | medium, app + server deploy | — |
| 3 Meet before test | medium; 3.2 needs decision 1 | — |
| 4 Today path | large | 0, 3.1 |
| 5 Library and progress | small–medium | 1.1 |

Phases 1, 2 and 3 can run in parallel (different files). Phase 4 starts after the mockup is agreed
and the Meet card exists.
