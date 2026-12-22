# Push notifications: a small lesson, not a reminder

**Date:** 2026-12-22 · **Status:** plan, nothing built · **Touches:** `lexicon.server` (most of it) and this app ·
**Follows:** Phase 7 "Reasons to come back" of `2026-12-22-ui-revamp.md`

## The short version

The server already picks a type, a time and a real word. Two things hold it back: **many learners never get a push, and
the ones who do rarely react.** In 12 weeks we logged 113 pushes to 23 people. Five were tapped, four of those by one
account.

What we do, in this order:

1. **Fix what is broken.** Dead devices are never removed, 79 of 131 accounts with a device can never be sent anything,
   and a settings bug can switch reminders off for good.
2. **Make every push worth reading without a tap.** It asks about one of the learner's own words. Reading it is
   already a second of practice.
3. **Put the effort in the first week.** Of 24 sign-ups in the last 60 days, 12 have words and 3 ever studied.
4. **Send less to people who don't react, then stop.** Today it goes on forever, once every 30 days.
5. **Use rules, not machine learning.** We have about 27 recently seen accounts. A/B tests cannot give answers at that
   size.

**Finished means:** every eligible learner is reached, no one gets more than the limits below, every text passes the
copy rules in all 9 languages, and a weekly message tells us what worked.

## Where we are (production, 2026-12-22)

| | Number |
|---|---|
| Active accounts | 161 |
| Accounts with an active push token | 131 |
| ...whose app registered in the last 60 / 30 days | 27 / 12 |
| ...with no settings row, so the send query skips them | 79 (25 of them have words due) |
| ...with notifications switched off in the app settings | 21 |
| Active tokens held by a single account | 93 |
| Accounts that studied in the last 14 days | 5 |

| Type, all time (first log: October) | Sent | Tapped | Studied the same or next day |
|---|---|---|---|
| Due cards | 84 | 2 | 5 |
| Milestone | 12 | 2 | 2 |
| Add words | 9 | 0 | 0 |
| Daily insight | 3 | 0 | 0 |
| Manual | 2 | 1 | 2 |
| Streak, weekly recap, comeback rescue | 1 each | 0 | 1 (recap) |
| **All** | **113** | **5** | **10** |

Three warnings about these numbers:

- **They are tiny.** They show what is broken. They do not show which text is better.
- **No tap was recorded from 26 October to 20 December.** That can be real, or tap reporting can be broken. A test on real
  phones comes first (step 0.1).
- **Some pushes are not in the table.** Review reminders are sent without a log entry (B4).

## What is broken

Found by reading the code. "Seen in data" means production numbers support it. None has been reproduced in a test yet;
each fix starts with one.

