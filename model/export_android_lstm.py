#!/usr/bin/env python3
"""Export the trained NumPy LSTM into an Android-readable JSON asset."""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--weights", default="model/artifacts/recovery_lstm.npz")
    parser.add_argument("--metadata", default="model/artifacts/metadata.json")
    parser.add_argument("--output", default="android/app/src/main/assets/recovery_lstm.json")
    args = parser.parse_args()

    weights_path = Path(args.weights)
    metadata_path = Path(args.metadata)
    output_path = Path(args.output)

    weights = np.load(weights_path)
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    arrays = {
        name: weights[name].astype(float).tolist()
        for name in ["Wf", "Wi", "Wo", "Wg", "bf", "bi", "bo", "bg", "Wy", "by"]
    }
    payload = {
        "model_type": metadata["model_type"],
        "window_days": metadata["window_days"],
        "feature_columns": metadata["feature_columns"],
        "class_names": metadata["class_names"],
        "input_size": int(weights["input_size"][0]),
        "hidden_size": int(weights["hidden_size"][0]),
        "num_classes": int(weights["num_classes"][0]),
        "normalization": metadata["normalization"],
        "metrics": metadata["metrics"],
        "weights": arrays,
    }
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"wrote {output_path} ({output_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
