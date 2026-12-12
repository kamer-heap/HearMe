# HearMe 1.2 — Stage 2: safe cleanup (branch `stage2-cleanup`)

**Removed (sign language, not required):** `ml/SignEngine.kt`, `ml/SignModel.kt`,
`ml/SignFeatures.kt`, `ml/SignDataset.kt`, `domain/SignSentenceBuilder.kt`,
`ui/talk/SignTab.kt`, `SignSentenceBuilderTest.kt`, `tools/sign_training/`, `SIGN_LANGUAGE.md`,
`res/xml/file_paths.xml`, 50 `sign_*` strings (EN + UR), CAMERA permission, camera feature,
FileProvider, CameraX and MediaPipe dependencies.

**Kept on purpose:**
- `SignTemplate` table + `SignDao` (unused): keeps the database at version 1, no migration,
  no risk to history/custom sounds/contacts. "Delete all data" still clears it.
- `MessageSource.SIGN` and the "Me (signed)" label: old history rows may contain it; removing
  it would crash when those rows load.
- SOS + Contacts: complete and integrated (Settings, Alert screen, Home tile) — kept.
- Flashlight still works without CAMERA permission (`CameraManager.setTorchMode`).

**Data safety:** removed `fallbackToDestructiveMigration()`. A future schema change now needs
an explicit Migration instead of silently deleting all user data.

---

# HearMe 1.1 – what was wrong, why, and what changed

This update fixes the existing project (it was not recreated). Every screen and feature of 1.0
is still there, the database schema is unchanged (version 1, so saved alerts, custom sounds,
taught signs and contacts stay), and all saved settings keep their keys.

**Important honesty note.** The code was checked here (every Kotlin file parses, every text
label exists in English and Urdu, the detection and training logic was run in Python). It was
**not compiled or run on a phone**: this build environment has no Android SDK and cannot
download Android libraries or the YAMNet / MediaPipe model files. Use `TESTING.md` on a real
phone before relying on any of it.

---

## 1. Project inspection summary

| Area | What exists | State found |
|---|---|---|
| Build | Gradle KTS, AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12, minSdk 26, target 35 | unchanged |
| Data | Room DB v1 (sound profiles, alerts, messages, contacts, taught signs) + DataStore settings | unchanged schema; 1 new setting key |
| Models | `assets/` holds only `PUT_MODELS_HERE.md`. **No `yamnet.tflite`, no `hand_landmarker.task`, no sign classifier** were in the uploaded ZIP | must be added (see below) |
| Sound | Foreground service + YAMNet via TFLite Task Library + per-sound thresholds | capture & classification problems (below) |
| Alerts | Notification channels, Vibrator, torch, full-screen Alert screen | vibration weak/unreliable, torch "once" |
| Talk | SpeechRecognizer captions, TextToSpeech, quick phrases, show card | fragile restart loop, Urdu-offline default, silent TTS cases |
| Sign | CameraX + MediaPipe hands + nearest-neighbour match to signs taught in-app | no trained model, no sentence, no start/stop |
| "Team members" | No literal "Team Members" text; the About line listed four student names | names removed |

## 2. Problems and their actual causes

### Sound detection – external sounds not detected
1. **Thresholds too strict for real distances.** Each sound needed a score ≥ 0.375 (default
   sensitivity) in 2 of 3 windows. Audio played *on the phone itself* reaches the mic very loud;
   a doorbell or another phone a few metres away is typically 20–30 dB quieter and YAMNet's
   correct-class score is often 0.2–0.4.
2. **No control over the microphone set-up.** The Task Library's `createAudioRecord()` chose the
   audio source; on some phones that path has phone-call style processing (noise suppression /
   gain control) that removes steady tones such as alarms and chimes.
3. **"Listening" could be shown when nothing was heard.** The status turned "On" with any audio
   frame, even pure digital silence (Android silences an app when another app records).