| # | Problem | Where | Effect |
|---|---|---|---|
| B1 | Dead tokens are recognised by the texts `registration-token-not-registered` / `invalid-registration-token`. Those are Node SDK codes. The Java SDK reports `MessagingErrorCode.UNREGISTERED`. | `NotificationSender.kt`, `isInvalidTokenError` | Dead devices stay active. **Seen in data:** 2 inactive Android tokens against 196 active, 93 on one account |
| B2 | The send queries need a `user_settings` row. Older accounts have none. | `NotificationScheduleRepository`, every send query | 79 accounts are never sent anything |
| B3 | Opening Settings while the phone blocks notifications saves "off" and syncs it. Allowing them later in the phone's own settings does not switch it back on. | `SettingsViewModel` `init` | Reminders stay off without the learner choosing it. May explain part of the 21 |
| B4 | Review reminders write no log and do not count ignored pushes. | `ReviewReminderDispatcher` | We cannot see, limit or back off from them. They go to exactly the accounts in B3 |
| B5 | A new streak record is "new" again every day the record grows. On day one it says "New record: 1 days in a row". | `MilestoneDetector` | One praise push a day, after the learner already studied |
| B6 | Milestones announce the lowest one passed. Someone who imports 300 words reads "25 words collected". | `MilestoneDetector` | Wrong and a little silly |
| B7 | Guessing a time zone from review times tries −12 first and keeps ties, so it leans far west. | `NotificationTimingService.deriveTimezoneOffset` | Streak warnings at the wrong local hour. **Seen in data:** two learners at −10 and −11 |
| B8 | No quiet hours. Without a known zone the push goes at 18:00 UTC. | `NotificationTimingService` | 02:00 or later in East Asia |
| B9 | No expiry and no replace key on the message. | `NotificationMessageBuilder` | A phone that was off gets old reminders, and they pile up |
| B10 | On Android every push uses one channel with importance HIGH. | `AndroidNotificationDisplayService`, manifest | A "try listening" tip pops over whatever the learner is doing |
| B11 | Android shows a stock "info" icon in the foreground, and sets no notification icon for the background. | same | Looks like a system message, not Lexicon |
| B12 | Two foreground pushes on Android share one tap intent (request code 0). | `AndroidNotificationDisplayService` | Tapping the older one opens the newer one's screen |
| B13 | The tap passes on only the log id, type and link. The comeback rescue's closing lines are dropped. | `MainActivity.reportNotificationTap`, iOS `notifyNotificationTapped` | The AI writes a personal ending nobody sees |
| B14 | iOS pushes carry no sound and no category. | `NotificationMessageBuilder` | They arrive silently, and the action buttons built in `iOSApp.swift` never appear on them |
| B15 | The server resets the frequency to `DAILY` on each settings sync, because the app does not send it. | `UserSettingsService.update` | "Every other day" and "weekly" exist but cannot be kept |
| B16 | A study reminder also shows while the learner is already in the app. | both platforms | Pure noise |

**B2 must not be fixed first.** On its own it would send today's texts to 79 long-gone accounts at once. It ships with
the limits and new texts in Phase 1.

## What the best apps do, and what we take

| App | What they do | What we take | What we leave |
|---|---|---|---|
| **Duolingo**, the rule | "Protect the channel": the team may change timing, texts and images freely, but may not send **more** without a strong reason and the CEO's approval. It came from Groupon, which raised its daily emails until people stopped reading. [1] | A fixed budget that no new push type can raise | |
| **Duolingo**, the choice | An algorithm picks the text. A text seen recently loses value and recovers with time. Result: +0.5% daily users, but **about +2% new-learner retention**. [2] | Never repeat a text soon. Spend the effort on new learners | The algorithm; it learned from about 200 million reminders |
| **Duolingo**, language | The best text differs by language. Choosing per language beat one choice for all. [2] | Write each language, don't translate word by word | |
| **Duolingo**, streak | The late "your streak is about to end" push was their first big win on streaks. [1] | One calm evening push, only when it is true | Sad owl, guilt, "these reminders don't seem to be working" |
| **Uber (Eats)** | One central gate for all pushes. It sets daily limits, a minimum gap (their example: 8 hours), send windows and expiry, and checks again just before sending. Fewer opt-outs, more relevance. [3] | One gate, a gap, expiry, and a last check at send time | The model and solver; one ordered list is enough for us |
| **Pinterest** | A weekly budget per person, by how active they are: 3% fewer to dormant people, 17% more to those who just came back. Weekly users +1%. [4] | A budget per stage; more care right after a return | The model |
| **Instagram** | Lowers a push that resembles recent ones. **Fewer pushes, more engagement.** [5] | Don't repeat the type, text or word | |
| **Apple, Google** | Apple: marketing pushes need opt-in and an off switch inside the app. Google: ask for permission after people know the app. [6] [7] | Tips get their own switch, no sales pushes at all; ask after the first good session | |

**The pattern:** none of them wins by sending more. They win with one gate, a strict budget, variety, and a reason to care
that is already inside the message.

### Our own angle

Uber can say "your car is here". Duolingo has the owl. Lexicon has something neither has: **the learner's own words**.
"Do you remember “Brücke”?" cannot come from another app, and it cannot be read without trying to answer.

## The promise

Five rules. A push that breaks one is not sent.

1. **It gives something before the tap:** a word, a true fact about their progress, or a clear next step.
2. **It is true.** Every number and word comes from the learner's data. No "others are learning", no invented urgency.
3. **It asks for a small thing.** At most 8 words, about 3 minutes. Never the size of the backlog.
4. **It never blames.** No guilt, no loss, no "we miss you".
5. **It knows when to stop.** Silence is an answer.

