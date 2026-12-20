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

Walk and review next, same lens: review completion, Word Rush (game + result), listening mode, voice
partner (setup, talk, recap), leaderboard, subscription, support chat, onboarding, sign-in, add-words
sheets, notifications and theme settings, empty states (no words, offline).

## Rules for every batch

- Strings in all 9 locales; no new "due" wording.
- Tests for any new logic; `detekt`, `checkModuleBoundaries`, `testDebugUnitTest` green.
- Check on the emulator (showcase account); remove any test data after.
- One commit per batch on `feature/voice-partner`.