### Classification – fire alarm shown as baby crying
YAMNet is **multi-label**: its 521 scores are independent (sigmoid), so an electronic alarm
raises several classes at once (Alarm, Beep, Siren, Whistle… and sometimes Baby cry). The old
code tested every sound against its own threshold and **alerted for every one that passed** –
so a fire alarm whose "Baby cry" score crossed 0.375 while its own labels stayed just below
produced a baby-crying alert. In addition, "Beep, bleep" (typical smoke-alarm sound) belonged
to *alarm clock*, not to *fire alarm*. Reading scores by list position (instead of label name)
was a further risk.

### Vibration not felt in tests
Could not be reproduced without a phone; the weaknesses found in the code were: Medium was a
single 200 ms pulse at default strength (easy to miss), High two short pulses; the pattern used
Android's repeat-index (hard to stop cleanly); effects started from an asynchronous settings
read; there was no `hasVibrator()` check; two code paths could start/stop the same vibrator.

### Flashlight "turns on only once"
Tests blinked only 2–4 times at 250 ms on/off. Many torches need 100–300 ms to react, so the
blinks merged into one short light. Critical only looped for real alerts, not for tests.

### Talk not working
1. Recogniser restarted **immediately** inside `onResults`/`onError` → many phones answer with
   `ERROR_RECOGNIZER_BUSY`/`ERROR_CLIENT`; the old code looped on CLIENT and stopped on BUSY.
2. Default caption language was **Urdu with "prefer offline"** – most phones have no offline
   Urdu model, so nothing was recognised.
3. Text-to-speech: speaking before the engine was ready, or without an installed Urdu voice,
   was silently dropped; media volume 0 also made "Speak" silent with no message.

### Sign to text not working
MediaPipe only finds hands; the app had **no trained sign classifier**. Only signs taught by
the user could be matched, with no sentence building, no start/stop and no "not recognised".

## 3. What changed (by file)

New files are marked **NEW**. All paths are relative to the project folder `HearMe/`.