## Who gets what

The stage comes from **studying**, not from tapping. Many people read a push and open the app from its icon.

| Stage | Who | At most | What they get |
|---|---|---|---|
| **First week** | Day 0–7 after sign-up | 4 in 7 days | The first-week series |
| **Building** | Studied in the last 2 days, fewer than 4 of the last 14 | 4 a week | Recall, one tip, recap |
| **Habit** | At least 4 of the last 14 days | 1 a day, only on days not studied yet | Recall, almost there, streak, recap |
| **Slipping** | 3–14 days away | 2 in the whole gap | Comeback rescue, then one recall |
| **Away** | 15–45 days away | 2 in the whole gap | One easy round, then the goodbye |
| **Quiet** | Longer, or after the goodbye | 0 | Nothing, until they come back |
| **Back** | First 7 days after a gap of 14 or more | 3 a week | Recall with easy words only |

Rules above all stages:

- **One learning push a day.** The only exception is the evening streak push: at least 8 hours after the first, at most
  twice a week.
- **Quiet from 21:00 to 08:00** in the learner's own time, unless they picked an hour in that window themselves.
- **Nothing after they studied today,** except the Sunday recap.
- **Not answered** means not tapped and no study within 24 hours. After 2 in a row: every other day. After 4: once a
  week. After 6: the goodbye, then silence. Any study or tap resets it.
- **Payment problems, support replies and account messages** sit outside the budget and always go out.
- **Signed up but never studied:** after the first week they go straight to *Quiet*.
- **What the learner chose wins** over all of this when it asks for less.

### The first week

A learner who studied that day gets nothing that day. After three unanswered pushes the series ends early.

| When | Has words | Has no words yet |
|---|---|---|
| Day 0, evening, at least 3 h after sign-up | Not studied yet: "“{word}” is first" | "What did you want to learn?" |
| Day 1, at the hour of the first session | "Still know “{word}”?" with a word from yesterday | – |
| Day 2 | A two-choice question | "Start with one photo" |
| Day 4 | A tip they have not used: photo, listening or Word Rush | – |
| Day 6–7 | "Your first week" with true numbers, if they studied | "Five words are enough to start", then silence |

The four-push limit still applies, so nobody gets every row.

## What we send

Twelve types become eight, plus the account messages. Listed in order of priority; the first one that fits wins.

| # | Type | When it fits | Opens |
|---|---|---|---|
| 1 | **Comeback rescue** (exists) | Planned for tonight by the current planner | That session |
| 2 | **Streak tonight** (rewrite) | A streak of 3 or more that really ends today | A short review |
| 3 | **First week** (new) | Day 0–7 | Depends on the row |
| 4 | **Weekly recap** (rewrite) | Sunday, something to show | The recap |
| 5 | **Almost there** (new) | Today's 8 words can take them past 10, 50, 100, 250, 500 or 1,000 known | Those words |
| 6 | **Recall** (the core; replaces due cards, review reminder and rematch) | 5 or more words due | Those words, the named one first |
| 7 | **Discover** (Word Rush, listening, photo) | Nothing due, the current cool-downs passed | That screen; today it only opens the app |
| 8 | **Away and goodbye** (new) | Stage *Away*, or 6 unanswered | An easy round; the goodbye opens Today |

**Removed**

- **Milestone push.** The app now celebrates right after the review that earned it. A second message hours later is old
  news. "Almost there" pulls forward instead. This removes B5 and B6 with it.
- **Daily insight push** and its fallback "Keep up the great work!". The insight card in the app stays.
- **The "motivation" texts and the AI adviser behind them.** It pays a model to choose one of five generic texts for
  about 20 people. The stages above do that job for free.
- **AI-written streak texts.** That prompt asks for urgency and one or two emojis, the opposite of the promise.

## The words

### Rules for every text

