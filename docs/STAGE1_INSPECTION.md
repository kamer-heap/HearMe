# Stage 1 — Project inspection (HearMe v1.1)

Date: 2026-12-12 · Baseline: Git tag `v1.1-baseline` on `main`; work continues on branch `stage2-cleanup`.

> Verification limits: this environment cannot compile Android code (no Android SDK, Maven
> blocked) or run a phone. "Status" below is from reading the code, not from device tests.

## 1. Architecture

| Layer | Files | Notes |
|---|---|---|
| App / DI | `HearMeApp.kt` (manual container), `MainActivity.kt` | Seeds built-in sounds, auto-deletes old history |
| Navigation | `ui/MainNav.kt` | Bottom tabs: Home, Talk, Sounds, Settings. Extra routes: History, Add sound, Contacts, Help, Sound check |
| Data | `data/Entities.kt`, `data/Database.kt` (Room **v1**), `data/SettingsRepository.kt` (DataStore) | Tables: sound_profiles, alert_events, messages, emergency_contacts, **sign_templates** |
| Detection | `ml/SoundEngine.kt` (AudioRecord + YAMNet via TFLite Task Audio), `domain/SoundDetector.kt`, `domain/PriorityEngine.kt`, `domain/BuiltInSounds.kt` | One microphone owner: `SoundMonitorService` |
| Service | `service/SoundMonitorService.kt` (FGS type microphone), `ListeningState.kt`, `ListeningTileService.kt` | |
| Alerts | `service/AlertDispatcher.kt`, `service/AlertEffects.kt`, `ui/alert/AlertActivity.kt`, `service/AlertActionReceiver.kt` | Torch uses `CameraManager.setTorchMode` (no CAMERA permission needed) |
| Talk | `ml/SpeechEngine.kt` (SpeechRecognizer), `ui/talk/TalkViewModel.kt`, `ui/talk/TalkScreen.kt` (Listen / Type / Sign tabs) | TTS inside TalkViewModel |
| Sign | `ml/Sign*.kt`, `ui/talk/SignTab.kt`, `domain/SignSentenceBuilder.kt`, `tools/sign_training/` | CameraX + MediaPipe |
| SOS | `service/SosHelper.kt`, `ui/settings/ContactsScreen.kt` | Opens SMS app with location |
| Tools | `tools/sound_eval/` (Python port of detector + YAMNet evaluator) | |

Dependencies (app/build.gradle.kts): Compose BOM 2024.12, Room 2.6.1, DataStore, Navigation,
CameraX 1.4.1 (**sign only**), MediaPipe tasks-vision 0.10.20 (**sign only**),
TFLite task-audio 0.4.4 (YAMNet). Models: **none in the project** (`yamnet.tflite` must be added).

## 2. Feature status (code reading)

| Feature | Status | Gap vs. new requirements |
|---|---|---|
| Sound detection (YAMNet) | Implemented, untested on device | Keep YAMNet. Need per-category thresholds, Confirmed/Possible below-threshold events |
| Monitoring during Talk | **Conflicts** | Talk sends `ACTION_PAUSE_CAPTURE` → monitoring stops whenever captions run |
| Error states | **Bug** | Model file corrupt, audio-init failure and generic errors are all reported as "microphone busy"; no "model loading" state |
| Alert patterns | Implemented, differ from spec | LOW is silent; Medium 2 taps; High 2×3; Critical stops after 3 min (spec: no timeout) |
| Stop Alert | Present as "I am aware" | Rename to **Stop Alert**; also on notification and Home |
| Duplicate prevention | Present | 5 s burst rule can hide a *different* important sound — must refine |
| Talk captions | Implemented (single language) | No translation; captions are saved to the `messages` table |
| Text-to-speech | Implemented (Type tab) | Keep; move out of the Talk caption screen |
| Custom sounds | Implemented (fingerprints only) | Audio is not kept, so it can't be replayed or re-processed |
| History | Implemented | Add explicit Confirmed / Possible label (field `possible` already exists — no schema change) |
| Onboarding | Implemented | No splash; no battery guidance step (Samsung/Oppo) |
| Reboot | Not implemented | Android 14+ forbids starting a microphone FGS from BOOT_COMPLETED → can only offer "Tap to resume" notification |
| SOS + Contacts | Complete and integrated (Contacts CRUD, location permission, SMS intent, Alert screen button, Settings, Home tile) | Recommend keep |
| Sign language | Implemented | **To remove** (Stage 2) |
| Data safety | **Risk** | `fallbackToDestructiveMigration()` would wipe all user data on any version bump without a migration |