| File | Change |
|---|---|
| `app/src/main/java/com/hearme/app/ml/SoundEngine.kt` | Own `AudioRecord`: UNPROCESSED → VOICE_RECOGNITION → MIC, platform NS/AGC/AEC off, 16 kHz float → 16-bit → 48 kHz fallback, 0.975 s window every 0.5 s, optional quiet-sound gain (max ×8, gated), scores by label name, 5 s digital-silence detection, level reporting |
| `app/src/main/java/com/hearme/app/domain/SoundDetector.kt` **NEW** | Weighted exclusive label groups, 1.5 s smoothing, top-5 check, winner-take-all with margin, safety bias for fire alarm/siren |
| `app/src/main/java/com/hearme/app/domain/BuiltInSounds.kt` | Weighted labels; "Beep" moved to fire alarm; **new** Door knock and Glass breaking (existing users get them automatically) |
| `app/src/main/java/com/hearme/app/domain/PriorityEngine.kt` | Built-in threshold 0.40–0.15 (default 0.275) on the smoothed winner score; documented |
| `app/src/main/java/com/hearme/app/domain/Severity.kt` | Distinct patterns: Critical 3 long buzzes repeating (cap 3 min), High 2 buzzes ×3, Medium 2 taps; flash counts |
| `app/src/main/java/com/hearme/app/service/AlertEffects.kt` **NEW** | Single vibration + torch controller: full-strength amplitude, alarm usage, loop we control, 0.5 s/0.5 s blinking, clean stop |
| `app/src/main/java/com/hearme/app/service/AlertDispatcher.kt` | Uses AlertEffects; in-memory settings; tests use exactly the real patterns |
| `app/src/main/java/com/hearme/app/service/SoundMonitorService.kt` | "Listening" only after real analysed audio; 8 s start watchdog; auto-retry on mic busy/silenced; one alert per event burst; releases effects on stop |
| `app/src/main/java/com/hearme/app/service/ListeningState.kt` | Mic level, live snapshot, mic description, `MIC_SILENCED` |
| `app/src/main/java/com/hearme/app/ml/SpeechEngine.kt` | Delayed restarts, recogniser re-creation on busy/client errors, clear language error, status callbacks |
| `app/src/main/java/com/hearme/app/ui/talk/TalkViewModel.kt` | Caption status, online-consent retry, TTS ready-queue, voice fallback, volume check, stop speaking; sign recognition loop, sentence, dataset recording |
| `app/src/main/java/com/hearme/app/ui/talk/TalkScreen.kt` | Caption status line, "Allow online captions" fix button, TTS problems + volume warning + speaking indicator |
| `app/src/main/java/com/hearme/app/ui/talk/SignTab.kt` | Redesigned: supported-vocabulary card, Start/Stop, status line, sentence card (Speak / Show card / Undo / Clear), taught signs (kept), training-data collection |
| `app/src/main/java/com/hearme/app/ml/SignEngine.kt` | Trained model + taught signs, Unsupported result, timestamp/rotation safety |
| `app/src/main/java/com/hearme/app/ml/SignFeatures.kt` **NEW** | Shared features (same maths as the Python tools) |
| `app/src/main/java/com/hearme/app/ml/SignModel.kt` **NEW** | Loads `assets/sign_model.json` (trained MLP), pure-Kotlin inference |
| `app/src/main/java/com/hearme/app/ml/SignDataset.kt` **NEW** | Saves/shares training CSV |
| `app/src/main/java/com/hearme/app/domain/SignSentenceBuilder.kt` **NEW** | Words → sentence, duplicate prevention |
| `app/src/main/java/com/hearme/app/ui/diagnostics/SoundCheckScreen.kt` **NEW** | Live mic level, YAMNet top 5, per-sound bars vs threshold, boost switch |
| `app/src/main/java/com/hearme/app/ui/home/HomeScreen.kt` | Status card with live mic meter + last alert, honest "Checking microphone" state, 6 quick-action tiles (responsive), new error |
| `app/src/main/java/com/hearme/app/ui/settings/SettingsScreen.kt` | Grouped into cards; Sound detection card (Sound check, boost, battery); hardware notes for vibration/flash |
| `app/src/main/java/com/hearme/app/ui/sounds/SoundsScreen.kt` | Sound check shortcut |
| `app/src/main/java/com/hearme/app/ui/sounds/AddSoundWizard.kt` | Uses the same mic set-up/boost as live listening |
| `app/src/main/java/com/hearme/app/ui/components/Components.kt` | `SectionCard`, `LevelMeter`, `StatusLine` |
| `app/src/main/java/com/hearme/app/ui/MainNav.kt` | Sound check route |
| `app/src/main/java/com/hearme/app/ui/onboarding/OnboardingScreen.kt` | Test buttons use the new test path |
| `app/src/main/java/com/hearme/app/data/SettingsRepository.kt` | `boost_quiet_sounds` setting; caption language follows app language until chosen |
| `app/src/main/res/values/strings.xml`, `values-ur/strings.xml` | ~80 new texts (English + Urdu); team names removed from About |
| `app/src/main/AndroidManifest.xml` | FileProvider for sharing the training CSV |
| `app/src/main/res/xml/file_paths.xml` **NEW** | FileProvider paths |
| `app/src/test/.../SoundDetectorTest.kt`, `SignSentenceBuilderTest.kt` **NEW** | Unit tests |
| `tools/sign_training/*` **NEW** | Train + export sign model; extract features from videos |
| `tools/sound_eval/*` **NEW** | Measure detection on your own recordings |

No Gradle, SDK, Kotlin or package changes. No new dependencies (`org.json` and `FileProvider`
are already part of Android / androidx.core).

## 4. Files you must NOT replace or delete
- `app/src/main/assets/yamnet.tflite`, `hand_landmarker.task` (and later `sign_model.json`) on your computer – they are not in the ZIP.
- `local.properties`, `.idea/`, your signing keys, `gradle/wrapper/` (unchanged).
- The app's data on the phone: install **over** the old app (do not uninstall) to keep history, custom sounds and settings.