| Rule | Reason |
|---|---|
| Title up to 40 characters, body up to 90 | Longer gets cut on a lock screen |
| The learner's word goes in the first 25 characters of the title | It is the only part that is always seen |
| One idea, one action | |
| No emoji, at most one "!" | Already the rule for comeback rescues; Lexicon should sound the same everywhere |
| Say the size: "8 words, about 3 min" | A clear end makes starting easy |
| Use the app's words: "known", "review", "streak" | Same meaning on every screen |
| Never: don't lose, don't forget, miss you, last chance, hurry, waiting for you, keep it up, journey, unlock, boost, fluent, fluency | Guilt, hype, or a promise we can't keep |
| Never a word longer than 30 characters in the title | Falls back to a text without the word |

`RescueCopyLinter` already checks most of this. We use it for **every** text in **every** language, in a unit test, so a
bad text cannot ship.

### Before and after

| Today | Why it fails | New |
|---|---|---|
| "Your 13-day streak resets in 4h 🔥" | Threat; "4h" needs working out | **Day 14 is still open** / One short review before 01:00 keeps the streak. |
| "📚 Time to review!" / "Keep the streak going!" | Could be any app; may be false | **Do you remember “Brücke”?** / 8 words, about 3 min. Most of them you know. |
| "💡 Keep up the great work!" / "...closer to fluency" | Empty, and a promise | Removed |
| "Start your word list ✨" | A task with no picture in it | **What did you want to learn?** / Five words are enough to start. Type them or take a photo. |
| "▼ 23% less than last week" | A Sunday scolding | **Your week: 34 words reviewed** / “Schmetterling” finally stuck. |
| "Learn with your ears 🎧" | Feature advert | **12 words while you cook** / Lexicon reads them aloud, with the meaning. |

### The texts

`{word}` is their word, `{meaning}` its translation, `{n}` a true number. Buttons come in Phase 4.

**Recall.** Six texts. The one this learner saw longest ago goes next, and the same word is not in a title twice in 14
days.

| Key | Title | Body | Only when |
|---|---|---|---|
| `recall.remember` | Do you remember “{word}”? | {n} words, about {m} min. | Always |
| `recall.reverse` | “{meaning}” in {language}? | You know this one. {n} words, about {m} min. | The word is at level 3 or higher |
| `recall.choice` | “{word}”: {a} or {b}? | Check it, with {n−1} more. About {m} min. | Another of their words can be the wrong answer, same language, clearly different meaning |
| `recall.close` | “{word}” is one step from known | Get it right today and it rests for a month. | Level 5 and due (a known word comes back after 30 days) |
| `recall.again` | “{word}”, second try | It got away last time. {n} words, about {m} min. | Missed in the last review |
| `recall.easy` | {n} words you mostly know | About {m} min, starting with “{word}”. | Most of the 8 are at level 3 or higher |

**Streak tonight.** The time is the learner's own clock. Streak days end at midnight UTC, so it is 01:00 in Berlin.

| Key | Title | Body |
|---|---|---|
| `streak.open` | Day {n+1} is still open | One short review before {time} keeps the streak. |
| `streak.word` | “{word}” makes it day {n+1} | A short review before {time} is enough. |

**Almost there**

| Key | Title | Body |
|---|---|---|
| `almost.one` | One word from {goal} known | It could be “{word}”. It's in today's review. |
| `almost.few` | {k} words from {goal} known | All {k} are in today's review. About {m} min. |

**Weekly recap.** Leads with the best true thing. It never compares downwards.

| Key | Title | Body | Only when |
|---|---|---|---|
| `week.known` | {n} more words you know | “{word}” was the hardest. See your week. | One or more became known |
| `week.beat` | This week you got “{word}” | After {k} misses. See your week. | A word missed 3 times or more was answered right |
| `week.days` | You studied on {n} days | {k} words reviewed. See your week. | Otherwise, 2 days or more |

**First week**

| Key | Title | Body |
|---|---|---|
| `first.start` | “{word}” is first | {n} words, about {m} min. That's day one. |
| `first.tomorrow` | Still know “{word}”? | You met it yesterday. Now is when it sticks. |
| `first.empty` | What did you want to learn? | Five words are enough to start. Type them or take a photo. |
| `first.photo` | A menu, a sign, a page | Take a photo and pick the words you want to keep. |
| `first.last` | Five words are enough to start | We'll leave it here. Lexicon is ready when you are. |
| `first.week` | Your first week: {n} words | You got “{word}” right {k} times. |

