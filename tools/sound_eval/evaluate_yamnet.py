"""
Measure HearMe's sound detection on real recordings - evidence for thresholds, not guesses.

Folder layout (16 kHz mono WAV is best; other rates are resampled):
    recordings/fire_alarm/*.wav   recordings/siren/*.wav   recordings/car_horn/*.wav
    recordings/doorbell/*.wav     recordings/door_knock/*.wav   recordings/baby_cry/*.wav
    recordings/background/*.wav   (TV, talking, traffic - should give NO alert)
Record them the way the app hears them: phone mic, sound source 1-5 m away.

    pip install numpy scipy ai-edge-litert      (or: tflite-runtime)
    python evaluate_yamnet.py ../../app/src/main/assets/yamnet.tflite recordings

Prints, per file, the sound HearMe would pick and its score; per class, how often it was right;
and how many background files would have alerted at each sensitivity.
"""
import os
import sys
import zipfile

import numpy as np
from scipy.io import wavfile
from scipy.signal import resample_poly

from hearme_detector import Det, sounds

try:
    from ai_edge_litert.interpreter import Interpreter
except ImportError:
    from tflite_runtime.interpreter import Interpreter

RATE, WIN, HOP = 16000, 15600, 8000


def labels_from_model(path):
    with zipfile.ZipFile(path) as z:  # TFLite metadata stores the label file as a zip entry
        name = next(n for n in z.namelist() if n.endswith(".txt"))
        return [l.strip() for l in z.read(name).decode().splitlines() if l.strip()]


def load_wav(p):
    sr, x = wavfile.read(p)
    x = x.astype(np.float32)
    if x.ndim > 1:
        x = x.mean(axis=1)
    if np.abs(x).max() > 1.5:
        x /= 32768.0
    if sr != RATE:
        from math import gcd
        g = gcd(sr, RATE)
        x = resample_poly(x, RATE // g, sr // g).astype(np.float32)
    return x


def boost(w):  # same as SoundEngine.applyGain
    rms = float(np.sqrt(np.mean(w * w)))
    g = 1.0 if rms < 0.0015 or rms >= 0.05 else min(0.05 / rms, 8.0)
    return np.clip(w * g, -1, 1)


def main(model_path, root, use_boost=True):
    it = Interpreter(model_path=model_path)
    it.allocate_tensors()
    inp, out = it.get_input_details()[0], it.get_output_details()[0]
    labels = labels_from_model(model_path)
    missing = sorted({l for _, ls, _ in sounds for l in ls} - set(labels))
    if missing:
        print("WARNING labels not in model:", missing)
    results = []
    for cls in sorted(os.listdir(root)):
        d = os.path.join(root, cls)
        if not os.path.isdir(d):
            continue
        for f in sorted(os.listdir(d)):
            if not f.lower().endswith(".wav"):
                continue
            x = load_wav(os.path.join(d, f))
            det, best = Det(), (None, 0.0)
            for s in range(0, max(1, len(x) - WIN + 1), HOP):
                w = x[s:s + WIN]
                if len(w) < WIN:
                    w = np.pad(w, (0, WIN - len(w)))
                w = boost(w) if use_boost else w
                it.set_tensor(inp["index"], w.reshape(inp["shape"]).astype(np.float32))
                it.invoke()
                scores = it.get_tensor(out["index"]).reshape(-1)
                winner, _, sm = det.process(dict(zip(labels, map(float, scores))))
                if winner and sm[winner] > best[1]:
                    best = (winner, sm[winner])
            results.append((cls, f, best[0], best[1]))
            print(f"{cls:12s} {f:30s} -> {best[0]!s:12s} {best[1]:.2f}")
    print("\nper class (correct = HearMe picked this sound at default sensitivity 0.275):")
    for cls in sorted({r[0] for r in results} - {"background"}):
        rs = [r for r in results if r[0] == cls]
        ok = sum(1 for r in rs if r[2] == cls and r[3] >= 0.275)
        print(f"  {cls:12s} {ok}/{len(rs)}")
    bg = [r for r in results if r[0] == "background"]
    if bg:
        for sens in (0.0, 0.25, 0.5, 0.75, 1.0):
            thr = 0.40 - 0.25 * sens
            fp = sum(1 for r in bg if r[2] and r[3] >= thr)
            print(f"  background files that would alert at sensitivity {sens:.2f} (threshold {thr:.3f}): {fp}/{len(bg)}")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2], "--no-boost" not in sys.argv)