## 3. Sign-language removal map (Stage 2)

Delete: `ml/SignEngine.kt`, `ml/SignModel.kt`, `ml/SignFeatures.kt`, `ml/SignDataset.kt`,
`domain/SignSentenceBuilder.kt`, `ui/talk/SignTab.kt`, `test/.../SignSentenceBuilderTest.kt`,
`tools/sign_training/`, `SIGN_LANGUAGE.md`, `res/xml/file_paths.xml`.
Edit: `HearMeApp.kt` (signEngine), `TalkViewModel.kt`, `TalkScreen.kt` (Sign tab),
`HomeScreen.kt` (tile), `SettingsScreen.kt` (deleteAll), `AndroidManifest.xml` (CAMERA
permission, camera features, FileProvider), `app/build.gradle.kts` (CameraX, MediaPipe,
`task` noCompress), strings (47 `sign_*` + related), README/TESTING/CHANGES/PUT_MODELS_HERE.
**Database:** `SignTemplate`/`SignDao` live in Room v1. Options: (a) keep the table definition
unused — no migration, zero data risk (recommended); (b) Migration 1→2 that drops the table.
CAMERA permission: used only by Sign → safe to remove (flashlight does not need it).

## 4. Microphone concurrency findings (decides Talk design)

Android documentation (sharing audio input):
- Two ordinary apps can never capture at the same time; one receives silence. With no
  privacy-sensitive source, the app with UI on top gets audio.
- The Assistant app can capture in the background alongside an ordinary app.
- `SpeechRecognizer` usually runs inside the Google app (another app) — so whether HearMe's
  monitoring and captions both get audio depends on the device (e.g. whether the Google app is
  the default Assistant). **Must be tested on your phones.**
- Android 13+ adds `RecognizerIntent.EXTRA_AUDIO_SOURCE`: HearMe could own the single
  microphone and pass the same audio to the recognizer. Recognizer support varies → must test.

Planned approach (Stage 3/5): keep **one** HearMe microphone owner; try (1) shared audio via
EXTRA_AUDIO_SOURCE on Android 13+, (2) concurrent capture with silence detection, (3) if the
monitoring stream goes silent, show **"Sound alerts paused"** and resume the moment captions stop.
Status is driven by what the audio stream actually delivers, never assumed.

## 5. Translation
ML Kit on-device Translation supports Urdu (`ur`) ↔ English. Models download on first use
(needs internet once; ~30 MB per language) → requires new dependency `com.google.mlkit:translate`.
Urdu speech recognition is provided by the phone's speech service; offline Urdu is not
guaranteed and must be checked per device.

## 6. Stage plan (each stage ends with a report and waits for confirmation)

| Stage | Main files |
|---|---|
| 2 Cleanup | Sign removal map above; SOS/Contacts kept; replace destructive DB fallback with explicit migrations |
| 3 Detection | `BuiltInSounds.kt` (per-category confirm/possible thresholds), `SoundDetector.kt`, `PriorityEngine.kt`, `SoundEngine.kt`, `SoundMonitorService.kt`, new `AudioHub` (single mic owner, shared stream), Python `tools/sound_eval/` kept in sync, tests |
| 4 Alerts | `Severity.kt` (Low 1 / Medium 4 / High 4 strong / Critical repeat), `AlertEffects.kt` (no timeout), `AlertDispatcher.kt`, `AlertActivity.kt` (Stop Alert), `ListeningState.kt` + error states, reboot "tap to resume" |
| 5 Talk | New Talk screen (English/Urdu, Start/Stop, original + translation, model status, warning, silence auto-stop), `SpeechEngine.kt`, new `Translator` wrapper, TTS moved to its own screen, no caption saving |
| 6 UI | Splash, onboarding with battery guidance + safety notice, Home, History (Confirmed/Possible), Custom Sounds, Settings, wording |
| 7 Docs/tests | README, TESTING (device test sheet), detector docs |