**Discover**

| Key | Title | Body |
|---|---|---|
| `rush.best` | {score} is your best so far | One round of Word Rush with your own words? |
| `rush.new` | Your words, but fast | Word Rush is a quick round with words you know. |
| `listen.new` | {n} words while you cook | Lexicon reads them aloud, with the meaning. |
| `listen.back` | Nothing due. Want to listen? | {n} of your words, hands-free. |

**Away and goodbye**

| Key | Title | Body |
|---|---|---|
| `away.easy` | You probably still know “{word}” | {n} easy words, about {m} min. Nothing to catch up on. |
| `away.bye` | We'll stop the reminders | Your {n} words are saved. You can turn reminders on again in Settings. |

"Turn on again" needs no action from learners who come back by themselves: studying ends the silence.

### Languages

- The nine languages the app has. Each text is **written** for the language, by the rules above, not translated.
- French says "tu", Persian uses the polite form, as decided in the revamp.
- A word in another script goes between direction marks (U+2068, U+2069), or Persian lines come out in the wrong order.
- Each language uses its own quotation marks, as the current files do.
- Order: English and German first, then the rest. All nine must pass the text check before Phase 1 ships. A native reader
  for Persian, Japanese, Korean, Chinese and Polish is worth asking for.

## When we send

1. **The hour the learner picked** in Settings. Already works.
2. Otherwise **the hour they usually start**: the most common local start hour over the last 90 days, one vote per day.
   Today every single review votes, so one long evening outweighs two weeks of mornings.
3. Otherwise, in the first week, **the hour of their first session.**
4. Otherwise **18:00 local time.**

The app sends its time zone with the push token, so a zone is always known on new versions. For old versions without a
zone we keep 18:00 UTC and send no streak push. Guessing the zone is deleted (B7).

**Checked again just before sending:** still not studied today, still due, still inside the hours, still allowed. The push
expires after 6 hours; a streak push expires at the deadline.

## How it looks and behaves on the phone

| | Android | iOS |
|---|---|---|
| **Identity** | One-colour Lexicon icon and brand colour | App icon, automatic |
| **Loudness** | Channels: *Practice* (default), *Progress* (low), *Tips* (low), *Account* (high). Only Account pops over other apps | Normal sound for practice, streak and account; silent for progress and tips. Never "time sensitive" |
| **One at a time** | Same tag, a new push replaces the old one | Same through `apns-collapse-id` |
| **App open** | Learning pushes are not shown | Same |
| **Tap** | Opens that exact word, with all push data passed on | Same |

- **New channels must respect old choices.** Android does not let an app raise a channel the user turned down. If someone
  blocked `lexicon_notifications`, the new channels start blocked too.
- **Old app versions keep working.** If the channel in the message does not exist, Android uses the default from the
  manifest.

### Answer inside the notification (Phase 4)

The step from "good reminder" to "this is why I like Lexicon":

> **Do you remember “Brücke”?**
> 8 words, about 3 min.
> `Show answer`

> **Brücke = bridge**
> 7 more words, about 3 min.
> `Continue`

The learner gets value with no app start. It is a separate phase because it has real risk:

- Android can only show buttons if our own code builds the notification, so the message must be data-only. Installed
  versions treat data-only messages as silent and would show **nothing**. The server must know the app version of each
  device first; Phase 2 adds that.
- On iOS the button has to swap the notification for a new one in the background. Test this on a phone before
  designing further.
- A revealed answer must **not** count as a correct review. It says nothing about what the learner knew.

## Asking permission, and the settings

**When we ask**

1. At the end of the **first finished session**, not before. The learner has just met words that need to come back.
2. Our own question first, so a "no" does not use up the one system prompt iOS allows:

   > **Want a nudge when “Brücke” is due?**
   > One a day at most, never at night. You pick the time.
   > `Yes, at 18:00` · `Not now`

