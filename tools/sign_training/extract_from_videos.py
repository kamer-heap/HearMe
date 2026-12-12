"""
Turn sign videos into training rows with EXACTLY the app's features (SignFeatures.kt).

Folder layout:  videos/<label>/<anything>.mp4    (one sign per clip; e.g. clips from WLASL
                 or your own recordings). Add videos/_none/ with clips of no sign.

    pip install mediapipe opencv-python numpy
    python extract_from_videos.py videos hand_landmarker.task out.csv [--signer-from-folder]

Every 20-frame window that has a hand becomes one example (step 10 frames).
Frames are mirrored first, like the app's front camera, so "Left" means the same hand.

NOTE: written to match the app but not run in this project's build environment
(MediaPipe models could not be downloaded there). Check the output on a few clips.
"""
import csv
import os
import sys

import cv2
import mediapipe as mp
import numpy as np

WINDOW, STEP, MIN_FRAMES = 20, 10, 15


def frame_features(result):
    out = np.zeros(126, dtype=np.float32)
    used = [False, False]
    for i, hand in enumerate(result.hand_landmarks):
        side = result.handedness[i][0].category_name if i < len(result.handedness) else None
        slot = 0 if side == "Left" else 1
        if used[slot]:
            slot = 1 - slot
        if used[slot] or len(hand) < 21:
            continue
        used[slot] = True
        w = hand[0]
        scale = max(((p.x - w.x) ** 2 + (p.y - w.y) ** 2) ** 0.5 for p in hand) or 1.0
        for j in range(21):
            p = hand[j]
            b = slot * 63 + j * 3
            out[b:b + 3] = [(p.x - w.x) / scale, (p.y - w.y) / scale, (p.z - w.z) / scale]
    return out


def sequence(frames):
    if len(frames) < MIN_FRAMES:
        return None
    F = np.stack(frames)
    return np.concatenate([F.mean(0), F.std(0), F[-1] - F[0]])


def main(video_root, model_path, out_csv, signer_from_folder=False):
    BaseOptions = mp.tasks.BaseOptions
    HL = mp.tasks.vision.HandLandmarker
    opts = mp.tasks.vision.HandLandmarkerOptions(
        base_options=BaseOptions(model_asset_path=model_path),
        running_mode=mp.tasks.vision.RunningMode.VIDEO, num_hands=2,
        min_hand_detection_confidence=0.5, min_hand_presence_confidence=0.5, min_tracking_confidence=0.5)
    rows = 0
    with HL.create_from_options(opts) as lm, open(out_csv, "w", newline="") as f:
        w = csv.writer(f)
        header = ["label"] + [f"f{i}" for i in range(378)] + (["signer"] if signer_from_folder else [])
        w.writerow(header)
        for label in sorted(os.listdir(video_root)):
            d = os.path.join(video_root, label)
            if not os.path.isdir(d):
                continue
            for name in sorted(os.listdir(d)):
                cap = cv2.VideoCapture(os.path.join(d, name))
                fps = cap.get(cv2.CAP_PROP_FPS) or 30
                feats, t = [], 0
                while True:
                    ok, frame = cap.read()
                    if not ok:
                        break
                    frame = cv2.flip(frame, 1)
                    img = mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
                    res = lm.detect_for_video(img, int(t * 1000 / fps))
                    t += 1
                    if res.hand_landmarks:
                        feats.append(frame_features(res))
                cap.release()
                for s in range(0, max(1, len(feats) - WINDOW + 1), STEP):
                    seq = sequence(feats[s:s + WINDOW])
                    if seq is not None:
                        extra = [name.split("_")[0]] if signer_from_folder else []
                        w.writerow([label] + [f"{v:.5f}" for v in seq] + extra)
                        rows += 1
    print(f"wrote {rows} examples to {out_csv}")


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3], "--signer-from-folder" in sys.argv)
