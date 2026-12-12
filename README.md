# HearMe 1.1 – start here

**New in 1.1:** a new microphone set-up for real-world sounds, a new sound decision step that
fixes wrong labels (fire alarm shown as baby crying), strong distinct vibration and repeated
blinking, reliable captions and speech, real sign-to-text pipeline (trained model + taught signs,
sentence building), live *Sound check* screen, cleaner card-based UI.
Read these files:

| File | What it tells you |
|---|---|
| `CHANGES.md` | Every problem found, its real cause, and every modified/new file |
| `TESTING.md` | What was verified here and the checklist for your phone |
| `SIGN_LANGUAGE.md` | Supported vocabulary, limits, how to train the sign model |
| `app/src/main/assets/PUT_MODELS_HERE.md` | Model files you must add |

## Updating your project in Android Studio (beginner steps)

1. **Close Android Studio.** Make a backup copy of your current `HearMe` folder (for example
   `HearMe_backup`).
2. In your current project, note the model files in `app/src/main/assets/`
   (`yamnet.tflite`, `hand_landmarker.task`) – **keep them**.
3. Unzip `HearMe_v1.1.zip`. Copy everything from the unzipped `HearMe` folder **over** your
   project folder and choose *Replace* for files with the same name. (Or copy only the files
   listed in `CHANGES.md`; the `changed_files` folder in the delivery has exactly those, in the
   same folder structure.) Do not delete your `assets` model files, `local.properties` or `.idea`.
4. Open the project in Android Studio. Wait for *Gradle sync* (bottom bar) to finish.
5. *Build → Clean Project*, then *Build → Make Project*.
6. Plug in your phone (Developer options → USB debugging on) and press *Run ▶*.
   Install over the old app – **do not uninstall it first**, so history and settings stay.
7. Go through `TESTING.md`.

---

# HearMe – Android app for Deaf and hard-of-hearing people

Sound awareness, live captions, type-to-speak and sign-to-text, built from the
*HearMe Mobile App Design and HCI Specification v1.0*.
Kotlin · Jetpack Compose · Material 3 · Room · DataStore · TensorFlow Lite (YAMNet) · MediaPipe · CameraX.

## Run it

1. Open the `HearMe` folder in **Android Studio** (Ladybug or newer). Let Gradle sync.
2. Download the two model files into `app/src/main/assets/` (links in `app/src/main/assets/PUT_MODELS_HERE.md`):
   - `yamnet.tflite` (sound detection)
   - `hand_landmarker.task` (Sign mode)
3. Run on a **real phone** (Android 8.0+). Emulators have no real microphone, vibration or flash.

> Spec Phase 0: test background listening with the screen locked for 30+ minutes on the phones
> your users actually have before building on it.

## What is in the app (spec → code)

| Spec | Where |
|------|-------|
| Onboarding: Welcome + safety → permissions (explained first) → language / text size / mode → Test my alerts | `ui/onboarding/OnboardingScreen.kt` |
| Home: status card with switch, Pause 1 h, mode chips, Start talking / Sign to text, recent alerts, error banner | `ui/home/HomeScreen.kt` |
| Alert screen: full screen, colour + icon + text + vibration, I am aware / SOS / Mute 1 h / Wrong alert? | `ui/alert/AlertActivity.kt` |
| Talk → Listen: live captions (Urdu / English), bigger/smaller text, quick phrases, reply by typing | `ui/talk/TalkScreen.kt`, `ml/SpeechEngine.kt` |
| Talk → Type: type-to-speak, speed, editable quick phrases, full-screen "Show card" | `ui/talk/TalkScreen.kt` |
| Talk → Sign (beta): camera + hand landmarks, confidence, Speak / Clear, teach your own signs | `ui/talk/SignTab.kt`, `ml/SignEngine.kt` |
| Sounds: per-sound switch, severity per mode, sensitivity, mute 1 h, feel alert, warning if fire alarm off | `ui/sounds/SoundsScreen.kt` |
| Add my sound: 4-step wizard (Name → Record 3–5 → Test → Alert level) | `ui/sounds/AddSoundWizard.kt` |
| Settings: language, text size, theme (incl. high contrast), vibration, flash, test alerts, battery, contacts, SOS, online-caption consent, auto-delete, delete all data, help, about + safety | `ui/settings/*` |
| History: search, filter, delete with Undo | `ui/history/HistoryScreen.kt` |
| Background listening (foreground service, type microphone) | `service/SoundMonitorService.kt` |
| Priority Engine: mode × severity × 2-of-3 windows × 30 s cooldown × mute | `domain/PriorityEngine.kt` (+ unit tests) |
| Alerts: notification channels, vibration patterns, torch ≤ 2 Hz, full-screen intent with fallback | `service/AlertDispatcher.kt` |
| Never fail silently (DP8): persistent "Listening stopped. Tap to restart" | `SoundMonitorService.onDestroy`, `AlertDispatcher.showProblem` |
| Quick Settings tile | `service/ListeningTileService.kt` |
| SOS with location (opens messages app, user taps Send – no SEND_SMS) | `service/SosHelper.kt` |
| Design tokens from spec 6.1 | `ui/theme/Theme.kt`, `ui/SeverityStyle.kt` |
| English + Urdu (RTL) | `res/values/strings.xml`, `res/values-ur/strings.xml` |

## Interface changes made for ease of use

The spec's screens and rules are kept. On top of them:

- **Plain, action-first wording everywhere** ("Where are you?" above the mode chips, a one-line hint under each mode explaining what changes).
- **Every error has a fix button** (open settings, restart, install voice, add recordings).
- **Big targets**: all buttons ≥ 48 dp, primary buttons 56 dp, whole settings rows are tappable, Back/Next pinned at the bottom (thumb zone).
- **Pause 1 hour / Resume now** directly on the Home status card and in the notification.
- **Battery hint** appears on Home only when the phone may kill HearMe.
- **Show card → "Turn around"** flips the text 180° so the person across the counter can read it.
- **Reply bar inside Listen**: captions, quick phrases and typing on one screen, so a conversation never needs tab switching.
- **Tap any caption** to show it full screen.
- **Language switch for captions** (اردو / English) right above the captions; **A− / A+** buttons instead of a hidden setting.
- **Sounds screen**: edit any mode without switching to it; "Feel this alert" button per sound; fire-alarm-off warning.
- **Wizard**: big round record button, sample dots, "Remove last recording", optional test with a clear "found / not found".
- **Sign mode works without a trained model**: users (ideally a Deaf signer) can *teach* signs with 3 captures each.
- **Test alerts never pollute History**, and a "TEST" banner shows on the alert screen.
- **High-contrast theme** (black / white / yellow) for outdoors, plus in-app text size up to 200 %.
- **Online captions need explicit consent** (dialog names the provider); off by default.

## Known limits (be honest in the report)

- Detection thresholds (`PriorityEngine.thresholdFor`) are starting values — tune them with real recordings.
- Captions use the phone's SpeechRecognizer; Urdu availability and quality vary by phone. Benchmark WER (spec 8.3).
- Sound alerts pause while captions or the wizard use the microphone (Android does not share the mic); the UI says so.
- Full-screen alerts over the lock screen need the "full-screen intent" permission on Android 14+; Settings shows a link when it is missing, otherwise a heads-up notification + vibration + flash is used.
- Sign mode recognises static hand shapes taught on the device; it is labelled Beta.
- Uses manual dependency wiring (`HearMeApp`) instead of Hilt to keep the project small; swapping in Hilt later is straightforward.
