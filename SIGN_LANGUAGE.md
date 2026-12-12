# Sign to text – what works, what is needed

## How it works
Camera (front) → **MediaPipe Hand Landmarker** finds 21 points per hand → HearMe turns ~0.7 s
of those points into 378 numbers (`SignFeatures.kt`: hand shape + movement) → a **classifier**
names the sign → the English word is added to the sentence.

MediaPipe does **not** know any sign. Recognition needs one of these (both can be used together):

| Source | What you do | Good for |
|---|---|---|
| **Trained model** `assets/sign_model.json` | Collect examples, train on a computer (below), copy the file in, rebuild | Moving signs (Hello, Thank you, Please), many signers |
| **Taught signs** (Sign tab → "Signs HearMe knows" → Teach a sign) | 3 captures of a still hand shape | Quick personal signs, no computer needed |

If neither matches with enough confidence the app shows **"Sign not recognised"** – it never
guesses. Only the signs listed in "Supported signs" can be recognised. This is **isolated-word
recognition, not sign-language translation** (no grammar, facial expressions or sentences).

**Status today:** no trained model is included, because no labelled sign data was provided.
Until you add one, Hello / Thank you / Yes / No / Help / Please are recognised **only if you
teach them** in the app (still-shape signs work best this way).

## Train a real model for Hello, Thank you, Yes, No, Help, Please

1. **Decide the sign language** (PSL or ASL) and ask a Deaf signer to show the exact signs.
2. **Collect examples on the phone**: Sign tab → Start recognition → "Collect training data".
   Type the word (`hello`, `thank_you`, `yes`, `no`, `help`, `please`), start signing, tap
   *Record example*, keep signing ~1 s. Aim for **30–50 examples per sign from at least 5
   people**, in different light. Also record **`_none`** examples (hands resting, scratching
   face, random movement) – this is how the model learns to say "not a supported sign".
3. *Share CSV* → send `sign_dataset.csv` to your computer (one CSV per phone/person is fine).
   *Optional:* use public videos instead, e.g. **WLASL** or **MS-ASL** (ASL word clips) or a PSL
   word dataset you have rights to, with `tools/sign_training/extract_from_videos.py`
   (needs `pip install mediapipe opencv-python` and `hand_landmarker.task`; this script was
   written to match the app but could not be run in the build environment).
4. Train (Windows/Mac/Linux, Python 3.9+):
   ```
   cd tools/sign_training
   pip install numpy scikit-learn
   python train_sign_model.py path/to/*.csv --out ../../app/src/main/assets/sign_model.json
   ```
   If your CSV has a `signer` column, add `--group-column signer` to test on people the model
   never saw (the honest test).
5. Read the printout: **held-out accuracy**, confusion matrix, and the "confidence ≥ 0.7" line
   (the app's threshold, `SignEngine.MODEL_THRESHOLD`). Only ship the model if these are good
   enough for you; the script also checks that the exported file gives the same answers as the
   trained model.
6. Rebuild and install. The Sign tab's "Supported signs" card now lists the model's words.

The training script was verified in this project on generated data (export check difference
< 1e-5). Generated data says nothing about real accuracy – only your held-out results do.

## Limitations
- Single words; signs must be done fully in view of the front camera, in good light.
- Accuracy depends entirely on the amount and variety of training data.
- Two-handed signs work if both hands are visible; face/body cues are not used.
