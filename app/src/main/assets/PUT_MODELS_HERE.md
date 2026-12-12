# Model files (download once, then rebuild)

Put this file in this folder (`app/src/main/assets/`). They are NOT in the ZIP.

| File name (exact)       | What it does                     | Where to get it |
|-------------------------|----------------------------------|-----------------|
| `yamnet.tflite`         | Sound detection (521 sound types) — **required** | https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/audio_classification/android/lite-model_yamnet_classification_tflite_1.tflite (rename to `yamnet.tflite`) — or Kaggle: google/yamnet → TFLite → classification-tflite. Use the *classification* version (it contains the label list). |

Without them the app still runs and says clearly what is missing (Home / Sound check).
If Sound check lists "labels not found", the YAMNet file is not the official one.
