# Voice Partner — Phase 0 findings: on-device speech-to-text

**Date:** 2026-12-16 · **Plan:** [2026-12-16-voice-conversation-partner.md](2026-12-16-voice-conversation-partner.md)
**Verdict:** **Go with Whisper small (int8) + Silero VAD**, pending one real-phone check with a human voice (§6).

## 1. What was tested

- **Engine:** sherpa-onnx, the library the app already ships for TTS. It was run three ways: desktop
  Python 2.0.4, the app's Android aar 1.13.8 on an arm64 emulator, and the app's iOS xcframework
  1.13.8 through Kotlin/Native on the iOS simulator.
- **Models:** Whisper tiny, base and small, all int8, plus Silero VAD.
- **Test set:** 12 languages (all TTS languages except Persian, which has no macOS voice) ×
  4 short A2–B1 sentences. Each sentence was rendered three ways with macOS voices:
  - **clean:** a native voice;
  - **noisy:** the same with pink noise at about 10 dB signal-to-noise ratio;
  - **accent:** an English voice reading the target text, a crude worst case for a learner accent
    (Latin scripts only).
- **Metric:** word error rate, or character error rate for Chinese, after lowercasing and
  removing punctuation.
- **Speed caveat:** all timings ran on an Apple-silicon Mac (emulator and simulator share its CPU).
  They are **not phone timings**.

## 2. Results

**Mean error rate:**

| Model | Size on disk | Clean | Noisy | "Accent" | Decode per 2–3 s sentence (Mac CPU) |
|---|---|---|---|---|---|
| tiny  | 109 MB | 42% | 55% | 100% | 0.13 s |
| base  | 156 MB | 20–23% | 39–43% | 81% | 0.16–0.23 s |
| **small** | **369 MB** | **10–15%** | **15–19%** | **68–72%** | **0.46–0.69 s** |

Ranges cover the desktop, Android emulator and iOS simulator runs, which agree with each other.

**Whisper small, per language (Android emulator):**

| | en | de | es | fr | it | pt | nl | tr | ru | zh | ar | hi |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| clean | 0 | 0 | 0 | 6 | 10 | 6 | 4 | 8 | 0 | 15 | 22 | 91 |
| noisy | 0 | 0 | 0 | 9 | 9 | 3 | 19 | 59 | 0 | 15 | 22 | 96 |

## 3. What works

- **No new dependency.** The aar and xcframework we already ship include Whisper and Silero VAD
  on both platforms.
  - Android: `OfflineRecognizer`, `OfflineWhisperModelConfig`, `Vad`, `SileroVadModelConfig`.
  - iOS: the C API through the existing cinterop. A Kotlin/Native test ran it on the simulator.
- **One model for every language.** `setConfig` (Android) and `SherpaOnnxOfflineRecognizerSetConfig`
  (iOS) switch language on a loaded model in 0–4 ms. Loading takes 1.3–2 s, once per session.
- **VAD is reliable and cheap.** With a 0.9 s silence threshold it split every test recording into
  the right sentences: 24 of 24 on iOS, and the two-sentence check on desktop and Android. It costs
  about 25 ms per 8 s of audio.
- **Whisper small** is very good on clean and lightly noisy speech in 10 of 12 languages.

## 4. Problems found (each changes the plan)

1. **Truncated output on the app's sherpa-onnx 1.13.8.**
   - Whisper decoding is capped at 6 tokens per second of audio. Hindi, whose words need many
     tokens, gets cut to a syllable or two ("मी"), and fast speech can lose its last words.
   - The `max_tokens_per_second` option fixes it in **2.0.4** (desktop: Hindi error 82% → 64%,
     French 6% → 0%). **1.13.8 ignores it** on both Android and iOS (Hindi stays at 91%).
   - **Action (Phase 4):** upgrade sherpa-onnx to 2.0.4. On Android the `.aar` is a drop-in; iOS
     needs the xcframework rebuilt from source. This also upgrades the library behind TTS, so TTS
     must be retested on both platforms.
2. **Hindi stays weak even after the fix** (64% on small). **Action:** leave Hindi out of the
   partner in v1 unless a real-voice test proves otherwise. Persian was not tested (no macOS
   voice); test it before enabling it.
3. **Turkish breaks down in noise** (59–63% noisy, 8% clean). It's usable in quiet rooms only;
   say so in the UI hint.
4. **Hallucinations on unclear audio.**
   - Whisper sometimes outputs bracketed captions instead of words, for example "(Zuruf)",
     "(Propos en anglais)" or "(Arapça konuşma)".
   - Tiny and base repeat words in loops ("die die die …").
   - **Action:** in `VoiceTurnLoop`, drop transcripts that are entirely in brackets or parentheses,
     or that repeat the same token more than 3 times. Treat them like an empty transcript: no
     server turn, and say "didn't catch that".
5. **Download size.** Small int8 is about 369 MB, once for all languages, plus TTS at about 64 MB
   per language. Base saves about 200 MB but roughly doubles the error rate in noise, so it isn't
   worth offering. **Action:** keep the one-time download card from the plan, and show the size.
6. **The "accent" test failed on every model** (68%+). It's an English voice reading German
   letters as English ("Ich" → "itch"), which is far worse than a real learner, so it isn't a
   verdict. Real learner speech is the one question still open (§6).

## 5. Decisions for the plan

| Decision | Value |
|---|---|
| ASR model | Whisper **small**, int8 (`small-encoder.int8.onnx`, `small-decoder.int8.onnx`, `small-tokens.txt`) |
| VAD | Silero, `min_silence_duration` 0.9 s, threshold 0.5, `max_speech_duration` 20 s |
| Per stream | `max_tokens_per_second = 25`, language forced, task `transcribe`, about 0.3 s tail padding |
| Recognizer | One per session, language switched with `setConfig`, 4 threads |
| sherpa-onnx | Upgrade 1.13.8 → 2.0.4 (Phase 4), then retest TTS |
| Languages in v1 | en de es fr it pt nl ru zh ar tr; **hi** off unless a real-voice test passes; **fa** not tested |

## 6. Still open: real phone and real voice

Two numbers can't come from the Mac:
- decode time on a mid-range phone (a guess is 2–3× the Mac, so about 1–1.8 s per sentence);
- accuracy on a real learner's voice and accent.

The spike for this is built and waiting (uncommitted, debug builds only):
- Android: `composeApp/src/androidDebug/.../AsrSpikeActivity.kt` plus
  `platforms/src/androidMain/kotlin/asr/spike/AsrSpikeEngine.kt`. It is a hands-free live test:
  pick a model and language, tap Listen, and speak. It shows each transcript with its decode time.
- iOS: `platforms/src/iosMain/kotlin/asr/spike/IosAsrSpike.kt` and its simulator test.

**Pass bar:** on a real mid-range Android phone, with Ali speaking 10+ sentences in a language he
is learning, at least 8 out of 10 sentences must come out good enough for a conversation partner
to understand, with a median decode time under 2 s.

## 7. Reproduce

Spike scripts live in the session scratchpad (`asr-spike/`) and are **not** in the repo:
- `make_audio.py`: test clips from macOS voices;
- `bench.py`: desktop benchmark plus VAD check;
- `score_android.py`, `score_ios.py`: device scoring.

All spike code is marked `SPIKE … Delete after Phase 0`.
