# First run before sign-in

Phase 5 of the [UI revamp plan](../plans/2026-12-22-ui-revamp.md). A new learner meets five words before we ask for
an account.

## The flow

1. **Welcome.** A card flips through real words. "Start" or "I have an account".
2. **Language**, then **level**. The learner's own language comes from the phone. We ask only when the phone's
   language isn't one we support, or is the language being learned.
3. **Words.** A built-in starter pack of ten, the first five ticked. No network, no AI.
4. **First session.** The normal review loop with those words, without editing and without AI examples.
5. **Save your progress.** "5 words met. That was day 1." Sign in to keep them.
6. **Pace** and **reminders**, one per screen, both skippable.
7. **More words.** AI words prepared while the learner answered step 6. Skipped silently if they aren't there.
8. The Today tab.

"I have an account" goes to the normal sign-in with a way back. A signed-in account with an empty library gets
steps 2 to 4 and 6 to 8.

## Rules

- **A guest never reaches the tabs.** Everything behind them assumes an account. A guest has the first run only.
- **State comes from what's stored, not from a new flag.** Signed out and never onboarded: no words means the first
  run, words mean the save-progress page. Killing the app after the session therefore reopens on "Save your progress".
- **There is no "Not now" on the save page.** The prototype allowed it, but it would lead nowhere: see the first rule.

## Upload on sign-in

Guest words are ordinary words waiting for upload, so the existing queue sends them. One thing had to change.

`syncWithRemote` pushes before it pulls, and the server matches uploads by content and overwrites level, ease and
interval. A returning learner who tries the app as a guest and meets a word they already know would reset it.

So the **first** sync on a device (no sync timestamp) runs in this order:

1. Pull everything.
2. Drop waiting local words the account already has. The account's copy wins.
3. Upload the rest. A failure fails the sync, the timestamp stays unset, and the next sync starts over.
4. Store the pulled words and set the timestamp.

Later syncs still push first. `uploadPendingWords` does nothing until the first sync has finished, so no other caller
can get ahead of it.

After sign-in the streak is recorded for the words reviewed as a guest, and queued review analytics are retried.
If the account had words of its own, the learner is returning and goes straight to Today.

## Starter pack

A table in `domain`: 10 words per level, 3 levels, 14 languages, with articles where the language has them. A test
checks that every cell is filled and that no list repeats a word. **It needs a native speaker's review per language.**

## Measuring

`first_session_finished`, `save_progress_shown`, `guest_signed_in` (with `returning`). Together with the store's
install count and the existing sign-in event they give install to first review, and first review to sign-in.

## Left out

- Tap to hear in the pack: a fresh install would have to download a voice first.
- Asking for a reminder time: nothing uses the stored time yet. It belongs with the reminder work in Phase 7.