3. After "Not now", ask **once** more, after the third study day. Then never again; Settings stays available.

Onboarding asks for reminders today. We move that question to the end of the first session, together with the reminder
time that is already offered there.

**Settings, one sheet**

| Row | Choice |
|---|---|
| Practice reminders | On/off, time (picked or automatic) |
| How often | Every day · A few times a week · Once a week |
| Streak and weekly recap | On/off |
| Tips | On/off. Only ways to practise, never offers, so Apple's opt-in rule for marketing does not apply |

- The two switches that overlap today, "notifications" and "review reminders", become one.
- The phone's permission is reported separately and **never overwrites the learner's choice** (B3).
- Learners who may be off because of B3 are not switched on silently. If the phone allows notifications but the app says
  off, Today shows one card: "Reminders are off. Turn them on?"

## In the code

### Server

One gate in place of three dispatchers that do not know about each other.

```
every 30 min
  PushRunner      who is due this hour (missing settings = defaults)
    PushFacts     loaded once per learner: stage, due words, streak, zone, last pushes
    choosePush()  pure function: limits → first type that fits → freshest text → PushChoice or a reason for none
    deliver()     check again → write log → send → record    (exists today, kept)
```

| Change | Detail |
|---|---|
| **New** `choosePush(facts, now)` | No database, no Spring. The stage table and limits above become its table-driven test |
| **New** `PushTemplates` | Key, condition, link, sound, expiry. Texts stay in `i18n/notifications*.properties` |
| **Change** `NotificationMessageBuilder` | Channel, sound, replace key, expiry, iOS category |
| **Change** `isInvalidTokenError` | Use `MessagingErrorCode.UNREGISTERED`. `INVALID_ARGUMENT` can also mean a bad message, so it must not delete a token |
| **Move** `RescueCopyLinter` | From rescues to all texts |
| **Keep** | `DueBite`, `PracticeNudgePolicy` cool-downs, the whole `rescue` package, `PushLanguage`, tap tracking |
| **Delete** | `ReviewReminderDispatcher`, `NotificationTypeSelector`, `NotificationAiAdvisor`, `EngagementSegmentService`, `EngagementSegmentScheduler`, `deriveTimezoneOffset`, the milestone push, prompts `notification-advice`, `streak-reminder`, `milestone-message` |

Before deleting, check who else uses them. The admin page shows segments (`NotificationAdminService`, `admin-ui/notifications.js`), and `MilestoneDetector` lives in the `study`
package.

**Database.** Next free number is V63; run `git fetch` and check `origin/main` first.

- `notification_log`: add `variant`, `lead_word_id`, `stage`.
- `push_tokens`: add `app_version`, `os_allowed`. "Last seen" is the existing `updated_at`, renewed when a signed-in app
  starts.
- `user_settings`: add `progress_enabled` and `tips_enabled`. `notificationsEnabled` becomes "practice reminders";
  `reviewRemindersEnabled` is still accepted from old apps and no longer used once Phase 1 maps it.
- No table for "why nothing was sent": a counter per reason is enough.

**API.** Only additions, so old apps keep working. `register-token` accepts `timezone`, `appVersion` and `osAllowed`. In
settings a missing `notificationFrequency` keeps the stored value (B15), as `reminderTimeChosen` already does.

### App

| Where | Change |
|---|---|
| `SettingsViewModel` | Remove the block that saves "off" (B3) |
| `RegisterPushTokenUseCase`, data source | Send zone, version, phone permission; send again when the permission changes |
| `AndroidNotificationDisplayService` | Channels, icon, tag, own tap intent per push (B10–B12) |
| `MainActivity`, `iOSApp.swift`, `MainViewController.kt` | Pass all push data on (B13); skip learning pushes while open (B16) |
| `NotificationTapHandler` | Links for Word Rush, listening and photo import |
| `NotificationSettingsSheet`, `FirstRun` | New sheet; permission after the first session |
| `ScheduleNotificationsUseCase` | The on-device reminder, for people who have not signed in, uses `recall.remember` with a real word |
| `doc/notifications.md` | Rewrite; it describes types that no longer exist |

