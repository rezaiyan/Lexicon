# Screen-by-screen revision

**Goal:** every screen tells the same story as the new Today path: today's plan, never the whole pile; words
you met, are learning, know; one clear next step. Found by walking the showcase account on the emulator
(2026-12-20). Builds on `2026-12-18-today-revamp.md` (Today path and Meet cards are shipped:
`e5d798e5`, `297b406b`).

## Batch 1 — one number everywhere (highest impact, small)

The home card says "30 today"; three other places still show the pile.

- [x] **Study collapsed bar** — "72 words · 30 due" → "30 today" (or "Day done" with a check).
- [x] **Insights › Coming up** — "55 due now · Review now" shows the whole pile, the number the pace was
      built to hide. Show today's plan and the next days from `DailyPlan` (catch-up schedule / tomorrow),
      button "Continue today".
- [x] **Settings › Daily Goal** — "Words to review per day" is the old meaning. Rename to "Your pace ·
      10 new words a day" and open the same pace sheet as the home card.
- [x] **Level numbering** — Learning Stages says "Level 1 First Encounter", the word sheet says
      "First Encounter · Lv.0". Pick one (stage names, no numbers).

## Batch 2 — Study tab is too long

Today card, three practice cards, seven tall stage cards, five tag cards: about four screens of scrolling.

- [x] **Learning Stages** → one card: a stage bar plus a slim row per stage (tap still browses that
      stage, long-press still offers tags). Stages and tags now fit on one screen.
- [x] **Tags** → a row of chips with counts, not two-column cards with the same orange icon.
- [ ] **Practice** → keep, but the Today path already sends you to Word Rush; consider merging
      "Speak with a partner" into the Use step later (needs server `focusWordIds`).

## Batch 3 — Words tab (from the Today plan, Phase 5)

- [x] Every row said "Due" in purple. Rows now say where the word stands: **Lined up** (not started, no
      meter), **Known** (mastered, green check), or a calm "Ready" / "in 3d" with the strength meter.
      Shelf filter chips skipped: the existing stage filter (filter button) already narrows the list.
- [x] Word sheet: no "Next review" date for a word not started yet (it showed the day it was added).
      "Starts in N days" would need the plan per word; skipped for now.

## Batch 4 — day-done and navigation polish

- [x] **Day-done moment**: once a day, a sheet with confetti, the streak, a seven-day strip and
      "Tomorrow: …" (unit-tested; not yet seen live: reaching it on the showcase needs 30 reviews).
- [x] **Back gesture**: closes Tag Manager, Leaderboard, browse-mode review and the review summary;
      in Word Rush the first Back pauses, the second leaves.
- [x] **Settings**: "TTS Models" → "Voices"; sections "Learning" / "App".

## Batch 5 — screens not yet walked

Walked: Word Rush, listening, voice partner setup, leaderboard, subscription, support chat, add-words
and AI sheets, offline (Insights, leaderboard, subscription). Not walked: onboarding and sign-in (would
need a logout of the showcase), the review summary (needs 30 reviews).

- [x] **Crash: Go Premium closed the app** whenever plans failed to load (always on the emulator).
      `ErrorScreen`/`EmptyScreen` scrolled inside a scrolling parent; they now scroll only with a bounded
      height. Same latent crash fixed for the Study tab's error state. Title shortened to "Couldn't load the plans".
- [x] **Partner: "Start talking" greyed out with no reason on screen**: the voice download card was below
      the fold; it now sits first.
- [x] **"Due" wording** left in listening ("Ready", "55 words ready, the ones you need most first") and the
      partner option ("Use today's words"). English only, see next item.
- [ ] **Missing translations (big)**: every non-English locale lacks 390–535 strings (partner ~73,
      listening ~68, AI ~52, add-words ~38, voices ~19, summary ~17), so those screens show English to
      German, Spanish and other users. Own task.
- [x] **Adding words while catching up**: the add sheet said "Recommended" for AI words while the
      plan has paused new words. Now, while catching up, its subtitle says "New words wait while you catch up"
      and the badge is gone.
- Looked fine: support chat, Word Rush, leaderboard (also offline), Insights offline (from cache).
- [x] **Strings showing code**: `\'` showed a backslash ("Today\'s"), `%%` showed twice ("80%% right" in
      Insights). All plain now; the unused `word_rush_seconds` (`%1$.1f`, never filled) is gone.

### Batch 6 — the rest

Walked: Settings (pace, notifications, theme, voices, passkeys, about, delete-account dialog), Edit
Profile, add words (type, file, photo).

- [x] **Theme names were English in every language** (hardcoded in the enum); now translated, and the
      Theme row shows the current choice instead of "Customize appearance".
- [x] **Notifications row** said "On - Alerts enabled"; now "On" / "Off".
- [x] **Note field placeholder cut mid-word**; the note field now wraps (an example sentence fits), and
      one-line placeholders end with "…".
- [x] **Username** looked empty next to "Alex" with no reason to fill it; the hint now says it is the
      name on the leaderboard (English; other languages keep the old rules text).
- Looked fine: voices, passkeys, delete-account dialog (cancelled), import file, scan photo.
- Not walked, they change the curated showcase or cost money: onboarding and sign-in, empty library,
  review summary, day-done sheet, Word Rush result, partner conversation and recap. Need a throwaway
  test account.

## Rules for every batch

- Strings in all 9 locales; no new "due" wording.
- Tests for any new logic; `detekt`, `checkModuleBoundaries`, `testDebugUnitTest` green.
- Check on the emulator (showcase account); remove any test data after.
- One commit per batch on `feature/voice-partner`.
