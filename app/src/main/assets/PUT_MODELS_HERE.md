# Model files (download once, then rebuild)

Put these files in this folder (`app/src/main/assets/`). They are NOT in the ZIP.

| File name (exact)       | What it does                     | Where to get it |
|-------------------------|----------------------------------|-----------------|
| `yamnet.tflite`         | Sound detection (521 sound types) — **required** | https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/audio_classification/android/lite-model_yamnet_classification_tflite_1.tflite (rename to `yamnet.tflite`) — or Kaggle: google/yamnet → TFLite → classification-tflite. Use the *classification* version (it contains the label list). |
| `hand_landmarker.task`  | Hand tracking for Sign mode — **required for Sign** | https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task |
| `sign_model.json`       | Trained sign classifier — optional | Make it yourself with `tools/sign_training/train_sign_model.py` (see `SIGN_LANGUAGE.md`) |

Without them the app still runs and says clearly what is missing (Home / Sound check / Sign tab).
If Sound check lists "labels not found", the YAMNet file is not the official one.
