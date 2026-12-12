# Testing HearMe 1.1

## What was verified here (code level) – and what was not

| Check | Result |
|---|---|
| Every Kotlin file parses (tree-sitter Kotlin grammar) | ✅ 0 syntax errors |
| Every icon/function used is imported; every string key exists in English **and** Urdu with the same placeholders | ✅ |
| Sound decision logic (Python port of `SoundDetector`, reads the real `BuiltInSounds.kt`) on 8 scenarios incl. "fire alarm with a Baby-cry side score" | ✅ picks fire alarm; 0 failures |
| Sign model training + export (`train_sign_model.py`) on generated data, 2 and 7 labels | ✅ export matches scikit-learn within 1e-5 |
| Gradle build / Android Studio compile | ❌ **not possible here** (no Android SDK, Maven blocked) |
| Kotlin unit tests (`./gradlew test`) | ❌ not run here – run them yourself |
| Anything on a phone (microphone, YAMNet scores, vibration, torch, camera, captions, TTS) | ❌ **not tested** – needs your device |

So: the logic is checked, but **no feature has been proven on a real phone yet**. Please run
the checklist below and note the results.

## Before you start
1. Copy `yamnet.tflite` and `hand_landmarker.task` into `app/src/main/assets/` (see `PUT_MODELS_HERE.md`).
2. Android Studio → *Build → Make Project*. Fix anything red (send me the messages if stuck).
3. *Run ▶* on a **real phone** with USB debugging on.
4. In Android Studio run the unit tests: right-click `app/src/test` → *Run 'Tests in test'*.

## Device checklist (tick and write what happened)

| # | Test | How | Pass if |
|---|---|---|---|
| 1 | App launches | Open app | Home appears, no crash |
| 2 | Home works | Tap each quick-action tile | Each opens the right screen |
| 3 | Monitoring start/stop | Switch on, wait; switch off | "Checking microphone…" then green "Listening" with a moving level bar; off → grey, notification gone |
| 4 | Mic really hears | Home or Settings → Sound check, clap | Level bar jumps |
| 5 | External sound | Play a sound from **another phone** 1–3 m away | Sound check: matching bar rises |
| 6 | Fire alarm | Play a smoke-alarm recording from another phone | Critical alert "Fire / smoke alarm" (not baby crying) |
| 7 | Doorbell | Real doorbell or recording | High alert "Doorbell" (Home mode) |
| 8 | Siren | Siren recording, Road mode | Critical alert "Siren" |
| 9 | Car horn | Horn recording, Road mode | High alert "Car horn" |
| 10 | Critical vibration | Settings → Test my alerts → Critical | 3 long buzzes repeating until "I am aware" |
| 11 | High vibration | Test High | 2 buzzes, 3 times, then stops |
| 12 | Medium vibration | Test Medium | 2 short taps |
| 13 | Flash | Same tests with Camera light on | Critical: blinks every second until dismissed; High 4 blinks; Medium 2 |
| 14 | Settings saved | Change text size, theme, switches; close and reopen app | Same values |
| 15 | Talk – captions | Talk → Listen → Start captions, speak English | Status "Hearing speech…", text appears; keeps working for several sentences |
| 16 | Talk – speak | Type tab → type → Speak | Phone speaks; volume warning if media volume is 0 |
| 17 | Camera preview | Sign → Start recognition | Preview shows, dots on your hand |
| 18 | Hand landmarks | Show hand / hide hand | "Reading your sign…" / "No hand seen" |
| 19 | Sign → text | Teach "hello" (or install a trained model), then sign it | "Recognised: Hello", word added to sentence |
| 20 | Sentence | Sign two different supported signs | "Hello thank you"; holding one sign adds it only once |
| 21 | Background | Start listening, lock phone 30 min, play alarm | Alert appears on lock screen |
| 22 | Permission denied | Deny microphone / camera | Clear message with "Open settings", no crash |
| 23 | Switching screens | Move quickly between all tabs while listening | No crash; captions/camera stop when you leave them |
| 24 | Old features | History, contacts, SOS, Add my sound wizard, Help, Urdu language | All still work |

### Tuning detection with evidence
- Sound check shows each sound's bar and the threshold (green = would alert).
- On a computer, `tools/sound_eval/evaluate_yamnet.py` runs the same logic on your own WAV
  recordings and prints hit rates per sound and false alarms on background noise per
  sensitivity. Change sensitivity (Sounds screen) based on those numbers, not guesses.
