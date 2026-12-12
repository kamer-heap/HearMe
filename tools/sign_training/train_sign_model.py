"""
Train HearMe's sign classifier and export assets/sign_model.json.

Input: one or more CSV files with a header row "label,f0,...,f377" - exported from the app
(Sign tab > Collect training data > Share CSV) or made by extract_from_videos.py.
Every row is one example (~0.7 s of hand movement, see SignFeatures.kt).

    pip install numpy scikit-learn
    python train_sign_model.py data/*.csv --out ../../app/src/main/assets/sign_model.json

Recommended data: 30+ examples per sign from 5+ different people, different light and clothes,
plus a label "_none" with random hand movements / resting hands so the app can say
"not a supported sign" instead of forcing a guess.

The script holds back 20 % of the examples (or whole people with --group-column) and prints the
accuracy and confusion matrix on those - that is your evidence of how well it works. Do not ship
a model whose held-out accuracy you have not checked.
"""
import argparse
import csv
import json
import sys

import numpy as np
from sklearn.metrics import classification_report, confusion_matrix
from sklearn.model_selection import GroupShuffleSplit, train_test_split
from sklearn.neural_network import MLPClassifier

FEATURES = 378
FEATURE_NAME = "seq_stats_v1"
WINDOW = 20


def load(paths, group_column=None):
    X, y, groups = [], [], []
    for p in paths:
        with open(p, newline="", encoding="utf-8") as f:
            r = csv.reader(f)
            header = next(r)
            gi = header.index(group_column) if group_column and group_column in header else None
            fi = [i for i, h in enumerate(header) if h.startswith("f")]
            if len(fi) != FEATURES:
                sys.exit(f"{p}: expected {FEATURES} feature columns, found {len(fi)}")
            for row in r:
                if not row:
                    continue
                y.append(row[0].strip().lower())
                X.append([float(row[i]) for i in fi])
                groups.append(row[gi] if gi is not None else p)
    return np.asarray(X, dtype=np.float32), np.asarray(y), np.asarray(groups)


def export(model, mean, scale, labels, path):
    layers = []
    n = len(model.coefs_)
    for k, (W, b) in enumerate(zip(model.coefs_, model.intercepts_)):
        act = model.activation if k < n - 1 else ("softmax" if len(labels) > 2 else "logistic")
        layers.append({"W": np.round(W, 6).tolist(), "b": np.round(b, 6).tolist(), "activation": act})
    if len(labels) == 2:
        # sklearn uses one logistic output for 2 classes; expand to 2 softmax outputs
        W, b = model.coefs_[-1], model.intercepts_[-1]
        layers[-1] = {
            "W": np.round(np.hstack([-W / 2, W / 2]), 6).tolist(),
            "b": np.round(np.array([-b[0] / 2, b[0] / 2]), 6).tolist(),
            "activation": "softmax",
        }
    out = {
        "format": "hearme-sign-mlp-1",
        "feature": FEATURE_NAME,
        "window": WINDOW,
        "labels": [str(l) for l in labels],
        "mean": np.round(mean, 6).tolist(),
        "scale": np.round(scale, 6).tolist(),
        "layers": layers,
    }
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f)


def forward(js, x):
    """Same maths as SignModel.predict() in the app (used to verify the export)."""
    v = (np.asarray(x, dtype=np.float64) - np.array(js["mean"])) / np.where(np.array(js["scale"]) == 0, 1, np.array(js["scale"]))
    for L in js["layers"]:
        v = v @ np.array(L["W"]) + np.array(L["b"])
        a = L["activation"]
        if a == "relu":
            v = np.maximum(v, 0)
        elif a == "tanh":
            v = np.tanh(v)
        elif a == "softmax":
            e = np.exp(v - v.max())
            v = e / e.sum()
        elif a == "logistic":
            v = 1 / (1 + np.exp(-v))
    return v


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("csv", nargs="+")
    ap.add_argument("--out", default="sign_model.json")
    ap.add_argument("--group-column", help="column with the signer's name, to test on unseen people")
    ap.add_argument("--hidden", default="128,64")
    ap.add_argument("--min-per-label", type=int, default=10)
    args = ap.parse_args()

    X, y, groups = load(args.csv, args.group_column)
    labels, counts = np.unique(y, return_counts=True)
    print("examples per label:", dict(zip(labels, counts)))
    few = [l for l, c in zip(labels, counts) if c < args.min_per_label]
    if few:
        sys.exit(f"too few examples for {few} (need {args.min_per_label}+ each)")
    if len(labels) < 2:
        sys.exit("need at least 2 labels (add '_none' examples)")

    if args.group_column and len(set(groups)) > 1:
        tr, te = next(GroupShuffleSplit(test_size=0.2, random_state=0).split(X, y, groups))
        print("test set = unseen signers:", sorted(set(groups[te])))
    else:
        tr, te = train_test_split(np.arange(len(y)), test_size=0.2, random_state=0, stratify=y)

    mean = X[tr].mean(axis=0)
    scale = X[tr].std(axis=0)
    scale[scale < 1e-6] = 1.0
    Xs = (X - mean) / scale

    hidden = tuple(int(h) for h in args.hidden.split(","))
    model = MLPClassifier(hidden_layer_sizes=hidden, activation="relu", alpha=1e-3,
                          max_iter=600, early_stopping=True, random_state=0)
    model.fit(Xs[tr], y[tr])
    pred = model.predict(Xs[te])
    print(f"\nheld-out accuracy: {(pred == y[te]).mean():.3f} on {len(te)} examples")
    print(classification_report(y[te], pred, zero_division=0))
    print("confusion matrix (rows = true, columns = predicted):", [str(c) for c in model.classes_])
    print(confusion_matrix(y[te], pred, labels=model.classes_))

    proba = model.predict_proba(Xs[te])
    conf = proba.max(axis=1)
    for t in (0.6, 0.7, 0.8, 0.9):
        keep = conf >= t
        acc = (model.classes_[proba.argmax(axis=1)][keep] == y[te][keep]).mean() if keep.any() else float("nan")
        print(f"confidence >= {t}: answers {keep.mean():.0%} of signs, {acc:.3f} of those correct")

    # Refit on everything for the shipped model, then verify the exported maths.
    model.fit(Xs, y)
    export(model, mean, scale, list(model.classes_), args.out)
    with open(args.out, encoding="utf-8") as f:
        js = json.load(f)
    ref = model.predict_proba(Xs[:20])
    mine = np.array([forward(js, x) for x in X[:20]])
    err = float(np.abs(ref - mine).max())
    print(f"\nexport check: max difference vs scikit-learn = {err:.2e}")
    if err > 1e-3:
        sys.exit("export mismatch - do not use this file")
    print(f"wrote {args.out} with labels {js['labels']}")


if __name__ == "__main__":
    main()