## Phases

Size: S is up to a day or two of work, M is several.

### Phase 0 — See and stop the damage · server · S

- [x] 0.1 Real push to a real Android phone and a real iPhone, app closed, in background and open. Tap each and check
      `opened_at`. **If taps are not recorded, fix that before anything else.**
      **Done 2026-12-22:** taps are recorded on Android (emulator) with the app closed, in background and open, and on a
      real iPhone with the app open and not open (fully closed not confirmed). One iPhone tap was lost, probably while
      the server restarted, see 0.8.
- [x] 0.2 B1, with a test for each error code.
- [x] 0.3 Check every active token once with Firebase's dry run and switch off the dead ones. The list of what would
      change is reviewed first. This gives the real number of reachable people.
      **Done 2026-12-22:** 148 of 239 tokens were dead and are switched off; 89 accounts are reachable, not 131.
- [x] 0.4 Stop the milestone push (B5, B6), the insight fallback and the AI streak text.
- [x] 0.5 Log review reminders (B4).
- [x] 0.6 Expiry and replace key (B9).
- [x] 0.7 Weekly numbers for all pushes in the Monday Telegram digest that rescues already use.
- [x] 0.8 A tap is never lost (app). Until now the app reported a tap once; if the phone is offline or the server is
      restarting, the push counted as ignored.
      - Write the tapped log id to a small local table first, then send it, like listening sessions do.
      - Send what is left at the next tap and every time the app comes to the front.
      - Remove an id when the server accepts it, or answers 4xx (not this account's push). Sign-out clears the table.
      - The server already ignores repeats, so sending twice is safe. A late report gets the time it arrived.
      - **Checked 2026-12-22** on an emulator: tapped in airplane mode, recorded when the app came back. Reaches people
        with the next app release.

**Done when** the digest shows two honest weeks. Those are the baseline.

### Phase 1 — One gate and new words · server · M

- [ ] 1.1 `choosePush` with stages, limits, gap, quiet hours and back-off, table test first.
- [ ] 1.2 New texts in 9 languages, checked by the linter in a test.
- [ ] 1.3 Start hour by day, time zone guessing removed (B7, B8).
- [ ] 1.4 One type list, old dispatchers and the AI adviser deleted.
- [ ] 1.5 Preview: a dry run over real accounts that prints what each **would** get for 7 days. Read it all before
      switching on. About 27 accounts make that possible.
- [ ] 1.6 Missing settings count as defaults (B2), only for devices seen in the last 60 days. Accounts longer away than
      45 days stay in *Quiet*.

**Done when** the 7-day preview breaks no limit and we would be happy to receive every text in it.

### Phase 2 — The app side · app + small server part · M

- [ ] 2.1 B3, and the "Reminders are off" card.
- [ ] 2.2 Channels, icon, sound, tap data, nothing while the app is open (B10–B14, B16).
- [ ] 2.3 Zone, version and phone permission with the token. No send to devices that block notifications.
- [ ] 2.4 New settings sheet and frequency (B15).
- [ ] 2.5 Permission question after the first session.

The server part goes live before the app. **Done when** checked on a real Android phone and iPhone, in light, dark and
Persian.

### Phase 3 — First week and goodbye · server · S

- [ ] 3.1 First-week series.
- [ ] 3.2 *Away* and *Back* stages, goodbye, silence.
- [ ] 3.3 Almost there, and the new recap texts.

Phase 3 has the largest expected effect. If time is short, do 0, 1 and 3 and leave 2 and 4.

### Phase 4 — Answer in the notification · app + server · M

- [ ] 4.1 Half-day test on both platforms. Stop here if iOS is unreliable.
- [ ] 4.2 "Show answer", then "Continue".
- [ ] 4.3 "Later today" moves the push by 3 hours, once.

### Phase 5 — Learn · ongoing · S

Once a month: read the numbers, replace the weakest text, never raise the budget.

## How we know it works

**Main number:** share of pushes followed by study within 24 hours. A tap alone is not learning.

| | Now | Goal, 8 weeks after Phase 3 |
|---|---|---|
| Study after a push (same or next day now, 24 h later) | 10 of 113 (9%) | 20% |
| Taps | 5 of 113 (4%) | 10% |
| New sign-ups who study at least once | 3 of 24 (60 days) | 1 in 3 |
| New learners who study on 3 days in their first week | not measured | measure first |
| Eligible learners who got a push when one was due | not measured | 95% |
| Limit or quiet-hour violations | not measured | 0 |

The goals are my judgement, not benchmarks. The first-time study goal also depends on onboarding, so push cannot take all
the credit or all the blame.

**Alarms**, sent to Telegram through the existing hub:

- A text followed by 2 opt-outs within 7 days in a month is paused. `RescueGuard` already works this way.
- A drop in sends to zero, or failed sends above 20% in a day.

**No A/B tests for now.** Revisit at about 1,000 weekly learners. Until then: absolute numbers, reading the 7-day preview,
and asking a few learners. The rescue holdout stays as it is.

## Risks

| Risk | What we do |
|---|---|
| Fixing B2 wakes up people who left long ago | 60-day device limit, *Quiet* stage, preview before switching on |
| Deleting tokens that still work | Only on `UNREGISTERED`; a live app registers again at its next start |
| A learner's word is private or rude, and shows on the lock screen | Phones can hide content; add "Hide words in notifications" only if someone asks |
| `recall.choice` offers two right answers | Compare normalised meanings, skip synonyms the learner saved, otherwise use another text |
| Old apps in the field | Only additions to the API; new behaviour depends on `app_version` |
| Streak days end at midnight UTC, odd for Asia and America | We print the learner's local time. Local-day streaks are their own project |

## Decisions for Ali

**Decided 2026-12-22: yes to all five, as recommended.**

| # | Question | Recommended | Why |
|---|---|---|---|
| 1 | Drop the milestone and daily insight pushes? | **Yes** | The app already shows both, at a better moment |
| 2 | No emoji in any push? | **Yes** | Rescues already work this way; one voice, and it stands out between louder apps |
| 3 | Stop completely after 6 unanswered pushes? | **Yes** | A muted app can't be un-muted by us; a quiet one can come back |
| 4 | Remove the AI adviser? | **Yes** | It costs money to choose between five generic texts. AI stays in rescues, where it writes something personal |
| 5 | A second push on streak evenings? | **Yes**, from a 3-day streak, twice a week at most | Duolingo's biggest streak win. The alternative is one a day without exception |

## Left out on purpose

- **Machine learning for time or text.** Far too little data.
- **Friend and leaderboard pushes** ("Sara passed you"). Five active learners; it would be empty or awkward.
- **Email and WhatsApp.** Fix one channel first.
- **Discount pushes.** They would spend the trust this plan builds.
- **Live Activities and web push.** No clear use yet.

## Sources

1. [How Duolingo reignited user growth](https://www.lennysnewsletter.com/p/how-duolingo-reignited-user-growth), Jorge Mazal, then Duolingo's product chief
2. [A Sleeping, Recovering Bandit Algorithm for Optimizing Recurring Notifications](https://research.duolingo.com/papers/yancey.kdd20.pdf), KDD 2020, and [the readable version](https://blog.duolingo.com/hi-its-duo-the-ai-behind-the-meme/)
3. [How Uber optimizes the timing of push notifications](https://www.uber.com/us/en/blog/how-uber-optimizes-push-notifications-using-ml/), 2022, about Uber Eats
4. [User state-based notification volume optimization](https://medium.com/pinterest-engineering/user-state-based-notification-volume-optimization-7764118f73ff), Pinterest, 2020
5. [A new ranking framework for better notification quality on Instagram](https://engineering.fb.com/2025/09/02/ml-applications/a-new-ranking-framework-for-better-notification-quality-on-instagram/), Meta, 2025
6. [App Review Guidelines, 4.5.4](https://developer.apple.com/app-store/review/guidelines/), Apple
7. [Notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission), Android, and [managing FCM registrations](https://firebase.google.com/docs/cloud-messaging/manage-tokens), Firebase

Production numbers: read-only queries through `ali db`, 2026-12-22.
